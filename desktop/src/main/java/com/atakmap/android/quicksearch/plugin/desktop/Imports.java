package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.host.ImportedFile;
import com.atakmap.android.quicksearch.plugin.host.KmlReader;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The files the desktop host has imported: its "feature database", the
 * twin of ATAK's imported file overlays. Any thread.
 */
public final class Imports {

    /** The files at one moment. */
    public static final class Snapshot {
        /** Changes whenever a file is opened or closed. */
        public final int version;
        public final List<ImportedFile> files;

        Snapshot(int version, List<ImportedFile> files) {
            this.version = version;
            this.files = files;
        }
    }

    private final List<ImportedFile> files = new ArrayList<>();
    private int version;

    /** Reads a KML or KMZ file and adds it. */
    public ImportedFile open(File f) throws IOException {
        ImportedFile r = KmlReader.read(f);
        add(r);
        return r;
    }

    public synchronized void add(ImportedFile f) {
        files.add(f);
        version++;
    }

    public synchronized void closeAll() {
        for (ImportedFile f : files)
            f.close();
        files.clear();
        version++;
    }

    public synchronized int version() {
        return version;
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(version,
                Collections.unmodifiableList(new ArrayList<>(files)));
    }
}
