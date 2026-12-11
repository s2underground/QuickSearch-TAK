package com.atakmap.android.quicksearch.plugin.host;

import com.atakmap.android.quicksearch.plugin.core.Features;

import java.io.File;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Reads the placemarks of a KML or KMZ file: names, descriptions,
 * ExtendedData, folders, geometry and the colours of their styles. The
 * stand-in for ATAK's own importer in hosts without one (the desktop,
 * TAK-X), enough to search and draw a file; not a full KML implementation (no network links, regions,
 * models or ground overlays).
 *
 * <p>Files are untrusted: DTDs are refused (no entities, no external
 * fetches), a file may hold at most {@link #MAX_BYTES} of KML, and a KMZ
 * is read in memory, never unpacked to disk.
 */
public final class KmlReader {

    /** Most KML read from one file (uncompressed). */
    public static final long MAX_BYTES = 64L << 20;
    /** Folders nested deeper than this are skipped. */
    static final int MAX_DEPTH = 100;
    /** KML's default colour: opaque white. */
    static final int WHITE = 0xFFFFFFFF;

    private KmlReader() {
    }

    public static ImportedFile read(File f) throws IOException {
        String title = f.getName();
        if (title.toLowerCase(Locale.ROOT).endsWith(".kmz")) {
            try (ZipFile z = new ZipFile(f)) {
                ZipEntry e = kmlEntry(z);
                if (e == null)
                    throw new IOException("no KML file inside " + title);
                try (InputStream in = z.getInputStream(e)) {
                    return read(title, in);
                }
            }
        }
        try (InputStream in = new FileInputStream(f)) {
            return read(title, in);
        }
    }

    /** A KMZ's main KML: doc.kml, else the first .kml at the top, else any. */
    static ZipEntry kmlEntry(ZipFile z) {
        ZipEntry top = null, any = null;
        Enumeration<? extends ZipEntry> en = z.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            String n = e.getName().toLowerCase(Locale.ROOT);
            if (e.isDirectory() || !n.endsWith(".kml"))
                continue;
            if (n.equals("doc.kml"))
                return e;
            if (top == null && n.indexOf('/') < 0)
                top = e;
            if (any == null)
                any = e;
        }
        return top != null ? top : any;
    }

    /** Reads KML from a stream (not closed). */
    public static ImportedFile read(String title, InputStream in)
            throws IOException {
        Document doc = parse(new Limited(in, MAX_BYTES));
        ImportedFile file = new ImportedFile(title);
        Styles styles = new Styles(doc);
        visit(doc.getDocumentElement(), new ArrayList<>(), file, styles, 0);
        return file;
    }

    static Document parse(InputStream in) throws IOException {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true);
            f.setFeature(
                    "http://xml.org/sax/features/external-general-entities",
                    false);
            f.setFeature(
                    "http://xml.org/sax/features/external-parameter-entities",
                    false);
            f.setFeature("http://apache.org/xml/features/nonvalidating/"
                    + "load-external-dtd", false);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            DocumentBuilder b = f.newDocumentBuilder();
            b.setErrorHandler(new ErrorHandler() {
                @Override
                public void warning(SAXParseException e) {
                }

                @Override
                public void error(SAXParseException e) throws SAXException {
                    throw e;
                }

                @Override
                public void fatalError(SAXParseException e)
                        throws SAXException {
                    throw e;
                }
            });
            return b.parse(new InputSource(in));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("not a KML file: " + e.getMessage(), e);
        }
    }

    // ---- placemarks -----------------------------------------------------

    private static void visit(Element e, List<String> path, ImportedFile file,
            Styles styles, int depth) {
        if (depth > MAX_DEPTH)
            return;
        String n = local(e);
        if (n.equals("Placemark")) {
            placemark(e, path, file, styles);
            return;
        }
        boolean container = n.equals("Document") || n.equals("Folder");
        String name = container ? trimmed(childText(e, "name")) : null;
        if (name != null)
            path.add(name);
        for (Element c : children(e))
            visit(c, path, file, styles, depth + 1);
        if (name != null)
            path.remove(path.size() - 1);
    }

    private static void placemark(Element pm, List<String> path,
            ImportedFile file, Styles styles) {
        String name = trimmed(childText(pm, "name"));
        Map<String, String> attrs = new LinkedHashMap<>();
        String desc = childText(pm, "description");
        if (desc != null && !desc.trim().isEmpty())
            attrs.put("description", desc);
        Element ext = child(pm, "ExtendedData");
        if (ext != null) {
            for (Element d : children(ext)) {
                if (local(d).equals("Data")) {
                    put(attrs, d.getAttribute("name"), childText(d, "value"));
                } else if (local(d).equals("SchemaData")) {
                    for (Element s : children(d))
                        if (local(s).equals("SimpleData"))
                            put(attrs, s.getAttribute("name"),
                                    s.getTextContent());
                }
            }
        }

        List<Placemark.Part> parts = new ArrayList<>();
        Features.Geometry g = null;
        for (Element c : children(pm)) {
            g = geometry(c, parts, 0);
            if (g != null)
                break;
        }
        if (parts.isEmpty())
            g = null;

        Element inline = child(pm, "Style");
        Style st = inline != null ? new Style(inline)
                : styles.resolve(childText(pm, "styleUrl"));
        file.add(new Placemark(file, name, attrs, String.join("/", path), g,
                parts, st.iconHref, st.iconColor, st.lineColor,
                st.fillColor));
    }

    private static void put(Map<String, String> attrs, String key,
            String value) {
        if (key != null && !key.isEmpty() && value != null)
            attrs.put(key, value);
    }

    /** Adds the drawable parts of a geometry element; null if none. */
    private static Features.Geometry geometry(Element g,
            List<Placemark.Part> parts, int depth) {
        if (depth > MAX_DEPTH)
            return null;
        switch (local(g)) {
            case "Point": {
                double[] c = coordinates(childText(g, "coordinates"));
                if (c.length < 2)
                    return null;
                parts.add(new Placemark.Part(Placemark.Part.Kind.POINT,
                        new double[] {
                                c[0], c[1]
                        }));
                return Features.Geometry.POINT;
            }
            case "LineString":
            case "LinearRing": {
                double[] c = coordinates(childText(g, "coordinates"));
                if (c.length < 2)
                    return null;
                parts.add(new Placemark.Part(Placemark.Part.Kind.LINE, c));
                return Features.Geometry.LINE;
            }
            case "Polygon": {
                int before = parts.size();
                for (Element b : children(g)) {
                    String n = local(b);
                    if (!n.equals("outerBoundaryIs")
                            && !n.equals("innerBoundaryIs"))
                        continue;
                    Element ring = child(b, "LinearRing");
                    double[] c = ring == null ? new double[0]
                            : coordinates(childText(ring, "coordinates"));
                    if (c.length >= 2)
                        parts.add(new Placemark.Part(
                                Placemark.Part.Kind.RING, c));
                }
                return parts.size() > before ? Features.Geometry.POLYGON
                        : null;
            }
            case "Track": {
                StringBuilder sb = new StringBuilder();
                for (Element c : children(g))
                    if (local(c).equals("coord"))
                        sb.append(c.getTextContent().trim()
                                .replaceAll("\\s+", ",")).append(' ');
                double[] c = coordinates(sb.toString());
                if (c.length < 2)
                    return null;
                parts.add(new Placemark.Part(Placemark.Part.Kind.LINE, c));
                return Features.Geometry.LINE;
            }
            case "MultiGeometry":
            case "MultiTrack": {
                Features.Geometry only = null;
                int kinds = 0;
                for (Element c : children(g)) {
                    Features.Geometry k = geometry(c, parts, depth + 1);
                    if (k != null) {
                        only = k;
                        kinds++;
                    }
                }
                return kinds == 0 ? null
                        : kinds == 1 ? only : Features.Geometry.COLLECTION;
            }
            default:
                return null;
        }
    }

    /**
     * KML coordinates ("lon,lat[,alt] lon,lat ...") as lon, lat pairs;
     * tuples that aren't a valid position are skipped.
     */
    static double[] coordinates(String text) {
        if (text == null)
            return new double[0];
        String[] tuples = text.trim().replaceAll("\\s*,\\s*", ",")
                .split("\\s+");
        double[] out = new double[tuples.length * 2];
        int n = 0;
        for (String t : tuples) {
            String[] v = t.split(",");
            if (v.length < 2)
                continue;
            try {
                double lon = Double.parseDouble(v[0]);
                double lat = Double.parseDouble(v[1]);
                if (!(lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180))
                    continue;
                out[n++] = lon;
                out[n++] = lat;
            } catch (NumberFormatException e) {
                // not a number: skip the tuple
            }
        }
        double[] r = new double[n];
        System.arraycopy(out, 0, r, 0, n);
        return r;
    }

    // ---- styles ---------------------------------------------------------

    /** The parts of a KML style the desktop uses. */
    static final class Style {
        static final Style DEFAULT = new Style();

        String iconHref;
        int iconColor = WHITE, lineColor = WHITE, fillColor = WHITE;

        private Style() {
        }

        Style(Element s) {
            Element icon = child(s, "IconStyle");
            if (icon != null) {
                iconColor = color(childText(icon, "color"), WHITE);
                Element i = child(icon, "Icon");
                iconHref = i == null ? null : trimmed(childText(i, "href"));
            }
            Element line = child(s, "LineStyle");
            if (line != null)
                lineColor = color(childText(line, "color"), WHITE);
            Element poly = child(s, "PolyStyle");
            if (poly != null) {
                fillColor = color(childText(poly, "color"), WHITE);
                if ("0".equals(trimmed(childText(poly, "fill"))))
                    fillColor = 0;
            }
        }
    }

    /** The file's shared styles, by id. */
    private static final class Styles {
        final Map<String, Style> byId = new HashMap<>();
        final Map<String, String> maps = new HashMap<>();

        Styles(Document doc) {
            NodeList ss = doc.getElementsByTagNameNS("*", "Style");
            for (int i = 0; i < ss.getLength(); i++) {
                Element s = (Element) ss.item(i);
                if (!s.getAttribute("id").isEmpty())
                    byId.put(s.getAttribute("id"), new Style(s));
            }
            NodeList ms = doc.getElementsByTagNameNS("*", "StyleMap");
            for (int i = 0; i < ms.getLength(); i++) {
                Element m = (Element) ms.item(i);
                if (m.getAttribute("id").isEmpty())
                    continue;
                for (Element pair : children(m)) {
                    if (local(pair).equals("Pair") && "normal".equals(
                            trimmed(childText(pair, "key"))))
                        maps.put(m.getAttribute("id"),
                                trimmed(childText(pair, "styleUrl")));
                }
            }
        }

        /** A "#id" style or style map in this file; else the default. */
        Style resolve(String url) {
            for (int hops = 0; hops < 3; hops++) {
                url = trimmed(url);
                if (url == null || !url.startsWith("#"))
                    return Style.DEFAULT;
                String id = url.substring(1);
                Style s = byId.get(id);
                if (s != null)
                    return s;
                url = maps.get(id);
            }
            return Style.DEFAULT;
        }
    }

    /** A KML colour ("aabbggrr", hex) as ARGB. */
    static int color(String kml, int fallback) {
        String s = trimmed(kml);
        if (s == null)
            return fallback;
        if (s.startsWith("#"))
            s = s.substring(1);
        if (s.length() != 8)
            return fallback;
        try {
            long v = Long.parseLong(s, 16);
            int a = (int) (v >>> 24) & 0xFF, b = (int) (v >>> 16) & 0xFF,
                    g = (int) (v >>> 8) & 0xFF, r = (int) v & 0xFF;
            return a << 24 | r << 16 | g << 8 | b;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    // ---- DOM helpers ----------------------------------------------------

    private static String local(Node n) {
        String l = n.getLocalName();
        if (l != null)
            return l;
        String q = n.getNodeName();
        int c = q.indexOf(':');
        return c < 0 ? q : q.substring(c + 1);
    }

    private static List<Element> children(Element e) {
        List<Element> out = new ArrayList<>();
        for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling())
            if (c.getNodeType() == Node.ELEMENT_NODE)
                out.add((Element) c);
        return out;
    }

    private static Element child(Element e, String localName) {
        for (Element c : children(e))
            if (local(c).equals(localName))
                return c;
        return null;
    }

    private static String childText(Element e, String localName) {
        Element c = child(e, localName);
        return c == null ? null : c.getTextContent();
    }

    private static String trimmed(String s) {
        if (s == null)
            return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    /** Fails once more than a set number of bytes has been read. */
    private static final class Limited extends FilterInputStream {
        private long left;

        Limited(InputStream in, long max) {
            super(in);
            this.left = max;
        }

        private void count(long n) throws IOException {
            if (n > 0 && (left -= n) < 0)
                throw new IOException("KML larger than " + (MAX_BYTES >> 20)
                        + " MB");
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0)
                count(1);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            count(n);
            return n;
        }

        @Override
        public long skip(long n) throws IOException {
            long s = super.skip(n);
            count(s);
            return s;
        }
    }
}
