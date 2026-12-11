package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.CoordinateParser.Result;
import com.atakmap.coremap.maps.coords.Ellipsoid;
import com.atakmap.coremap.maps.coords.MGRSPoint;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.TreeSet;

/**
 * Refactor step 2: the core's own grid decoder ({@link CoreGrids}, for
 * hosts without one) against ATAK's ({@link AtakGrids}, what the plugin
 * uses), through {@link CoordinateParser}. Results go to
 * {@code core-grids.txt}, so any change shows up in review.
 *
 * <ul>
 * <li>Over every reference in the MGRS/UTM sweep, the coordinate inputs
 * and some hand-picked edge cases: where both read a reference they give
 * the same format and land within {@link #TOL_M} of each other, except in
 * zone 31V, which ATAK's MGRS decoder misreads (see below).</li>
 * <li>Over a 1° grid of the whole UTM area, ATAK's encoder writes each
 * point to the metre and the core must read it back to within the 1 m
 * square. ATAK's own decoder is put through the same round trip and the
 * points it gets wrong are listed: all of zone 31V (56 to 64°N, 0 to 3°E),
 * where it lands about 700 km away. QuickSearch 1.0 on a device has that
 * fault; it is kept in the refactor (no behaviour change) and noted in
 * docs/CORE-REFACTOR.md for a bug-fix release.</li>
 * </ul>
 */
public class CoreGridsTest {

    /**
     * Largest allowed distance between the two decoders' answers. ATAK's
     * transverse Mercator series drifts by up to a few tens of centimetres
     * far from a zone's central meridian (the wide Svalbard zones); the
     * core's (Krüger, sixth order) stays under a millimetre.
     */
    static final double TOL_M = 0.5;

    /** Hand-picked: zone edges, Norway and Svalbard, UTM limits. */
    static final String[] EXTRA = { "32VKM0000000000", "32VLM9999999999",
            "31VEE0000000000", "31XDH0000000000", "33XVG0000000000",
            "35XMJ0000000000", "37XDE0000000000", "32XNG0000000000",
            "34XEJ0000000000", "36XWG0000000000", "01CDS", "01XDE",
            "60XWG", "60CWS", "01N 166021 0", "60N 833978 0",
            "17S 500000 0", "17N 500000 0", "17N 500000 9999999",
            "17S 500000 10000000", "17S 500000 99999999",
            "17S 100000 3895000", "17S 999999 3895000",
            "17S 512345.5 3895000.25", "31N 500000 9300000",
            "31M 500000 1200000", "33X 500000 9330000" };

    /** Every reference once, in a fixed order. */
    static List<String> references() {
        LinkedHashSet<String> refs = new LinkedHashSet<>();
        for (double[] p : GoldenSnapshotTest.sweepPoints()) {
            String[] mgrs = GoldenSnapshotTest.sweepMgrs(p);
            if (mgrs != null)
                refs.addAll(Arrays.asList(mgrs));
            String utm = GoldenSnapshotTest.sweepUtm(p);
            if (utm != null)
                refs.add(utm);
        }
        refs.addAll(Arrays.asList(GoldenSnapshotTest.COORDINATE_INPUTS));
        refs.addAll(Arrays.asList(EXTRA));
        return new ArrayList<>(refs);
    }

    @Test
    public void coreDecoderAgainstAtak() {
        Golden.check("core-grids.txt", comparison() + roundTrip());
    }

