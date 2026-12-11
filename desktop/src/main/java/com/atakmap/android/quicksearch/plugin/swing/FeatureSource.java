package com.atakmap.android.quicksearch.plugin.swing;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.port.ImportedFeatures;

import java.util.List;

/**
 * The host's index of imported features, as {@link SwingPane} uses it: the
 * core's {@link ImportedFeatures} port plus the index itself, built with
 * the core's {@link Features.Builder} (ATAK's twin: FeatureIndex).
 */
public interface FeatureSource extends ImportedFeatures {

    /**
     * The current index, (re)built first if {@link #indexing()}. Called on
     * the pane's background thread; may take a while.
     */
    List<Features.Entry> ensureBuilt();
}
