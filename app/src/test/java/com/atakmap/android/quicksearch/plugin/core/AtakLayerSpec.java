package com.atakmap.android.quicksearch.plugin.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.atakmap.android.quicksearch.plugin.core.SearchScorer.Field;

/**
 * Refactor step 1: a test-side transcription of the decisions QuickSearch
 * 1.0 makes in its Android/ATAK classes (MapItemSearcher, FeatureIndex,
 * SearchHit, ResultAdapter, SearchPane), written against plain records
 * instead of ATAK objects. The golden files record what it produces.
 *
 * When those decisions move into the core (steps 2 to 5), the core's
 * output must match these goldens exactly. This class must not be
 * "improved": it describes v1.0 (commit a908ea4) as it is.
 */
final class AtakLayerSpec {

    private AtakLayerSpec() {
    }

    // ---- constants (SearchPane, FeatureIndex) ---------------------------

    static final int MAX_RESULTS = 200;
    static final long DEBOUNCE_MS = 200;
    static final long KEYBOARD_DELAY_MS = 150;
    static final double ZOOM_IN_IF_COARSER_THAN = 3.0; // m per pixel
    static final double COORD_VIEW_HALF_WIDTH_M = 400;
    static final int MAX_FEATURES = 100000;
    static final long MAX_TEXT_CHARS = 4000000L;
    static final int SNIPPET_CHARS = 140;

    static final String PIN_TYPE = "b-m-p-s-m";
    static final int PIN_COLOR = 0xFFFFFF00; // android.graphics.Color.YELLOW
    static final boolean PIN_SHOWS_DETAILS = false;
    /** 1.0's strings.xml pin_remarks (moved into the core in step 3). */
    static final String PIN_REMARKS = "Dropped by QuickSearch from: %1$s";

    // ---- map items (MapItemSearcher) ------------------------------------

    /** What MapItemSearcher reads from an ATAK MapItem. */
    static final class Item {
        String title, callsign, remarks, type, iconsetpath;
        boolean visible = true;
        boolean addToObjList = true; // the item's own meta flag
        boolean hasPoint = true; // PointMapItem / Shape with a valid point
        double lat, lon;

        Item(String title) {
            this.title = title;
        }

        Item callsign(String c) {
            callsign = c;
            return this;
        }

        Item remarks(String r) {
            remarks = r;
            return this;
        }

        Item type(String t) {
            type = t;
            return this;
        }

        Item icon(String path) {
            iconsetpath = path;
            return this;
        }

        Item at(double la, double lo) {
            lat = la;
            lon = lo;
            hasPoint = true;
            return this;
        }

        Item noPoint() {
            hasPoint = false;
            return this;
        }

        Item hidden() {
            visible = false;
            return this;
        }

        Item helper() {
            addToObjList = false;
            return this;
        }
    }

    /** An ATAK MapGroup: friendly name, items, child groups. */
    static final class Group {
        final String name;
        final List<Item> items = new ArrayList<>();
        final List<Group> children = new ArrayList<>();

        Group(String name) {
            this.name = name;
        }

        Group add(Item i) {
            items.add(i);
            return this;
        }

        Group add(Group g) {
            children.add(g);
            return this;
        }
    }

    /** MapItemSearcher.nameOf: title, else callsign, else null. */
    static String nameOf(Item item) {
        String name = item.title;
        if (name == null || name.trim().isEmpty())
            name = item.callsign;
        if (name == null || name.trim().isEmpty())
            return null;
        return name;
    }

    /** MapItemSearcher.searchable. */
    static boolean searchable(Item item) {
        return item != null && item.visible && item.addToObjList
                && nameOf(item) != null;
    }

