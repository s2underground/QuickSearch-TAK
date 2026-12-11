package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import org.junit.Test;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Entry;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Feature;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.FeatureSet;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Geom;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Group;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Hit;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Item;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.MapState;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Source;
import com.atakmap.android.quicksearch.plugin.core.CoordinateParser.Result;
import com.atakmap.android.quicksearch.plugin.core.SearchScorer.Field;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.coremap.maps.coords.Ellipsoid;
import com.atakmap.coremap.maps.coords.MGRSPoint;
import com.atakmap.coremap.maps.coords.UTMPoint;

/**
 * Refactor step 1: locks what QuickSearch 1.0 does today. The core's
 * outputs (coordinates, scores, feature text, distances) and, through
 * {@link AtakLayerSpec}, the decisions still made in Android code (item
 * and feature fields, ranking, status line, Go to row, jump, pin) are
 * written to golden files. Any change to them must be intended and
 * reviewed.
 *
 * The MGRS/UTM sweep records what ATAK's own decoders return today, so a
 * core decoder (step 2) can be shown to land in the same place.
 *
 * Regenerate on purpose: ./gradlew testCivDebugUnitTest
 * -Pquicksearch.golden.update=true
 */
public class GoldenSnapshotTest {

    @Test
    public void coordinates() {
        Golden.check("coordinates.txt", coordinatesSnapshot());
    }

    @Test
    public void mgrsUtmSweep() {
        Golden.check("mgrs-utm-sweep.txt", sweepSnapshot());
    }

    @Test
    public void scores() {
        Golden.check("scores.txt", scoresSnapshot());
    }

    @Test
    public void featureText() {
        Golden.check("feature-text.txt", featureTextSnapshot());
    }

    @Test
    public void geoMath() {
        Golden.check("geomath.txt", geoMathSnapshot());
    }

    @Test
    public void atakLayer() {
        Golden.check("atak-layer.txt", atakLayerSnapshot());
    }

    @Test
    public void searchSession() {
        Golden.check("search-session.txt", sessionSnapshot());
    }

    /** Same output whatever the machine's locale and time zone. */
    @Test
    public void deterministicAcrossLocales() {
        String[] base = all();
        Locale loc = Locale.getDefault();
        TimeZone tz = TimeZone.getDefault();
        try {
            String[][] settings = { { "tr-TR", "Asia/Kathmandu" },
                    { "ar-EG", "America/St_Johns" } };
            for (String[] s : settings) {
                Locale.setDefault(Locale.forLanguageTag(s[0]));
                TimeZone.setDefault(TimeZone.getTimeZone(s[1]));
                String[] other = all();
                for (int i = 0; i < base.length; i++)
                    assertEquals("snapshot " + i + " under " + s[0], base[i],
                            other[i]);
            }
        } finally {
            Locale.setDefault(loc);
            TimeZone.setDefault(tz);
        }
    }

    private static String[] all() {
        return new String[] { coordinatesSnapshot(), sweepSnapshot(),
                scoresSnapshot(), featureTextSnapshot(), geoMathSnapshot(),
                atakLayerSnapshot(), sessionSnapshot() };
    }

    // ------------------------------------------------------------------
    // Coordinates

    static final String[] COORDINATE_INPUTS = {
            "# MGRS",
            "17SNV1234567890", "17S NV 12345 67890", "17snv1234567890",
            "17S NV 1234567890", "17 S NV 12345 67890", "4QFJ12345678",
            "4QFJ1234567", "17SNV", "17SNV15", "17SNV1357", "17SNV135791",
            "17SNV12345678", "17S NV 1234 67890", "17S NV 123 456",
            "61SNV12345", "0SNV1234", "00SNV1234", "17INV1234",
            "17SIV1234", "17SNW1234", "17SNO1234", "17ZNV1234",
            "17SNV12345678901", "18TWL8345106411", "31UDQ4825111932",
            "32VLK1234567890", "33XVG1234567890", "35XMH1234567890",
            "56HLH3436551710", "23KPQ8432066511", "54SUE7742543516",
            "1CCK1234567890", "60XWJ1234567890", "38SMB4400090000",
            "‎17S NV 12345 67890‏", "17S\tNV\t12345\t67890",
            "  17SNV1234567890  ", "17-S-NV-12345-67890", "MGRS 17SNV1234567890",
            "# UTM",
            "17S 512345 3895000", "17S 512345.5 3895000.25",
            "17 S 512345 3895000", "17S 512345mE 3895000mN",
            "17S 512345E 3895000N", "17S 512345 E 3895000 N",
            "17s 512345 3895000", "33N 500000 0", "56H 334365 6251710",
            "1C 500000 1000000", "61S 512345 3895000", "0S 512345 3895000",
            "17S 51234 3895000", "17S 5123456 3895000",
            "17S 512345 389500012", "17S 512345", "17I 512345 3895000",
            "# decimal degrees",
            "35.2271, -80.8431", "35.2271,-80.8431", "35.2271 -80.8431",
            "35.2271N 80.8431W", "N35.2271 W80.8431", "35.2271N80.8431W",
            "N 35.2271 W 80.8431", "35.2271° N, 80.8431° W",
            "-33.8688, 151.2093", "151.2093, -33.8688", "91, 45",
            "95, 100", "180, 90", "0,0", "0, 0", "90, 180", "-90, -180",
            "90.0001, 0", "-90.5, 10", "45, 180.5", "+35.2271, +80.8431",
            "lat: 35.2271 lon: -80.8431",
            "Latitude=35.2271, Longitude=-80.8431",
            "LAT 35.2271 LNG -80.8431", "lat 35.2271 long -80.8431",
            "(35.2271, -80.8431)", "[35.2271; -80.8431]",
            "35.2271|-80.8431", "35.2271 / -80.8431",
            "35,2271 80,8431", "N35.2271 S80.8431", "E80.8431 N35.2271",
            "W80.8431 S35.2271", "35.2271N -80.8431W", "-35.2271N 80.8431W",
            "35.2271 N 80.8431", "N35.2271", "35.2271", "35 -80",
            "35.2271, -80.8431, 12", "35.2271S, 80.8431E",
            "35.2271 n 80.8431 w",
            "# degrees and minutes",
            "N35 13.627 W080 50.587", "35°13.627'N 80°50.587'W",
            "35 13.627, -80 50.587", "35 13.627 -80 50.587",
            "35 60.0 N 80 1 W", "35 59.999 N 80 0 W", "35.5 13 N 80 1 W",
            "35 -13 N 80 1 W", "35 +13 N 80 1 W", "N 35 13 W 80 50",
            "35 13 N 80 50 35.2 W",
            "# degrees, minutes and seconds",
            "35°13'37.6\"N 80°50'35.2\"W", "35 13 37.6 N 80 50 35.2 W",
            "N 35 13 37.6 W 80 50 35.2", "35°13′37.6″N 80°50′35.2″W",
            "35º13’37.6”N 80º50’35.2”W", "35˚13‘37.6“N 80˚50`35.2´W",
            "35 13 37.6 80 50 35.2", "-35 13 37.6 -80 50 35.2",
            "35 13 60 N 80 50 35 W", "35 13.5 37 N 80 50 35 W",
            "35 13 37.6 N 80 50 35.2 W 12", "33°51'07.7\"S 151°12'33.5\"E",
            "# map links",
            "https://www.google.com/maps/@35.2271,-80.8431,15z",
            "https://www.google.com/maps/place/Foo/@35.2271,-80.8431,17z/data=!3m1",
            "https://maps.google.com/?q=35.2271,-80.8431",
            "https://maps.google.com/?q=35.2271%2C-80.8431",
            "https://maps.google.com/?q=35.2271%2c-80.8431",
            "http://maps.google.com/maps?ll=-33.8688,151.2093&z=12",
            "https://maps.apple.com/?ll=35.2271,-80.8431&q=Pin",
            "https://www.openstreetmap.org/#map=15/35.2271/-80.8431",
            "https://www.openstreetmap.org/?mlat=35.2271&mlon=-80.8431",
            "https://www.openstreetmap.org/search?query=35.2271,-80.8431",
            "geo:35.2271,-80.8431?z=15", "GEO:35.2271,-80.8431",
            "geo:0,0?q=35.2271,-80.8431(Label)",
            "https://example.com/page?id=12,34",
            "https://example.com/page?id=95,34", "https://maps.google.com/",
            "maps.google.com/?q=35.2271,-80.8431",
            "see google.com/maps/@35.2271,-80.8431,15z",
            "https://www.google.com/maps/@91.5,-80.8431,15z",
            "# not coordinates",
            "", "   ", "test point", "fire 2", "hydrant", "1", "12",
            "123 456", "1 2 3", "1 2 3 4 5", "N", "N S", "abc,def",
            "17S", "Alpha 1", "Division Bravo", "16 S", "35.2271.5, 80",
            "1e5, 2", "∞, 0", "NaN, 0", "٣٥, ٨٠" };

