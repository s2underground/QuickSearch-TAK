package com.atakmap.android.quicksearch.plugin.atak;

import com.atakmap.android.features.FeatureHierarchyListItem;
import com.atakmap.android.maps.MapItem;
import com.atakmap.android.maps.MapTouchController;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.maps.Marker;
import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.MapControl;
import com.atakmap.android.user.PlacePointTool;
import com.atakmap.android.util.ATAKUtilities;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.map.CameraController;
import com.atakmap.map.layer.feature.FeatureDataStore2;

/** ATAK's map view, self marker and marker placement for the core. */
public final class AtakMapControl implements MapControl {

    /** What an imported feature's {@link Features.Record#ref} holds. */
    public static final class FeatureRef {
        final FeatureDataStore2 db;
        final long fid;

        public FeatureRef(FeatureDataStore2 db, long fid) {
            this.db = db;
            this.fid = fid;
        }
    }

    private final MapView mapView;

    public AtakMapControl(MapView mapView) {
        this.mapView = mapView;
    }

    @Override
    public double[] self() {
        Marker self = mapView.getSelfMarker();
        if (self == null || self.getGroup() == null)
            return null;
        GeoPoint p = self.getPoint();
        if (p == null || !p.isValid())
            return null;
        return new double[] { p.getLatitude(), p.getLongitude() };
    }

    @Override
    public double[] center() {
        GeoPoint c = mapView.getCenterPoint().get();
        return c == null ? null
                : new double[] { c.getLatitude(), c.getLongitude() };
    }

    @Override
    public double metersPerPixel() {
        return mapView.getMapResolution();
    }

    @Override
    public boolean fit(double south, double west, double north,
            double east) {
        return ATAKUtilities.scaleToFit(mapView, new GeoPoint[] {
                new GeoPoint(south, west), new GeoPoint(north, east)
        }, mapView.getWidth(), mapView.getHeight());
    }

    @Override
    public void panTo(double lat, double lon) {
        CameraController.Programmatic.panTo(mapView.getRenderer3(),
                new GeoPoint(lat, lon), true);
    }

    @Override
    public void goTo(Hit hit, boolean openMenu) {
        if (hit.ref instanceof MapItem) {
            MapTouchController.goTo((MapItem) hit.ref, openMenu);
        } else if (hit.ref instanceof Features.Entry) {
            // the same list item the Overlay Manager uses, so tapping a
            // result behaves exactly like tapping it there
            Features.Entry e = (Features.Entry) hit.ref;
            FeatureRef r = (FeatureRef) e.ref;
            new FeatureHierarchyListItem(r.db, r.fid, e.name, e.iconUri,
                    e.iconColor, e.isPoint, e.minX, e.minY, e.maxX, e.maxY)
                    .goTo(openMenu);
        }
    }

    @Override
    public void place(Pin pin) {
        new PlacePointTool.MarkerCreator(new GeoPoint(pin.lat, pin.lon))
                .setType(pin.type)
                .setColor(pin.color)
                .setMetaString("remarks", pin.remarks)
                .showCotDetails(pin.showDetails)
                .placePoint();
    }
}
