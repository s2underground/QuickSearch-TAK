package com.atakmap.android.quicksearch.plugin.core.port;

/**
 * Host service: the items on the map (markers, shapes, routes, contacts)
 * and the groups they sit in. The core decides which are searchable, what
 * is searched and what a result shows.
 */
public interface MapItems {

    /**
     * Visits every group depth first from the root: {@link Visitor#enter}
     * for a group, then {@link Visitor#item} for each of its items, then
     * its child groups the same way, then {@link Visitor#leave}. Nothing
     * is visited if there is no map.
     */
    void walk(Visitor v);

    interface Visitor {
        /** A group begins (its display name; the root group first). */
        void enter(String name, boolean isRoot);

        /** An item of the current group, valid only during this call. */
        void item(Item item);

        /** The current group ends. */
        void leave();
    }

    /**
     * One map item, read on demand: the core asks only for what it needs,
     * in the order it needs it. The host may reuse one object for every
     * item, so the core keeps {@link #ref()} rather than the object.
     */
    interface Item {
        /** Shown on the map now. */
        boolean visible();

        /** False for helper parts the host hides from its own lists. */
        boolean listed();

        String title();

        String callsign();

        String remarks();

        /** The CoT type, or null. */
        String type();

        /** The icon's path in the host's icon sets, or null. */
        String iconPath();

        /** {lat, lon} of a valid position, or null. */
        double[] position();

        /** The host's handle for the item, kept in its search result. */
        Object ref();
    }
}
