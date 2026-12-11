package com.s2underground.quicksearch.takx;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.atakmap.android.quicksearch.plugin.core.CoreGrids;
import com.atakmap.android.quicksearch.plugin.core.CoordinateParser;
import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.Texts;
import com.atakmap.android.quicksearch.plugin.core.app.FileSearch;
import com.atakmap.android.quicksearch.plugin.core.app.QuickSearchApp;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.MapItems;
import com.atakmap.android.quicksearch.plugin.core.port.Pane;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;
import com.atakmap.android.quicksearch.plugin.host.MgrsFormats;
import com.atakmap.android.quicksearch.plugin.host.Placemark;
import com.s2underground.quicksearch.takx.Fakes.Fake;

import gov.nasa.worldwind.geom.Sector;
import gov.tak.api.icons.IIconSetManager;
import gov.tak.api.location.ILocationProviderManager;
import gov.tak.api.maps.coords.GeoPoint;
import gov.tak.api.maps.coords.GeoPointMetaData;
import gov.takx.api.coordinatesystem.ILocation;
import gov.takx.api.filesystem.IVFSFile;
import gov.takx.api.globe.IGlobeDelegate;
import gov.takx.api.mapobject.IFileMapObject;
import gov.takx.api.mapobject.IMapObject;
import gov.takx.api.mapobject.IMapObjectManager;
import gov.takx.api.plugin.app.IAppPluginDelegate;
import gov.takx.api.plugin.synthetic.ISyntheticPluginDefinition;
import gov.takx.api.pointdropper.IPointDropperService;
import gov.takx.api.pointdropper.PointDropperConfiguration;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The TAK-X side of QuickSearch against TAK-X's own interfaces and
 * classes, with stand-ins for TAK-X's services: map objects as the core's
 * map items, imported KML files, the globe, the pin.
 */