    /** MapItemSearcher.describeType. */
    static String describeType(String type, String iconsetpath) {
        StringBuilder sb = new StringBuilder();
        if (type != null) {
            sb.append(type).append(' ');
            if (type.startsWith("a-f"))
                sb.append("friendly ");
            else if (type.startsWith("a-h"))
                sb.append("hostile enemy ");
            else if (type.startsWith("a-n"))
                sb.append("neutral ");
            else if (type.startsWith("a-u"))
                sb.append("unknown ");
            if (type.startsWith("b-m-p-s-m"))
                sb.append("spot ");
            else if (type.startsWith("b-m-r"))
                sb.append("route ");
            else if (type.startsWith("u-d-"))
                sb.append("drawing shape ");
            else if (type.startsWith("b-m-p-w"))
                sb.append("waypoint ");
            else if (type.startsWith("b-m-p-c"))
                sb.append("checkpoint ");
            else if (type.startsWith("b-r-f-h-c"))
                sb.append("casevac medevac ");
        }
        String icon = iconsetpath;
        if (icon != null && !icon.isEmpty()) {
            String file = icon.substring(icon.lastIndexOf('/') + 1);
            int dot = file.lastIndexOf('.');
            if (dot > 0)
                file = file.substring(0, dot);
            sb.append(file.replace('_', ' ').replace('-', ' '));
        }
        return sb.toString();
    }

    /** MapItemSearcher.walk: the group path shown and searched. */
    static String childPath(String path, String groupName, boolean isRoot) {
        if (!isRoot && groupName != null && !groupName.isEmpty())
            return path.isEmpty() ? groupName : path + " › " + groupName;
        return path;
    }

    /** MapItemSearcher.score: the detail line. */
    static String itemDetail(String groupPath, String remarks) {
        String detail = groupPath;
        if (remarks != null && !remarks.trim().isEmpty())
            detail = detail.isEmpty() ? remarks.trim()
                    : detail + " · " + remarks.trim();
        return detail;
    }

    /** MapItemSearcher.score: the fields scored. */
    static String[] itemFields(Item item, String groupPath) {
        String[] fields = new String[Field.values().length];
        fields[Field.NAME.ordinal()] = nameOf(item);
        fields[Field.REMARKS.ordinal()] = item.remarks;
        fields[Field.TYPE.ordinal()] = describeType(item.type,
                item.iconsetpath);
        fields[Field.GROUP.ordinal()] = groupPath;
        return fields;
    }

    // ---- imported features (FeatureIndex) -------------------------------

    /** An ATAK FeatureSet. */
    static final class FeatureSet {
        final long id;
        final String name, type;

        FeatureSet(long id, String name, String type) {
            this.id = id;
            this.name = name;
            this.type = type;
        }
    }

    /** Geometry kinds FeatureIndex distinguishes. */
    enum Geom {
        POINT, LINE, POLYGON, COLLECTION, OTHER, NONE
    }

    /** What FeatureIndex reads from an ATAK Feature. */
    static final class Feature {
        final long id;
        final String name;
        final long setId;
        final Map<String, Object> attrs = new LinkedHashMap<>();
        Geom geom = Geom.POINT;
        double minX, minY, maxX, maxY; // envelope (lon/lat)
        String styleIcon; // FeatureHierarchyListItem.iconUriFromStyle
        int styleColor = -1; // FeatureHierarchyListItem.colorFromStyle
        boolean visible = true;

        Feature(long id, String name, long setId) {
            this.id = id;
            this.name = name;
            this.setId = setId;
        }

        Feature attr(String k, Object v) {
            attrs.put(k, v);
            return this;
        }

        Feature point(double lat, double lon) {
            geom = Geom.POINT;
            minX = maxX = lon;
            minY = maxY = lat;
            return this;
        }

        Feature box(Geom g, double s, double w, double n, double e) {
            geom = g;
            minX = w;
            minY = s;
            maxX = e;
            maxY = n;
            return this;
        }

        Feature icon(String uri, int color) {
            styleIcon = uri;
            styleColor = color;
            return this;
        }

        Feature hidden() {
            visible = false;
            return this;
        }
    }

    /** One feature database behind File Overlays (FeatureIndex.Source). */
    static final class Source {
        final String uri;
        final Map<String, String> typeTitles = new LinkedHashMap<>();
        final Map<String, String> typeIcons = new LinkedHashMap<>();
        final List<FeatureSet> sets = new ArrayList<>();
        final List<Feature> features = new ArrayList<>();

        Source(String uri) {
            this.uri = uri;
        }
    }

