package com.atakmap.android.quicksearch.plugin.core;

import com.atakmap.android.quicksearch.plugin.core.SearchScorer.Field;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Features in imported files (KML/KMZ, shapefiles, GPX, GeoJSON...): how
 * the host's features become a searchable index, and how it is searched.
 *
 * <p>The host reads its feature databases (ATAK keeps these features in a
 * database, not as map items) and hands each feature to a
 * {@link Builder} as a {@link Record}; the core decides the name, the
 * searchable text and words, the detail line, the icon and the limits.
 */
public final class Features {

    /** Most features indexed across all files. */
    public static final int MAX_FEATURES = 100000;
    /** Total description characters kept; beyond this, names only. */
    public static final long MAX_TEXT_CHARS = 4000000L;
    /** Description characters shown under a result's name. */
    public static final int SNIPPET_CHARS = 140;

    private Features() {
    }

    /** Geometry kinds that get searchable words. */
    public enum Geometry {
        POINT, LINE, POLYGON, COLLECTION, OTHER
    }

    /** One feature as the host read it. */
    public static final class Record {
        /** The feature's own name, or null. */
        public String name;
        /** Attribute values as text ({@link #attributeText}), in order. */
        public Map<String, String> attributes;
        /** Null if the feature has no geometry. */
        public Geometry geometry;
        /** Bounding box (degrees); NaN if unknown. */
        public double minX = Double.NaN, minY = Double.NaN,
                maxX = Double.NaN, maxY = Double.NaN;
        /** Its feature set (folder) name and type ("KML", "SHP"...). */
        public String setName, setType;
        /** The title of the file list entry its type belongs to. */
        public String sourceTitle;
        /** The icon from the feature's own style, or null. */
        public String styleIcon;
        /** The icon colour from its style (ARGB). */
        public int styleColor;
        /** The icon of the file list entry its type belongs to, or null. */
        public String typeIcon;
        /** The host's handle (e.g. database and feature id). */
        public Object ref;
    }

    /** One indexed feature. */
    public static final class Entry {
        public final String name, detail;
        /** Icon URI, or null for none. */
        public final String iconUri;
        public final int iconColor;
        public final boolean isPoint;
        public final double minX, minY, maxX, maxY;
        public final SearchScorer.Doc doc;
        /** The host's handle from the {@link Record}. */
        public final Object ref;

        Entry(Record r, String name, String detail, String iconUri,
                SearchScorer.Doc doc) {
            this.name = name;
            this.detail = detail;
            this.iconUri = iconUri;
            this.iconColor = r.styleColor;
            this.isPoint = r.geometry == Geometry.POINT;
            this.minX = r.minX;
            this.minY = r.minY;
            this.maxX = r.maxX;
            this.maxY = r.maxY;
            this.doc = doc;
            this.ref = r.ref;
        }
    }

    /**
     * Builds an index feature by feature, within {@link #MAX_FEATURES}
     * and {@link #MAX_TEXT_CHARS}.
     */
    public static final class Builder {
        private final int maxFeatures;
        private long textBudget;
        private final List<Entry> out = new ArrayList<>();

        public Builder() {
            this(MAX_FEATURES, MAX_TEXT_CHARS);
        }

        /** Smaller limits, for tests. */
        public Builder(int maxFeatures, long maxTextChars) {
            this.maxFeatures = maxFeatures;
            this.textBudget = maxTextChars;
        }

        /** How many more features fit (the host's query limit). */
        public int remaining() {
            return maxFeatures - out.size();
        }

        /**
         * Adds a feature if it has a name, a geometry and a known box.
         *
         * @return false once the index is full: stop reading
         */
        public boolean add(Record r) {
            Map<String, String> attrs = r.attributes == null
                    ? Collections.<String, String>emptyMap() : r.attributes;
            String name = FeatureText.displayName(r.name, attrs);
            if (name == null || r.geometry == null || Double.isNaN(r.minX))
                return remaining() > 0;

            String text = textBudget > 0 ? FeatureText.searchableText(attrs)
                    : "";
            textBudget -= text.length();

            String path = folderPath(r.setName);
            String iconUri = r.styleIcon != null ? r.styleIcon : r.typeIcon;

            String[] fields = new String[Field.values().length];
            fields[Field.NAME.ordinal()] = name;
            fields[Field.REMARKS.ordinal()] = text;
            fields[Field.TYPE.ordinal()] = join(r.sourceTitle, r.setType,
                    geometryWords(r.geometry), iconWords(iconUri));
            fields[Field.GROUP.ordinal()] = path;

            out.add(new Entry(r, name, detail(path, text), iconUri,
                    SearchScorer.doc(fields)));
            return remaining() > 0;
        }

        public List<Entry> entries() {
            return out;
        }
    }

    /**
     * @param originLat where distances are measured from (to the middle
     *        of each feature's box); NaN if unknown
     */
    public static List<Hit> search(List<Entry> index, SearchScorer.Query q,
            double originLat, double originLon) {
        List<Hit> hits = new ArrayList<>();
        if (q.isEmpty())
            return hits;
        for (Entry e : index) {
            int s = SearchScorer.score(q, e.doc);
            if (s <= 0)
                continue;
            double dist = Double.NaN;
            if (!Double.isNaN(originLat) && !Double.isNaN(originLon))
                dist = GeoMath.distanceMeters(originLat, originLon,
                        (e.minY + e.maxY) / 2, (e.minX + e.maxX) / 2);
            hits.add(new Hit(e.name, e.detail, s, dist, e));
        }
        return hits;
    }

    /**
     * An attribute value as searchable text: strings as they are, whole
     * numbers without ".0", lists joined with spaces; null for anything
     * else (blobs and so on are skipped).
     */
    public static String attributeText(Object value) {
        if (value instanceof String)
            return (String) value;
        if (value instanceof Integer || value instanceof Long)
            return String.valueOf(value);
        if (value instanceof Double)
            return trimDouble((Double) value);
        if (value instanceof String[])
            return join((String[]) value);
        return null;
    }

    static String trimDouble(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15)
            return String.valueOf((long) d);
        return String.valueOf(d);
    }

    /** A feature set name as a folder path ("/" becomes " › "). */
    public static String folderPath(String setName) {
        return setName == null ? "" : setName.replace("/", " › ");
    }

    static String geometryWords(Geometry g) {
        switch (g) {
            case POINT:
                return "point";
            case LINE:
                return "line";
            case POLYGON:
                return "area polygon";
            case COLLECTION:
                return "collection";
            default:
                return null;
        }
    }

    /** The icon file's name as words ("fire_hydrant.png" -> "fire hydrant"). */
    static String iconWords(String iconUri) {
        if (iconUri == null)
            return null;
        String file = iconUri.substring(iconUri.lastIndexOf('/') + 1);
        int q = file.indexOf('?');
        if (q >= 0)
            file = file.substring(0, q);
        int dot = file.lastIndexOf('.');
        if (dot > 0)
            file = file.substring(0, dot);
        return file.replace('_', ' ').replace('-', ' ');
    }

    /** The detail line: folder path, then the start of the text. */
    static String detail(String path, String text) {
        String snippet = text;
        if (snippet.length() > SNIPPET_CHARS)
            snippet = snippet.substring(0, SNIPPET_CHARS) + "…";
        if (path.isEmpty())
            return snippet;
        return snippet.isEmpty() ? path : path + " · " + snippet;
    }

    /** Non-empty parts joined with single spaces. */
    static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty())
                continue;
            if (sb.length() > 0)
                sb.append(' ');
            sb.append(p);
        }
        return sb.toString();
    }
}
