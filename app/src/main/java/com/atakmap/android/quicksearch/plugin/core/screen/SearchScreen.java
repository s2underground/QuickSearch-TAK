package com.atakmap.android.quicksearch.plugin.core.screen;

import com.atakmap.android.quicksearch.plugin.core.CoordinateParser;
import com.atakmap.android.quicksearch.plugin.core.GeoMath;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.Results;
import com.atakmap.android.quicksearch.plugin.core.Texts;
import com.atakmap.android.quicksearch.plugin.core.port.Formats;

/**
 * QuickSearch's one screen: the search box, the status line and the result
 * list (a "Go to" row first when the text is a coordinate, then the
 * results). The host renders it and runs the actions.
 */
public final class SearchScreen {

    private SearchScreen() {
    }

    /** Actions. Result actions are a prefix plus the result's index. */
    public static final String GO_COORDINATE = "go_coordinate",
            PIN = "pin", GO = "go:", MENU = "menu:";
    /** The status line's slot. */
    public static final String SLOT_STATUS = "status";

    /** What a search has found so far. */
    public static final class State {
        /** The box's text, trimmed. */
        public String query = "";
        /** The text read as a coordinate, or null. */
        public CoordinateParser.Result coordinate;
        /** Where distances are measured from; NaN when unknown. */
        public double originLat = Double.NaN, originLon = Double.NaN;
        /** True: the origin is your position; false: the map centre. */
        public boolean originIsSelf;
        public Results<? extends Hit> results = Results.none();
        /** Imported files are still being searched. */
        public boolean filesPending;
        /** ...and their index is being (re)built first. */
        public boolean indexing;
        /** Map items looked at, imported features in the index. */
        public int itemsSearched, featuresIndexed;
    }

    /** The search box for the text as typed (not trimmed). */
    public static SearchBox box(String typed) {
        return new SearchBox(Texts.SEARCH_HINT, Texts.CLEAR,
                typed != null && !typed.isEmpty());
    }

    public static Screen build(String typed, State s, Formats formats) {
        Screen screen = new Screen();
        screen.add(box(typed));
        screen.add(Text.of(status(s), 13, Tone.DIM, false)
                .inSlot(SLOT_STATUS));
        if (s.coordinate != null)
            screen.add(goToRow(s, formats));
        for (int i = 0; i < s.results.shown.size(); i++) {
            Hit h = s.results.shown.get(i);
            screen.add(new ResultRow(null, h.name, h.detail,
                    !h.detail.isEmpty(), distance(h.distance, formats), null,
                    GO + i, MENU + i, i));
        }
        return screen;
    }

    /** The status line above the list. */
    public static String status(State s) {
        if (s.query.isEmpty())
            return Texts.STATUS_HINT;
        String from = s.originIsSelf ? Texts.FROM_SELF : Texts.FROM_CENTER;
        String pending = s.filesPending
                ? "  " + (s.indexing ? Texts.INDEXING : Texts.SEARCHING_FILES)
                : "";
        int count = s.results.total;
        if (s.coordinate != null && count == 0)
            return Texts.COORDINATE + "  " + from + pending;
        if (count == 0) {
            if (s.filesPending)
                return pending.trim();
            return Texts.none(s.itemsSearched, s.featuresIndexed);
        }
        String n = count > Results.MAX ? Texts.many(Results.MAX)
                : Texts.count(count);
        return n + "  " + from + pending;
    }

    /** What Enter does: go to the coordinate, else to the top result. */
    public static String enter(State s) {
        if (s.coordinate != null)
            return GO_COORDINATE;
        return s.results.shown.isEmpty() ? null : GO + 0;
    }

    /** The result index in a {@link #GO} or {@link #MENU} action, or -1. */
    public static int hitIndex(String action) {
        String n = action == null ? null
                : action.startsWith(GO) ? action.substring(GO.length())
                        : action.startsWith(MENU)
                                ? action.substring(MENU.length())
                                : null;
        if (n == null)
            return -1;
        try {
            return Integer.parseInt(n);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static ResultRow goToRow(State s, Formats formats) {
        CoordinateParser.Result c = s.coordinate;
        double d = Double.isNaN(s.originLat) || Double.isNaN(s.originLon)
                ? Double.NaN
                : GeoMath.distanceMeters(s.originLat, s.originLon,
                        c.latitude, c.longitude);
        return new ResultRow(ResultRow.ICON_POSITION,
                Texts.goTo(formats.point(c.latitude, c.longitude)),
                Texts.readAs(c), true, distance(d, formats),
                Button.of(PIN, Texts.ROW_PIN), GO_COORDINATE, PIN, -1);
    }

    private static String distance(double meters, Formats formats) {
        return Double.isNaN(meters) ? "" : formats.distance(meters);
    }
}
