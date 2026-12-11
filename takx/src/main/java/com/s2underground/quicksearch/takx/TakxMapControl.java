package com.s2underground.quicksearch.takx;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.GeoMath;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.app.QuickSearchApp;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.MapControl;
import com.atakmap.android.quicksearch.plugin.host.Placemark;

import gov.nasa.worldwind.View;
import gov.nasa.worldwind.WorldWindow;
import gov.nasa.worldwind.geom.Sector;
import gov.nasa.worldwind.geom.Vec4;
import gov.tak.api.location.ILocationProviderManager;
import gov.tak.api.maps.coords.GeoPoint;
import gov.tak.api.maps.coords.GeoPointMetaData;
import gov.takx.api.coordinatesystem.RaptorLocation;
import gov.takx.api.globe.IGlobeDelegate;
import gov.takx.api.mapobject.IMapObject;
import gov.takx.api.plugin.app.IAppPluginDelegate;
import gov.takx.api.pointdropper.IPointDropperService;
import gov.takx.api.pointdropper.PointDropperConfiguration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/**
 * The TAK-X globe for the core: your position (a GPS receiver or a fixed
 * location, if TAK-X has one), the view, going to a result and placing
 * the pin as a TAK-X CoT marker.
 *
 * <p>Going to a point zooms in the way going to a coordinate does (an
 * 800 m wide view when zoomed out past 3 m per pixel, else only a pan);
 * a line or area from a file is fitted. A map object is also selected,
 * and its own TAK-X menu opens for a right-click (ATAK: a long press).
 */
class TakxMapControl implements MapControl {

    private static final Logger LOG = LoggerFactory.getLogger(
            TakxMapControl.class);

    private final IAppPluginDelegate delegate;
    private final Supplier<IGlobeDelegate> globe;
    private final Supplier<ILocationProviderManager> locations;
    private final Supplier<IPointDropperService> dropper;
    private final TakxMapItems items;
    private final Runnable cannotPlace;

    TakxMapControl(IAppPluginDelegate delegate,
            Supplier<IGlobeDelegate> globe,
            Supplier<ILocationProviderManager> locations,
            Supplier<IPointDropperService> dropper, TakxMapItems items,
            Runnable cannotPlace) {
        this.delegate = delegate;
        this.globe = globe;
        this.locations = locations;
        this.dropper = dropper;
        this.items = items;
        this.cannotPlace = cannotPlace;
    }

    @Override
    public double[] self() {
        try {
            ILocationProviderManager l = locations.get();
            GeoPointMetaData m = l == null ? null : l.getCurrentLocation();
            GeoPoint p = m == null ? null : m.get();
            return p == null || !p.isValid() ? null : new double[] {
                    p.getLatitude(), p.getLongitude()
            };
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("no position from TAK-X", e);
            return null;
        }
    }

    @Override
    public double[] center() {
        try {
            IGlobeDelegate g = globe.get();
            GeoPoint c = g == null ? null : g.getCenterLocation();
            return c == null || !c.isValid() ? null : new double[] {
                    c.getLatitude(), c.getLongitude()
            };
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("no globe centre", e);
            return null;
        }
    }

    /**
     * Ground metres per pixel at the view's centre; infinite when unknown
     * (going to a point then fits the 800 m view).
     */
    @Override
    public double metersPerPixel() {
        try {
            WorldWindow w = window();
            View v = w == null ? null : w.getView();
            if (v == null)
                return Double.POSITIVE_INFINITY;
            Vec4 eye = v.getCurrentEyePoint();
            Vec4 c = v.getCenterPoint();
            double d = eye != null && c != null ? eye.distanceTo3(c)
                    : v.getCurrentEyePosition().getElevation();
            double mpp = v.computePixelSizeAtDistance(d);
            return mpp > 0 ? mpp : Double.POSITIVE_INFINITY;
        } catch (RuntimeException | LinkageError e) {
            return Double.POSITIVE_INFINITY;
        }
    }