public class TakxGlueTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private final List<IMapObject> objects = new ArrayList<>();
    private Fake manager, globe, delegate, dropper, locations;
    private TakxMapItems items;
    private TakxFiles files;
    private TakxMapControl map;
    private int cannotPlace;

    private static IMapObject object(String uid, String name, String group,
            String remarks, String type, double lat, double lon) {
        Fake f = new Fake().answer("getUid", uid).answer("getName", name)
                .answer("getGroupName", group).answer("getRemarks", remarks)
                .answer("getCotType", type).answer("isVisible", true)
                .answer("shouldShowInExplorer", true)
                .answer("getLocation", new GeoPoint(lat, lon))
                .answer("getMetaString",
                        (Function<Object[], Object>) a -> a[1]);
        return Fakes.of(IMapObject.class, f);
    }

    private IFileMapObject file(File f) {
        Fake vf = new Fake().answer("getFile", f);
        IVFSFile v = Fakes.of(IVFSFile.class, vf);
        return Fakes.of(IFileMapObject.class, new Fake()
                .answer("getUid", "file-" + f.getName())
                .answer("getVfsFile", v).answer("getName", f.getName())
                .answer("isVisible", true));
    }

    @Before
    public void setUp() {
        objects.add(object("u1", "Engine 22", "Friendly",
                "Type 3 engine, 4 crew", "a-f-G-U-C", 39.0105, -105.5082));
        objects.add(object("u2", "ICP", "Markers",
                "Incident command post", "b-m-p-s-m", 39.0402, -105.4551));
        objects.add(object("u3", "Water Source 3", null, "Pond",
                "b-m-p-w", 39.0061, -105.4973));
        Fake hidden = new Fake().answer("getUid", "u4")
                .answer("getName", "Hidden marker")
                .answer("getGroupName", "Markers")
                .answer("isVisible", false)
                .answer("shouldShowInExplorer", true)
                .answer("getLocation", new GeoPoint(39, -105.5));
        objects.add(Fakes.of(IMapObject.class, hidden));

        manager = new Fake()
                .answer("getMapObjects",
                        (Function<Object[], Object>) a -> new ArrayList<>(
                                objects))
                .answer("getMapObject", (Function<Object[], Object>) a -> {
                    for (IMapObject o : objects)
                        if (o.getUid().equals(a[0]))
                            return o;
                    return null;
                });
        globe = new Fake().answer("getCenterLocation",
                new GeoPoint(39.01, -105.5));
        delegate = new Fake();
        dropper = new Fake();
        locations = new Fake();
        IMapObjectManager m = Fakes.of(IMapObjectManager.class, manager);
        items = new TakxMapItems(() -> m);
        files = new TakxFiles(items);
        IGlobeDelegate g = Fakes.of(IGlobeDelegate.class, globe);
        IPointDropperService d = Fakes.of(IPointDropperService.class,
                dropper);
        ILocationProviderManager l = Fakes.of(ILocationProviderManager.class,
                locations);
        map = new TakxMapControl(Fakes.of(IAppPluginDelegate.class, delegate),
                () -> g, () -> l, () -> d, items, () -> cannotPlace++) {
            @Override
            PointDropperConfiguration.Builder dropOf(String cotType) {
                return injected(super.dropOf(cotType));
            }
        };
    }

    /**
     * TAK-X injects the drop builder's icon set manager when it makes one;
     * stand in for that with one that knows every CoT type.
     */
    private static PointDropperConfiguration.Builder injected(
            PointDropperConfiguration.Builder b) {
        IIconSetManager icons = Fakes.of(IIconSetManager.class, new Fake()
                .answer("getOrCreateCotDefinition", (Function<Object[], Object>)
                        a -> Fakes.of(ISyntheticPluginDefinition.class,
                                new Fake())));
        try {
            Field f = PointDropperConfiguration.Builder.class
                    .getDeclaredField("iconSetManager");
            f.setAccessible(true);
            f.set(b, icons);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("TAK-X's drop builder changed", e);
        }
        return b;
    }

    // ---- map items --------------------------------------------------------

    @Test
    public void walksMapObjectsByGroupName() {
        objects.add(file(new File("x.kml"))); // files are not map items
        List<String> seen = new ArrayList<>();
        items.walk(new MapItems.Visitor() {
            @Override
            public void enter(String name, boolean isRoot) {
                seen.add((isRoot ? "root " : "group ") + name);
            }

            @Override
            public void item(MapItems.Item i) {
                seen.add(i.title() + (i.visible() ? "" : " (hidden)"));
            }

            @Override
            public void leave() {
                seen.add("leave");
            }
        });
        assertEquals(List.of("root " + TakxMapItems.ROOT, "group Friendly",
                "Engine 22", "leave", "group " + TakxMapItems.UNGROUPED,
                "Water Source 3", "leave", "group Markers", "ICP",
                "Hidden marker (hidden)", "leave", "leave"), seen);
    }

    private static class Panes implements Pane {
        int again, soon;

        @Override
        public void hideKeyboard() {
        }

        @Override
        public void searchAgain() {
            again++;
        }

        @Override
        public void searchAgainSoon() {
            soon++;
        }
    }

    private QuickSearchApp app(Panes pane, List<String> warnings) {
        return new QuickSearchApp(CoreGrids.INSTANCE, new MgrsFormats(), map,
                items, files, pane, (msg, t) -> warnings.add(msg));
    }

    private void search(QuickSearchApp app, String text) {
        files.refreshSources();
        FileSearch job = app.begin(text);
        if (job != null)
            app.filesFound(job, Features.search(files.ensureBuilt(),
                    job.query, job.originLat, job.originLon));
    }

    private static String status(QuickSearchApp app) {
        return ((Text) app.screen().slot(SearchScreen.SLOT_STATUS)).text;
    }

    @Test
    public void theCoreSearchesTakxObjects() {
        QuickSearchApp app = app(new Panes(), new ArrayList<>());
        search(app, "engine");
        assertEquals("1 match.  " + Texts.FROM_CENTER, status(app));
        Hit h = app.shown().get(0);
        assertEquals("Engine 22", h.name);
        assertEquals("Friendly · Type 3 engine, 4 crew", h.detail);
        assertSame(objects.get(0), h.ref);

        search(app, "zzqx");
        assertEquals(Texts.none(3, 0), status(app)); // hidden not counted
    }

    @Test
    public void distancesAreFromTakxsPosition() {
        GeoPoint you = new GeoPoint(39.0, -105.5);
        locations.answer("getCurrentLocation", new GeoPointMetaData(you));
        QuickSearchApp app = app(new Panes(), new ArrayList<>());
        search(app, "icp");
        assertEquals("1 match.  " + Texts.FROM_SELF, status(app));
        assertEquals(39.0, map.self()[0], 0);
    }

    // ---- imported files ---------------------------------------------------

    private File kml(String name, String placemark) throws IOException {
        File f = tmp.newFile(name);
        Files.write(f.toPath(), ("<kml xmlns=\"http://www.opengis.net/kml/2.2\">"
                + "<Document><name>Plan</name><Placemark><name>" + placemark
                + "</name><description>Bucket dips</description><Point>"
                + "<coordinates>-105.52,39.02</coordinates></Point>"
                + "</Placemark></Document></kml>")
                .getBytes(StandardCharsets.UTF_8));
        return f;
    }

    @Test
    public void searchesKmlFilesImportedIntoTakx() throws IOException {
        File f = kml("plan.kml", "Helispot H-1");
        objects.add(file(f));
        objects.add(file(tmp.newFile("photo.jpg"))); // not KML: skipped
        QuickSearchApp app = app(new Panes(), new ArrayList<>());

        files.refreshSources();
        assertTrue(files.indexing());
        search(app, "helispot");
        assertFalse(files.indexing());
        assertEquals(1, files.indexedCount());
        Hit h = app.shown().get(0);
        assertEquals("Helispot H-1", h.name);
        assertEquals("Plan · Bucket dips", h.detail);

        // going to it fits the 800 m view (zoom unknown without a globe
        // window), as going to a coordinate does
        app.run(SearchScreen.GO + 0);
        assertEquals(1, globe.calls("goTo").size());
        Sector s = (Sector) globe.calls("goTo").get(0).args[0];
        assertEquals(39.02, s.getCentroid().getLatitude().degrees, 1e-3);
        assertEquals(-105.52, s.getCentroid().getLongitude().degrees, 1e-3);

        // the file is removed from TAK-X: its results stop working
        objects.removeIf(o -> o instanceof IFileMapObject);
        files.refreshSources();
        assertTrue(files.indexing());
        files.ensureBuilt();
        assertTrue(((Placemark) ((Features.Entry) h.ref).ref).file.closed());
        assertEquals(0, files.indexedCount());
    }

    @Test
    public void aChangedFileIsReadAgain() throws IOException {
        File f = kml("plan.kml", "Helispot H-1");
        objects.add(file(f));
        files.refreshSources();
        files.ensureBuilt();
        assertFalse(files.indexing());
        Files.write(f.toPath(), Files.readString(f.toPath())
                .replace("Helispot H-1", "Helispot H-2 renamed")
                .getBytes(StandardCharsets.UTF_8));
        assertTrue(f.setLastModified(f.lastModified() + 5000));
        files.refreshSources();
        assertTrue(files.indexing());
        assertEquals("Helispot H-2 renamed", files.ensureBuilt().get(0).name);
    }

    // ---- the globe ----------------------------------------------------------

    @Test
    public void goToSelectsTheObjectAndRightClickOpensItsMenu() {
        QuickSearchApp app = app(new Panes(), new ArrayList<>());
        search(app, "engine");
        app.run(SearchScreen.GO + 0);
        assertEquals(1, delegate.calls("selectMapObject").size());
        assertEquals("u1", delegate.calls("selectMapObject").get(0).args[0]);
        assertEquals(1, globe.calls("goTo").size()); // zoomed in
        assertTrue(delegate.calls("getMapObjectController").size() == 0);

        app.run(SearchScreen.MENU + 0);
        assertEquals(1, delegate.calls("getMapObjectController").size());
    }

    @Test
    public void aRemovedObjectIsLoggedAndSearchedAgain() {
        Panes pane = new Panes();
        List<String> warnings = new ArrayList<>();
        QuickSearchApp app = app(pane, warnings);
        search(app, "water");
        objects.remove(2);
        app.run(SearchScreen.GO + 0);
        assertEquals(List.of("could not go to Water Source 3"), warnings);
        assertEquals(1, pane.again);
        assertTrue(delegate.calls("selectMapObject").isEmpty());
    }

    @Test
    public void fitAndPan() {
        assertTrue(map.fit(39, -105.6, 39.1, -105.4));
        Sector s = (Sector) globe.calls("goTo").get(0).args[0];
        assertEquals(39.0, s.getMinLatitude().degrees, 1e-9);
        assertEquals(-105.4, s.getMaxLongitude().degrees, 1e-9);
        assertFalse(map.fit(39, 179, 39.1, -179)); // antimeridian: pan
        map.panTo(39.5, -105.25);
        ILocation l = (ILocation) globe.calls("centerOn").get(0).args[0];
        assertEquals(39.5, l.getLatitude(), 0);
        assertEquals(-105.25, l.getLongitude(), 0);
        assertEquals(39.01, map.center()[0], 0);
        assertNull(map.self());
        assertEquals(Double.POSITIVE_INFINITY, map.metersPerPixel(), 0);
    }

    // ---- the pin --------------------------------------------------------------

    @Test
    public void thePinIsATakxCotMarkerWithThePinsTypeColourAndRemarks() {
        Fake placed = new Fake();
        IMapObject marker = Fakes.of(IMapObject.class, placed);
        dropper.answer("dropPoint", (Function<Object[], Object>) a -> {
            PointDropperConfiguration c = (PointDropperConfiguration) a[0];
            c.initializer().accept(marker); // as TAK-X does when it makes it
            placed.answer("getRemarks", placed.calls("setRemarks").get(0)
                    .args[0]);
            return marker;
        });
        CoordinateParser.Result r = CoordinateParser.parse(
                "39.005, -105.49", CoreGrids.INSTANCE);
        map.place(Pin.at(r, "39.005, -105.49"));

        Fakes.Call drop = dropper.calls("dropPoint").get(0);
        PointDropperConfiguration c = (PointDropperConfiguration) drop.args[0];
        assertEquals(Pin.TYPE, c.cotType());
        ILocation at = (ILocation) drop.args[1];
        assertEquals(39.005, at.getLatitude(), 0);
        assertEquals(-105.49, at.getLongitude(), 0);
        assertEquals("Dropped by QuickSearch from: 39.005, -105.49",
                placed.calls("setRemarks").get(0).args[0]);
        Fakes.Call color = placed.calls("setMetaInteger").get(0);
        assertEquals("color", color.args[0]);
        assertEquals(Pin.COLOR, color.args[1]);
        assertEquals(1, placed.calls("setRemarks").size()); // set once
        assertEquals(0, cannotPlace);
    }

    @Test
    public void withoutAPointDropperThePinIsReported() {
        IAppPluginDelegate d = Fakes.of(IAppPluginDelegate.class, delegate);
        TakxMapControl none = new TakxMapControl(d, () -> null, () -> null,
                () -> null, items, () -> cannotPlace++);
        none.place(Pin.at(CoordinateParser.parse("39, -105",
                CoreGrids.INSTANCE), "39, -105"));
        assertEquals(1, cannotPlace);
        assertNull(none.center());
        assertFalse(none.fit(0, 0, 1, 1));
        try {
            none.goTo(new Hit("x", "", 1, 0, "not TAK-X"), false);
            fail();
        } catch (IllegalArgumentException e) {
            // the core logs it and searches again
        }
    }
}
