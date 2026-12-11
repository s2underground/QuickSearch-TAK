package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Entry;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Group;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.MapState;
import com.atakmap.android.quicksearch.plugin.core.CoordinateParser.Result;
import com.atakmap.android.quicksearch.plugin.core.app.FileSearch;
import com.atakmap.android.quicksearch.plugin.core.app.QuickSearchApp;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Refactor step 5: the core now searches the map items and the imported
 * files and runs the actions ({@link MapItemSearch}, {@link Features},
 * {@link QuickSearchApp}). Each is run over the golden tests' sample map
 * through {@link SpecHost} and checked against {@link AtakLayerSpec}, the
 * transcription of 1.0's Android code: the index, every search, every
 * screen and every action.
 */
public class QuickSearchAppTest {

    private static final String[] ORIGINS = { "self", "self at 0,0",
            "no self", "self invalid" };

    private static MapState map(String origin) {
        MapState m = GoldenSnapshotTest.sampleMap();
        if (origin.equals("self at 0,0"))
            m.self.at(0, 0);
        else if (origin.equals("no self"))
            m.self = null;
        else if (origin.equals("self invalid"))
            m.selfValid = false;
        return m;
    }

    private static List<String> queries() {
        List<String> q = new ArrayList<>(
                Arrays.asList(GoldenSnapshotTest.SESSION_QUERIES));
        q.addAll(Arrays.asList(GoldenSnapshotTest.QUERIES));
        return q;
    }

    @Test
    public void featureIndexAs10() {
        MapState m = GoldenSnapshotTest.sampleMap();
        sameIndex(AtakLayerSpec.buildIndex(m.sources),
                SpecHost.index(m.sources));
        // the limits, with small numbers standing in for the real ones
        int[][] limits = { { 5, 30 }, { 1, 0 }, { 3, 1000 }, { 100, 1 } };
        for (int[] l : limits)
            sameIndex(AtakLayerSpec.buildIndex(m.sources, l[0], l[1]),
                    SpecHost.index(m.sources, l[0], l[1]));
    }

    private static void sameIndex(List<Entry> spec,
            List<Features.Entry> core) {
        assertEquals("index size", spec.size(), core.size());
        List<SearchScorer.Query> qs = new ArrayList<>();
        for (String q : queries())
            qs.add(SearchScorer.prepare(q));
        for (int i = 0; i < spec.size(); i++) {
            Entry s = spec.get(i);
            Features.Entry c = core.get(i);
            String at = "entry " + i + " " + s.name;
            assertEquals(at, s.fid, ((AtakLayerSpec.Feature) c.ref).id);
            assertEquals(at, s.name, c.name);
            assertEquals(at, s.detail, c.detail);
            assertEquals(at, s.iconUri, c.iconUri);
            assertEquals(at, s.iconColor, c.iconColor);
            assertEquals(at, s.isPoint, c.isPoint);
            assertEquals(at, s.minX, c.minX, 0);
            assertEquals(at, s.minY, c.minY, 0);
            assertEquals(at, s.maxX, c.maxX, 0);
            assertEquals(at, s.maxY, c.maxY, 0);
            for (SearchScorer.Query q : qs)
                assertEquals(at, SearchScorer.score(q, s.doc),
                        SearchScorer.score(q, c.doc));
        }
    }

    @Test
    public void searchesAs10() {
        for (String o : ORIGINS) {
            MapState m = map(o);
            List<Entry> specIndex = AtakLayerSpec.buildIndex(m.sources);
            List<Features.Entry> coreIndex = SpecHost.index(m.sources);
            boolean[] isSelf = new boolean[1];
            double[] origin = AtakLayerSpec.origin(m, isSelf);
            for (String text : queries()) {
                SearchScorer.Query q = SearchScorer.prepare(text);
                int[] searched = new int[1];
                List<AtakLayerSpec.Hit> specItems = AtakLayerSpec
                        .searchItems(m, q, origin, searched);
                MapItemSearch.Found items = MapItemSearch.search(
                        new SpecHost.Items(m), q, origin[0], origin[1]);
                assertEquals(text, searched[0], items.searched);
                sameHits(text, specItems, items.hits);
                sameHits(text,
                        AtakLayerSpec.searchFeatures(specIndex, q, origin),
                        Features.search(coreIndex, q, origin[0],
                                origin[1]));
            }
        }
    }

    private static void sameHits(String text, List<AtakLayerSpec.Hit> spec,
            List<Hit> core) {
        assertEquals(text, spec.size(), core.size());
        for (int i = 0; i < spec.size(); i++) {
            AtakLayerSpec.Hit s = spec.get(i);
            Hit c = core.get(i);
            assertEquals(text, s.name, c.name);
            assertEquals(text, s.detail, c.detail);
            assertEquals(text, s.score, c.score);
            assertEquals(text, s.distance, c.distance, 0);
        }
    }

