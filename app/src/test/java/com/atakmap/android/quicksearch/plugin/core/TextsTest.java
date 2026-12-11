package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.CoordinateParser.Format;
import com.atakmap.android.quicksearch.plugin.core.CoordinateParser.Result;

import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Refactor step 4: QuickSearch's texts moved from strings.xml into the
 * core ({@link Texts}). Each must read exactly as 1.0's (its strings.xml
 * is kept as src/test/resources/strings-1.0.xml), and the app's
 * strings.xml keeps only what Android itself reads.
 */
public class TextsTest {

    @Test
    public void sameWordsAs10() {
        assertEquals(Strings.get("search_hint"), Texts.SEARCH_HINT);
        assertEquals(Strings.get("clear"), Texts.CLEAR);
        assertEquals(Strings.get("status_hint"), Texts.STATUS_HINT);
        assertEquals(Strings.get("status_from_self"), Texts.FROM_SELF);
        assertEquals(Strings.get("status_from_center"), Texts.FROM_CENTER);
        assertEquals(Strings.get("status_coordinate"), Texts.COORDINATE);
        assertEquals(Strings.get("status_indexing"), Texts.INDEXING);
        assertEquals(Strings.get("status_searching_files"),
                Texts.SEARCHING_FILES);
        assertEquals(Strings.get("row_pin"), Texts.ROW_PIN);
        assertEquals(Strings.get("fmt_dd"), Texts.formatName(Format.DD));
        assertEquals(Strings.get("fmt_dm"), Texts.formatName(Format.DM));
        assertEquals(Strings.get("fmt_dms"), Texts.formatName(Format.DMS));
        assertEquals(Strings.get("fmt_link"), Texts.formatName(Format.LINK));
        assertEquals("MGRS", Texts.formatName(Format.MGRS));
        assertEquals("UTM", Texts.formatName(Format.UTM));
        assertEquals(Strings.get("pin_remarks", "x"),
                com.atakmap.android.quicksearch.plugin.core.overlay.Pin
                        .REMARKS_PREFIX + "x");
        int[] ns = { 0, 1, 2, 7, 199, 200, 201, 1234, 100000,
                Integer.MAX_VALUE };
        for (int n : ns) {
            assertEquals(Strings.plural("status_count", n), Texts.count(n));
            assertEquals(Strings.get("status_many", n), Texts.many(n));
            for (int m : ns)
                assertEquals(Strings.get("status_none", n, m),
                        Texts.none(n, m));
        }
        String[] points = { "16S GH 19064 13261", "", "35°13'37\"N",
                "%s %d" };
        for (String p : points)
            assertEquals(Strings.get("row_go_to", p), Texts.goTo(p));
        String[] coords = { "17SNV1234567890", "17S 512345 3895000",
                "35.2271, -80.8431", "N35 13.627 W080 50.587",
                "35°13'37.6\"N 80°50'35.2\"W", "geo:-33.8688,151.2093",
                "-0.000001, -179.999999" };
        for (String c : coords) {
            Result r = CoordinateParser.parse(c, AtakGrids.INSTANCE);
            assertEquals(AtakLayerSpec.goToDetail(r), Texts.readAs(r));
        }
    }

    /** strings.xml keeps the app's name and description, as in 1.0. */
    @Test
    public void appStringsKeepOnlyNameAndDescription() {
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("app_name", Strings.get("app_name"));
        expected.put("app_desc", Strings.get("app_desc"));
        assertEquals(expected, Strings.current());
    }
}
