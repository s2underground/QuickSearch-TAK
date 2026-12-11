package com.atakmap.android.quicksearch.plugin.core.overlay;

import com.atakmap.android.quicksearch.plugin.core.CoordinateParser;

/**
 * The spot marker that Drop pin leaves at a pasted coordinate, described
 * without any map API. A host places it (ATAK: a marker made with
 * PlacePointTool).
 *
 * <p>It is QuickSearch's only map item, and other devices see it once it
 * is shared, so its type, colour and remarks are a format that never
 * changes: type {@value #TYPE}, yellow, remarks
 * "{@value #REMARKS_PREFIX}" plus the text the user pasted.
 */
public final class Pin {

    /** CoT type: a spot map marker. */
    public static final String TYPE = "b-m-p-s-m";
    /** Marker colour as ARGB: opaque yellow. */
    public static final int COLOR = 0xFFFFFF00;
    /** The remarks start with this, followed by the pasted text. */
    public static final String REMARKS_PREFIX =
            "Dropped by QuickSearch from: ";

    public final double lat, lon;
    public final String type;
    /** ARGB. */
    public final int color;
    public final String remarks;
    /** Whether the host opens the marker's details pane after placing it. */
    public final boolean showDetails;

    private Pin(double lat, double lon, String type, int color,
            String remarks, boolean showDetails) {
        this.lat = lat;
        this.lon = lon;
        this.type = type;
        this.color = color;
        this.remarks = remarks;
        this.showDetails = showDetails;
    }

    /**
     * The pin for a recognized coordinate.
     *
     * @param pastedText what the user typed or pasted, trimmed
     */
    public static Pin at(CoordinateParser.Result coordinate,
            String pastedText) {
        return new Pin(coordinate.latitude, coordinate.longitude, TYPE, COLOR,
                REMARKS_PREFIX + pastedText, false);
    }
}