    static String coordinatesSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("# CoordinateParser.parse: input -> format lat,lon"
                + " (7 decimals) or -\n");
        for (String in : COORDINATE_INPUTS) {
            if (in.startsWith("# ")) {
                sb.append('\n').append(in).append('\n');
                continue;
            }
            sb.append(show(in)).append(" -> ").append(result(
                    parse(in))).append('\n');
        }
        StringBuilder longIn = new StringBuilder("35.2271, -80.8431");
        while (longIn.length() <= 512)
            longIn.append(' ');
        sb.append("\n# length limit\n");
        sb.append("513 chars (coordinate + spaces) -> ").append(result(
                parse(longIn.toString()))).append('\n');
        sb.append("null -> ").append(result(parse(null)))
                .append('\n');
        return sb.toString();
    }

    static String result(Result r) {
        if (r == null)
            return "-";
        return r.format + " " + Golden.ll(r.latitude, r.longitude);
    }

    /** Input text with invisible characters made visible. */
    static String show(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\t')
                sb.append("\\t");
            else if (c == '"')
                sb.append("\\\"");
            else if (c < 0x20 || c == 0x200E || c == 0x200F)
                sb.append(String.format(Locale.US, "\\u%04X", (int) c));
            else
                sb.append(c);
        }
        return sb.append('"').toString();
    }

    // ------------------------------------------------------------------
    // MGRS / UTM sweep through ATAK's decoders

    static final String BANDS = "CDEFGHJKLMNPQRSTUVWX";

    /** A core pin, written as AtakLayerSpec.pin writes 1.0's. */
    static String pinLine(Pin p) {
        return "jump, then place type=" + p.type + " color="
                + String.format(Locale.US, "%08X", p.color) + " at "
                + Golden.ll(p.lat, p.lon) + " remarks=\"" + p.remarks
                + "\" showDetails=" + p.showDetails + ", then search again";
    }

    /** What the plugin does: the parser with ATAK's grid decoder. */
    static Result parse(String in) {
        return CoordinateParser.parse(in, AtakGrids.INSTANCE);
    }

    static String sweepSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("# CoordinateParser over MGRS and UTM references made by"
                + " ATAK's encoder.\n# One point per zone and band (spread"
                + " by a fixed low-discrepancy sequence) plus edge cases.\n"
                + "# MGRS at 0 to 5 digit pairs, UTM to the metre. lat,lon"
                + " to 9 decimals.\n");
        for (double[] p : sweepPoints()) {
            sb.append("\n@ ").append(Golden.num(p[0], 9)).append(',')
                    .append(Golden.num(p[1], 9)).append('\n');
            String[] mgrs = sweepMgrs(p);
            if (mgrs == null) {
                sb.append("  MGRS encode failed\n");
            } else {
                for (String ref : mgrs)
                    sb.append("  ").append(ref).append(" -> ")
                            .append(sweepResult(ref)).append('\n');
            }
            String utm = sweepUtm(p);
            if (utm == null)
                sb.append("  UTM encode failed\n");
            else
                sb.append("  ").append(utm).append(" -> ")
                        .append(sweepResult(utm)).append('\n');
        }
        return sb.toString();
    }

    /**
     * The sweep's points: one per UTM zone and band (spread by a fixed
     * low-discrepancy sequence), then edge cases.
     */
    static List<double[]> sweepPoints() {
        int k = 0;
        List<double[]> pts = new ArrayList<>();
        for (int z = 1; z <= 60; z++) {
            for (int b = 0; b < BANDS.length(); b++) {
                double south = -80 + 8 * b;
                double height = b == BANDS.length() - 1 ? 12 : 8;
                k++;
                double lat = south + 0.05 + spread(k, 0.6180339887498949)
                        * (height - 0.1);
                double lon = -180 + 6 * (z - 1) + 0.05
                        + spread(k, 0.4142135623730951) * 5.9;
                pts.add(new double[] { lat, lon });
            }
        }
        double[][] edges = { { 0, 0 }, { 0.000001, -0.000001 },
                { -0.000001, 179.999999 }, { 0, -180 }, { 83.999, 10 },
                { -79.999, -10 }, { 56.5, 3.5 }, { 63.9, 2.9 },
                { 60, 6.0001 }, { 78, 8.9 }, { 78, 9.1 }, { 78, 20.9 },
                { 78, 21.1 }, { 78, 32.9 }, { 78, 33.1 }, { 78, 41.9 },
                { 38.0406, -84.5037 }, { -33.8688, 151.2093 },
                { 35.2271, -80.8431 }, { 64.1466, -21.9426 },
                { -54.8019, -68.3030 }, { 1.3521, 103.8198 } };
        pts.addAll(Arrays.asList(edges));
        return pts;
    }

    /**
     * A point as MGRS by ATAK's encoder at 0 to 5 digit pairs, or null if
     * ATAK can't encode it.
     */
    static String[] sweepMgrs(double[] p) {
        String[] parts;
        try {
            MGRSPoint m = MGRSPoint.fromLatLng(Ellipsoid.WGS_84, p[0], p[1],
                    null);
            parts = new String[] { m.getZoneDescriptor(),
                    m.getGridDescriptor(), m.getEastingDescriptor(),
                    m.getNorthingDescriptor() };
        } catch (RuntimeException e) {
            return null;
        }
        String[] refs = new String[6];
        for (int d = 0; d <= 5; d++)
            refs[d] = parts[0] + parts[1] + digits(parts[2], d)
                    + digits(parts[3], d);
        return refs;
    }

    /** A point as UTM by ATAK's encoder, to the metre, or null. */
    static String sweepUtm(double[] p) {
        try {
            UTMPoint u = UTMPoint.fromLatLng(Ellipsoid.WGS_84, p[0], p[1],
                    null);
            return String.format(Locale.US, "%s %d %d",
                    u.getZoneDescriptor(), Math.round(u.getEasting()),
                    Math.round(u.getNorthing()));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Fractional part of k * step: an even spread in [0, 1). */
    private static double spread(int k, double step) {
        double v = k * step;
        return v - Math.floor(v);
    }

    private static String digits(String s, int n) {
        String padded = s;
        while (padded.length() < 5)
            padded = "0" + padded;
        return padded.substring(0, n);
    }

    private static String sweepResult(String in) {
        Result r = parse(in);
        if (r == null)
            return "-";
        return r.format + " " + Golden.num(r.latitude, 9) + ","
                + Golden.num(r.longitude, 9);
    }

    // ------------------------------------------------------------------
    // Scores

    /** name, remarks, type words, group: as MapItemSearcher fills them. */
    static final String[][] DOCS = {
            { "Test Point 1", null, "b-m-p-s-m spot", "User Objects" },
            { "Test Point 2", "near the gate", "b-m-p-s-m spot",
                    "User Objects" },
            { "Fire Line 2", "dozer line, hot spots",
                    "u-d-f drawing shape", "Division Alpha" },
            { "Water 2", null, "a-f-G friendly", "" },
            { "ALPHA-1", "team lead", "a-f-G-U-C friendly",
                    "Cursor on Target" },
            { "Bravo-2", null, "a-f-G friendly", "Cursor on Target" },
            { "alpha1", null, null, null },
            { "Café Rouge", "rendez-vous", "b-m-p-w waypoint",
                    "Restaurants" },
            { "Ünited Hydrant", "", "b-m-p-s-m spot", "" },
            { "Hydrant 14", "flow 1500 gpm, 6\" main",
                    "KML point fire hydrant", "Hydrants › Division Bravo" },
            { "Helispot H-1", "helitack base", "a-f-A friendly", "" },
            { "Staging Area", "staging for engines",
                    "u-d-r drawing shape", "Incident" },
            { "Medevac LZ", "casevac", "b-r-f-h-c casevac medevac", "" },
            { "Hostile OP", "observed 0600", "a-h-G hostile enemy", "" },
            { "Checkpoint 7", null, "b-m-p-c checkpoint", "Route Blue" },
            { "Route Blue", "MSR", "b-m-r route", "" },
            { "", "only remarks fire", null, null },
            { "Ñandú", null, null, null },
            { "İstanbul", null, null, null },
            { "ΑΘΗΝΑ", null, null, null },
            { "東京 Station", null, null, null },
            { "x", null, null, null },
            { "The quick brown fox jumps over the lazy dog near the old"
                    + " mill by the river", null, null, null },
            { "Grid 35", "seen at 35.2271, -80.8431", null, null },
            { "Long Remarks", longText(), null, "Notes" } };

    static final String[] QUERIES = { "test", "Test Point", "test point 1",
            "tset", "tes", "teest", "point 2", "fire 2", "fire", "fier",
            "2", "1", "alpha1", "alpha 1", "alpha-1", "bravo2", "BRAVO 2",
            "cafe", "café", "CAFE ROUGE", "rouge cafe", "hydrant",
            "hydrnt", "hyrdant", "hydrants", "united", "spot", "friendly",
            "hostile", "enemy", "medevac", "division", "division alpha",
            "cursor", "nandu", "istanbul", "αθηνα", "東京", "station", "x",
            "quick fox", "mill", "lazy dogs", "1500", "6", "gpm",
            "0600", "35", "35.2271, -80.8431", "zebra", "", "   ", "!!!",
            "r", "msr", "blue", "lead", "zzzz9", "remarksword" };

    static String longText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; sb.length() < 2200; i++)
            sb.append("word").append(i).append(' ');
        sb.append("remarksword end");
        return sb.toString();
    }

    static String scoresSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("# SearchScorer.normalize\n");
        String[] norm = { "Test Point 1", "  ALPHA-1  ", "Café Rouge",
                "Ünited", "Ñandú", "İstanbul", "ISTANBUL", "ΑΘΗΝΑ",
                "東京 Station", "a_b-c.d/e", "6\" main", "!!!", "",
                "ﬁre", "Ａｌｐｈａ", "x́y", "Straße", "١٢٣ abc" };
        for (String s : norm)
            sb.append(show(s)).append(" -> ").append(
                    show(SearchScorer.normalize(s))).append('\n');

        sb.append("\n# SearchScorer.doc: normalized fields and word lists\n");
        for (String[] d : DOCS) {
            SearchScorer.Doc doc = SearchScorer.doc(d);
            sb.append(show(d[0] == null ? "" : d[0])).append('\n');
            for (Field f : Field.values()) {
                int i = f.ordinal();
                String t = doc.text[i];
                if (t.length() > 80)
                    t = t.substring(0, 80) + "...(" + t.length() + ")";
                sb.append("  ").append(f).append(" text=").append(show(t));
                if (doc.words[i] != null)
                    sb.append(" words=").append(
                            Arrays.toString(doc.words[i]));
                sb.append('\n');
            }
        }

        sb.append("\n# SearchScorer.score: query -> docs that match,"
                + " best first as scored\n");
        for (String q : QUERIES) {
            SearchScorer.Query query = SearchScorer.prepare(q);
            sb.append(show(q)).append(" words=")
                    .append(Arrays.toString(query.words)).append('\n');
            for (String[] d : DOCS) {
                int s = SearchScorer.score(query, d);
                int s2 = SearchScorer.score(query, SearchScorer.doc(d));
                if (s != s2)
                    throw new AssertionError("score paths differ for " + q);
                if (s > 0)
                    sb.append("  ").append(show(d[0] == null ? "" : d[0]))
                            .append(" = ").append(s).append('\n');
            }
        }

        sb.append("\n# SearchScorer.withinOneEdit\n");
        String[][] pairs = { { "test", "test" }, { "test", "tset" },
                { "test", "tests" }, { "test", "tes" }, { "test", "best" },
                { "test", "tsst" }, { "test", "etst" }, { "test", "stet" },
                { "hydrant", "hydrnt" }, { "hydrant", "hyrdant" },
                { "hydrant", "hydranst" }, { "abcd", "abdc" },
                { "abcd", "badc" }, { "abcd", "abcdef" }, { "", "a" },
                { "a", "" }, { "", "" }, { "ab", "ba" }, { "abc", "acb" },
                { "abc", "xbc" }, { "abc", "axc" } };
        for (String[] p : pairs)
            sb.append(show(p[0])).append(' ').append(show(p[1]))
                    .append(" -> ")
                    .append(SearchScorer.withinOneEdit(p[0], p[1]))
                    .append('\n');

        sb.append("\n# SearchScorer.wordScore (name rules) and"
                + " scanWordScore (remarks rules)\n");
        String[][] ws = { { "test", "test point 1" }, { "test point 1",
                "test point 1" }, { "point", "test point 1" },
                { "poi", "test point 1" }, { "oint", "test point 1" },
                { "1", "alpha1" }, { "alpha", "alpha1" },
                { "lpha", "alpha1" }, { "tset", "test point" },
                { "tes", "test point" }, { "pont", "test point" },
                { "poitn", "test point" }, { "x", "" }, { "", "abc" },
                { "a1", "a1b2" }, { "b2", "a1b2" }, { "1b", "a1b2" },
                { "word12", "word1 word12 word123" },
                { "word1", "word12 word1" }, { "ord1", "word1" } };
        for (String[] p : ws)
            sb.append(show(p[0])).append(" in ").append(show(p[1]))
                    .append(" -> name ")
                    .append(SearchScorer.wordScore(p[0], p[1]))
                    .append(", remarks ")
                    .append(p[0].isEmpty() || p[1].isEmpty() ? "n/a"
                            : String.valueOf(SearchScorer.scanWordScore(
                                    p[0], p[1])))
                    .append('\n');
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Feature text

    static String featureTextSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("# FeatureText.stripHtml\n");
        String[] html = { "plain text", "<b>bold</b> text",
                "<table><tr><td>Unit</td><td>Engine 5</td></tr></table>",
                "<![CDATA[<p>Hydrant &amp; valve</p>]]>",
                "<script>var x = 1;</script>after",
                "<STYLE type=\"text/css\">p{}</STYLE>shown",
                "a &lt;b&gt; &quot;c&quot; &apos;d&apos; &#39;e&#39; &nbsp;f",
                "&#65;&#x42;&#X43;&#99999999;&#xZZ;", "&amp;lt;",
                "line\nbreak\t\ttab", "<br/>x<br />y", "a < b and c > d",
                "<img src='x.png'>", "", "   ", "<p>   </p>",
                "&#128293; fire", "Caf&#233;" };
        for (String h : html)
            sb.append(show(h)).append(" -> ")
                    .append(show(FeatureText.stripHtml(h))).append('\n');
        sb.append("null -> ").append(show(FeatureText.stripHtml(null)))
                .append('\n');

        sb.append("\n# FeatureText.displayName\n");
        Object[][] names = { { "Hydrant 4", null }, { "  Padded  ", null },
                { "", map("name", "From Attr") },
                { null, map("Name", "<b>Html Name</b>") },
                { "   ", map("NAME", "Upper") },
                { null, map("nAmE", "Mixed case key") },
                { null, map("name", "  ", "Name", "Second") },
                { null, map("desc", "no name") }, { null, null },
                { "Own", map("name", "Attr") } };
        for (Object[] n : names) {
            @SuppressWarnings("unchecked")
            Map<String, String> a = (Map<String, String>) n[1];
            sb.append(n[0] == null ? "null" : show((String) n[0]))
                    .append(' ').append(a).append(" -> ");
            String d = FeatureText.displayName((String) n[0], a);
            sb.append(d == null ? "null" : show(d)).append('\n');
        }

        sb.append("\n# FeatureText.searchableText\n");
        List<Map<String, String>> attrs = new ArrayList<>();
        attrs.add(map("description",
                "<table><tr><td>Hydrant</td><td>flow 1500</td></tr></table>",
                "Unit", "Engine 5", "Status", "Active"));
        attrs.add(map("name", "Skip me", "Name:en", "skip", "name_alt",
                "skip", "NAME", "skip", "names", "keep (not a name key)"));
        attrs.add(map("timestamp", "2026-01-01", "begin", "x", "end", "x",
                "altitudeMode", "clampToGround", "tessellate", "1",
                "extrude", "0", "visibility", "1", "drawOrder", "2",
                "icon", "x.png", "styleUrl", "#s", "OGR_STYLE", "x", "id",
                "7", "FID", "8", "ogc_fid", "9", "OBJECTID", "10",
                "Shape_Area", "1.5", "SHAPE_LENG", "2", "shape_length",
                "3", "gml_id", "g", "Remarks", "kept"));
        attrs.add(map("a", "", "b", "<p></p>", "c", "  x  ", "d", null));
        attrs.add(new LinkedHashMap<String, String>());
        attrs.add(null);
        Map<String, String> big = new LinkedHashMap<>();
        for (int i = 0; i < 40; i++)
            big.put("k" + i, "value" + i + " " + repeat("abcdefghij", 6));
        attrs.add(big);
        Map<String, String> one = new LinkedHashMap<>();
        one.put("description", repeat("0123456789", 250));
        attrs.add(one);
        for (Map<String, String> a : attrs) {
            String t = FeatureText.searchableText(a);
            String shown = a == null ? "null"
                    : a.size() > 12 ? a.size() + " attributes"
                            : abbreviate(a.toString());
            sb.append(shown).append("\n  -> (").append(t.length())
                    .append(" chars) ").append(show(abbreviate(t)))
                    .append('\n');
        }
        sb.append("MAX_CHARS = ").append(FeatureText.MAX_CHARS).append('\n');
        return sb.toString();
    }

    static Map<String, String> map(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2)
            m.put(kv[i], kv[i + 1]);
        return m;
    }

    static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++)
            sb.append(s);
        return sb.toString();
    }

    static String abbreviate(String s) {
        if (s.length() <= 200)
            return s;
        return s.substring(0, 120) + " ... " + s.substring(s.length() - 60);
    }

    // ------------------------------------------------------------------
    // GeoMath

    static String geoMathSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("# GeoMath.distanceMeters (3 decimals)\n");
        double[][] pairs = { { 0, 0, 0, 0 }, { 0, 0, 0, 1 },
                { 0, 0, 1, 0 }, { 35.2271, -80.8431, 35.2271, -80.8431 },
                { 35.2271, -80.8431, 38.0406, -84.5037 },
                { 38.0406, -84.5037, -33.8688, 151.2093 },
                { 89.9, 0, 89.9, 180 }, { 0, 179.9, 0, -179.9 },
                { 90, 0, -90, 0 }, { 0, 0, 0, 180 },
                { 35.2271, -80.8431, 35.2272, -80.8431 },
                { Double.NaN, 0, 0, 0 } };
        for (double[] p : pairs)
            sb.append(Golden.ll(p[0], p[1])).append(" to ")
                    .append(Golden.ll(p[2], p[3])).append(" = ")
                    .append(Golden.num(GeoMath.distanceMeters(p[0], p[1],
                            p[2], p[3]), 3))
                    .append('\n');

        sb.append("\n# GeoMath.offset (north m, east m)\n");
        double[][] offs = { { 35.2271, -80.8431, 400, 400 },
                { 35.2271, -80.8431, -400, -400 }, { 0, 0, 1000, 0 },
                { 0, 179.999, 0, 1000 }, { 0, -179.999, 0, -1000 },
                { 89.999, 10, 1000, 0 }, { -89.999, 10, -1000, 0 },
                { 90, 10, 0, 400 }, { 60, 0, 0, 1000 },
                { -33.8688, 151.2093, 400, -400 } };
        for (double[] o : offs) {
            double[] r = GeoMath.offset(o[0], o[1], o[2], o[3]);
            sb.append(Golden.ll(o[0], o[1])).append(" + (")
                    .append(Golden.num(o[2], 1)).append(", ")
                    .append(Golden.num(o[3], 1)).append(") = ")
                    .append(Golden.ll(r[0], r[1])).append('\n');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Decisions in the Android/ATAK classes

    static String atakLayerSnapshot() {
        StringBuilder sb = new StringBuilder();
        sb.append("# Constants\n");
        sb.append("MAX_RESULTS=").append(AtakLayerSpec.MAX_RESULTS)
                .append(" DEBOUNCE_MS=").append(AtakLayerSpec.DEBOUNCE_MS)
                .append(" KEYBOARD_DELAY_MS=")
                .append(AtakLayerSpec.KEYBOARD_DELAY_MS)
                .append(" ZOOM_IN_IF_COARSER_THAN=")
                .append(AtakLayerSpec.ZOOM_IN_IF_COARSER_THAN)
                .append(" COORD_VIEW_HALF_WIDTH_M=")
                .append(AtakLayerSpec.COORD_VIEW_HALF_WIDTH_M)
                .append("\nMAX_FEATURES=")
                .append(AtakLayerSpec.MAX_FEATURES)
                .append(" MAX_TEXT_CHARS=")
                .append(AtakLayerSpec.MAX_TEXT_CHARS)
                .append(" SNIPPET_CHARS=")
                .append(AtakLayerSpec.SNIPPET_CHARS).append('\n');

        sb.append("\n# Texts (res/values/strings.xml)\n");
        for (Map.Entry<String, String> e : Strings.all().entrySet())
            sb.append(e.getKey()).append(" = ").append(show(e.getValue()))
                    .append('\n');

        sb.append("\n# Interaction (SearchPane, ResultAdapter,"
                + " QuickSearchPlugin)\n");
        sb.append("toolbar button: opens the pane; closes it if open\n");
        sb.append("pane: default location, width 0.4, height 0.5\n");
        sb.append("on shown: search again, focus box, select all,"
                + " keyboard after 150 ms\n");
        sb.append("on hidden: cancel pending search, hide keyboard\n");
        sb.append("typing: clear button shown when text is not empty;"
                + " search 200 ms after the last change\n");
        sb.append("clear button: empty the box, focus, show keyboard\n");
        sb.append("tap Go to row: jump to coordinate\n");
        sb.append("long-press Go to row: drop pin\n");
        sb.append("Drop pin button: drop pin\n");
        sb.append("tap result: hide keyboard, go to it (ATAK goTo)\n");
        sb.append("long-press result: hide keyboard, go to it and open its"
                + " radial menu\n");
        sb.append("go-to failure: search again\n");
        sb.append("Enter/Search/Go/Done: search now if the text changed;"
                + " then the coordinate if any, else the first result,"
                + " else nothing\n");
        sb.append("map items: searched on the UI thread at once; imported"
                + " files: on one background thread, stale results"
                + " dropped\n");

        sb.append("\n# Screen (layouts)\n");
        sb.append("pane: vertical, padding 6dp\n");
        sb.append("  box: 18sp, hint search_hint, one line, no suggestions,"
                + " IME action search, select all on focus\n");
        sb.append("  clear: 44x44dp image button,"
                + " ic_menu_close_clear_cancel, transparent, invisible"
                + " when empty\n");
        sb.append("  status: 13sp #B0B0B0, padding start/end 4dp bottom"
                + " 4dp\n");
        sb.append("  list: divider #33FFFFFF 1dp, fast scroll\n");
        sb.append("row: min height 52dp, padding 4dp, centred vertically\n");
        sb.append("  icon 32x32dp, margin end 8dp (Go to row:"
                + " ic_menu_mylocation)\n");
        sb.append("  title 16sp #FFFFFF one line ellipsized\n");
        sb.append("  detail 12sp #A0A0A0 one line ellipsized, hidden when"
                + " empty (always shown on the Go to row)\n");
        sb.append("  distance 13sp #C8C8C8, margin start 6dp, empty when"
                + " unknown, user's range units\n");
        sb.append("  Drop pin button 40dp high, 13sp, padding 10dp, only"
                + " on the Go to row\n");

        sb.append("\n# MapItemSearcher.describeType (type, iconsetpath)\n");
        String[][] types = { { "a-f-G-U-C", null }, { "a-h-G", null },
                { "a-n-A", null }, { "a-u-S", null }, { "a-p-G", null },
                { "b-m-p-s-m", null }, { "b-m-p-s-p-i", null },
                { "b-m-r", null }, { "u-d-f", null }, { "u-d-r", null },
                { "u-d-c-c", null }, { "b-m-p-w", null },
                { "b-m-p-w-GOTO", null }, { "b-m-p-c", null },
                { "b-m-p-c-ip", null }, { "b-r-f-h-c", null },
                { "a-f-G-E-V-A", null }, { null, null }, { "", null },
                { "a-f-G",
                        "34ae1613-9645-4222-a9d2-e5f243dea2865/Military/fire_station.png" },
                { "a-u-G", "6d781afb-89a6-4c07-b2b9-a89748b6a38f/"
                        + "Google/firedept-truck.png" },
                { null, "asset://icons/reference_point.png" },
                { null, "noslash" }, { null, ".hidden" },
                { null, "dir/name.with.dots.png" }, { null, "" },
                { null, "dir/" } };
        for (String[] t : types)
            sb.append(t[0]).append(", ").append(t[1]).append(" -> ")
                    .append(show(AtakLayerSpec.describeType(t[0], t[1])))
                    .append('\n');

        sb.append("\n# MapItemSearcher.nameOf / searchable\n");
        Item[] items = { new Item("Title"), new Item("  ").callsign("CS"),
                new Item(null).callsign("CS"), new Item("").callsign(" "),
                new Item(null), new Item("Hidden").hidden(),
                new Item("Helper").helper(), new Item("  Spaced  ") };
        for (Item i : items) {
            String n = AtakLayerSpec.nameOf(i);
            sb.append(show(String.valueOf(i.title))).append(" callsign=")
                    .append(show(String.valueOf(i.callsign)))
                    .append(" visible=").append(i.visible)
                    .append(" addToObjList=").append(i.addToObjList)
                    .append(" -> name=")
                    .append(n == null ? "null" : show(n))
                    .append(" searchable=")
                    .append(AtakLayerSpec.searchable(i)).append('\n');
        }

        sb.append("\n# MapItemSearcher group path and detail\n");
        sb.append("root -> ").append(show(AtakLayerSpec.childPath("",
                "Root Name", true))).append('\n');
        sb.append("User Objects -> ").append(show(AtakLayerSpec.childPath(
                "", "User Objects", false))).append('\n');
        sb.append("nested -> ").append(show(AtakLayerSpec.childPath(
                "Cursor on Target", "Friendly", false))).append('\n');
        sb.append("unnamed -> ").append(show(AtakLayerSpec.childPath(
                "Cursor on Target", "", false))).append('\n');
        String[][] details = { { "", null }, { "", "  remarks  " },
                { "Group", null }, { "Group", " " },
                { "Group › Sub", "Some remarks" } };
        for (String[] d : details)
            sb.append("detail(").append(show(d[0])).append(", ")
                    .append(d[1] == null ? "null" : show(d[1]))
                    .append(") -> ")
                    .append(show(AtakLayerSpec.itemDetail(d[0], d[1])))
                    .append('\n');

        sb.append("\n# FeatureIndex attribute values, words and detail\n");
        double[] ds = { 0, -0.0, 1, 1.5, -2.25, 1e14, 1e15, 1e16,
                123456789.0, 0.1 + 0.2, Double.NaN,
                Double.POSITIVE_INFINITY };
        for (double d : ds)
            sb.append("trimDouble(").append(d).append(") -> ")
                    .append(AtakLayerSpec.trimDouble(d)).append('\n');
        Map<String, Object> typed = new LinkedHashMap<>();
        typed.put("s", "text");
        typed.put("i", 42);
        typed.put("l", 9000000000L);
        typed.put("d", 2.0);
        typed.put("arr", new String[] { "a", "", null, "b" });
        typed.put("bytes", new byte[] { 1 });
        sb.append("attributes -> ").append(AtakLayerSpec.attributes(typed))
                .append('\n');
        for (Geom g : Geom.values())
            sb.append("geometryWords(").append(g).append(") -> ")
                    .append(AtakLayerSpec.geometryWords(g)).append('\n');
        String[] icons = { null, "asset://icons/fire_hydrant.png",
                "http://maps.google.com/mapfiles/kml/shapes/heliport.png",
                "file:///sdcard/atak/icon-red_dot.png?x=1",
                "icon.with.dots.svg", "noext", "/", "a/.hidden",
                "root/sub/file-name_one.PNG?q=a/b" };
        for (String ic : icons)
            sb.append("iconWords(").append(ic).append(") -> ")
                    .append(AtakLayerSpec.iconWords(ic)).append('\n');
        String[][] fdet = { { "", "" }, { "Folder", "" },
                { "", "short text" }, { "Folder › Sub", "short text" },
                { "F", repeat("x", 140) }, { "F", repeat("y", 141) },
                { "", repeat("z", 300) } };
        for (String[] f : fdet)
            sb.append("detail(").append(show(f[0])).append(", ")
                    .append(f[1].length()).append(" chars) -> ")
                    .append(show(abbreviate(AtakLayerSpec.featureDetail(
                            f[0], f[1]))))
                    .append('\n');
        sb.append("join -> ").append(show(AtakLayerSpec.join("KML Files",
                null, "", "point", "fire hydrant"))).append('\n');

        sb.append("\n# Status line (SearchPane.statusText)\n");
        // Since step 4 the core writes the status line; CoreScreens checks
        // it against AtakLayerSpec (1.0) for every case.
        sb.append("empty box -> ").append(CoreScreens.status("", false, 0,
                true, false, false, 0, 0)).append('\n');
        int[] counts = { 0, 1, 2, 199, 200, 201, 5000 };
        for (boolean coord : new boolean[] { false, true })
            for (boolean self : new boolean[] { true, false })
                for (int pend = 0; pend < 3; pend++)
                    for (int c : counts) {
                        sb.append("coordinate=").append(coord)
                                .append(" self=").append(self)
                                .append(" pending=")
                                .append(pend == 0 ? "no"
                                        : pend == 1 ? "indexing"
                                                : "searching")
                                .append(" count=").append(c).append(" -> ")
                                .append(CoreScreens.status("abc", coord, c,
                                        self, pend > 0, pend == 1, 17,
                                        1234))
                                .append('\n');
                    }

        sb.append("\n# Go to row, jump and pin for each coordinate"
                + " recognized\n");
        String[] samples = { "17SNV1234567890", "17S 512345 3895000",
                "35.2271, -80.8431", "N35 13.627 W080 50.587",
                "35°13'37.6\"N 80°50'35.2\"W",
                "https://maps.google.com/?q=-33.8688,151.2093",
                "0,0", "89.9999, 179.9999" };
        double[] origin = { 38.0406, -84.5037 };
        for (String s : samples) {
            Result r = parse(s);
            CoreScreens.check(s, CoreScreens.state(s.trim(), r, origin,
                    true, Results.none(), false, false, 0, 0),
                    AtakLayerSpec.statusText(s.trim(), true, 0, true, false,
                            false, 0, 0));
            sb.append(show(s)).append('\n');
            sb.append("  title: ").append(AtakLayerSpec.goToTitle(r))
                    .append('\n');
            sb.append("  detail: ").append(AtakLayerSpec.goToDetail(r))
                    .append('\n');
            sb.append("  distance from ").append(Golden.ll(origin[0],
                    origin[1])).append(": ")
                    .append(Golden.num(GeoMath.distanceMeters(origin[0],
                            origin[1], r.latitude, r.longitude), 3))
                    .append(" m\n");
            for (double mpp : new double[] { 0.5, 3.0, 3.01, 250 })
                sb.append("  jump at ").append(mpp).append(" m/px: ")
                        .append(AtakLayerSpec.jump(r, mpp)).append('\n');
            // Since step 3 the pin comes from the core; it must still be
            // exactly 1.0's.
            String pin = pinLine(Pin.at(r, s.trim()));
            assertEquals(AtakLayerSpec.pin(r, s.trim()), pin);
            sb.append("  pin: ").append(pin).append('\n');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // Whole searches over a sample map

    static MapState sampleMap() {
        MapState m = new MapState();
        m.centerLat = 39.5;
        m.centerLon = -105.6;
        Item self = new Item("ALPHA-6").type("a-f-G-U-C").at(39.62, -105.81);
        m.self = self;

        Group user = new Group("User Objects")
                .add(new Item("Test Point 1").type("b-m-p-s-m")
                        .at(39.601, -105.802))
                .add(new Item("Test Point 2").type("b-m-p-s-m")
                        .remarks("near the gate").at(39.605, -105.79))
                .add(new Item("test point 3").type("b-m-p-s-m")
                        .at(39.601, -105.802))
                .add(new Item("Hidden Test").type("b-m-p-s-m").hidden()
                        .at(39.6, -105.8))
                .add(new Item("Fire Line 2").type("u-d-f")
                        .remarks("dozer line, hot spots").at(39.58, -105.77))
                .add(new Item("Staging Area").type("u-d-r")
                        .remarks("staging for engines").at(39.55, -105.7))
                .add(new Item(null).callsign("Drop Point 9")
                        .type("b-m-p-s-m").at(39.57, -105.75))
                .add(new Item("   ").type("b-m-p-s-m").at(39.5, -105.5))
                .add(new Item("Unplaced Note").type("b-m-p-s-m")
                        .remarks("no position").noPoint());
        Group cot = new Group("Cursor on Target")
                .add(new Group("Friendly")
                        .add(new Item("ALPHA-1").type("a-f-G-U-C")
                                .remarks("team lead").at(39.63, -105.83))
                        .add(new Item("Bravo-2").type("a-f-G-U-C")
                                .icon("ab12/Military/fire_engine.png")
                                .at(39.64, -105.84)))
                .add(new Group("Hostile").add(new Item("Hostile OP")
                        .type("a-h-G").remarks("observed 0600")
                        .at(39.7, -105.9)))
                .add(new Group("").add(new Item("Medevac LZ")
                        .type("b-r-f-h-c").remarks("casevac")
                        .at(39.61, -105.8)));
        Group route = new Group("Route Blue")
                .add(new Item("Route Blue").type("b-m-r").remarks("MSR")
                        .at(39.6, -105.85))
                .add(new Item("Checkpoint 7").type("b-m-p-c")
                        .at(39.62, -105.86))
                .add(new Item("Range Ring Part").type("u-r-b-c-c").helper()
                        .at(39.6, -105.8));
        m.root.add(user).add(cot).add(route);
        m.root.add(new Item("Root Level Marker").type("b-m-p-s-m")
                .at(0, 0));

        Source kml = new Source("kml.sqlite");
        kml.typeTitles.put("KML", "KML Files");
        kml.typeIcons.put("KML", "asset://icons/kml.png");
        kml.sets.add(new FeatureSet(1, "QuickSearch-Test.kmz", "KML"));
        kml.sets.add(new FeatureSet(2, "QuickSearch-Test.kmz/Division Bravo",
                "KML"));
        kml.sets.add(new FeatureSet(3, null, "KML"));
        kml.features.add(new Feature(101, "Drop Point 4", 1)
                .point(39.58, -105.66)
                .attr("description", "<table><tr><td>Hydrant</td>"
                        + "<td>flow 1500 gpm</td></tr></table>")
                .icon("http://maps.google.com/mapfiles/kml/paddle/red-circle.png",
                        0xFFFF0000));
        kml.features.add(new Feature(102, "Helispot H-1", 2)
                .point(39.6, -105.7).attr("Unit", "helitack")
                .attr("Status", "Open").attr("Pads", 2));
        kml.features.add(new Feature(103, "Staging", 2)
                .point(39.62, -105.68).attr("Capacity", 12.0));
        kml.features.add(new Feature(104, "Fire Perimeter", 1)
                .box(Geom.POLYGON, 39.5, -105.8, 39.65, -105.6)
                .attr("description", "Acres: 1,240. Containment 30%"));
        kml.features.add(new Feature(105, null, 1).point(39.5, -105.5)
                .attr("name", "<b>Named By Attribute</b>"));
        kml.features.add(new Feature(106, "", 1).point(39.5, -105.5));
        kml.features.add(new Feature(107, "Hidden Feature", 1).hidden()
                .point(39.5, -105.5));
        kml.features.add(new Feature(108, "Dozer Line", 3)
                .box(Geom.LINE, 39.55, -105.75, 39.57, -105.72)
                .attr("tags", new String[] { "fire", "line" }));
        kml.features.add(new Feature(109, "Mixed Bag", 2)
                .box(Geom.COLLECTION, 39.0, -106.0, 40.0, -105.0));
        kml.features.add(new Feature(110, "No Geometry", 1).box(Geom.NONE,
                0, 0, 0, 0));
        kml.features.add(new Feature(111, "NaN Envelope", 1).box(
                Geom.POINT, Double.NaN, Double.NaN, Double.NaN,
                Double.NaN));
        kml.features.add(new Feature(112, "Test Point 1", 1)
                .point(39.601, -105.802));

        Source shp = new Source("shp.sqlite");
        shp.typeTitles.put("SHP", "Shapefiles");
        shp.typeTitles.put("GPX", "GPX Files");
        shp.typeIcons.put("SHP", "asset://icons/shapefile.png");
        shp.sets.add(new FeatureSet(1, "hydrants.shp", "SHP"));
        shp.sets.add(new FeatureSet(2, "track.gpx", "GPX"));
        shp.features.add(new Feature(201, "H-0042", 1)
                .point(39.59, -105.79).attr("FID", 41)
                .attr("STATUS", "In service").attr("FLOW_GPM", 1250.0)
                .attr("Shape_Leng", 0.0));
        shp.features.add(new Feature(202, "H-0043", 1)
                .point(39.592, -105.791).attr("STATUS", "Out of service"));
        shp.features.add(new Feature(203, "Morning Track", 2)
                .box(Geom.LINE, 39.6, -105.85, 39.62, -105.8));
        m.sources.add(kml);
        m.sources.add(shp);
        return m;
    }

    static final String[] SESSION_QUERIES = { "", "test", "test point 1",
            "tset", "hydrant", "h 0042", "in service", "division bravo",
            "kml", "shapefiles", "point", "line", "polygon", "fire",
            "friendly", "hostile", "spot", "cursor on target", "1500",
            "named", "red circle", "drop point", "35.2271, -80.8431",
            "17SNV1234567890", "39.6 -105.8", "zebra", "  Test  " };

    static String sessionSnapshot() {
        StringBuilder sb = new StringBuilder();
        MapState m = sampleMap();
        List<Entry> index = AtakLayerSpec.buildIndex(m.sources);
        sb.append("# Feature index (FeatureIndex.build)\n");
        for (Entry e : index) {
            sb.append(e.fid).append(' ').append(show(e.name))
                    .append(" point=").append(e.isPoint).append(" env=")
                    .append(Golden.num(e.minY, 6)).append(',')
                    .append(Golden.num(e.minX, 6)).append("..")
                    .append(Golden.num(e.maxY, 6)).append(',')
                    .append(Golden.num(e.maxX, 6)).append(" icon=")
                    .append(e.iconUri).append(' ')
                    .append(String.format(Locale.US, "%08X", e.iconColor))
                    .append('\n');
            sb.append("  detail=").append(show(e.detail)).append('\n');
            for (Field f : Field.values())
                sb.append("  ").append(f).append('=')
                        .append(e.fields[f.ordinal()] == null ? "null"
                                : show(e.fields[f.ordinal()]))
                        .append('\n');
        }

        String[] origins = { "self", "self at 0,0", "no self", "self invalid" };
        for (String o : origins) {
            m.self = sampleMap().self;
            m.selfValid = true;
            if (o.equals("self at 0,0"))
                m.self.at(0, 0);
            else if (o.equals("no self"))
                m.self = null;
            else if (o.equals("self invalid"))
                m.selfValid = false;
            for (String q : SESSION_QUERIES) {
                if (!o.equals("self") && !q.equals("test")
                        && !q.equals("35.2271, -80.8431"))
                    continue; // other origins: a sample is enough
                sb.append("\n## ").append(show(q)).append(" (origin: ")
                        .append(o).append(")\n");
                session(sb, m, index, q);
            }
        }

        // the 200 cap and its status line
        MapState many = new MapState();
        many.self = new Item("ME").at(10, 10);
        Group g = new Group("User Objects");
        for (int i = 0; i < 250; i++)
            g.add(new Item(String.format(Locale.US, "Marker %03d", i))
                    .type("b-m-p-s-m").at(10 + i * 0.001, 10));
        many.root.add(g);
        sb.append("\n## \"marker\" over 250 markers (origin: self)\n");
        session(sb, many, new ArrayList<Entry>(), "marker");

        // index limits, small numbers standing in for the real ones
        sb.append("\n# Index limits (FeatureIndex.build with small limits)\n");
        List<Entry> capped = AtakLayerSpec.buildIndex(m.sources, 5, 30);
        for (Entry e : capped)
            sb.append(e.fid).append(' ').append(show(e.name))
                    .append(" remarks=")
                    .append(show(e.fields[Field.REMARKS.ordinal()]))
                    .append('\n');
        return sb.toString();
    }

    private static void session(StringBuilder sb, MapState m,
            List<Entry> index, String text) {
        Result coordinate = parse(text);
        String coordinateText = text.trim();
        boolean[] isSelf = new boolean[1];
        double[] origin = AtakLayerSpec.origin(m, isSelf);
        SearchScorer.Query q = SearchScorer.prepare(text);
        int[] searched = new int[1];
        List<Hit> items = AtakLayerSpec.searchItems(m, q, origin, searched);
        boolean pending = !q.isEmpty();

        // first paint: map items only, files still being searched
        int[] total = new int[1];
        List<Hit> shown = AtakLayerSpec.merge(items, new ArrayList<Hit>(),
                total);
        sb.append("origin ").append(Golden.ll(origin[0], origin[1]))
                .append(isSelf[0] ? " (you)" : " (map center)").append('\n');
        if (pending) {
            String status = AtakLayerSpec.statusText(coordinateText,
                    coordinate != null, total[0], isSelf[0], true,
                    !m.indexBuilt, searched[0], 0);
            // the core's screen for the same moment must match 1.0's
            int rows = CoreScreens.rows(CoreScreens.check(text,
                    CoreScreens.state(coordinateText, coordinate, origin,
                            isSelf[0], CoreScreens.merge(items,
                                    new ArrayList<Hit>(), shown, total[0]),
                            true, !m.indexBuilt, searched[0], 0),
                    status)).size();
            assertEquals(shown.size() + (coordinate != null ? 1 : 0), rows);
            sb.append("first status: ").append(status).append('\n');
            sb.append("first rows: ").append(shown.size()
                    + (coordinate != null ? 1 : 0)).append('\n');
        }

        // final: files merged in
        List<Hit> features = AtakLayerSpec.searchFeatures(index, q, origin);
        shown = AtakLayerSpec.merge(items, features, total);
        String status = AtakLayerSpec.statusText(coordinateText,
                coordinate != null, total[0], isSelf[0], false, false,
                searched[0], index.size());
        SearchScreen.State core = CoreScreens.state(coordinateText,
                coordinate, origin, isSelf[0], CoreScreens.merge(items,
                        features, shown, total[0]),
                false, false, searched[0], index.size());
        CoreScreens.check(text, core, status);
        sb.append("status: ").append(status).append('\n');
        if (coordinate != null) {
            sb.append("  [go to] ").append(AtakLayerSpec.goToTitle(
                    coordinate)).append(" | ")
                    .append(AtakLayerSpec.goToDetail(coordinate))
                    .append(" | ")
                    .append(Golden.num(GeoMath.distanceMeters(origin[0],
                            origin[1], coordinate.latitude,
                            coordinate.longitude), 3))
                    .append(" m\n");
        }
        int n = 0;
        for (Hit h : shown) {
            if (n++ >= 25) {
                sb.append("  ... ").append(shown.size() - 25)
                        .append(" more rows, last: ")
                        .append(show(shown.get(shown.size() - 1).name))
                        .append('\n');
                break;
            }
            sb.append("  [").append(h.feature ? "file" : "item").append("] ")
                    .append(show(h.name)).append(" | ")
                    .append(show(h.detail)).append(" | ").append(h.score)
                    .append(" | ")
                    .append(Double.isNaN(h.distance) ? "-"
                            : Golden.num(h.distance, 3) + " m")
                    .append(" | ").append(h.icon).append('\n');
        }
        String enter = coordinate != null ? "go to coordinate"
                : shown.isEmpty() ? "nothing"
                        : "go to " + show(shown.get(0).name);
        String coreEnter = SearchScreen.enter(core);
        assertEquals(enter, coreEnter == null ? "nothing"
                : coreEnter.equals(SearchScreen.GO_COORDINATE)
                        ? "go to coordinate"
                        : "go to " + show(core.results.shown
                                .get(SearchScreen.hitIndex(coreEnter)).name));
        sb.append("enter: ").append(enter).append('\n');
    }
}
