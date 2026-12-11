package com.atakmap.android.quicksearch.plugin.host;

import com.atakmap.android.quicksearch.plugin.core.Mgrs;
import com.atakmap.android.quicksearch.plugin.core.port.Formats;

import java.util.Locale;

/**
 * Positions and distances for hosts without ATAK's display settings:
 * MGRS (ATAK's default display) and metres / kilometres.
 */
public final class MgrsFormats implements Formats {

    @Override
    public String point(double lat, double lon) {
        try {
            return Mgrs.of(lat, lon);
        } catch (IllegalArgumentException e) {
            return String.format(Locale.US, "%.5f, %.5f", lat, lon);
        }
    }

    @Override
    public String distance(double meters) {
        if (meters < 1000)
            return String.format(Locale.US, "%.0f m", meters);
        if (meters < 100000)
            return String.format(Locale.US, "%.1f km", meters / 1000);
        return String.format(Locale.US, "%.0f km", meters / 1000);
    }
}
