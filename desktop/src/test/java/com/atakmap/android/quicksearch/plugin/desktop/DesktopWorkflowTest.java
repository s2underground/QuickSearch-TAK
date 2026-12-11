package com.atakmap.android.quicksearch.plugin.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.atakmap.android.quicksearch.plugin.core.CoreGrids;
import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.Mgrs;
import com.atakmap.android.quicksearch.plugin.core.Texts;
import com.atakmap.android.quicksearch.plugin.core.app.FileSearch;
import com.atakmap.android.quicksearch.plugin.core.app.QuickSearchApp;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.Log;
import com.atakmap.android.quicksearch.plugin.core.port.Pane;
import com.atakmap.android.quicksearch.plugin.core.screen.Item;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;
import com.atakmap.android.quicksearch.plugin.host.MgrsFormats;
import com.atakmap.android.quicksearch.plugin.host.Placemark;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

/**
 * Step 6's end-to-end run: QuickSearch's core, unchanged, driven through
 * the desktop host's ports (markers, imported KML, the map) the way the
 * pane drives it, with no Swing and no ATAK.
 */
public class DesktopWorkflowTest {

    /** Records what the core asks of the pane, the log and the window. */
    static final class Recorder implements Pane, Log, DesktopMap.Listener {
        int searchAgain, searchAgainSoon, changed;
        final List<String> warnings = new ArrayList<>();
        final List<Object> menus = new ArrayList<>();

        @Override
        public void hideKeyboard() {
        }

        @Override
        public void searchAgain() {
            searchAgain++;
        }

        @Override
        public void searchAgainSoon() {
            searchAgainSoon++;
        }

        @Override
        public void warn(String message, Throwable t) {
            warnings.add(message);
        }

        @Override
        public void changed() {
            changed++;
        }

        @Override
        public void openMenu(Object what) {
            menus.add(what);
        }
    }

    private Markers markers;
    private Imports imports;
    private Viewport view;
    private Recorder rec;
    private DesktopMap map;
    private FeatureIndex index;
    private QuickSearchApp app;

    @Before
    public void setUp() throws IOException {
        markers = new Markers();
        Samples.addMarkers(markers);
        imports = new Imports();
        imports.add(Samples.kml());
        view = new Viewport();
        view.setSize(800, 600);
        view.center(39.01, -105.5);
        view.setMetersPerPixel(20);
        rec = new Recorder();
        map = new DesktopMap(view, markers, rec);
        index = new FeatureIndex(imports);
        app = new QuickSearchApp(CoreGrids.INSTANCE, new MgrsFormats(),
                map, markers, index, rec, rec);
    }

    /** A whole search, as the pane runs it (files on "its thread"). */
    private Screen search(String text) {
        FileSearch job = app.begin(text);
        if (job != null)
            assertTrue(app.filesFound(job, Features.search(
                    index.ensureBuilt(), job.query, job.originLat,
                    job.originLon)));
        return app.screen();
    }

    private static String status(Screen s) {
        return ((Text) s.slot(SearchScreen.SLOT_STATUS)).text;
    }

    private static List<ResultRow> rows(Screen s) {
        List<ResultRow> out = new ArrayList<>();
        for (Item i : s.items())
            if (i instanceof ResultRow)
                out.add((ResultRow) i);
        return out;
    }

    private int rowTitled(String title) {
        List<ResultRow> rows = rows(app.screen());
        for (int i = 0; i < rows.size(); i++)
            if (rows.get(i).title.equals(title))
                return i;
        throw new AssertionError("no row " + title + " in "
                + titles(app.screen()));
    }

    private static List<String> titles(Screen s) {
        List<String> out = new ArrayList<>();
        for (ResultRow r : rows(s))
            out.add(r.title);
        return out;
    }

    @Test
    public void emptyBoxShowsTheHint() {
        Screen s = search("");
        assertEquals(Texts.STATUS_HINT, status(s));
        assertTrue(rows(s).isEmpty());
    }

    @Test
    public void filesAreIndexedOnFirstSearchThenSearched() {
        FileSearch job = app.begin("helispot");
        assertTrue(index.indexing());
        assertEquals(Texts.INDEXING, status(app.screen()));
        app.filesFound(job, Features.search(index.ensureBuilt(), job.query,
                job.originLat, job.originLon));
        assertFalse(index.indexing());
        assertEquals(5, index.indexedCount());

        Screen s = app.screen();
        assertEquals("1 match.  " + Texts.FROM_CENTER, status(s));
        ResultRow r = rows(s).get(0);
        assertEquals("Helispot H-1", r.title);
        assertEquals("QuickSearch Test › Division Alpha · Landing zone on the"
                + " ridge. Bucket dips from Lake Pine. Helitack 7 Open",
                r.detail);
        assertEquals("2.1 km", r.distance);
        assertEquals(SearchScreen.GO + 0, r.tap);

        // the index is built: the next search only searches
        app.begin("medical");
        assertEquals(Texts.SEARCHING_FILES, status(app.screen()));
    }

    @Test
    public void goingToAPointFeatureCentresAndZoomsIn() {
        search("helispot");
        app.run(SearchScreen.GO + 0);
        assertEquals(39.02, view.center()[0], 1e-9);
        assertEquals(-105.52, view.center()[1], 1e-9);
        assertEquals(DesktopMap.CLOSE_MPP, view.metersPerPixel(), 1e-9);
        assertEquals("Helispot H-1", ((Placemark) map.selected()).name);
        assertTrue(rec.menus.isEmpty());
    }

