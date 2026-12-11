package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.swing.FeatureSource;

import java.util.Collections;
import java.util.List;

/**
 * The index of imported features (the desktop twin of the ATAK plugin's
 * FeatureIndex): every placemark of every imported file, as the core's
 * {@link Features.Builder} keeps them. Rebuilt on the pane's background
 * thread after a file is opened or closed.
 */
public final class FeatureIndex implements FeatureSource {

    /** The set type and file list title of every KML feature. */
    static final String KML = "KML";

    private final Imports imports;
    private volatile int builtVersion = -1;
    private List<Features.Entry> index = Collections.emptyList();

    public FeatureIndex(Imports imports) {
        this.imports = imports;
    }

    /** Any thread; never waits for a build. */
    @Override
    public boolean indexing() {
        return imports.version() != builtVersion;
    }

    @Override
    public synchronized int indexedCount() {
        return index.size();
    }

    @Override
    public synchronized List<Features.Entry> ensureBuilt() {
        Imports.Snapshot s = imports.snapshot();
        if (s.version == builtVersion)
            return index;
        Features.Builder b = new Features.Builder();
        read: for (ImportedFile f : s.files) {
            for (Placemark p : f.placemarks()) {
                if (!b.add(record(p)))
                    break read;
            }
        }
        index = Collections.unmodifiableList(b.entries());
        builtVersion = s.version;
        return index;
    }

    /** A placemark as the core reads features. */
    static Features.Record record(Placemark p) {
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
