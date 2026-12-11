package com.atakmap.android.quicksearch.plugin.atak;

import com.atakmap.android.quicksearch.plugin.core.port.GridDecoder;
import com.atakmap.coremap.maps.coords.Ellipsoid;
import com.atakmap.coremap.maps.coords.MGRSPoint;
import com.atakmap.coremap.maps.coords.UTMPoint;

/**
 * ATAK's own MGRS and UTM decoders, the same calls QuickSearch 1.0 made
 * inside CoordinateParser, so pasted grid references land exactly where
 * they did.
 */
public final class AtakGrids implements GridDecoder {

    public static final AtakGrids INSTANCE = new AtakGrids();

    private AtakGrids() {
    }

    @Override
    public double[] mgrs(String compact) {
        MGRSPoint p = MGRSPoint.decodeString(compact, Ellipsoid.WGS_84, null);
        return p == null ? null : p.toLatLng(null);
    }

    @Override
    public double[] utm(String zone3, String easting, String northing) {
        UTMPoint p = UTMPoint.decodeString(zone3, easting, northing);
        return p == null ? null : p.toLatLng(null);
    }
}