    /** FeatureIndex.Entry. */
    static final class Entry {
        final long fid;
        final String name, detail, iconUri;
        final int iconColor;
        final boolean isPoint;
        final double minX, minY, maxX, maxY;
        final String[] fields;
        final SearchScorer.Doc doc;

        Entry(long fid, String name, String detail, String iconUri,
                int iconColor, boolean isPoint, Feature f, String[] fields) {
            this.fid = fid;
            this.name = name;
            this.detail = detail;
            this.iconUri = iconUri;
            this.iconColor = iconColor;
            this.isPoint = isPoint;
            this.minX = f.minX;
            this.minY = f.minY;
            this.maxX = f.maxX;
            this.maxY = f.maxY;
            this.fields = fields;
            this.doc = SearchScorer.doc(fields);
        }
    }

    /** FeatureIndex.attributes: typed values to text, in order. */
    static Map<String, String> attributes(Map<String, Object> a) {
        Map<String, String> out = new LinkedHashMap<>();
        if (a == null)
            return out;
        for (Map.Entry<String, Object> e : a.entrySet()) {
            Object o = e.getValue();
            String v = null;
            if (o instanceof String)
                v = (String) o;
            else if (o instanceof Integer || o instanceof Long)
                v = String.valueOf(o);
            else if (o instanceof Double)
                v = trimDouble((Double) o);
            else if (o instanceof String[]) {
                v = join((String[]) o);
            }
            if (v != null)
                out.put(e.getKey(), v);
        }
        return out;
    }

