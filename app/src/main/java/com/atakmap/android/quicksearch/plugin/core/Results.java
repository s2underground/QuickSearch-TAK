package com.atakmap.android.quicksearch.plugin.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Map item and imported feature results merged, ranked
 * ({@link Hit#BY_RANK}) and capped at {@link #MAX}.
 *
 * @param <H> the host's hit type
 */
public final class Results<H extends Hit> {

    /** At most this many results are listed. */
    public static final int MAX = 200;

    /** The listed results, best first (at most {@link #MAX}). */
    public final List<H> shown;
    /** How many matched in all. */
    public final int total;

    private Results(List<H> shown, int total) {
        this.shown = Collections.unmodifiableList(shown);
        this.total = total;
    }

    public static <H extends Hit> Results<H> none() {
        return new Results<>(new ArrayList<H>(), 0);
    }

    public static <H extends Hit> Results<H> merge(List<? extends H> items,
            List<? extends H> features) {
        List<H> all = new ArrayList<>(items.size() + features.size());
        all.addAll(items);
        all.addAll(features);
        Collections.sort(all, Hit.BY_RANK);
        int total = all.size();
        if (all.size() > MAX)
            all = new ArrayList<>(all.subList(0, MAX));
        return new Results<>(all, total);
    }
}