    private static String comparison() {
        List<String> refs = references();
        StringBuilder only = new StringBuilder();
        StringBuilder apart = new StringBuilder();
        int both = 0, onlyAtak = 0, onlyCore = 0;
        double worst = 0;
        String worstRef = null;
        for (String ref : refs) {
            Result a = CoordinateParser.parse(ref, AtakGrids.INSTANCE);
            Result c = CoordinateParser.parse(ref, CoreGrids.INSTANCE);
            if (a == null && c == null)
                continue;
            if (a != null && c != null) {
                assertEquals("format of " + ref, a.format, c.format);
                both++;
                double d = GeoMath.distanceMeters(a.latitude, a.longitude,
                        c.latitude, c.longitude);
                if (d > TOL_M) {
                    assertTrue("decoders " + Math.round(d) + " m apart at "
                            + ref, ref.startsWith("31V")
                                    && a.format == CoordinateParser.Format.MGRS);
                    apart.append(ref).append(" -> atak ").append(show(a))
                            .append(", core ").append(show(c)).append('\n');
                } else if (d > worst) {
                    worst = d;
                    worstRef = ref;
                }
                continue;
            }
            if (a != null)
                onlyAtak++;
            else
                onlyCore++;
            only.append(ref).append(" -> atak ").append(show(a))
                    .append(", core ").append(show(c)).append('\n');
        }
        assertTrue("too few references read", both > 7000);
        assertTrue("decoders differ by " + worst + " m at " + worstRef,
                worst <= TOL_M);
        return "# CoreGrids (the core's decoder) against AtakGrids (ATAK's),"
                + " through CoordinateParser,\n# over the sweep, the"
                + " coordinate inputs and hand-picked edge cases. Where both"
                + " read a\n# reference they agree within "
                + Golden.num(TOL_M, 1) + " m, except in zone 31V.\n"
                + "references: " + refs.size() + "\n"
                + "read by both: " + both + "\n"
                + "read by ATAK only: " + onlyAtak + "\n"
                + "read by the core only: " + onlyCore + "\n"
                + "\n# Read by only one of them:\n" + only
                + "\n# Read by both, more than " + Golden.num(TOL_M, 1)
                + " m apart (ATAK misreads zone 31V):\n" + apart;
    }

    /**
     * ATAK's encoder writes a 1° grid to the metre; each decoder reads it
     * back. The core must land in the 1 m square every time.
     */
    private static String roundTrip() {
        int points = 0;
        List<String> atakWrong = new ArrayList<>();
        TreeSet<String> atakZones = new TreeSet<>();
        double atakMin = Double.MAX_VALUE, atakMax = 0;
        for (double lat = -79.5; lat < 84; lat += 1) {
            for (double lon = -179.5; lon < 180; lon += 1) {
                MGRSPoint m = MGRSPoint.fromLatLng(Ellipsoid.WGS_84, lat,
                        lon, null);
                String ref = m.getZoneDescriptor() + m.getGridDescriptor()
                        + five(m.getEastingDescriptor())
                        + five(m.getNorthingDescriptor());
                points++;
                Result c = CoordinateParser.parse(ref, CoreGrids.INSTANCE);
                assertTrue("core can't read " + ref, c != null);
                double dc = GeoMath.distanceMeters(lat, lon, c.latitude,
                        c.longitude);
                assertTrue("core reads " + ref + " " + dc + " m from "
                        + lat + "," + lon, dc < 1.5);
                Result a = CoordinateParser.parse(ref, AtakGrids.INSTANCE);
                double da = a == null ? Double.NaN
                        : GeoMath.distanceMeters(lat, lon, a.latitude,
                                a.longitude);
                if (a == null || da >= 1.5) {
                    atakWrong.add(ref);
                    atakZones.add(m.getZoneDescriptor());
                    atakMin = Math.min(atakMin, da);
                    atakMax = Math.max(atakMax, da);
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("\n# Round trip over a 1 degree grid (80S to 84N): ATAK's"
                + " encoder to the metre, read back.\n")
                .append("points: ").append(points).append('\n')
                .append("core lands in the 1 m square: ").append(points)
                .append('\n')
                .append("ATAK's decoder misses: ").append(atakWrong.size());
        if (!atakWrong.isEmpty())
            sb.append(", zones ").append(atakZones).append(", ")
                    .append(Math.round(atakMin / 1000)).append(" to ")
                    .append(Math.round(atakMax / 1000)).append(" km off");
        sb.append('\n');
        for (String ref : atakWrong)
            sb.append("  ").append(ref).append('\n');
        return sb.toString();
    }

    private static String five(String s) {
        String padded = s;
        while (padded.length() < 5)
            padded = "0" + padded;
        return padded;
    }

    private static String show(Result r) {
        return r == null ? "-"
                : r.format + " " + Golden.ll(r.latitude, r.longitude);
    }
}
