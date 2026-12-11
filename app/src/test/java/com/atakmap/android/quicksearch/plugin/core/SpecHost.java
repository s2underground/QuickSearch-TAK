package com.atakmap.android.quicksearch.plugin.core;

import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Feature;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.FeatureSet;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Group;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.MapState;
import com.atakmap.android.quicksearch.plugin.core.AtakLayerSpec.Source;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.ImportedFeatures;
import com.atakmap.android.quicksearch.plugin.core.port.Log;
import com.atakmap.android.quicksearch.plugin.core.port.MapControl;
import com.atakmap.android.quicksearch.plugin.core.port.MapItems;
import com.atakmap.android.quicksearch.plugin.core.port.Pane;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Refactor step 5: a test host that gives the core the same map, files
 * and map view as {@link AtakLayerSpec}'s model of ATAK, and records what
 * the core asks the host to do. It does what the ATAK host classes do
 * (AtakMapItems, FeatureIndex, AtakMapControl, SearchPane), over the
 * spec's records instead of ATAK's objects.
 */
final class SpecHost {

    private SpecHost() {
    }

    /** The spec's groups and items, walked as AtakMapItems walks ATAK's. */
    static final class Items implements MapItems {
        final MapState map;

        Items(MapState map) {
            this.map = map;
        }

        @Override
        public void walk(Visitor v) {
            walk(map.root, true, v);
        }

        private static void walk(Group g, boolean isRoot, Visitor v) {
            v.enter(g.name, isRoot);
            for (final AtakLayerSpec.Item it : g.items) {
                v.item(new Item() {
                    @Override
                    public boolean visible() {
                        return it.visible;
                    }

                    @Override
                    public boolean listed() {
                        return it.addToObjList;
                    }

                    @Override
                    public String title() {
                        return it.title;
                    }

                    @Override
                    public String callsign() {
                        return it.callsign;
                    }

                    @Override
                    public String remarks() {
                        return it.remarks;
                    }

                    @Override
                    public String type() {
                        return it.type;
                    }

                    @Override
                    public String iconPath() {
                        return it.iconsetpath;
                    }

                    @Override
                    public double[] position() {
                        return it.hasPoint ? new double[] { it.lat, it.lon }
                                : null;
                    }

                    @Override
                    public Object ref() {
                        return it;
                    }
                });
            }
            for (Group c : g.children)
                walk(c, false, v);
            v.leave();
        }
    }

    /**
     * The core's index over the spec's files, read the way FeatureIndex
     * reads ATAK's databases (visible features only, the query limit
     * counting every row returned).
     */
    static List<Features.Entry> index(List<Source> srcs, int maxFeatures,
            long maxText) {
        Features.Builder b = new Features.Builder(maxFeatures, maxText);
        for (Source src : srcs) {
            Map<Long, FeatureSet> sets = new LinkedHashMap<>();
            for (FeatureSet s : src.sets)
                sets.put(s.id, s);
            int limit = b.remaining();
            if (limit <= 0)
                break;
            int returned = 0;
            for (Feature f : src.features) {
                if (!f.visible)
                    continue;
                if (returned++ >= limit)
                    break;
                if (!b.add(record(src, sets, f)))
                    break;
            }
        }
        return b.entries();
    }

    static List<Features.Entry> index(List<Source> srcs) {
        return index(srcs, Features.MAX_FEATURES, Features.MAX_TEXT_CHARS);
    }

    private static Features.Record record(Source src,
            Map<Long, FeatureSet> sets, Feature f) {
        Features.Record r = new Features.Record();
        r.name = f.name;
        Map<String, String> attrs = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : f.attrs.entrySet()) {
            String v = Features.attributeText(e.getValue());
            if (v != null)
                attrs.put(e.getKey(), v);
        }
        r.attributes = attrs;
        switch (f.geom) {
            case POINT:
                r.geometry = Features.Geometry.POINT;
                break;
            case LINE:
                r.geometry = Features.Geometry.LINE;
                break;
            case POLYGON:
                r.geometry = Features.Geometry.POLYGON;
                break;
            case COLLECTION:
                r.geometry = Features.Geometry.COLLECTION;
                break;
            case OTHER:
                r.geometry = Features.Geometry.OTHER;
                break;
            default:
                r.geometry = null;
        }
        if (r.geometry != null) {
            r.minX = f.minX;
            r.minY = f.minY;
            r.maxX = f.maxX;
            r.maxY = f.maxY;
        }
        FeatureSet set = sets.get(f.setId);
        r.setName = set == null ? null : set.name;
        r.setType = set == null ? null : set.type;
        r.sourceTitle = r.setType == null ? null
                : src.typeTitles.get(r.setType);
        r.typeIcon = r.setType == null ? null : src.typeIcons.get(r.setType);
        r.styleIcon = f.styleIcon;
        r.styleColor = f.styleColor;
        r.ref = f;
        return r;
    }

    /** Everything the core asked the host to do, in order. */
    static final class Recorder implements MapControl, Pane, Log,
            ImportedFeatures {
        final MapState map;
        final List<String> calls = new ArrayList<>();
        double metersPerPixel = 1;
        boolean fitWorks = true;
        boolean goToFails;
        int indexedCount;
        int indexedCountReads;
        Pin placed;

        Recorder(MapState map) {
            this.map = map;
        }

        @Override
        public double[] self() {
            // AtakMapControl: a self marker in a group with a valid point
            AtakLayerSpec.Item s = map.self;
            return s != null && s.hasPoint && map.selfValid
                    ? new double[] { s.lat, s.lon } : null;
        }

        @Override
        public double[] center() {
            return new double[] { map.centerLat, map.centerLon };
        }

        @Override
        public double metersPerPixel() {
            return metersPerPixel;
        }

        @Override
        public boolean fit(double south, double west, double north,
                double east) {
            calls.add("fit sw " + Golden.ll(south, west) + " ne "
                    + Golden.ll(north, east));
            return fitWorks;
        }

        @Override
        public void panTo(double lat, double lon) {
            calls.add("pan to " + Golden.ll(lat, lon));
        }

        @Override
        public void goTo(Hit hit, boolean openMenu) {
            calls.add("go to " + hit.name + (openMenu ? " + menu" : ""));
            if (goToFails)
                throw new IllegalStateException("gone");
        }

        @Override
        public void place(Pin pin) {
            placed = pin;
            calls.add("place");
        }

        @Override
        public void hideKeyboard() {
            calls.add("hide keyboard");
        }

        @Override
        public void searchAgain() {
            calls.add("search again");
        }

        @Override
        public void searchAgainSoon() {
            calls.add("search again soon");
        }

        @Override
        public void warn(String message, Throwable t) {
            calls.add("log: " + message);
        }

        @Override
        public boolean indexing() {
            return !map.indexBuilt;
        }

        @Override
        public int indexedCount() {
            indexedCountReads++;
            return indexedCount;
        }
    }
}
