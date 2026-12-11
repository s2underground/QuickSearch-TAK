package com.atakmap.android.quicksearch.plugin.core.app;

import com.atakmap.android.quicksearch.plugin.core.SearchScorer;

/**
 * A search of the imported files for the host to run on its background
 * thread: run {@link com.atakmap.android.quicksearch.plugin.core.Features#search}
 * over its index with these values, then hand the hits back to
 * {@link QuickSearchApp#filesFound}.
 */
public final class FileSearch {

    final int seq;
    public final SearchScorer.Query query;
    /** Where distances are measured from; NaN if unknown. */
    public final double originLat, originLon;

    FileSearch(int seq, SearchScorer.Query query, double originLat,
            double originLon) {
        this.seq = seq;
        this.query = query;
        this.originLat = originLat;
        this.originLon = originLon;
    }
}
