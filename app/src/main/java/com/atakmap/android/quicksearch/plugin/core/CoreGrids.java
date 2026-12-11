package com.atakmap.android.quicksearch.plugin.core;

import com.atakmap.android.quicksearch.plugin.core.port.GridDecoder;

/**
 * The core's own MGRS and UTM reader ({@link Mgrs}), for hosts that have
 * none (a desktop). ATAK uses its own decoder instead, so that results on
 * a device stay exactly as in QuickSearch 1.0.
 */
public final class CoreGrids implements GridDecoder {

    public static final CoreGrids INSTANCE = new CoreGrids();

    private CoreGrids() {
    }

    @Override
    public double[] mgrs(String compact) {
        return Mgrs.parse(compact);
    }

    @Override
    public double[] utm(String zone3, String easting, String northing) {
        int zone = Integer.parseInt(zone3.substring(0, zone3.length() - 1));
        char band = zone3.charAt(zone3.length() - 1);
        boolean south = band < 'N';
        double e = Double.parseDouble(easting);
        double n = Double.parseDouble(northing);
        // UTM covers 80°S to 84°N: in the south the northing runs from
        // about 1,100 km up to 10,000 km at the equator, in the north from
        // 0 to about 9,330 km (the same limits Mgrs.parse uses).
        boolean inRange = south ? n >= 1000000 && n <= 10000000
                : n >= 0 && n < 9400000;
        if (zone < 1 || zone > 60 || e <= 0 || e >= 1000000 || !inRange)
            return null;
        return Mgrs.utmInverse(e, n, zone, south);
    }
}
