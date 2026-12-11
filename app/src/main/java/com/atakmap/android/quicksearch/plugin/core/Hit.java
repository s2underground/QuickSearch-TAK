package com.atakmap.android.quicksearch.plugin.core;

import java.util.Comparator;

/**
 * One search result: a name, a detail line, its score, how far away it is
 * and what it is ({@link #ref}).
 */
public class Hit {

    public final String name;
    /** Second line of the row; empty, never null. */
    public final String detail;
    public final int score;
    /** Metres from the search origin, NaN if unknown. */
    public final double distance;
    /**
     * What the result is: the host's handle of a map item, or a
     * {@link Features.Entry} for an imported feature. Opaque to the core.
     */
    public final Object ref;

    public Hit(String name, String detail, int score, double distance) {
        this(name, detail, score, distance, null);
    }

    public Hit(String name, String detail, int score, double distance,
            Object ref) {
        this.name = name;
        this.detail = detail == null ? "" : detail;
        this.score = score;
        this.distance = distance;
        this.ref = ref;
    }

    /**
     * Best score first, then known distance before unknown, then nearest,
     * then name ignoring case.
     */
    public static final Comparator<Hit> BY_RANK = new Comparator<Hit>() {
        @Override
        public int compare(Hit a, Hit b) {
            if (a.score != b.score)
                return a.score > b.score ? -1 : 1;
            boolean an = Double.isNaN(a.distance);
            boolean bn = Double.isNaN(b.distance);
            if (an != bn)
                return an ? 1 : -1;
            if (!an && a.distance != b.distance)
                return Double.compare(a.distance, b.distance);
            return a.name.compareToIgnoreCase(b.name);
        }
    };
}