    @Test
    public void goingToAnAreaFitsIt() {
        search("perimeter");
        app.run(SearchScreen.MENU + 0);
        double[] sw = view.toScreen(38.99, -105.53);
        double[] ne = view.toScreen(39.03, -105.47);
        assertTrue(sw[0] >= 0 && ne[0] <= 800 && ne[1] >= 0 && sw[1] <= 600);
        assertEquals(1, rec.menus.size());
        assertEquals("Fire Perimeter", ((Placemark) rec.menus.get(0)).name);
    }

    @Test
    public void markersAndFeaturesAreSearchedTogether() {
        Screen s = search("engine 22");
        List<String> t = titles(s);
        assertTrue(t.toString(), t.contains("Engine 22"));
        assertTrue(t.toString(), t.contains("Drop Point 4"));
        Hit marker = app.shown().get(rowTitled("Engine 22"));
        assertTrue(marker.ref instanceof Marker);
        assertEquals("Friendly · Type 3 engine, 4 crew", marker.detail);

        app.run(SearchScreen.MENU + rowTitled("Engine 22"));
        assertSame(marker.ref, rec.menus.get(0));
        assertEquals(39.0105, view.center()[0], 1e-9);
    }

    @Test
    public void hiddenAndUnlistedMarkersAreNotSearched() {
        Screen s = search("zzqx");
        assertEquals(Texts.none(9, 5), status(s));
        assertTrue(rows(search("old staging")).stream()
                .noneMatch(r -> r.title.equals("Old staging")));
        assertTrue(rows(search("route helper")).isEmpty());
        assertEquals("Markers › Hazards · Lines down, keep 100 ft away",
                rows(search("power line")).get(0).detail);
    }

    @Test
    public void dropPinPlacesAMarkerThatCanBeFound() {
        Screen s = search("39.005, -105.49");
        ResultRow go = rows(s).get(0);
        assertEquals("Go to " + Mgrs.of(39.005, -105.49), go.title);
        assertEquals("Read as decimal degrees · 39.00500, -105.49000",
                go.detail);
        assertEquals(Texts.ROW_PIN, go.button.label);
        assertEquals(Texts.COORDINATE + "  " + Texts.FROM_CENTER, status(s));

        app.run(go.button.action);
        // zoomed out (20 m/px): fitted to the 800 m box around it
        assertEquals(39.005, view.center()[0], 1e-6);
        assertEquals(-105.49, view.center()[1], 1e-9);
        assertTrue(view.metersPerPixel() < QuickSearchApp.ZOOM_IN_IF_COARSER_THAN);
        assertEquals(1, rec.searchAgainSoon);

        Marker pin = null;
        for (Marker m : markers.all())
            if ("Pin 1".equals(m.title))
                pin = m;
        assertEquals(Pin.TYPE, pin.type);
        assertEquals(Pin.COLOR, pin.color);
        assertEquals("Dropped by QuickSearch from: 39.005, -105.49",
                pin.remarks);

        // the pane searches again: the pin is a map item now
        Screen again = search("dropped by quicksearch");
        assertEquals("Pin 1", rows(again).get(0).title);
        assertEquals("Markers · Dropped by QuickSearch from: 39.005, -105.49",
                rows(again).get(0).detail);
    }

    @Test
    public void goingToACoordinateWhenCloseOnlyPans() {
        view.setMetersPerPixel(1.5);
        double scale = view.degreesPerPixel();
        search("17SNV1234567890");
        app.run(SearchScreen.GO_COORDINATE);
        double[] ll = Mgrs.parse("17SNV1234567890");
        assertEquals(ll[0], view.center()[0], 1e-9);
        assertEquals(ll[1], view.center()[1], 1e-9);
        assertEquals(scale, view.degreesPerPixel(), 0); // same zoom
        assertEquals(0, rec.searchAgainSoon);
    }

    @Test
    public void enterGoesToTheTopResult() {
        search("icp");
        app.enter("icp");
        assertEquals(39.0402, view.center()[0], 1e-9);
        assertEquals(0, rec.searchAgain);
        app.enter("water");
        assertEquals(1, rec.searchAgain); // text changed: searched first
    }

    @Test
    public void aRemovedMarkerIsLoggedAndSearchedAgain() {
        search("water source");
        int i = rowTitled("Water Source 3");
        markers.remove((Marker) app.shown().get(i).ref);
        double[] before = view.center();
        app.run(SearchScreen.GO + i);
        assertEquals(1, rec.warnings.size());
        assertEquals("could not go to Water Source 3", rec.warnings.get(0));
        assertEquals(1, rec.searchAgain);
        assertEquals(before[0], view.center()[0], 0);
    }

    @Test
    public void aClosedFileIsLoggedAndLeavesTheIndex() {
        search("medical");
        imports.closeAll();
        app.run(SearchScreen.GO + rowTitled("Medical Unit"));
        assertEquals("could not go to Medical Unit", rec.warnings.get(0));
        assertEquals(1, rec.searchAgain);
        assertTrue(index.indexing());
        assertEquals(Texts.none(9, 0), status(search("medical")));
    }

    @Test
    public void distancesAreFromYouOnceYouHaveAPosition() {
        assertEquals("1 match.  " + Texts.FROM_CENTER,
                status(search("lookout")));
        map.setSelf(new double[] {
                39.0, -105.5
        });
        Screen s = search("lookout");
        assertEquals("1 match.  " + Texts.FROM_SELF, status(s));
        assertEquals("4.8 km", rows(s).get(0).distance);
        map.setSelf(new double[] {
                0, 0
        }); // a 0,0 fix is no fix
        assertEquals("1 match.  " + Texts.FROM_CENTER,
                status(search("lookout")));
        map.setSelf(null);
        assertNull(map.self());
    }
}