    @Override
    public boolean fit(double south, double west, double north,
            double east) {
        IGlobeDelegate g = globe.get();
        if (g == null || east < west || south > north)
            return false;
        try {
            g.goTo(Sector.fromDegrees(south, north, west, east));
            return true;
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("could not fit the view", e);
            return false;
        }
    }

    @Override
    public void panTo(double lat, double lon) {
        IGlobeDelegate g = globe.get();
        if (g == null)
            return;
        try {
            g.centerOn(new RaptorLocation(lat, lon));
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("could not pan", e);
        }
    }

    @Override
    public void goTo(Hit hit, boolean openMenu) {
        try {
            if (hit.ref instanceof IMapObject)
                goTo((IMapObject) hit.ref, openMenu);
            else if (hit.ref instanceof Features.Entry)
                goTo((Features.Entry) hit.ref);
            else
                throw new IllegalArgumentException("not a TAK-X result");
        } catch (LinkageError e) {
            throw new IllegalStateException(e);
        }
    }

    private void goTo(IMapObject o, boolean openMenu) {
        if (!items.exists(o))
            throw new IllegalStateException("map object removed");
        GeoPoint p = o.getLocation();
        if (p != null && p.isValid())
            closeIn(p.getLatitude(), p.getLongitude());
        delegate.selectMapObject(o.getUid());
        if (openMenu && p != null && p.isValid()) {
            IGlobeDelegate g = globe.get();
            if (g != null)
                delegate.getMapObjectController(o).ifPresent(c -> c
                        .createPopupMenu(g, new RaptorLocation(
                                p.getLatitude(), p.getLongitude())));
        }
    }

    private void goTo(Features.Entry e) {
        Placemark p = (Placemark) e.ref;
        if (p.file.closed())
            throw new IllegalStateException(p.file.title + " closed");
        if (e.isPoint || e.minX == e.maxX && e.minY == e.maxY
                || !fit(e.minY, e.minX, e.maxY, e.maxX))
            closeIn((e.minY + e.maxY) / 2, (e.minX + e.maxX) / 2);
    }

    /** As the core goes to a coordinate. */
    private void closeIn(double lat, double lon) {
        if (metersPerPixel() > QuickSearchApp.ZOOM_IN_IF_COARSER_THAN) {
            double h = QuickSearchApp.COORD_VIEW_HALF_WIDTH_M;
            double[] sw = GeoMath.offset(lat, lon, -h, -h);
            double[] ne = GeoMath.offset(lat, lon, h, h);
            if (fit(sw[0], sw[1], ne[0], ne[1]))
                return;
        }
        panTo(lat, lon);
    }

    /**
     * A TAK-X CoT marker with the pin's type, colour and remarks (TAK-X
     * sends the colour as ATAK does, from the "color" value). TAK-X names
     * it the way it names CoT points.
     */
    @Override
    public void place(Pin pin) {
        IPointDropperService d = dropper.get();
        if (d == null) {
            cannotPlace.run();
            return;
        }
        try {
            PointDropperConfiguration c = dropOf(pin.type).useCotNamer()
                    .initializer(o -> mark(o, pin)).build();
            IMapObject o = d.dropPoint(c, new RaptorLocation(pin.lat,
                    pin.lon));
            if (o != null && !pin.remarks.equals(o.getRemarks())) {
                mark(o, pin);
                delegate.commitUpdates(o);
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("could not place the pin", e);
            cannotPlace.run();
        }
    }

    /**
     * TAK-X's drop builder for a CoT type. TAK-X fills in the builder's
     * icon set manager as it makes one; the tests stand in for that here.
     */
    PointDropperConfiguration.Builder dropOf(String cotType) {
        return PointDropperConfiguration.builder(cotType);
    }

    private static void mark(IMapObject o, Pin pin) {
        o.setRemarks(pin.remarks);
        o.setMetaInteger("color", pin.color);
    }

    /**
     * The globe's WorldWind window, as WorldWind's own interface (TAK-X's
     * type also extends JOGL types this plugin doesn't compile against).
     */
    private WorldWindow window() {
        IGlobeDelegate g = globe.get();
        Object w = g == null ? null : g.getWorldWindow();
        return w instanceof WorldWindow ? (WorldWindow) w : null;
    }
}
