package com.atakmap.android.quicksearch.plugin.core;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * QuickSearch 1.0's English texts, read from a copy of its
 * res/values/strings.xml (src/test/resources/strings-1.0.xml), so the
 * golden files show exactly what 1.0's pane shows. Since step 4 the texts
 * live in the core ({@link Texts}) and must stay equal to these. The XML
 * is parsed with DTDs and external entities disabled.
 */
final class Strings {

    private static Map<String, String> strings;
    private static Map<String, String> plurals; // "name/quantity" -> text

    private Strings() {
    }

    /** A string resource, as Context.getString(id) returns it. */
    static String get(String name) {
        load();
        String s = strings.get(name);
        if (s == null)
            throw new AssertionError("no string " + name);
        return s;
    }

    /**
     * Context.getString(id, args). Android formats with the device's
     * default locale; the snapshots use Locale.US so they are the same on
     * every machine (the texts are English only).
     */
    static String get(String name, Object... args) {
        return String.format(Locale.US, get(name), args);
    }

    /** Resources.getQuantityString(id, count, count), English rules. */
    static String plural(String name, int count) {
        load();
        String q = count == 1 ? "one" : "other";
        String s = plurals.get(name + "/" + q);
        if (s == null)
            throw new AssertionError("no plural " + name + "/" + q);
        return String.format(Locale.US, s, count);
    }

    /** Every string, in file order (for the snapshot). */
    static Map<String, String> all() {
        load();
        Map<String, String> out = new LinkedHashMap<>(strings);
        for (Map.Entry<String, String> e : plurals.entrySet())
            out.put("plurals:" + e.getKey(), e.getValue());
        return out;
    }

    private static synchronized void load() {
        if (strings != null)
            return;
        Map<String, String> s = new LinkedHashMap<>();
        Map<String, String> p = new LinkedHashMap<>();
        parse(file("src/test/resources/strings-1.0.xml"), s, p);
        strings = s;
        plurals = p;
    }

    /** The app's strings.xml as it is now (name -> text; plurals too). */
    static Map<String, String> current() {
        Map<String, String> s = new LinkedHashMap<>();
        Map<String, String> p = new LinkedHashMap<>();
        parse(file("src/main/res/values/strings.xml"), s, p);
        for (Map.Entry<String, String> e : p.entrySet())
            s.put("plurals:" + e.getKey(), e.getValue());
        return s;
    }

    private static void parse(File file, Map<String, String> s,
            Map<String, String> p) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true);
            f.setFeature(
                    "http://xml.org/sax/features/external-general-entities",
                    false);
            f.setFeature(
                    "http://xml.org/sax/features/external-parameter-entities",
                    false);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            DocumentBuilder b = f.newDocumentBuilder();
            Document d = b.parse(file);
            NodeList list = d.getElementsByTagName("string");
            for (int i = 0; i < list.getLength(); i++) {
                Element e = (Element) list.item(i);
                s.put(e.getAttribute("name"), unescape(e.getTextContent()));
            }
            NodeList pl = d.getElementsByTagName("plurals");
            for (int i = 0; i < pl.getLength(); i++) {
                Element e = (Element) pl.item(i);
                NodeList items = e.getElementsByTagName("item");
                for (int j = 0; j < items.getLength(); j++) {
                    Element it = (Element) items.item(j);
                    p.put(e.getAttribute("name") + "/"
                            + it.getAttribute("quantity"),
                            unescape(it.getTextContent()));
                }
            }
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    /** Android's resource escapes: \' \" \\ \n \t \@ \?. */
    private static String unescape(String raw) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 1 < raw.length()) {
                char n = raw.charAt(++i);
                sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** A file of the app module, from the project or app folder. */
    private static File file(String rel) {
        for (String base : new String[] { ".", "app" }) {
            File f = new File(base, rel);
            if (f.isFile())
                return f;
        }
        throw new AssertionError(rel + " not found");
    }
}
