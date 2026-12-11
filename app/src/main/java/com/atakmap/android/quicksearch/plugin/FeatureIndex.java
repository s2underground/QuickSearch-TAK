package com.atakmap.android.quicksearch.plugin;

import android.widget.BaseAdapter;

import com.atakmap.android.features.FeatureDataStoreHierarchyListItem;
import com.atakmap.android.features.FeatureDataStoreMapOverlay;
import com.atakmap.android.features.FeatureHierarchyListItem;
import com.atakmap.android.hierarchy.HierarchyListFilter;
import com.atakmap.android.hierarchy.HierarchyListItem;
import com.atakmap.android.hierarchy.action.Actions;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.overlay.MapOverlay;
import com.atakmap.android.overlay.MapOverlayParent;
import com.atakmap.android.quicksearch.plugin.atak.AtakMapControl;
import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.port.ImportedFeatures;
import com.atakmap.coremap.log.Log;
import com.atakmap.map.layer.feature.AttributeSet;
import com.atakmap.map.layer.feature.Feature;
import com.atakmap.map.layer.feature.FeatureCursor;
import com.atakmap.map.layer.feature.FeatureDataStore2;
import com.atakmap.map.layer.feature.FeatureDefinition2;
import com.atakmap.map.layer.feature.FeatureSet;
import com.atakmap.map.layer.feature.FeatureSetCursor;
import com.atakmap.map.layer.feature.geometry.Envelope;
import com.atakmap.map.layer.feature.geometry.Geometry;
import com.atakmap.map.layer.feature.geometry.GeometryCollection;
import com.atakmap.map.layer.feature.geometry.LineString;
import com.atakmap.map.layer.feature.geometry.Point;
import com.atakmap.map.layer.feature.geometry.Polygon;
import com.atakmap.map.layer.feature.style.Style;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Searchable index of features in imported files: KML/KMZ, shapefiles, GPX,
 * GeoJSON and anything else ATAK lists under File Overlays.
 *
 * ATAK keeps those features in a feature database, not as map items, and
 * its query API only filters by feature name. To also search descriptions
 * and data fields, this reads every visible feature once into the core's
 * index ({@link Features.Builder}, which decides what is kept) and rebuilds
 * when the database reports a change (import, delete, visibility toggle).
 *
 * Threading: {@link #refreshSources(MapView)} runs on the UI thread; building
 * runs on the caller's background thread.
 */
final class FeatureIndex implements ImportedFeatures,
        FeatureDataStore2.OnDataStoreContentChangedListener {

    private static final String TAG = "QuickSearch.FeatureIndex";

    /** One imported database, as found through the File Overlays list. */
    private static final class Source {
        final FeatureDataStore2 db;
        // feature set type ("KML", "SHP", ...) -> overlay title and icon
        final Map<String, String> typeTitles = new HashMap<>();
        final Map<String, String> typeIcons = new HashMap<>();

        Source(FeatureDataStore2 db) {
            this.db = db;
        }
    }

    // UI thread only
    private final Map<MapOverlay, Source> overlaySources = new IdentityHashMap<>();

    // guarded by this
    private final Map<FeatureDataStore2, Source> sources = new IdentityHashMap<>();
    private List<Features.Entry> entries = Collections.emptyList();
    private volatile boolean dirty = true;
    private int lastIndexedCount;

    // ---- UI thread ------------------------------------------------------

    /**
     * Find the feature databases behind the File Overlays list. Cheap after
     * the first call; new overlays (a new file type imported) are picked up.
     */
    void refreshSources(MapView mapView) {
        List<FeatureDataStoreMapOverlay> found = new ArrayList<>();
        collect(mapView.getMapOverlayManager().getOverlays(), found, 0);

        boolean changed = false;
        Map<FeatureDataStore2, Source> next = new IdentityHashMap<>();
        for (FeatureDataStoreMapOverlay overlay : found) {
            Source src = overlaySources.get(overlay);
            if (src == null) {
                src = describe(overlay);
                if (src == null)
                    continue;
                overlaySources.put(overlay, src);
                changed = true;
            }
            // fresh objects each time, so the background thread never sees
            // a map that is still being filled in
            Source merged = next.get(src.db);
            if (merged == null) {
                merged = new Source(src.db);
                next.put(src.db, merged);
            }
            merged.typeTitles.putAll(src.typeTitles);
            merged.typeIcons.putAll(src.typeIcons);
        }

        synchronized (this) {
            for (FeatureDataStore2 db : next.keySet()) {
                if (!sources.containsKey(db)) {
                    db.addOnDataStoreContentChangedListener(this);
                    changed = true;
                }
            }
            for (FeatureDataStore2 db : sources.keySet()) {
                if (!next.containsKey(db)) {
                    db.removeOnDataStoreContentChangedListener(this);
                    changed = true;
                }
            }
            sources.clear();
            sources.putAll(next);
        }
        if (changed)
            dirty = true;
    }

    private static void collect(Collection<MapOverlay> overlays,
            List<FeatureDataStoreMapOverlay> out, int depth) {
        if (overlays == null || depth > 4)
            return;
        for (MapOverlay o : overlays) {
            if (o instanceof FeatureDataStoreMapOverlay)
                out.add((FeatureDataStoreMapOverlay) o);
            else if (o instanceof MapOverlayParent)
                collect(((MapOverlayParent) o).getOverlays(), out, depth + 1);
        }
    }

    /** Learn the database, title and icon behind one File Overlays entry. */
    private static Source describe(FeatureDataStoreMapOverlay overlay) {
        try {
            // no adapter: the list model then registers no change listener
            HierarchyListItem li = overlay.getListModel((BaseAdapter) null,
                    Actions.ACTION_GOTO, (HierarchyListFilter) null);
            if (!(li instanceof FeatureDataStoreHierarchyListItem))
                return null;
            FeatureDataStoreHierarchyListItem fli = (FeatureDataStoreHierarchyListItem) li;
            Source src = new Source(fli.getFeatureDatabase());
            FeatureDataStore2.FeatureQueryParameters p = fli
                    .getFeatureQueryParams();
            if (p != null && p.featureSetFilter != null
                    && p.featureSetFilter.types != null) {
                for (String type : p.featureSetFilter.types) {
                    src.typeTitles.put(type, overlay.getName());
                    src.typeIcons.put(type, fli.getIconUri());
                }
            }
            return src;
        } catch (RuntimeException e) {
            Log.w(TAG, "could not read overlay " + overlay.getName(), e);
            return null;
        }
    }

    // ---- background thread ----------------------------------------------

    /** Features in the current index (0 until the first build). */
    @Override
    public synchronized int indexedCount() {
        return lastIndexedCount;
    }

    @Override
    public boolean indexing() {
        return dirty;
    }

    /**
     * Only the single search thread calls this. The build itself runs
     * without holding the lock, so the UI thread is never blocked by it.
     */
    List<Features.Entry> ensureBuilt() {
        List<Source> srcs;
        synchronized (this) {
            if (!dirty)
                return entries;
            dirty = false; // changes during the build set it again
            srcs = new ArrayList<>(sources.values());
        }
        List<Features.Entry> built = build(srcs);
        synchronized (this) {
            entries = built;
            lastIndexedCount = built.size();
        }
        return built;
    }

    private static List<Features.Entry> build(List<Source> srcs) {
        Features.Builder index = new Features.Builder();
        long start = System.currentTimeMillis();

        for (Source src : srcs) {
            Map<Long, FeatureSet> sets = featureSets(src.db);

            FeatureDataStore2.FeatureQueryParameters params = new FeatureDataStore2.FeatureQueryParameters();
            params.visibleOnly = true;
            params.limit = index.remaining();
            if (params.limit <= 0)
                break;

            FeatureCursor cursor = null;
            try {
                cursor = src.db.queryFeatures(params);
                while (cursor.moveToNext()) {
                    Feature f = cursor.get();
                    if (f == null)
                        continue;
                    if (!index.add(record(src, sets, f)))
                        break;
                }
            } catch (Exception e) {
                Log.w(TAG, "error indexing " + src.db.getUri(), e);
            } finally {
                if (cursor != null)
                    cursor.close();
            }
        }
        List<Features.Entry> out = index.entries();
        Log.d(TAG, "indexed " + out.size() + " features in "
                + (System.currentTimeMillis() - start) + " ms");
        return out;
    }

    /** What the core needs to know about one feature. */
    private static Features.Record record(Source src,
            Map<Long, FeatureSet> sets, Feature f) {
        Features.Record r = new Features.Record();
        r.name = f.getName();
        r.attributes = attributes(f.getAttributes());
        Geometry geom = f.getGeometry();
        r.geometry = geometryOf(geom);
        Envelope env = geom == null ? null : geom.getEnvelope();
        if (env != null) {
            r.minX = env.minX;
            r.minY = env.minY;
            r.maxX = env.maxX;
            r.maxY = env.maxY;
        }
        FeatureSet set = sets.get(f.getFeatureSetId());
        r.setName = set == null ? null : set.getName();
        r.setType = set == null ? null : set.getType();
        r.sourceTitle = r.setType == null ? null
                : src.typeTitles.get(r.setType);
        r.typeIcon = r.setType == null ? null : src.typeIcons.get(r.setType);
        Style style = f.getStyle();
        r.styleIcon = FeatureHierarchyListItem.iconUriFromStyle(style);
        r.styleColor = FeatureHierarchyListItem.colorFromStyle(style);
        r.ref = new AtakMapControl.FeatureRef(src.db, f.getId());
        return r;
    }

    private static Features.Geometry geometryOf(Geometry g) {
        if (g == null)
            return null;
        if (g instanceof Point)
            return Features.Geometry.POINT;
        if (g instanceof LineString)
            return Features.Geometry.LINE;
        if (g instanceof Polygon)
            return Features.Geometry.POLYGON;
        if (g instanceof GeometryCollection)
            return Features.Geometry.COLLECTION;
        return Features.Geometry.OTHER;
    }

    private static Map<Long, FeatureSet> featureSets(FeatureDataStore2 db) {
        Map<Long, FeatureSet> sets = new HashMap<>();
        FeatureSetCursor c = null;
        try {
            c = db.queryFeatureSets(
                    new FeatureDataStore2.FeatureSetQueryParameters());
            while (c.moveToNext()) {
                FeatureSet s = c.get();
                if (s != null)
                    sets.put(s.getId(), s);
            }
        } catch (Exception e) {
            Log.w(TAG, "error reading feature sets", e);
        } finally {
            if (c != null)
                c.close();
        }
        return sets;
    }

    /** Text-like attribute values as text (the core's rule), in order. */
    private static Map<String, String> attributes(AttributeSet a) {
        Map<String, String> out = new LinkedHashMap<>();
        if (a == null)
            return out;
        Set<String> names = a.getAttributeNames();
        if (names == null)
            return out;
        for (String key : names) {
            try {
                Class<?> t = a.getAttributeType(key);
                Object value = null;
                if (t == String.class)
                    value = a.getStringAttribute(key);
                else if (t == Integer.TYPE || t == Integer.class)
                    value = a.getIntAttribute(key);
                else if (t == Long.TYPE || t == Long.class)
                    value = a.getLongAttribute(key);
                else if (t == Double.TYPE || t == Double.class)
                    value = a.getDoubleAttribute(key);
                else if (t == String[].class)
                    value = a.getStringArrayAttribute(key);
                String v = Features.attributeText(value);
                if (v != null)
                    out.put(key, v);
            } catch (RuntimeException ignored) {
                // skip attributes that fail to read
            }
        }
        return out;
    }

    void dispose() {
        synchronized (this) {
            for (FeatureDataStore2 db : sources.keySet())
                db.removeOnDataStoreContentChangedListener(this);
            sources.clear();
            entries = Collections.emptyList();
        }
        overlaySources.clear();
    }

    // ---- change notifications (any thread) ------------------------------

    @Override
    public void onDataStoreContentChanged(FeatureDataStore2 dataStore) {
        dirty = true;
    }

    @Override
    public void onFeatureInserted(FeatureDataStore2 dataStore, long fid,
            FeatureDefinition2 def, long version) {
        dirty = true;
    }

    @Override
    public void onFeatureUpdated(FeatureDataStore2 dataStore, long fid,
            int modificationMask, String name, Geometry geom, Style style,
            AttributeSet attribs, int attribsUpdateType) {
        dirty = true;
    }

    @Override
    public void onFeatureDeleted(FeatureDataStore2 dataStore, long fid) {
        dirty = true;
    }

    @Override
    public void onFeatureVisibilityChanged(FeatureDataStore2 dataStore,
            long fid, boolean visible) {
        dirty = true;
    }
}
