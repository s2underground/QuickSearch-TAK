package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.Features;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** One placemark read from a KML or KMZ file. */
public final class Placemark {

    /** One drawable part of its geometry: lon, lat pairs. */
    public static final class Part {
        public enum Kind {
            POINT, LINE, RING
        }

        public final Kind kind;
        /** lon0, lat0, lon1, lat1, ... */
        public final double[] lonLat;

        Part(Kind kind, double[] lonLat) {
            this.kind = kind;
            this.lonLat = lonLat;
        }
    }

    public final ImportedFile file;
    public final String name;
    /** Description first, then ExtendedData values, in file order. */
    public final Map<String, String> attributes;
    /** Its Document and Folder names joined with "/". */
    public final String folderPath;
    /** Null if it has no geometry this reader knows. */
    public final Features.Geometry geometry;
    public final List<Part> parts;
    /** Bounding box in degrees; NaN without geometry. */
    public final double minLon, minLat, maxLon, maxLat;
    /** Its style's icon (or null) and colours (ARGB). */
    public final String iconHref;
    public final int iconColor, lineColor, fillColor;

    Placemark(ImportedFile file, String name, Map<String, String> attributes,
            String folderPath, Features.Geometry geometry, List<Part> parts,
            String iconHref, int iconColor, int lineColor, int fillColor) {
        this.file = file;
        this.name = name;
        this.attributes = Collections.unmodifiableMap(attributes);
        this.folderPath = folderPath;
        this.geometry = geometry;
        this.parts = Collections.unmodifiableList(parts);
        double x0 = Double.NaN, y0 = Double.NaN, x1 = Double.NaN,
                y1 = Double.NaN;
        for (Part p : parts) {
            for (int i = 0; i + 1 < p.lonLat.length; i += 2) {
                double x = p.lonLat[i], y = p.lonLat[i + 1];
                x0 = Double.isNaN(x0) ? x : Math.min(x0, x);
                x1 = Double.isNaN(x1) ? x : Math.max(x1, x);
                y0 = Double.isNaN(y0) ? y : Math.min(y0, y);
                y1 = Double.isNaN(y1) ? y : Math.max(y1, y);
            }
        }
        this.minLon = x0;
        this.minLat = y0;
        this.maxLon = x1;
        this.maxLat = y1;
        this.iconHref = iconHref;
        this.iconColor = iconColor;
        this.lineColor = lineColor;
        this.fillColor = fillColor;
    }
}