    /** Whole searches through the controller, screen by screen. */
    @Test
    public void sessionsAs10() {
        for (String o : ORIGINS) {
            for (String text : queries()) {
                MapState m = map(o);
                m.indexBuilt = text.length() % 2 == 0; // both kinds
                session(m, text);
            }
        }
        // the 200 cap
        MapState many = new MapState();
        many.self = new AtakLayerSpec.Item("ME").at(10, 10);
        Group g = new Group("User Objects");
        for (int i = 0; i < 250; i++)
            g.add(new AtakLayerSpec.Item(
                    String.format(Locale.US, "Marker %03d", i))
                    .type("b-m-p-s-m").at(10 + i * 0.001, 10));
        many.root.add(g);
        session(many, "marker");
    }

    private static void session(MapState m, String text) {
        SpecHost.Recorder host = new SpecHost.Recorder(m);
        List<Entry> specIndex = AtakLayerSpec.buildIndex(m.sources);
        host.indexedCount = specIndex.size();
        QuickSearchApp app = app(m, host);

        Result coordinate = GoldenSnapshotTest.parse(text);
        String query = text.trim();
        boolean[] isSelf = new boolean[1];
        double[] origin = AtakLayerSpec.origin(m, isSelf);
        SearchScorer.Query q = SearchScorer.prepare(text);
        int[] searched = new int[1];
        List<AtakLayerSpec.Hit> items = AtakLayerSpec.searchItems(m, q,
                origin, searched);
        int[] total = new int[1];

        // first paint: map items only
        FileSearch job = app.begin(text);
        assertEquals(text, !q.isEmpty(), job != null);
        List<AtakLayerSpec.Hit> shown = AtakLayerSpec.merge(items,
                new ArrayList<AtakLayerSpec.Hit>(), total);
        CoreScreens.check(text, CoreScreens.state(query, coordinate, origin,
                isSelf[0], CoreScreens.merge(items,
                        new ArrayList<AtakLayerSpec.Hit>(), shown, total[0]),
                job != null, job != null && !m.indexBuilt, searched[0],
                host.indexedCount), statusOf(app.screen()));
        assertEquals(text, AtakLayerSpec.statusText(query,
                coordinate != null, total[0], isSelf[0], job != null,
                !m.indexBuilt, searched[0], host.indexedCount),
                statusOf(app.screen()));
        if (job == null)
            return;

        // final: the files' hits arrive
        assertEquals(origin[0], job.originLat, 0);
        assertEquals(origin[1], job.originLon, 0);
        m.indexBuilt = true;
        assertTrue(app.isCurrent(job));
        assertTrue(app.filesFound(job, Features.search(
                SpecHost.index(m.sources), job.query, job.originLat,
                job.originLon)));
        List<AtakLayerSpec.Hit> features = AtakLayerSpec
                .searchFeatures(specIndex, q, origin);
        shown = AtakLayerSpec.merge(items, features, total);
        String status = AtakLayerSpec.statusText(query, coordinate != null,
                total[0], isSelf[0], false, false, searched[0],
                specIndex.size());
        assertEquals(text, status, statusOf(app.screen()));
        CoreScreens.check(text, CoreScreens.state(query, coordinate, origin,
                isSelf[0], CoreScreens.merge(items, features, shown,
                        total[0]),
                false, false, searched[0], specIndex.size()), status);
        assertEquals(text, shown.size(), app.shown().size());
        for (int i = 0; i < shown.size(); i++)
            assertEquals(text, shown.get(i).name, app.shown().get(i).name);

        // a newer search makes this one stale
        FileSearch next = app.begin(text);
        assertTrue(!app.isCurrent(job) && app.isCurrent(next));
        assertTrue(!app.filesFound(job, new ArrayList<Hit>()));
    }

    private static QuickSearchApp app(MapState m, SpecHost.Recorder host) {
        return new QuickSearchApp(AtakGrids.INSTANCE, CoreScreens.FORMATS,
                host, new SpecHost.Items(m), host, host, host);
    }

    private static String statusOf(Screen s) {
        return ((Text) s.slot(SearchScreen.SLOT_STATUS)).text;
    }

