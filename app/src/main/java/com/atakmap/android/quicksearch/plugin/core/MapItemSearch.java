package com.atakmap.android.quicksearch.plugin.core;

import com.atakmap.android.quicksearch.plugin.core.SearchScorer.Field;
import com.atakmap.android.quicksearch.plugin.core.port.MapItems;

import java.util.ArrayList;
import java.util.List;

/**
 * Searches the map's items: which are searchable, what is searched (name,
 * remarks, type words, group path) and what a result shows.
 *
 * <p>Skips helper items the host leaves out of its lists (range-ring
 * parts, shape handles, the radial focus marker and so on), items with no
 * name, and items that are hidden on the map.
 */
public final class MapItemSearch {

    /** The results, and how many named, visible items were looked at. */
    public static final class Found {
        public final List<Hit> hits;
        public final int searched;

        Found(List<Hit> hits, int searched) {
            this.hits = hits;
            this.searched = searched;
        }
    }

    private MapItemSearch() {
    }

    /**
     * @param originLat where distances are measured from; NaN if unknown
     */
    public static Found search(MapItems items, final SearchScorer.Query q,
            final double originLat, final double originLon) {
        final List<Hit> hits = new ArrayList<>();
        if (q.isEmpty())
            return new Found(hits, 0);
        final int[] searched = new int[1];
        final List<String> paths = new ArrayList<>();
        items.walk(new MapItems.Visitor() {
            @Override
            public void enter(String name, boolean isRoot) {
                String path = paths.isEmpty() ? ""
                        : paths.get(paths.size() - 1);
                paths.add(childPath(path, name, isRoot));
            }

            @Override
            public void item(MapItems.Item item) {
                if (!searchable(item))
                    return;
                searched[0]++;
                Hit h = score(item, paths.get(paths.size() - 1), q,
                        originLat, originLon);
                if (h != null)
                    hits.add(h);
            }

            @Override
            public void leave() {
                paths.remove(paths.size() - 1);
            }
        });
        return new Found(hits, searched[0]);
    }

    /**
     * A group's path as shown and searched: parent groups joined with
     * " › ", leaving out the root and groups with no name.
     *
     * <p>A group the host keeps out of its own lists is still searched:
     * ATAK flags "User Objects" and "Cursor on Target" that way, and they
     * hold nearly every real marker.
     */
    public static String childPath(String path, String groupName,
            boolean isRoot) {
        if (!isRoot && groupName != null && !groupName.isEmpty())
            return path.isEmpty() ? groupName : path + " › " + groupName;
        return path;
    }

    /** Title, else callsign, else null (blank counts as missing). */
    public static String nameOf(String title, String callsign) {
        String name = title;
        if (name == null || name.trim().isEmpty())
            name = callsign;
        if (name == null || name.trim().isEmpty())
            return null;
        return name;
    }

    static boolean searchable(MapItems.Item item) {
        return item != null && item.visible() && item.listed()
                && nameOf(item.title(), item.callsign()) != null;
    }

    private static Hit score(MapItems.Item item, String groupPath,
            SearchScorer.Query q, double originLat, double originLon) {
        String name = nameOf(item.title(), item.callsign());
        String remarks = item.remarks();
        String type = typeWords(item.type(), item.iconPath());

        String[] fields = new String[Field.values().length];
        fields[Field.NAME.ordinal()] = name;
        fields[Field.REMARKS.ordinal()] = remarks;
        fields[Field.TYPE.ordinal()] = type;
        fields[Field.GROUP.ordinal()] = groupPath;

        int s = SearchScorer.score(q, fields);
        if (s <= 0)
            return null;

        double[] loc = item.position();
        double dist = Double.NaN;
        if (loc != null && !Double.isNaN(originLat)
                && !Double.isNaN(originLon))
            dist = GeoMath.distanceMeters(originLat, originLon, loc[0],
                    loc[1]);
        return new Hit(name.trim(), detail(groupPath, remarks), s, dist,
                item.ref());
    }

    /** The detail line: the group path, then the remarks. */
    public static String detail(String groupPath, String remarks) {
        String detail = groupPath;
        if (remarks != null && !remarks.trim().isEmpty())
            detail = detail.isEmpty() ? remarks.trim()
                    : detail + " · " + remarks.trim();
        return detail;
    }

    /**
     * Searchable words for an item's kind: the raw CoT type, a few plain
     * English words for common CoT type families, and the icon file name
     * (so "fire" finds every fire icon).
     */
    public static String typeWords(String type, String iconPath) {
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
        if (iconPath != null && !iconPath.isEmpty()) {
            String file = iconPath.substring(iconPath.lastIndexOf('/') + 1);
            int dot = file.lastIndexOf('.');
            if (dot > 0)
                file = file.substring(0, dot);
            sb.append(file.replace('_', ' ').replace('-', ' '));
        }
        return sb.toString();
    }
}
