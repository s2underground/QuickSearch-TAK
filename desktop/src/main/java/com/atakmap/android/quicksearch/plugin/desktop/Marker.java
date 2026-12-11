package com.atakmap.android.quicksearch.plugin.desktop;

/** A map item of the desktop host: a marker at a point. */
public final class Marker {

    public final String title, callsign, remarks, type, iconPath;
    public final double lat, lon;
    /** ARGB. */
    public final int color;
    public final boolean visible, listed;

    public Marker(String title, String callsign, String remarks, String type,
            String iconPath, double lat, double lon, int color,
            boolean visible, boolean listed) {
        this.title = title;
        this.callsign = callsign;
        this.remarks = remarks;
        this.type = type;
        this.iconPath = iconPath;
        this.lat = lat;
        this.lon = lon;
        this.color = color;
        this.visible = visible;
        this.listed = listed;
    }

    /** A shown, listed marker with a title. */
    public static Marker of(String title, String remarks, String type,
            double lat, double lon, int color) {
        return new Marker(title, null, remarks, type, null, lat, lon, color,
                true, true);
    }

    /** A contact: named by its callsign, as ATAK's contacts are. */
    public static Marker contact(String callsign, String remarks,
            String type, double lat, double lon, int color) {
        return new Marker(null, callsign, remarks, type, null, lat, lon,
                color, true, true);
    }

    public Marker hidden() {
        return new Marker(title, callsign, remarks, type, iconPath, lat, lon,
                color, false, listed);
    }

    public Marker unlisted() {
        return new Marker(title, callsign, remarks, type, iconPath, lat, lon,
                color, visible, false);
    }

    /** What the map labels it with. */
    public String label() {
        return title != null && !title.trim().isEmpty() ? title
                : callsign == null ? "" : callsign;
    }

    /** A valid position. */
    public boolean placed() {
        return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
    }
}
