package com.atakmap.android.quicksearch.plugin.core;

import java.util.Locale;

/**
 * Every text QuickSearch shows, in English (moved out of strings.xml in
 * refactor step 4 so that every host shows the same words). Numbers are
 * written with Locale.US, as the rest of the core.
 */
public final class Texts {

    private Texts() {
    }

    // ---- search pane ----------------------------------------------------

    public static final String SEARCH_HINT =
            "Name, callsign, remarks, or coordinates";
    public static final String CLEAR = "Clear search";
    public static final String STATUS_HINT = "Search markers and imported"
            + " files (KML/KMZ, shapefiles, GPX) by name, description, icon"
            + " or group, or paste a coordinate (MGRS, UTM, lat/lon, map"
            + " link).";
    public static final String FROM_SELF = "Distances from you.";
    public static final String FROM_CENTER = "Distances from map center.";
    public static final String COORDINATE = "Coordinate recognized.";
    public static final String INDEXING = "Reading imported files…";
    public static final String SEARCHING_FILES = "Searching imported files…";

    /** "No matches. Map items searched: N. Imported features searched: M." */
    public static String none(int itemsSearched, int featuresSearched) {
        return String.format(Locale.US, "No matches. Map items searched: %1$d."
                + " Imported features searched: %2$d.", itemsSearched,
                featuresSearched);
    }

    /** "Too many matches; showing the top N." */
    public static String many(int shown) {
        return String.format(Locale.US,
                "Too many matches; showing the top %1$d.", shown);
    }

    /** "1 match." / "N matches." */
    public static String count(int n) {
        return String.format(Locale.US, n == 1 ? "%d match." : "%d matches.",
                n);
    }

    // ---- result rows ----------------------------------------------------

    public static final String ROW_PIN = "Drop pin";

    /** "Go to <point in the user's coordinate format>". */
    public static String goTo(String point) {
        return "Go to " + point;
    }

    /** "Read as <format name> · <lat, lon to 5 decimals>". */
    public static String readAs(CoordinateParser.Result c) {
        return "Read as " + formatName(c.format) + " · "
                + String.format(Locale.US, "%.5f, %.5f", c.latitude,
                        c.longitude);
    }

    /** What a coordinate was read as. */
    public static String formatName(CoordinateParser.Format f) {
        switch (f) {
            case MGRS:
                return "MGRS";
            case UTM:
                return "UTM";
            case DM:
                return "degrees, minutes";
            case DMS:
                return "degrees, minutes, seconds";
            case LINK:
                return "map link";
            case DD:
            default:
                return "decimal degrees";
        }
    }
}
