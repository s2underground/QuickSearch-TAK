package com.atakmap.android.quicksearch.plugin;

import android.content.Context;
import android.widget.ImageView;

import com.atakmap.android.quicksearch.plugin.core.Hit;

/**
 * One search result: either a map item (marker, shape, route, contact) or a
 * feature from an imported file (KML/KMZ, shapefile, GPX, GeoJSON, ...).
 * The core ranks and lists it; this adds what only ATAK can do with it.
 */
abstract class SearchHit extends Hit {

    SearchHit(String name, String detail, int score, double distance) {
        super(name, detail, score, distance);
    }

    /** Pan/zoom the map to the result; optionally open its radial menu. */
    abstract void goTo(boolean openMenu);

    /** Show the result's icon. */
    abstract void bindIcon(Context context, ImageView view);
}
