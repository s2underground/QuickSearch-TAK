package com.atakmap.android.quicksearch.plugin.host;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A KML or KMZ file a host has imported. */
public final class ImportedFile {

    /** Its file name. */
    public final String title;
    private final List<Placemark> placemarks = new ArrayList<>();
    private volatile boolean closed;

    ImportedFile(String title) {
        this.title = title;
    }

    void add(Placemark p) {
        placemarks.add(p);
    }

    public List<Placemark> placemarks() {
        return Collections.unmodifiableList(placemarks);
    }

    /** Closed files are gone from the map and the index. */
    public boolean closed() {
        return closed;
    }

    /** The host has closed it (its results now fail to go to). */
    public void close() {
        closed = true;
    }
}
