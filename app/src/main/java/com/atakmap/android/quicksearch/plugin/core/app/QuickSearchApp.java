package com.atakmap.android.quicksearch.plugin.core.app;

import com.atakmap.android.quicksearch.plugin.core.CoordinateParser;
import com.atakmap.android.quicksearch.plugin.core.GeoMath;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.MapItemSearch;
import com.atakmap.android.quicksearch.plugin.core.Results;
import com.atakmap.android.quicksearch.plugin.core.SearchScorer;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.Formats;
import com.atakmap.android.quicksearch.plugin.core.port.GridDecoder;
import com.atakmap.android.quicksearch.plugin.core.port.ImportedFeatures;
import com.atakmap.android.quicksearch.plugin.core.port.Log;
import com.atakmap.android.quicksearch.plugin.core.port.MapControl;
import com.atakmap.android.quicksearch.plugin.core.port.MapItems;
import com.atakmap.android.quicksearch.plugin.core.port.Pane;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;

import java.util.Collections;
import java.util.List;

/**
 * QuickSearch itself: what a search does, what the screen shows and what
 * each action does. The host owns the pane, the timing (debounce, the
 * keyboard) and the background thread, and provides the ports.
 *
 * <p>Threading: everything runs on the host's UI thread except
 * {@link #isCurrent}, which the background thread may call.
 *
 * <p>A search: the host calls {@link #begin} with the box's text. The core
 * reads the text as a coordinate, picks the distance origin, searches the
 * map items at once and, unless the text is empty, returns a
 * {@link FileSearch} for the host's background thread. The host runs it
 * and passes the hits to {@link #filesFound}; a newer search makes older
 * ones stale. {@link #screen} describes the pane at any moment.
 */
public final class QuickSearchApp {

    /**
     * When zoomed out further than this (metres per pixel), going to a
     * coordinate also zooms in; otherwise it only pans and keeps the zoom.
     */
    public static final double ZOOM_IN_IF_COARSER_THAN = 3.0;
    /** Half the width of the area shown after zooming to a coordinate. */
    public static final double COORD_VIEW_HALF_WIDTH_M = 400;

    private final GridDecoder grids;
    private final Formats formats;
    private final MapControl map;
    private final MapItems items;
    private final ImportedFeatures files;
    private final Pane pane;
    private final Log log;

    // UI thread state for the current search
    private String typed = "";
    private CoordinateParser.Result coordinate;
    private String coordinateText = "";
    private double originLat = Double.NaN, originLon = Double.NaN;
    private boolean originIsSelf;
    private List<Hit> itemHits = Collections.emptyList();
    private List<Hit> featureHits = Collections.emptyList();
    private int itemsSearched;
    private boolean featuresPending;
    private Results<Hit> results = Results.none();
    private SearchScreen.State state = new SearchScreen.State();
    private volatile int seq; // read by the background thread

    public QuickSearchApp(GridDecoder grids, Formats formats, MapControl map,
            MapItems items, ImportedFeatures files, Pane pane, Log log) {
        this.grids = grids;
        this.formats = formats;
        this.map = map;
        this.items = items;
        this.files = files;
        this.pane = pane;
        this.log = log;
    }

    // ---- searching ------------------------------------------------------

    /**
     * Searches for the box's text: the coordinate, the map items, and the
     * imported files to search next.
     *
     * @return the file search to run in the background, or null
     */
    public FileSearch begin(String text) {
        typed = text == null ? "" : text;
        coordinate = CoordinateParser.parse(typed, grids);
        coordinateText = typed.trim();

        double[] self = map.self();
        if (self != null && self[0] == 0 && self[1] == 0)
            self = null; // a 0,0 fix is no fix
        originIsSelf = self != null;
        double[] o = self != null ? self : map.center();
        originLat = o == null ? Double.NaN : o[0];
        originLon = o == null ? Double.NaN : o[1];

        SearchScorer.Query q = SearchScorer.prepare(typed);

        // map items: at once, on this thread
        MapItemSearch.Found found = MapItemSearch.search(items, q, originLat,
                originLon);
        itemHits = found.hits;
        itemsSearched = found.searched;

        // imported files: on the host's background thread
        int s = ++seq;
        featureHits = Collections.emptyList();
        featuresPending = !q.isEmpty();
        update();
        return featuresPending ? new FileSearch(s, q, originLat, originLon)
                : null;
    }

