package com.atakmap.android.quicksearch.plugin.core.port;

/**
 * Host service: positions and distances written the way the user set
 * them up (ATAK: the coordinate display format and range units from its
 * preferences).
 */
public interface Formats {

    /** A position in the user's coordinate format. */
    String point(double lat, double lon);

    /** A known distance (metres, finite) in the user's units. */
    String distance(double meters);
}
