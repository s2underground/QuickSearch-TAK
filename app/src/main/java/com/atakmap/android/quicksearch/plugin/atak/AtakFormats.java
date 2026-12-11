package com.atakmap.android.quicksearch.plugin.atak;

import com.atakmap.android.preference.UnitPreferences;
import com.atakmap.android.quicksearch.plugin.core.port.Formats;
import com.atakmap.coremap.conversions.Span;
import com.atakmap.coremap.conversions.SpanUtilities;
import com.atakmap.coremap.maps.coords.GeoPoint;

/**
 * Positions and distances the way the ATAK user set them up: the
 * coordinate display format and the range units from ATAK's preferences
 * (what QuickSearch 1.0's result list used).
 */
public final class AtakFormats implements Formats {

    private final UnitPreferences units;

    public AtakFormats(UnitPreferences units) {
        this.units = units;
    }

    @Override
    public String point(double lat, double lon) {
        return units.formatPoint(new GeoPoint(lat, lon), false);
    }

    @Override
    public String distance(double meters) {
        return SpanUtilities.formatType(units.getRangeSystem(), meters,
                Span.METER);
    }
}
