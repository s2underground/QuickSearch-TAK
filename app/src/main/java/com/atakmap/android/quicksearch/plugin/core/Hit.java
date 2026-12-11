package com.atakmap.android.quicksearch.plugin.core;

import java.util.Comparator;

/**
 * One search result as the core sees it: a name, a detail line, its score
 * and how far away it is. Hosts extend it with what they need to show and
 * go to it (ATAK: the map item or imported feature).
 */
public class Hit {

    public final String name;
    /** Second line of the row; empty, never null. */
    public final String detail;
    public final int score;
    /** Metres from the search origin, NaN if unknown. */
    public final double distance;

    public Hit(String name, String detail, int score, double distance) {
        this.name = name;
        this.detail = detail == null ? "" : detail;
        this.score = score;
        this.distance = distance;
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
