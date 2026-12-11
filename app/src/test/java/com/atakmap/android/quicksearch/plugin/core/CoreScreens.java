package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.port.Formats;
import com.atakmap.android.quicksearch.plugin.core.screen.Item;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Refactor step 4: the core's screen ({@link SearchScreen}) checked against
 * {@link AtakLayerSpec}, the transcription of what 1.0's Android code
 * showed. The golden tests call these with the spec's own values; any
 * difference fails, so the goldens stay as 1.0 wrote them.
 */
final class CoreScreens {

    private CoreScreens() {
    }

    /**
     * Points as AtakLayerSpec writes ATAK's formatted point, distances to
     * the millimetre (ATAK formats both in the user's units).
     */
    static final Formats FORMATS = new Formats() {
        @Override
        public String point(double lat, double lon) {
            return "{point " + Golden.ll(lat, lon) + "}";
        }

        @Override
        public String distance(double meters) {
            return Golden.num(meters, 3) + " m";
        }
    };

    /** A core hit standing for one of the spec's. */
    static final class SpecHit extends Hit {
        final AtakLayerSpec.Hit spec;

        SpecHit(AtakLayerSpec.Hit h) {
            super(h.name, h.detail, h.score, h.distance);
            spec = h;
        }
    }

    static List<SpecHit> wrap(List<AtakLayerSpec.Hit> hits) {
        List<SpecHit> out = new ArrayList<>();
        for (AtakLayerSpec.Hit h : hits)
            out.add(new SpecHit(h));
        return out;
    }

    /** The core's merge; checked equal to the spec's ranked list. */
    static Results<SpecHit> merge(List<AtakLayerSpec.Hit> items,
            List<AtakLayerSpec.Hit> features, List<AtakLayerSpec.Hit> shown,
            int total) {
        Results<SpecHit> r = Results.merge(wrap(items), wrap(features));
        assertEquals("total", total, r.total);
        assertEquals("shown", shown.size(), r.shown.size());
        for (int i = 0; i < shown.size(); i++)
            assertTrue("rank " + i, shown.get(i) == r.shown.get(i).spec);
        return r;
    }

    static SearchScreen.State state(String query, CoordinateParser.Result c,
            double[] origin, boolean self, Results<? extends Hit> results,
            boolean pending, boolean indexing, int searched, int indexed) {
        SearchScreen.State s = new SearchScreen.State();
        s.query = query;
        s.coordinate = c;
        if (origin != null) {
            s.originLat = origin[0];
            s.originLon = origin[1];
        }
        s.originIsSelf = self;
        s.results = results;
        s.filesPending = pending;
        s.indexing = indexing;
        s.itemsSearched = searched;
        s.featuresIndexed = indexed;
        return s;
    }

    /**
     * The core's status line for the spec's statusText arguments (count
     * results), checked equal to the spec's.
     */
    static String status(String query, boolean coordinate, int count,
            boolean self, boolean pending, boolean indexing, int searched,
            int indexed) {
        List<Hit> hits = new ArrayList<>();
        for (int i = 0; i < count; i++)
            hits.add(new Hit("hit " + i, null, 1, Double.NaN));
        SearchScreen.State s = state(query, coordinate
                ? CoordinateParser.parse("1,2", AtakGrids.INSTANCE) : null,
                null, self, Results.merge(hits, Collections.<Hit>emptyList()),
                pending, indexing, searched, indexed);
        String core = SearchScreen.status(s);
        assertEquals(AtakLayerSpec.statusText(query, coordinate, count, self,
                pending, indexing, searched, indexed), core);
        return core;
    }

    /** The rows of a built screen. */
    static List<ResultRow> rows(Screen screen) {
        List<ResultRow> rows = new ArrayList<>();
        for (Item it : screen.items())
            if (it instanceof ResultRow)
                rows.add((ResultRow) it);
        return rows;
    }

    /**
     * Builds the screen for a state and checks it against the spec: the
     * status line, the Go to row (title, detail, distance, pin button,
     * tap and long-press) and each result row.
     */
    static Screen check(String typed, SearchScreen.State s,
            String specStatus) {
        Screen screen = SearchScreen.build(typed, s, FORMATS);
        assertEquals(specStatus,
                ((Text) screen.slot(SearchScreen.SLOT_STATUS)).text);
        List<ResultRow> rows = rows(screen);
        int first = 0;
        if (s.coordinate != null) {
            ResultRow go = rows.get(0);
            assertEquals(AtakLayerSpec.goToTitle(s.coordinate), go.title);
            assertEquals(AtakLayerSpec.goToDetail(s.coordinate), go.detail);
            assertTrue(go.detailShown);
            assertEquals(ResultRow.ICON_POSITION, go.icon);
            String d = Double.isNaN(s.originLat) ? ""
                    : FORMATS.distance(GeoMath.distanceMeters(s.originLat,
                            s.originLon, s.coordinate.latitude,
                            s.coordinate.longitude));
            assertEquals(d, go.distance);
            assertEquals(Strings.get("row_pin"), go.button.label);
            assertEquals(SearchScreen.PIN, go.button.action);
            assertEquals(SearchScreen.GO_COORDINATE, go.tap);
            assertEquals(SearchScreen.PIN, go.longPress);
            first = 1;
        }
        assertEquals(s.results.shown.size() + first, rows.size());
        for (int i = 0; i < s.results.shown.size(); i++) {
            Hit h = s.results.shown.get(i);
            ResultRow r = rows.get(first + i);
            assertEquals(h.name, r.title);
            assertEquals(h.detail, r.detail);
            assertEquals(!h.detail.isEmpty(), r.detailShown);
            assertEquals(Double.isNaN(h.distance) ? ""
                    : FORMATS.distance(h.distance), r.distance);
            assertNull(r.icon);
            assertNull(r.button);
            assertEquals(SearchScreen.GO + i, r.tap);
            assertEquals(SearchScreen.MENU + i, r.longPress);
            assertEquals(i, r.hit);
            assertEquals(i, SearchScreen.hitIndex(r.tap));
            assertEquals(i, SearchScreen.hitIndex(r.longPress));
        }
        return screen;
    }
}
