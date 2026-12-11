package com.atakmap.android.quicksearch.plugin.core.port;

import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;

/** Host service: the map view, your position, and placing things. */
public interface MapControl {

    /**
     * Your own position as {lat, lon} when the host has one that is valid,
     * else null. (The core treats exactly 0,0 as no fix.)
     */
    double[] self();

    /** The map centre as {lat, lon}, or null. */
    double[] center();

    /** How zoomed in the map is: metres per pixel. */
    double metersPerPixel();

    /** Fits the view to a box; false if it couldn't. */
    boolean fit(double south, double west, double north, double east);

    /** Pans to a position, keeping the zoom. */
    void panTo(double lat, double lon);

    /**
     * Goes to a search result (the host's own go-to, e.g. ATAK's) and
     * optionally opens its menu. May throw if the result is gone.
     */
    void goTo(Hit hit, boolean openMenu);

    /** Places a marker. */
    void place(Pin pin);
}
