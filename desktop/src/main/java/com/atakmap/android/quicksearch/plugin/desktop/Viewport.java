package com.atakmap.android.quicksearch.plugin.desktop;

/**
 * What part of the world the desktop map shows: a Web Mercator view with
 * a centre, a scale and a size in pixels. Plain math, no Swing.
 */
public final class Viewport {

    static final double R = 6378137.0;
    static final double MAX_LAT = 85.05112878;
    /** Scale limits in metres per pixel at the equator. */
    static final double MIN_SCALE = 0.05, MAX_SCALE = 80000;
    /** Room left around a box that is fitted. */
    static final double FIT_MARGIN = 0.9;

    private double cx, cy; // centre, Mercator metres
    private double scale = 2000; // metres per pixel at the equator
    private int width, height;

    public void setSize(int width, int height) {
        this.width = width;
        this.height = height;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** {lat, lon} of the centre. */
    public double[] center() {
        return new double[] {
                lat(cy), lon(cx)
        };
    }

    public void center(double lat, double lon) {
        cx = x(lon);
        cy = y(lat);
    }

    /** Ground metres per pixel at the centre. */
    public double metersPerPixel() {
        return scale * Math.cos(Math.toRadians(lat(cy)));
    }

    /** Zooms to a ground resolution at the centre. */
    public void setMetersPerPixel(double mpp) {
        scale = clamp(mpp / Math.cos(Math.toRadians(lat(cy))));
    }

    /**
     * Centres a box and zooms so it fills most of the view.
     *
     * @return false without a size or a valid box
     */
    public boolean fit(double south, double west, double north,
            double east) {
        if (width <= 0 || height <= 0)
            return false;
        if (!(south >= -90 && north <= 90 && south <= north)
                || !(west >= -180 && west <= 180 && east >= -180
                        && east <= 180))
            return false;
        if (east < west)
            east += 360; // across the antimeridian
        double x0 = x(west), x1 = x(east), y0 = y(south), y1 = y(north);
        cx = wrapX((x0 + x1) / 2);
        cy = (y0 + y1) / 2;
        scale = clamp(Math.max((x1 - x0) / (width * FIT_MARGIN),
                (y1 - y0) / (height * FIT_MARGIN)));
        return true;
    }

    /** Pans by a number of pixels (the map moves with the pointer). */
    public void pan(double dxPx, double dyPx) {
        cx = wrapX(cx - dxPx * scale);
        cy = clampY(cy + dyPx * scale);
    }

    /** Zooms by a factor (over 1 = closer), keeping a pixel in place. */
    public void zoom(double factor, double px, double py) {
        double[] before = toWorld(px, py);
        scale = clamp(scale / factor);
        double[] after = toWorld(px, py);
        cx = wrapX(cx + before[0] - after[0]);
        cy = clampY(cy + before[1] - after[1]);
    }

    /** Screen position {x, y} of a point (pixels from the top left). */
    public double[] toScreen(double lat, double lon) {
        double dx = x(lon) - cx;
        double world = 2 * Math.PI * R;
        if (dx > world / 2)
            dx -= world;
        else if (dx < -world / 2)
            dx += world;
        return new double[] {
                width / 2.0 + dx / scale, height / 2.0 - (y(lat) - cy) / scale
        };
    }

    /** {lat, lon} under a screen position. */
    public double[] toLatLon(double px, double py) {
        double[] w = toWorld(px, py);
        return new double[] {
                lat(clampY(w[1])), lon(wrapX(w[0]))
        };
    }

    /** Degrees of longitude per pixel (the same everywhere). */
    public double degreesPerPixel() {
        return Math.toDegrees(scale / R);
    }

    private double[] toWorld(double px, double py) {
        return new double[] {
                cx + (px - width / 2.0) * scale,
                cy - (py - height / 2.0) * scale
        };
    }

    private static double clamp(double s) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, s));
    }

    static double x(double lon) {
        return R * Math.toRadians(lon);
    }

    static double y(double lat) {
        double l = Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
        return R * Math.log(Math.tan(Math.PI / 4 + Math.toRadians(l) / 2));
    }

    static double lat(double y) {
        return Math.toDegrees(2 * Math.atan(Math.exp(y / R)) - Math.PI / 2);
    }

    static double lon(double x) {
        return Math.toDegrees(x / R);
    }

    private static double wrapX(double x) {
        double half = Math.PI * R;
        while (x > half)
            x -= 2 * half;
        while (x < -half)
            x += 2 * half;
        return x;
    }

    private static double clampY(double y) {
        double max = y(MAX_LAT);
        return Math.max(-max, Math.min(max, y));
    }
}
