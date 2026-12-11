package com.s2underground.quicksearch.takx;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.host.ImportedFile;
import com.atakmap.android.quicksearch.plugin.host.KmlFeatures;
import com.atakmap.android.quicksearch.plugin.host.KmlReader;
import com.atakmap.android.quicksearch.plugin.swing.FeatureSource;

import gov.takx.api.filesystem.IVFSFile;
import gov.takx.api.mapobject.IFileMapObject;
import gov.takx.api.mapobject.IMapObject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The KML and KMZ files imported into TAK-X, as QuickSearch's index of
 * imported features. TAK-X lists each imported file as a file map object;
 * TAK-X's own KML layers can't be read back feature by feature, so the
 * files are read with QuickSearch's {@link KmlReader} (on the pane's
 * background thread) and indexed by the core.
 */
final class TakxFiles implements FeatureSource {

    private static final Logger LOG = LoggerFactory.getLogger(
            TakxFiles.class);

    /** One file as listed: where it is and which version. */
    private static final class Listed {
        final File file;
        final String key;

        Listed(File file) {
            this.file = file;
            this.key = file.getAbsolutePath() + "|" + file.lastModified()
                    + "|" + file.length();
        }
    }

    private final TakxMapItems objects;
    private volatile List<Listed> listed = Collections.emptyList();
    private volatile List<String> builtKeys;
    private List<Features.Entry> index = Collections.emptyList();
    private List<ImportedFile> read = Collections.emptyList();

    TakxFiles(TakxMapItems objects) {
        this.objects = objects;
    }

    /** Event thread: which KML / KMZ files TAK-X has now. */
    @Override
    public void refreshSources() {
        List<Listed> now = new ArrayList<>();
        for (IMapObject o : objects.snapshot()) {
            if (!(o instanceof IFileMapObject))
                continue;
            try {
                IVFSFile v = ((IFileMapObject) o).getVfsFile();
                File f = v == null ? null : v.getFile();
                if (f == null)
                    continue;
                String n = f.getName().toLowerCase(Locale.ROOT);
                if ((n.endsWith(".kml") || n.endsWith(".kmz")) && f.isFile())
                    now.add(new Listed(f));
            } catch (RuntimeException | LinkageError e) {
                LOG.debug("could not read an imported file's path", e);
            }
        }
        listed = now;
    }

    @Override
    public boolean indexing() {
        return !keys(listed).equals(builtKeys);
    }

    @Override
    public synchronized int indexedCount() {
        return index.size();
    }

    @Override
    public synchronized List<Features.Entry> ensureBuilt() {
        List<Listed> want = listed;
        List<String> keys = keys(want);
        if (keys.equals(builtKeys))
            return index;
        for (ImportedFile f : read)
            f.close(); // results from them now fail to go to
        List<ImportedFile> files = new ArrayList<>();
        for (Listed l : want) {
            try {
                files.add(KmlReader.read(l.file));
            } catch (IOException | RuntimeException e) {
                LOG.warn("QuickSearch could not read {}", l.file, e);
            }
        }
        read = files;
        index = KmlFeatures.index(files);
        builtKeys = keys;
        return index;
    }

    private static List<String> keys(List<Listed> l) {
        List<String> out = new ArrayList<>();
        for (Listed x : l)
            out.add(x.key);
        return out;
    }
}
