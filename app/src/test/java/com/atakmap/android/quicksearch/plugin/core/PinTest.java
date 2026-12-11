package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;

import org.junit.Test;

import java.util.Locale;

/**
 * Refactor step 3: the Drop pin marker, now described by the core, is
 * exactly what 1.0 placed (other devices see it).
 */
public class PinTest {

    @Test
    public void sameMarkerAs10() {
        String[] texts = { "17SNV1234567890", "35.2271, -80.8431",
                "35°13'37.6\"N 80°50'35.2\"W", "0,0", "89.9999, 179.9999",
                "https://maps.google.com/?q=-33.8688,151.2093&x=%s%d%1$s",
                "N35 13.627 W080 50.587" };
        for (String text : texts) {
            CoordinateParser.Result c = CoordinateParser.parse(text,
                    AtakGrids.INSTANCE);
            Pin p = Pin.at(c, text);
            assertEquals(c.latitude, p.lat, 0);
            assertEquals(c.longitude, p.lon, 0);
            assertEquals(AtakLayerSpec.PIN_TYPE, p.type);
            assertEquals(AtakLayerSpec.PIN_COLOR, p.color);
            assertEquals(AtakLayerSpec.PIN_SHOWS_DETAILS, p.showDetails);
            // 1.0 formatted the pasted text into strings.xml's
            // pin_remarks; a % in the text is not a format there either.
            assertEquals(String.format(Locale.US, AtakLayerSpec.PIN_REMARKS,
                    text), p.remarks);
        }
    }

    @Test
    public void formatConstants() {
        assertEquals("b-m-p-s-m", Pin.TYPE);
        assertEquals(0xFFFFFF00, Pin.COLOR); // android.graphics.Color.YELLOW
        assertEquals("Dropped by QuickSearch from: ", Pin.REMARKS_PREFIX);
        assertFalse(Pin.at(CoordinateParser.parse("1,2", AtakGrids.INSTANCE),
                "1,2").showDetails);
    }
}
