package com.s2underground.quicksearch.takx;

import com.atakmap.android.quicksearch.plugin.core.port.MapItems;

import gov.tak.api.maps.coords.GeoPoint;
import gov.takx.api.mapobject.IFileMapObject;
import gov.takx.api.mapobject.IMapObject;
import gov.takx.api.mapobject.IMapObjectManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * TAK-X's map objects (markers, contacts, shapes, routes) as the core's
 * {@link MapItems}. TAK-X keeps one flat list with a group name on each
 * object, so the walk is the root, then one group per name (sorted), with
 * its objects. Imported files are left out: {@link TakxFiles} searches
 * what is inside them.
 */
final class TakxMapItems implements MapItems {

    private static final Logger LOG = LoggerFactory.getLogger(
            TakxMapItems.class);
    /** The root group's name (not part of any path). */
    static final String ROOT = "TAK-X";
    /** The group of objects without one. */
    static final String UNGROUPED = "Map Items";

    private final Supplier<IMapObjectManager> objects;
    private boolean warned;

    TakxMapItems(Supplier<IMapObjectManager> objects) {
        this.objects = objects;
    }

    /** Every map object now, copied (TAK-X may change its list meanwhile). */
    List<IMapObject> snapshot() {
        IMapObjectManager m = objects.get();
        if (m == null)
            return new ArrayList<>();
        for (int tries = 0; tries < 3; tries++) {
            try {
                return new ArrayList<>(m.getMapObjects());
            } catch (ConcurrentModificationException e) {
                // changed while copying: try again
            }
        }
        return new ArrayList<>();
    }

    /** Whether TAK-X still has this object. */
    boolean exists(IMapObject o) {
        IMapObjectManager m = objects.get();
        if (m == null)
            return false;
        try {
            return m.getMapObject(o.getUid()) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public void walk(Visitor v) {
        Map<String, List<IMapObject>> groups = new TreeMap<>(
                String.CASE_INSENSITIVE_ORDER);
        for (IMapObject o : snapshot()) {
            if (o instanceof IFileMapObject)
                continue;
            String g = text(() -> o.getGroupName());
            if (g == null || g.trim().isEmpty())
                g = UNGROUPED;
            groups.computeIfAbsent(g, k -> new ArrayList<>()).add(o);
        }
        View view = new View();
        v.enter(ROOT, true);
        for (Map.Entry<String, List<IMapObject>> e : groups.entrySet()) {
            v.enter(e.getKey(), false);
            for (IMapObject o : e.getValue()) {
                view.o = o;
                v.item(view);
            }
            view.o = null;
            v.leave();
        }
        v.leave();
    }

    private String text(Supplier<String> s) {
        try {
            return s.get();
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn("could not read a TAK-X map object", e);
            }
            return null;
        }
    }

    /** One object, read on demand; reused for every object. */
    private final class View implements Item {
        IMapObject o;

        @Override
        public boolean visible() {
            try {
                return o.isVisible();
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }

        /** As TAK-X's Explorer lists it (ATAK: addToObjList). */
        @Override
        public boolean listed() {
            try {
                return o.shouldShowInExplorer() && !o.isTransient();
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }

        @Override
        public String title() {
            String n = text(() -> o.getName());
            return n != null && !n.trim().isEmpty() ? n
                    : text(() -> o.getTitle());
        }

        @Override
        public String callsign() {
            return text(() -> o.getMetaString("callsign", null));
        }

        @Override
        public String remarks() {
            return text(() -> o.getRemarks());
        }

        @Override
        public String type() {
            return text(() -> o.getCotType());
        }

        @Override
        public String iconPath() {
            return text(() -> {
                URI u = o.getIconImageURI();
                return u == null ? null : u.getPath();
            });
        }

        @Override
        public double[] position() {
            try {
                GeoPoint p = o.getLocation();
                if (p == null || !p.isValid())
                    return null;
                return new double[] {
                        p.getLatitude(), p.getLongitude()
                };
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        @Override
        public Object ref() {
            return o;
        }
    }
}
