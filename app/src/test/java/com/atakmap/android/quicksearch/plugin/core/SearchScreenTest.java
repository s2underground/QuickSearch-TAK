package com.atakmap.android.quicksearch.plugin.core;

import static org.junit.Assert.assertEquals;

import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.core.screen.Item;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchBox;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Refactor step 4: the whole screen as the core describes it, in each
 * state the pane can be in, written to screen.txt. This is what any host
 * (ATAK, TAK-X, a desktop) draws; GoldenSnapshotTest checks the same
 * screens against 1.0's Android code.
 */
public class SearchScreenTest {

    private static final double[] YOU = { 38.0406, -84.5037 };

    @Test
    public void screens() {
        StringBuilder sb = new StringBuilder();
        sb.append("# QuickSearch's screen as the core describes it."
                + " Points show as {point lat,lon}\n# (the host writes them"
                + " in the user's format), distances in metres.\n");

        dump(sb, "empty box", "", null, YOU, true, hits(0), false, false, 0,
                0);
        dump(sb, "typing, files still being read", "fire ", null, YOU, true,
                hits(2), true, true, 12, 0);
        dump(sb, "typing, files being searched, nothing yet", "fire", null,
                YOU, true, hits(0), true, false, 12, 0);
        dump(sb, "results, from you", "fire", null, YOU, true, hits(3),
                false, false, 12, 40);
        dump(sb, "results, from the map centre", "fire", null, YOU, false,
                hits(1), false, false, 12, 40);
        dump(sb, "no matches", "zzz", null, YOU, true, hits(0), false, false,
                12, 40);
        dump(sb, "coordinate", "17SNV1234567890",
                CoordinateParser.parse("17SNV1234567890", AtakGrids.INSTANCE),
                YOU, true, hits(0), false, false, 12, 40);
        dump(sb, "coordinate, no origin", "35.2271, -80.8431",
                CoordinateParser.parse("35.2271, -80.8431",
                        AtakGrids.INSTANCE),
                null, false, hits(0), false, false, 12, 40);
        dump(sb, "coordinate that also matches results", "35.2271 -80.8431",
                CoordinateParser.parse("35.2271 -80.8431",
                        AtakGrids.INSTANCE),
                YOU, true, hits(2), false, false, 12, 40);
        dump(sb, "too many matches", "a", null, YOU, true, hits(250), false,
                false, 400, 40);

        Golden.check("screen.txt", sb.toString());
    }

    @Test
    public void clearButtonFollowsTheText() {
        assertEquals(false, SearchScreen.box("").clearShown);
        assertEquals(false, SearchScreen.box(null).clearShown);
        // 1.0 showed it for any character, spaces included
        assertEquals(true, SearchScreen.box(" ").clearShown);
        assertEquals(true, SearchScreen.box("a").clearShown);
    }

    @Test
    public void actionIndexes() {
        assertEquals(0, SearchScreen.hitIndex("go:0"));
        assertEquals(199, SearchScreen.hitIndex("menu:199"));
        assertEquals(-1, SearchScreen.hitIndex(SearchScreen.GO_COORDINATE));
        assertEquals(-1, SearchScreen.hitIndex(SearchScreen.PIN));
        assertEquals(-1, SearchScreen.hitIndex("go:x"));
        assertEquals(-1, SearchScreen.hitIndex(null));
    }

    /** n results: every third has no detail, every fourth no distance. */
    private static Results<Hit> hits(int n) {
        List<Hit> items = new ArrayList<>();
        for (int i = 0; i < n; i++)
            items.add(new Hit("Hydrant " + (i + 1),
                    i % 3 == 2 ? null : "User Objects · near gate " + i,
                    1000 - i, i % 4 == 3 ? Double.NaN : 125.5 * i));
        return Results.merge(items, Collections.<Hit>emptyList());
    }

    private static void dump(StringBuilder sb, String title, String typed,
            CoordinateParser.Result c, double[] origin, boolean self,
            Results<Hit> results, boolean pending, boolean indexing,
            int searched, int indexed) {
        SearchScreen.State s = CoreScreens.state(typed.trim(), c, origin,
                self, results, pending, indexing, searched, indexed);
        Screen screen = SearchScreen.build(typed, s, CoreScreens.FORMATS);
        sb.append("\n## ").append(title).append(" (typed \"").append(typed)
                .append("\")\n");
        int rows = 0;
        for (Item it : screen.items()) {
            if (it instanceof SearchBox) {
                SearchBox b = (SearchBox) it;
                sb.append("box: hint \"").append(b.hint).append("\", clear \"")
                        .append(b.clearLabel).append("\" ")
                        .append(b.clearShown ? "shown" : "hidden")
                        .append('\n');
            } else if (it instanceof Text) {
                Text t = (Text) it;
                sb.append("text [").append(t.slot).append(", ")
                        .append(Golden.num(t.size, 0)).append(' ')
                        .append(t.tone).append("]: \"").append(t.text)
                        .append("\"\n");
            } else if (it instanceof ResultRow) {
                if (rows++ >= 4)
                    continue;
                ResultRow r = (ResultRow) it;
                sb.append("row: icon ")
                        .append(r.icon == null ? "result " + r.hit : r.icon)
                        .append(" | \"").append(r.title).append("\" | ")
                        .append(r.detailShown ? "\"" + r.detail + "\""
                                : "(no detail)")
                        .append(" | ")
                        .append(r.distance.isEmpty() ? "-" : r.distance)
                        .append(" | ")
                        .append(r.button == null ? "no button"
                                : "button \"" + r.button.label + "\" -> "
                                        + r.button.action)
                        .append(" | tap ").append(r.tap).append(", hold ")
                        .append(r.longPress).append('\n');
            } else {
                sb.append("? ").append(it.getClass().getSimpleName())
                        .append('\n');
            }
        }
        if (rows > 4)
            sb.append("... ").append(rows - 4).append(" more rows\n");
        sb.append("rows: ").append(rows).append(", enter: ")
                .append(SearchScreen.enter(s)).append('\n');
    }
}
