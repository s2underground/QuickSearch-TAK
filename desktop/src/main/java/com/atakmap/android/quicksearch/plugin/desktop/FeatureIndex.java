package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.host.KmlFeatures;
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
        index = KmlFeatures.index(s.files);
        builtVersion = s.version;
        return index;
    }
}
