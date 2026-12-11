package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.port.MapItems;

import java.util.ArrayList;
import java.util.List;

/**
 * The desktop host's map items: markers in a tree of named groups, as
 * ATAK keeps its map items (the root group, then "Friendly", "Markers"...).
 * Event thread only.
 */
public final class Markers implements MapItems {

    private static final class Group {
        final String name;
        final List<Marker> items = new ArrayList<>();
        final List<Group> children = new ArrayList<>();

        Group(String name) {
            this.name = name;
        }
    }

    private final Group root = new Group("Root");

    /**
     * Adds a marker to a group, made if missing; a path such as
     * "Markers/Pins" names a group inside another.
     */
    public void add(String groupPath, Marker m) {
        Group g = root;
        for (String name : groupPath.split("/")) {
            if (name.isEmpty())
                continue;
            Group child = null;
            for (Group c : g.children)
                if (c.name.equals(name))
                    child = c;
            if (child == null) {
                child = new Group(name);
                g.children.add(child);
            }
            g = child;
        }
        g.items.add(m);
    }

    public boolean remove(Marker m) {
        return remove(root, m);
    }

    private static boolean remove(Group g, Marker m) {
        if (g.items.remove(m))
            return true;
        for (Group c : g.children)
            if (remove(c, m))
                return true;
        return false;
    }

    public boolean contains(Marker m) {
        return all().contains(m);
    }

    /** Every marker, groups depth first. */
    public List<Marker> all() {
        List<Marker> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(Group g, List<Marker> out) {
        out.addAll(g.items);
        for (Group c : g.children)
            collect(c, out);
    }

    public void clear() {
        root.items.clear();
        root.children.clear();
    }

    // ---- MapItems -------------------------------------------------------

    @Override
    public void walk(Visitor v) {
        walk(root, true, v, new View());
    }

    private static void walk(Group g, boolean isRoot, Visitor v, View view) {
        v.enter(g.name, isRoot);
        for (Marker m : g.items) {
            view.m = m;
            v.item(view);
        }
        view.m = null;
        for (Group c : g.children)
            walk(c, false, v, view);
        v.leave();
    }

    /** One object for every item, as the ATAK host does. */
    private static final class View implements Item {
        Marker m;

        @Override
        public boolean visible() {
            return m.visible;
        }

        @Override
        public boolean listed() {
            return m.listed;
        }

        @Override
        public String title() {
            return m.title;
        }

        @Override
        public String callsign() {
            return m.callsign;
        }

        @Override
        public String remarks() {
            return m.remarks;
        }

        @Override
        public String type() {
            return m.type;
        }

        @Override
        public String iconPath() {
            return m.iconPath;
        }

        @Override
        public double[] position() {
            return m.placed() ? new double[] {
                    m.lat, m.lon
            } : null;
        }

        @Override
        public Object ref() {
            return m;
        }
    }
}
