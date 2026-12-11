package com.atakmap.android.quicksearch.plugin.atak;

import com.atakmap.android.maps.MapGroup;
import com.atakmap.android.maps.MapItem;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.PointMapItem;
import com.atakmap.android.maps.Shape;
import com.atakmap.android.quicksearch.plugin.core.port.MapItems;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.coremap.maps.coords.GeoPointMetaData;

/**
 * ATAK's map groups and items for the core's search. Runs on the UI
 * thread; map items are few enough that walking them is instant.
 */
public final class AtakMapItems implements MapItems {

    private final MapView mapView;

    public AtakMapItems(MapView mapView) {
        this.mapView = mapView;
    }

    @Override
    public void walk(Visitor v) {
        if (mapView == null)
            return;
        MapGroup root = mapView.getRootGroup();
        if (root == null)
            return;
        walk(root, root, v, new ItemView());
    }

    private static void walk(MapGroup group, MapGroup root, Visitor v,
            ItemView view) {
        v.enter(group.getFriendlyName(), group == root);
        for (MapItem item : group.getItems()) {
            view.item = item;
            v.item(view);
        }
        view.item = null;
        for (MapGroup child : group.getChildGroups())
            walk(child, root, v, view);
        v.leave();
    }

    /** One reusable view of the current item. */
    private static final class ItemView implements MapItems.Item {
        MapItem item;

        @Override
        public boolean visible() {
            return item != null && item.getVisible();
        }

        @Override
        public boolean listed() {
            // the item's own flag; on a group it means something else
            return item.getMetaBoolean("addToObjList", true);
        }

        @Override
        public String title() {
            return item.getTitle();
        }

        @Override
        public String callsign() {
            return item.getMetaString("callsign", null);
        }

        @Override
        public String remarks() {
            return item.getMetaString("remarks", null);
        }

        @Override
        public String type() {
            return item.getType();
        }

        @Override
        public String iconPath() {
            return item.getMetaString("iconsetpath", null);
        }

        @Override
        public double[] position() {
            GeoPoint p = null;
            if (item instanceof PointMapItem) {
                p = ((PointMapItem) item).getPoint();
            } else if (item instanceof Shape) {
                GeoPointMetaData c = ((Shape) item).getCenter();
                if (c != null)
                    p = c.get();
            }
            return p != null && p.isValid()
                    ? new double[] { p.getLatitude(), p.getLongitude() }
                    : null;
        }

        @Override
        public Object ref() {
            return item;
        }
    }
}
