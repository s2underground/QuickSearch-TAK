package com.atakmap.android.quicksearch.plugin.host;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.desktop.Samples;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class KmlReaderTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static ImportedFile kml(String body) throws IOException {
        String doc = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<kml xmlns=\"http://www.opengis.net/kml/2.2\""
                + " xmlns:gx=\"http://www.google.com/kml/ext/2.2\">" + body
                + "</kml>";
        return KmlReader.read("t.kml", new ByteArrayInputStream(
                doc.getBytes(StandardCharsets.UTF_8)));
    }

    private static Placemark named(ImportedFile f, String name) {
        for (Placemark p : f.placemarks())
            if (name.equals(p.name))
                return p;
        throw new AssertionError("no placemark " + name);
    }

    @Test
    public void readsTheSampleFile() throws IOException {
        ImportedFile f = Samples.kml();
        assertEquals(Samples.KML_TITLE, f.title);
        List<String> names = new ArrayList<>();
        for (Placemark p : f.placemarks())
            names.add(p.name);
        assertEquals(Arrays.asList("Helispot H-1", "Drop Point 4",
                "Staging Area", "Medical Unit", "Fire Perimeter"), names);

        Placemark h = named(f, "Helispot H-1");
        assertEquals("QuickSearch Test/Division Alpha", h.folderPath);
        assertEquals(Arrays.asList("description", "Unit", "Status"),
                new ArrayList<>(h.attributes.keySet()));
        assertEquals("<b>Landing zone</b> on the ridge. Bucket dips from"
                + " Lake Pine.", h.attributes.get("description"));
        assertEquals("Helitack 7", h.attributes.get("Unit"));
        assertEquals(Features.Geometry.POINT, h.geometry);
        assertEquals(-105.52, h.minLon, 0);
        assertEquals(39.02, h.maxLat, 0);
        assertEquals(KmlReader.WHITE, h.iconColor);

        Placemark fire = named(f, "Fire Perimeter");
        assertEquals("QuickSearch Test/Division Bravo", fire.folderPath);
        assertEquals(Features.Geometry.POLYGON, fire.geometry);
        assertEquals(1, fire.parts.size());
        assertEquals(Placemark.Part.Kind.RING, fire.parts.get(0).kind);
        assertEquals(10, fire.parts.get(0).lonLat.length);
        assertEquals(-105.53, fire.minLon, 0);
        assertEquals(-105.47, fire.maxLon, 0);
        assertEquals(38.99, fire.minLat, 0);
        assertEquals(39.03, fire.maxLat, 0);
        assertEquals("Updated 0800 hrs, 450 acres, 20% contained.",
                fire.attributes.get("description"));
    }

    @Test
    public void readsGeometryKinds() throws IOException {
        ImportedFile f = kml("<Document>"
                + "<Placemark><name>two points</name><MultiGeometry>"
                + "<Point><coordinates>1,2</coordinates></Point>"
                + "<Point><coordinates>3,4,100</coordinates></Point>"
                + "</MultiGeometry></Placemark>"
                + "<Placemark><name>one line</name><MultiGeometry>"
                + "<LineString><coordinates>1,2 3,4</coordinates></LineString>"
                + "</MultiGeometry></Placemark>"
                + "<Placemark><name>track</name><gx:Track>"
                + "<when>2026-01-01T00:00:00Z</when>"
                + "<gx:coord>-105 39 2000</gx:coord>"
                + "<gx:coord>-105.1 39.1 2000</gx:coord></gx:Track></Placemark>"
                + "<Placemark><name>spaced</name><LineString><coordinates>"
                + " 10, 20, 0  11 ,21 </coordinates></LineString></Placemark>"
                + "<Placemark><name>holes</name><Polygon><outerBoundaryIs>"
                + "<LinearRing><coordinates>0,0 4,0 4,4 0,0</coordinates>"
                + "</LinearRing></outerBoundaryIs><innerBoundaryIs><LinearRing>"
                + "<coordinates>1,1 2,1 2,2 1,1</coordinates></LinearRing>"
                + "</innerBoundaryIs></Polygon></Placemark>"
                + "<Placemark><name>bad</name><Point><coordinates>"
                + "200,100</coordinates></Point></Placemark>"
                + "<Placemark><name>none</name></Placemark>"
                + "</Document>");
        Placemark two = named(f, "two points");
        assertEquals(Features.Geometry.COLLECTION, two.geometry);
        assertEquals(2, two.parts.size());
        assertEquals(1, two.minLon, 0);
        assertEquals(4, two.maxLat, 0);
        assertEquals(Features.Geometry.LINE, named(f, "one line").geometry);
        Placemark track = named(f, "track");
        assertEquals(Features.Geometry.LINE, track.geometry);
        assertEquals(-105.1, track.minLon, 1e-12);
        assertEquals(39.1, track.maxLat, 1e-12);
        Placemark spaced = named(f, "spaced");
        assertEquals(4, spaced.parts.get(0).lonLat.length);
        assertEquals(21, spaced.maxLat, 0);
        Placemark holes = named(f, "holes");
        assertEquals(Features.Geometry.POLYGON, holes.geometry);
        assertEquals(2, holes.parts.size());
        assertNull(named(f, "bad").geometry);
        assertTrue(Double.isNaN(named(f, "bad").minLat));
        assertNull(named(f, "none").geometry);
    }

    @Test
    public void readsExtendedDataAndFolders() throws IOException {
        ImportedFile f = kml("<Document><name>Doc</name>"
                + "<Folder><name>A</name><Folder><name> </name>"
                + "<Folder><name>B</name>"
                + "<Placemark><name>p</name><ExtendedData>"
                + "<Data name=\"Unit\"><displayName>U</displayName>"
                + "<value>Engine 7</value></Data>"
                + "<SchemaData schemaUrl=\"#s\"><SimpleData name=\"ROAD\">"
                + "Main St</SimpleData></SchemaData></ExtendedData>"
                + "<Point><coordinates>5,6</coordinates></Point></Placemark>"
                + "</Folder></Folder></Folder></Document>");
        Placemark p = named(f, "p");
        assertEquals("Doc/A/B", p.folderPath);
        assertEquals("Engine 7", p.attributes.get("Unit"));
        assertEquals("Main St", p.attributes.get("ROAD"));
        assertEquals(2, p.attributes.size());
    }

    @Test
    public void readsStyleColours() throws IOException {
        ImportedFile f = kml("<Document>"
                + "<Style id=\"red\"><IconStyle><color>ff0000ff</color><Icon>"
                + "<href>files/red.png</href></Icon></IconStyle>"
                + "<LineStyle><color>7f00ff00</color></LineStyle>"
                + "<PolyStyle><color>40ff0000</color></PolyStyle></Style>"
                + "<Style id=\"hollow\"><PolyStyle><fill>0</fill></PolyStyle>"
                + "</Style>"
                + "<StyleMap id=\"m\"><Pair><key>highlight</key>"
                + "<styleUrl>#hollow</styleUrl></Pair><Pair><key>normal</key>"
                + "<styleUrl>#red</styleUrl></Pair></StyleMap>"
                + "<Placemark><name>shared</name><styleUrl>#red</styleUrl>"
                + "<Point><coordinates>1,1</coordinates></Point></Placemark>"
                + "<Placemark><name>mapped</name><styleUrl>#m</styleUrl>"
                + "<Point><coordinates>1,1</coordinates></Point></Placemark>"
                + "<Placemark><name>hollow</name><styleUrl>#hollow</styleUrl>"
                + "<Point><coordinates>1,1</coordinates></Point></Placemark>"
                + "<Placemark><name>inline</name><Style><IconStyle>"
                + "<color>#ff00ffff</color></IconStyle></Style>"
                + "<styleUrl>#red</styleUrl>"
                + "<Point><coordinates>1,1</coordinates></Point></Placemark>"
                + "<Placemark><name>remote</name>"
                + "<styleUrl>http://example.com/s.kml#red</styleUrl>"
                + "<Point><coordinates>1,1</coordinates></Point></Placemark>"
                + "</Document>");
        Placemark shared = named(f, "shared");
        assertEquals(0xFFFF0000, shared.iconColor);
        assertEquals("files/red.png", shared.iconHref);
        assertEquals(0x7F00FF00, shared.lineColor);
        assertEquals(0x400000FF, shared.fillColor);
        assertEquals(0xFFFF0000, named(f, "mapped").iconColor);
        assertEquals(0, named(f, "hollow").fillColor);
        assertEquals(0xFFFFFF00, named(f, "inline").iconColor);
        assertNull(named(f, "inline").iconHref);
        assertEquals(KmlReader.WHITE, named(f, "remote").iconColor);
        assertEquals(KmlReader.WHITE, KmlReader.color("nonsense", KmlReader.WHITE));
    }

    @Test
    public void refusesDtds() {
        String evil = "<?xml version=\"1.0\"?><!DOCTYPE kml ["
                + "<!ENTITY x SYSTEM \"file:///etc/hostname\">]>"
                + "<kml><Placemark><name>&x;</name><Point><coordinates>1,1"
                + "</coordinates></Point></Placemark></kml>";
        try {
            KmlReader.read("evil.kml", new ByteArrayInputStream(
                    evil.getBytes(StandardCharsets.UTF_8)));
            fail("a DTD was accepted");
        } catch (IOException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("DOCTYPE"));
        }
    }

    @Test
    public void refusesNonXml() {
        try {
            KmlReader.read("x.kml", new ByteArrayInputStream(
                    "PK not xml".getBytes(StandardCharsets.UTF_8)));
            fail();
        } catch (IOException e) {
            assertTrue(e.getMessage().startsWith("not a KML file"));
        }
    }

    private File kmz(String name, String... entries) throws IOException {
        File f = tmp.newFile(name);
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            for (String e : entries) {
                z.putNextEntry(new ZipEntry(e));
                String body = e.endsWith(".kml")
                        ? "<kml><Placemark><name>" + e + "</name><Point>"
                                + "<coordinates>1,1</coordinates></Point>"
                                + "</Placemark></kml>"
                        : "x";
                z.write(body.getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        return f;
    }

    @Test
    public void readsTheMainKmlOfAKmz() throws IOException {
        ImportedFile a = KmlReader.read(kmz("a.kmz", "files/icon.png",
                "files/other.kml", "doc.kml"));
        assertEquals("a.kmz", a.title);
        assertEquals("doc.kml", a.placemarks().get(0).name);
        ImportedFile b = KmlReader.read(kmz("b.kmz", "files/inner.kml",
                "top.kml"));
        assertEquals("top.kml", b.placemarks().get(0).name);
        ImportedFile c = KmlReader.read(kmz("c.KMZ", "files/inner.kml"));
        assertEquals("files/inner.kml", c.placemarks().get(0).name);
        try {
            KmlReader.read(kmz("d.kmz", "files/icon.png"));
            fail();
        } catch (IOException e) {
            assertEquals("no KML file inside d.kmz", e.getMessage());
        }
    }

    @Test
    public void readsTheRecoveredTestKmz() throws IOException {
        // the same placemarks as the sample, from a KMZ
        File f = tmp.newFile("QuickSearch-Test.kmz");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f));
                java.io.InputStream in = Samples.class
                        .getResourceAsStream("sample.kml")) {
            z.putNextEntry(new ZipEntry("doc.kml"));
            in.transferTo(z);
            z.closeEntry();
        }
        assertEquals(5, KmlReader.read(f).placemarks().size());
    }
}
