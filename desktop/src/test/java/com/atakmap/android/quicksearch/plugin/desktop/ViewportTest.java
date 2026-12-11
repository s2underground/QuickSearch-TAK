package com.atakmap.android.quicksearch.plugin.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ViewportTest {

    private static Viewport sized() {
        Viewport v = new Viewport();
        v.setSize(800, 600);
        return v;
    }

    @Test
    public void fitShowsTheWholeBox() {
        Viewport v = sized();
        assertTrue(v.fit(38.99, -105.53, 39.03, -105.47));
        for (double[] c : new double[][] {
                { 38.99, -105.53 }, { 39.03, -105.47 }, { 38.99, -105.47 },
                { 39.03, -105.53 }
        }) {
            double[] s = v.toScreen(c[0], c[1]);
            assertTrue(s[0] >= 0 && s[0] <= 800 && s[1] >= 0 && s[1] <= 600);
        }
        // it fills most of the view along its tight side
        double[] sw = v.toScreen(38.99, -105.53), ne = v.toScreen(39.03, -105.47);
        assertEquals(1, Math.max((ne[0] - sw[0]) / (800 * Viewport.FIT_MARGIN),
                (sw[1] - ne[1]) / (600 * Viewport.FIT_MARGIN)), 1e-9);
        assertEquals(-105.5, v.center()[1], 1e-9);
    }

    @Test
    public void fitNeedsASizeAndABox() {
        Viewport v = new Viewport();
        assertFalse(v.fit(0, 0, 1, 1));
        v = sized();
        assertFalse(v.fit(2, 0, 1, 1));
        assertFalse(v.fit(-91, 0, 1, 1));
        assertFalse(v.fit(0, 0, 1, 181));
        assertTrue(v.fit(0, 179, 1, -179)); // across the antimeridian
        assertEquals(180, Math.abs(v.center()[1]), 1e-9);
    }

    @Test
    public void screenAndLatLonRoundTrip() {
        Viewport v = sized();
        v.center(39, -105.5);
        v.setMetersPerPixel(12.5);
        assertEquals(12.5, v.metersPerPixel(), 1e-9);
        double[] s = v.toScreen(39.004, -105.51);
        double[] ll = v.toLatLon(s[0], s[1]);
        assertEquals(39.004, ll[0], 1e-9);
        assertEquals(-105.51, ll[1], 1e-9);
        double[] c = v.toScreen(39, -105.5);
        assertEquals(400, c[0], 1e-6);
        assertEquals(300, c[1], 1e-6);
    }

    @Test
    public void zoomKeepsThePointerPointAndPanMovesWithIt() {
        Viewport v = sized();
        v.center(39, -105.5);
        v.setMetersPerPixel(20);
        double[] under = v.toLatLon(100, 500);
        v.zoom(2, 100, 500);
        assertEquals(10, v.metersPerPixel(), 0.01);
        double[] after = v.toLatLon(100, 500);
        assertEquals(under[0], after[0], 1e-9);
        assertEquals(under[1], after[1], 1e-9);

        double[] p = v.toScreen(39.01, -105.49);
        v.pan(30, -40);
        double[] q = v.toScreen(39.01, -105.49);
        assertEquals(p[0] + 30, q[0], 1e-6);
        assertEquals(p[1] - 40, q[1], 1e-6);
    }
}
