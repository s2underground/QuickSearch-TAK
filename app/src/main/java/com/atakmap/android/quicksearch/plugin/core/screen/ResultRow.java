package com.atakmap.android.quicksearch.plugin.core.screen;

/**
 * One row of a result list: an icon, a title, a detail line, a distance at
 * the end and an optional button. Tapping the row runs {@link #tap};
 * holding it runs {@link #longPress}. (QuickSearch's own generic item:
 * Blast's ListRow has no icon, second line, distance or long-press.)
 */
public final class ResultRow extends Item {

    /** Icon id for a position (ATAK: the "my location" icon). */
    public static final String ICON_POSITION = "position";

    /**
     * Icon id the host maps, or null for the result's own icon (the host
     * draws it from result {@link #hit}).
     */
    public final String icon;
    public final String title;
    public final String detail;
    /** False: the detail line takes no space. */
    public final boolean detailShown;
    /** Formatted distance, empty when unknown. */
    public final String distance;
    /** A button at the end of the row, or null. */
    public final Button button;
    public final String tap;
    public final String longPress;
    /** Index of the result this row shows, -1 if it shows none. */
    public final int hit;

    public ResultRow(String icon, String title, String detail,
            boolean detailShown, String distance, Button button, String tap,
            String longPress, int hit) {
        super(null);
        this.icon = icon;
        this.title = title == null ? "" : title;
        this.detail = detail == null ? "" : detail;
        this.detailShown = detailShown;
        this.distance = distance == null ? "" : distance;
        this.button = button;
        this.tap = tap;
        this.longPress = longPress;
        this.hit = hit;
    }
}