    /** The indexed count is read only when "No matches" shows it. */
    @Test
    public void indexedCountReadOnlyWhenShown() {
        MapState m = GoldenSnapshotTest.sampleMap();
        SpecHost.Recorder host = new SpecHost.Recorder(m);
        QuickSearchApp app = app(m, host);
        FileSearch job = app.begin("test");
        app.screen();
        app.filesFound(job, new ArrayList<Hit>());
        app.screen();
        app.begin("");
        app.screen();
        assertEquals(0, host.indexedCountReads);
        job = app.begin("zebra");
        app.screen(); // files still pending
        assertEquals(0, host.indexedCountReads);
        app.filesFound(job, new ArrayList<Hit>());
        app.screen();
        assertEquals(1, host.indexedCountReads);
    }

    /** Go to row, Drop pin and the jump rule, as AtakLayerSpec has them. */
    @Test
    public void coordinateActionsAs10() {
        String[] samples = { "17SNV1234567890", "17S 512345 3895000",
                "35.2271, -80.8431", "N35 13.627 W080 50.587",
                "https://maps.google.com/?q=-33.8688,151.2093", "0,0",
                "89.9999, 179.9999", "  35.2271 -80.8431  " };
        double[] mpps = { 0.5, 3.0, 3.01, 250 };
        for (String text : samples) {
            Result r = GoldenSnapshotTest.parse(text);
            for (double mpp : mpps) {
                for (boolean fitWorks : new boolean[] { true, false }) {
                    String spec = AtakLayerSpec.jump(r, mpp);
                    String jump = spec.startsWith("fit")
                            ? spec.substring(0, spec.indexOf(" (else"))
                                    + (fitWorks ? ""
                                            : ", " + spec.substring(
                                                    spec.indexOf("(else ")
                                                            + 6,
                                                    spec.length() - 1))
                            : spec;

                    // tap the Go to row (Enter does the same)
                    SpecHost.Recorder host = host(mpp, fitWorks);
                    QuickSearchApp app = app(host.map, host);
                    app.begin(text);
                    app.run(SearchScreen.GO_COORDINATE);
                    assertEquals("hide keyboard, " + jump,
                            String.join(", ", host.calls));
                    host.calls.clear();
                    app.enter(text);
                    assertEquals("hide keyboard, " + jump,
                            String.join(", ", host.calls));

                    // Drop pin (button or long-press)
                    host.calls.clear();
                    app.run(SearchScreen.PIN);
                    assertEquals("hide keyboard, " + jump
                            + ", place, search again soon",
                            String.join(", ", host.calls));
                    String pin = GoldenSnapshotTest.pinLine(host.placed);
                    assertEquals(AtakLayerSpec.pin(r, text.trim()), pin);
                }
            }
        }
    }

    private static SpecHost.Recorder host(double mpp, boolean fitWorks) {
        SpecHost.Recorder host = new SpecHost.Recorder(
                GoldenSnapshotTest.sampleMap());
        host.metersPerPixel = mpp;
        host.fitWorks = fitWorks;
        return host;
    }

    @Test
    public void resultActionsAs10() {
        SpecHost.Recorder host = host(1, true);
        QuickSearchApp app = app(host.map, host);
        FileSearch job = app.begin("test");
        app.filesFound(job, new ArrayList<Hit>());
        String first = app.shown().get(0).name;
        String second = app.shown().get(1).name;

        app.run(SearchScreen.GO + 1);
        assertEquals("hide keyboard, go to " + second,
                String.join(", ", host.calls));
        host.calls.clear();
        app.run(SearchScreen.MENU + 0);
        assertEquals("hide keyboard, go to " + first + " + menu",
                String.join(", ", host.calls));

        // Enter with no coordinate: the top result; text unchanged
        host.calls.clear();
        app.enter("test");
        assertEquals("hide keyboard, go to " + first,
                String.join(", ", host.calls));
        // ...and with new text: search first, then act
        host.calls.clear();
        app.enter("zebra");
        assertEquals("search again", host.calls.get(0));

        // the result has gone since the search: log it and search again
        host.calls.clear();
        host.goToFails = true;
        app.run(SearchScreen.GO + 0);
        assertEquals("hide keyboard, go to " + first + ", log: could not go"
                + " to " + first + ", search again",
                String.join(", ", host.calls));

        // nothing to do
        host.calls.clear();
        app.run(null);
        app.run(SearchScreen.GO + 999);
        app.run(SearchScreen.PIN); // no coordinate
        app.run(SearchScreen.GO_COORDINATE);
        assertEquals("", String.join(", ", host.calls));
        app.begin("");
        assertNull(SearchScreen.enter(stateOf(app)));
    }

    private static SearchScreen.State stateOf(QuickSearchApp app) {
        // what Enter acts on: the screen's rows say the same
        SearchScreen.State s = new SearchScreen.State();
        s.results = Results.merge(app.shown(), new ArrayList<Hit>());
        return s;
    }
}