    /** FeatureIndex.trimDouble. */
    static String trimDouble(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15)
            return String.valueOf((long) d);
        return String.valueOf(d);
    }

    /** FeatureIndex.geometryWords. */
    static String geometryWords(Geom g) {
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

    /** FeatureIndex.iconWords. */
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

    /** FeatureIndex.detail. */
    static String featureDetail(String path, String text) {
        String snippet = text;
        if (snippet.length() > SNIPPET_CHARS)
            snippet = snippet.substring(0, SNIPPET_CHARS) + "…";
        if (path.isEmpty())
            return snippet;
        return snippet.isEmpty() ? path : path + " · " + snippet;
    }

    /** FeatureIndex.join. */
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

    /** FeatureIndex.build over the sources, in order. */
    static List<Entry> buildIndex(List<Source> srcs) {
        return buildIndex(srcs, MAX_FEATURES, MAX_TEXT_CHARS);
    }

    static List<Entry> buildIndex(List<Source> srcs, int maxFeatures,
            long maxTextChars) {
        List<Entry> out = new ArrayList<>();
        long textBudget = maxTextChars;
        for (Source src : srcs) {
            Map<Long, FeatureSet> sets = new LinkedHashMap<>();
            for (FeatureSet s : src.sets)
                sets.put(s.id, s);
            int limit = maxFeatures - out.size();
            if (limit <= 0)
                break;
            int returned = 0;
            for (Feature f : src.features) {
                if (!f.visible) // params.visibleOnly
                    continue;
                if (returned++ >= limit) // params.limit
                    break;
                Map<String, String> attrs = attributes(f.attrs);
                String name = FeatureText.displayName(f.name, attrs);
                if (name == null || f.geom == Geom.NONE)
                    continue;
                if (Double.isNaN(f.minX))
                    continue;

                String text = textBudget > 0
                        ? FeatureText.searchableText(attrs)
                        : "";
                textBudget -= text.length();

                FeatureSet set = sets.get(f.setId);
                String path = set == null || set.name == null ? ""
                        : set.name.replace("/", " › ");
                String type = set == null ? null : set.type;
                String sourceTitle = type == null ? null
                        : src.typeTitles.get(type);

                String iconUri = f.styleIcon;
                int iconColor = f.styleColor;
                if (iconUri == null && type != null)
                    iconUri = src.typeIcons.get(type);

                String[] fields = new String[Field.values().length];
                fields[Field.NAME.ordinal()] = name;
                fields[Field.REMARKS.ordinal()] = text;
                fields[Field.TYPE.ordinal()] = join(sourceTitle, type,
                        geometryWords(f.geom), iconWords(iconUri));
                fields[Field.GROUP.ordinal()] = path;

                out.add(new Entry(f.id, name, featureDetail(path, text),
                        iconUri, iconColor, f.geom == Geom.POINT, f,
                        fields));
                if (out.size() >= maxFeatures)
                    break;
            }
        }
        return out;
    }

    // ---- results (SearchHit, SearchPane) --------------------------------

    /** SearchHit: a map item or a feature. */
    static final class Hit {
        final boolean feature;
        final String name, detail;
        final int score;
        final double distance;
        final String icon; // what the icon is bound from

        Hit(boolean feature, String name, String detail, int score,
                double distance, String icon) {
            this.feature = feature;
            this.name = name;
            this.detail = detail == null ? "" : detail;
            this.score = score;
            this.distance = distance;
            this.icon = icon;
        }
    }

    /** SearchHit.BY_RANK. */
    static final Comparator<Hit> BY_RANK = new Comparator<Hit>() {
        @Override
        public int compare(Hit a, Hit b) {
            if (a.score != b.score)
                return a.score > b.score ? -1 : 1;
            boolean an = Double.isNaN(a.distance);
            boolean bn = Double.isNaN(b.distance);
            if (an != bn)
                return an ? 1 : -1;
            if (!an && a.distance != b.distance)
                return Double.compare(a.distance, b.distance);
            return a.name.compareToIgnoreCase(b.name);
        }
    };

    /** The map a search runs against. */
    static final class MapState {
        Group root = new Group(null);
        List<Source> sources = new ArrayList<>();
        Item self; // null = no self marker in a group
        boolean selfValid = true; // GeoPoint.isValid()
        double centerLat, centerLon;
        boolean indexBuilt; // false = FeatureIndex.needsRebuild()
    }

    /** MapItemSearcher.search; returns {hits, searched count}. */
    static List<Hit> searchItems(MapState map, SearchScorer.Query q,
            double[] origin, int[] searchedCount) {
        List<Hit> hits = new ArrayList<>();
        searchedCount[0] = 0;
        if (q.isEmpty())
            return hits;
        walk(map.root, "", true, q, origin, hits, searchedCount);
        return hits;
    }

    private static void walk(Group g, String path, boolean isRoot,
            SearchScorer.Query q, double[] origin, List<Hit> out,
            int[] count) {
        String here = childPath(path, g.name, isRoot);
        for (Item item : g.items) {
            if (!searchable(item))
                continue;
            count[0]++;
            String[] fields = itemFields(item, here);
            int s = SearchScorer.score(q, fields);
            if (s <= 0)
                continue;
            double dist = Double.NaN;
            if (item.hasPoint && origin != null)
                dist = GeoMath.distanceMeters(origin[0], origin[1],
                        item.lat, item.lon);
            out.add(new Hit(false, nameOf(item).trim(),
                    itemDetail(here, item.remarks), s, dist,
                    "item:" + item.type + " " + item.iconsetpath));
        }
        for (Group child : g.children)
            walk(child, here, false, q, origin, out, count);
    }

    /** FeatureIndex.search. */
    static List<Hit> searchFeatures(List<Entry> index, SearchScorer.Query q,
            double[] origin) {
        List<Hit> hits = new ArrayList<>();
        if (q.isEmpty())
            return hits;
        for (Entry e : index) {
            int s = SearchScorer.score(q, e.doc);
            if (s <= 0)
                continue;
            double dist = Double.NaN;
            if (origin != null)
                dist = GeoMath.distanceMeters(origin[0], origin[1],
                        (e.minY + e.maxY) / 2, (e.minX + e.maxX) / 2);
            hits.add(new Hit(true, e.name, e.detail, s, dist,
                    "feature:" + e.iconUri + " "
                            + String.format(Locale.US, "%08X",
                                    e.iconColor)));
        }
        return hits;
    }

    /** SearchPane.selfLocation + refresh: where distances come from. */
    static double[] origin(MapState map, boolean[] isSelf) {
        Item self = map.self;
        boolean ok = self != null && self.hasPoint && map.selfValid
                && !(self.lat == 0 && self.lon == 0);
        isSelf[0] = ok;
        return ok ? new double[] { self.lat, self.lon }
                : new double[] { map.centerLat, map.centerLon };
    }

    /** SearchPane.showResults: merge, rank, cap. */
    static List<Hit> merge(List<Hit> items, List<Hit> features,
            int[] total) {
        List<Hit> all = new ArrayList<>(items.size() + features.size());
        all.addAll(items);
        all.addAll(features);
        Collections.sort(all, BY_RANK);
        total[0] = all.size();
        if (all.size() > MAX_RESULTS)
            all = all.subList(0, MAX_RESULTS);
        return all;
    }

    /** SearchPane.statusText. */
    static String statusText(String coordinateText, boolean hasCoordinate,
            int count, boolean originIsSelf, boolean featuresPending,
            boolean needsRebuild, int searchedCount, int indexedCount) {
        if (coordinateText.isEmpty())
            return Strings.get("status_hint");

        String from = Strings.get(originIsSelf ? "status_from_self"
                : "status_from_center");
        String pending = featuresPending
                ? "  " + Strings.get(needsRebuild ? "status_indexing"
                        : "status_searching_files")
                : "";

        if (hasCoordinate && count == 0)
            return Strings.get("status_coordinate") + "  " + from + pending;
        if (count == 0) {
            if (featuresPending)
                return pending.trim();
            return Strings.get("status_none", searchedCount, indexedCount);
        }
        String n = count > MAX_RESULTS
                ? Strings.get("status_many", MAX_RESULTS)
                : Strings.plural("status_count", count);
        return n + "  " + from + pending;
    }

    /** ResultAdapter.formatName. */
    static String formatName(CoordinateParser.Format f) {
        switch (f) {
            case MGRS:
                return "MGRS";
            case UTM:
                return "UTM";
            case DM:
                return Strings.get("fmt_dm");
            case DMS:
                return Strings.get("fmt_dms");
            case LINK:
                return Strings.get("fmt_link");
            case DD:
            default:
                return Strings.get("fmt_dd");
        }
    }

    /**
     * ResultAdapter's Go to row. The point in the title is formatted by
     * ATAK in the user's coordinate format (UnitPreferences.formatPoint),
     * shown here as {point lat,lon}.
     */
    static String goToTitle(CoordinateParser.Result c) {
        return Strings.get("row_go_to", "{point " + Golden.ll(c.latitude,
                c.longitude) + "}");
    }

    static String goToDetail(CoordinateParser.Result c) {
        return Strings.get("row_read_as", formatName(c.format),
                String.format(Locale.US, "%.5f, %.5f", c.latitude,
                        c.longitude));
    }

    /**
     * SearchPane.goToCoordinate: fit an 800 m box when zoomed out past
     * 3 m/px (falls back to a pan if the fit fails), otherwise pan.
     */
    static String jump(CoordinateParser.Result c, double metersPerPixel) {
        double lat = c.latitude, lon = c.longitude;
        if (metersPerPixel > ZOOM_IN_IF_COARSER_THAN) {
            double[] sw = GeoMath.offset(lat, lon, -COORD_VIEW_HALF_WIDTH_M,
                    -COORD_VIEW_HALF_WIDTH_M);
            double[] ne = GeoMath.offset(lat, lon, COORD_VIEW_HALF_WIDTH_M,
                    COORD_VIEW_HALF_WIDTH_M);
            return "fit sw " + Golden.ll(sw[0], sw[1]) + " ne "
                    + Golden.ll(ne[0], ne[1]) + " (else pan to "
                    + Golden.ll(lat, lon) + ")";
        }
        return "pan to " + Golden.ll(lat, lon);
    }

    /** SearchPane.dropPinAtCoordinate: the marker other devices see. */
    static String pin(CoordinateParser.Result c, String coordinateText) {
        return "jump, then place type=" + PIN_TYPE + " color="
                + String.format(Locale.US, "%08X", PIN_COLOR)
                + " at " + Golden.ll(c.latitude, c.longitude)
                + " remarks=\""
                + String.format(Locale.US, PIN_REMARKS, coordinateText)
                + "\" showDetails=" + PIN_SHOWS_DETAILS
                + ", then search again";
    }
}
