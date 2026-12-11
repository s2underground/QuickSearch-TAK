package com.atakmap.android.quicksearch.plugin.core.port;

/**
 * Host service: the index of features in imported files. The host keeps
 * it (reading its own feature databases, on its own thread) and builds it
 * with the core's {@code Features.Builder}.
 */
public interface ImportedFeatures {

    /** The index must be (re)built before the next search. */
    boolean indexing();

    /**
     * Features in the current index (0 until the first build). May wait
     * for a lock: the core asks only when it shows the number.
     */
    int indexedCount();
}