    /** False once a newer search has started. Any thread. */
    public boolean isCurrent(FileSearch job) {
        return job.seq == seq;
    }

    /**
     * The imported files' hits for a search.
     *
     * @return false if the search is stale (nothing changed)
     */
    public boolean filesFound(FileSearch job, List<Hit> hits) {
        if (!isCurrent(job))
            return false;
        featureHits = hits;
        featuresPending = false;
        update();
        return true;
    }

    /** The host could not start the file search (it is shutting down). */
    public void filesNotSearched(FileSearch job) {
        if (!isCurrent(job))
            return;
        featuresPending = false;
        update();
    }

    /** Drops any search still running (the pane is going away). */
    public void cancel() {
        seq++;
    }

    /** Whether the box's text differs from what was last searched. */
    public boolean changed(String text) {
        return !(text == null ? "" : text).trim().equals(coordinateText);
    }

    private void update() {
        results = Results.merge(itemHits, featureHits);
        SearchScreen.State s = new SearchScreen.State();
        s.query = coordinateText;
        s.coordinate = coordinate;
        s.originLat = originLat;
        s.originLon = originLon;
        s.originIsSelf = originIsSelf;
        s.results = results;
        s.filesPending = featuresPending;
        s.itemsSearched = itemsSearched;
        state = s;
    }

    // ---- the screen -----------------------------------------------------

    /** The pane as it should look now. */
    public Screen screen() {
        SearchScreen.State s = state;
        s.indexing = s.filesPending && files.indexing();
        // the count is read only when "No matches" shows it: the host may
        // need a lock that its background thread holds while searching
        s.featuresIndexed = !s.query.isEmpty() && s.coordinate == null
                && s.results.total == 0 && !s.filesPending
                        ? files.indexedCount() : 0;
        return SearchScreen.build(typed, s, formats);
    }

    /** The results listed now (row actions point into this). */
    public List<Hit> shown() {
        return results.shown;
    }

    // ---- actions --------------------------------------------------------

    /** Enter in the box: search now if the text changed, then act. */
    public void enter(String text) {
        if (changed(text))
            pane.searchAgain();
        run(SearchScreen.enter(state));
    }

    /** Runs a screen action ({@link SearchScreen}'s action ids). */
    public void run(String action) {
        if (action == null)
            return;
        if (action.equals(SearchScreen.GO_COORDINATE)) {
            goToCoordinate();
        } else if (action.equals(SearchScreen.PIN)) {
            dropPin();
        } else {
            int i = SearchScreen.hitIndex(action);
            if (i >= 0 && i < results.shown.size())
                goTo(results.shown.get(i),
                        action.startsWith(SearchScreen.MENU));
        }
    }

    private void goTo(Hit hit, boolean openMenu) {
        pane.hideKeyboard();
        try {
            map.goTo(hit, openMenu);
        } catch (RuntimeException e) {
            // e.g. the item or file was removed since the search ran
            log.warn("could not go to " + hit.name, e);
            pane.searchAgain();
        }
    }

    private void goToCoordinate() {
        if (coordinate == null)
            return;
        pane.hideKeyboard();
        double lat = coordinate.latitude, lon = coordinate.longitude;
        if (map.metersPerPixel() > ZOOM_IN_IF_COARSER_THAN) {
            double[] sw = GeoMath.offset(lat, lon, -COORD_VIEW_HALF_WIDTH_M,
                    -COORD_VIEW_HALF_WIDTH_M);
            double[] ne = GeoMath.offset(lat, lon, COORD_VIEW_HALF_WIDTH_M,
                    COORD_VIEW_HALF_WIDTH_M);
            if (map.fit(sw[0], sw[1], ne[0], ne[1]))
                return;
        }
        map.panTo(lat, lon);
    }

    /** Goes to the coordinate and leaves a spot marker there. */
    private void dropPin() {
        if (coordinate == null)
            return;
        goToCoordinate();
        map.place(Pin.at(coordinate, coordinateText));
        pane.searchAgainSoon();
    }
}
