package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.host.ImportedFile;
import com.atakmap.android.quicksearch.plugin.host.KmlReader;

import java.io.IOException;
import java.io.InputStream;

/**
 * Sample data for trying the harness: markers and contacts around a
 * made-up wildfire in Colorado, and the QuickSearch test KML (folders,
 * HTML descriptions, ExtendedData, a polygon) from the plugin's own
 * testing.
 */
public final class Samples {

    static final int FRIENDLY = 0xFF4FC3F7, RED = 0xFFFF5252,
            GREEN = 0xFF69F0AE, WHITE = 0xFFFFFFFF, ORANGE = 0xFFFF9100;

    /** The sample KML's file name. */
    public static final String KML_TITLE = "QuickSearch-Test.kml";

    private Samples() {
    }

    public static void addMarkers(Markers m) {
        m.add("Friendly", Marker.contact("Engine 22",
                "Type 3 engine, 4 crew", "a-f-G-U-C", 39.0105, -105.5082,
                FRIENDLY));
        m.add("Friendly", Marker.contact("Helitack 7", "Bell 205, bucket",
                "a-f-A-M-H", 39.0251, -105.5213, FRIENDLY));
        m.add("Friendly", Marker.contact("DIVS Alpha",
                "Division Alpha supervisor", "a-f-G-U-C", 39.0183,
                -105.5148, FRIENDLY));
        m.add("Friendly", Marker.contact("Dozer 3",
                "Line construction, north flank", "a-f-G-E-V", 38.9982,
                -105.4821, FRIENDLY));
        m.add("Markers", Marker.of("ICP",
                "Incident command post, Pine Valley school", "b-m-p-s-m",
                39.0402, -105.4551, WHITE));
        m.add("Markers", Marker.of("Water Source 3",
                "Pond, 30,000 gal, drafting OK", "b-m-p-w", 39.0061,
                -105.4973, GREEN));
        m.add("Markers", Marker.of("Safety Zone SZ-2",
                "Meadow, 5 acres, all resources", "b-m-p-s-m", 39.0284,
                -105.4622, GREEN));
        m.add("Markers", Marker.of("Lookout L-1", "Ridge top, radio relay",
                "b-m-p-s-m", 39.0352, -105.5324, ORANGE));
        m.add("Markers/Hazards", Marker.of("Power line crossing",
                "Lines down, keep 100 ft away", "b-m-p-s-m", 39.0147,
                -105.4769, RED));
        // not searchable: hidden, and a helper part ATAK keeps unlisted
        m.add("Markers", Marker.of("Old staging", "Moved to Staging Area",
                "b-m-p-s-m", 39.0011, -105.4702, WHITE).hidden());
        m.add("Markers", Marker.of("Route helper", null, "b-m-p-c",
                39.0122, -105.4911, WHITE).unlisted());
    }

    /** The sample KML file, read. */
    public static ImportedFile kml() throws IOException {
        try (InputStream in = Samples.class
                .getResourceAsStream("sample.kml")) {
            if (in == null)
                throw new IOException("sample.kml missing");
            return KmlReader.read(KML_TITLE, in);
        }
    }
}
