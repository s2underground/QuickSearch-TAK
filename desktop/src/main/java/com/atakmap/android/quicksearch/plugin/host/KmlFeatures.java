package com.atakmap.android.quicksearch.plugin.host;

import com.atakmap.android.quicksearch.plugin.core.Features;

import java.util.Collections;
import java.util.List;

/** Placemarks from KML files as the core indexes imported features. */
public final class KmlFeatures {

    /** The set type and file list title of every KML feature. */
    public static final String KML = "KML";

    private KmlFeatures() {
    }

    /** Indexes every placemark of the files, within the core's limits. */
    public static List<Features.Entry> index(List<ImportedFile> files) {
        Features.Builder b = new Features.Builder();
        read: for (ImportedFile f : files) {
            for (Placemark p : f.placemarks()) {
                if (!b.add(record(p)))
                    break read;
            }
        }
        return Collections.unmodifiableList(b.entries());
    }

    /** A placemark as the core reads a feature; its ref is the placemark. */
    public static Features.Record record(Placemark p) {
        Features.Record r = new Features.Record();
        r.name = p.name;
        r.attributes = p.attributes;
        r.geometry = p.geometry;
        r.minX = p.minLon;
        r.minY = p.minLat;
        r.maxX = p.maxLon;
        r.maxY = p.maxLat;
        r.setName = p.folderPath;
        r.setType = KML;
        r.sourceTitle = KML;
        r.styleIcon = p.iconHref;
        r.styleColor = p.geometry == Features.Geometry.POINT ? p.iconColor
                : p.lineColor;
        r.ref = p;
        return r;
    }
}
