package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.overlay.Pin;
import com.atakmap.android.quicksearch.plugin.core.port.MapControl;
import com.atakmap.android.quicksearch.plugin.host.Placemark;

/**
 * The desktop host's map for the core: its view, your position (a
 * computer has no GPS: none until you set one) and placing pins. Event
 * thread only.
 *
 * <p>Going to a result is the desktop's own choice, as ATAK's go-to is
 * ATAK's: it centres on a marker or point (zooming in to
 * {@link #CLOSE_MPP} if further out) and fits a line or area; a result
 * whose marker or file is gone throws, as the port allows.
 */
public final class DesktopMap implements MapControl {

    /** Going to a point zooms in to at least this (metres per pixel). */
    static final double CLOSE_MPP = 2.0;
    /** The group pins are placed in. */
    static final String PIN_GROUP = "Markers";

    /** What the window does when the map changes. */
    public interface Listener {
        /** Redraw. */
        void changed();

        /** Show a marker's or placemark's menu. */
        void openMenu(Object what);
    }

    private final Viewport view;
    private final Markers markers;
    private final Listener listener;
    private double[] self;
    private Object selected;
    private int pins;

    public DesktopMap(Viewport view, Markers markers, Listener listener) {
        this.view = view;
        this.markers = markers;
        this.listener = listener;
    }

    public Viewport view() {
        return view;
    }

    /** Your position, or null for none. */
    public void setSelf(double[] latLon) {
        self = latLon == null ? null : latLon.clone();
        listener.changed();
    }

    /** The marker or placemark last gone to, or null. */
    public Object selected() {
        return selected;
    }

    public void select(Object what) {
        selected = what;
        listener.changed();
    }

    // ---- MapControl -----------------------------------------------------

    @Override
    public double[] self() {
        return self == null ? null : self.clone();
    }

    @Override
    public double[] center() {
        return view.center();
    }

    @Override
    public double metersPerPixel() {
        return view.metersPerPixel();
    }

    @Override
    public boolean fit(double south, double west, double north,
            double east) {
        boolean ok = view.fit(south, west, north, east);
        listener.changed();
        return ok;
    }

    @Override
    public void panTo(double lat, double lon) {
        view.center(lat, lon);
        listener.changed();
    }

    @Override
    public void goTo(Hit hit, boolean openMenu) {
        Object what = hit.ref;
        if (what instanceof Marker) {
            Marker m = (Marker) what;
            if (!markers.contains(m))
                throw new IllegalStateException("marker removed");
            closeIn(m.lat, m.lon);
        } else if (what instanceof Features.Entry) {
            Features.Entry e = (Features.Entry) what;
            Placemark p = (Placemark) e.ref;
            if (p.file.closed())
                throw new IllegalStateException(p.file.title + " closed");
            what = p;
            if (e.isPoint || e.minX == e.maxX && e.minY == e.maxY
                    || !view.fit(e.minY, e.minX, e.maxY, e.maxX))
                closeIn((e.minY + e.maxY) / 2, (e.minX + e.maxX) / 2);
        } else {
            throw new IllegalArgumentException("not a desktop result");
        }
        selected = what;
        listener.changed();
        if (openMenu)
            listener.openMenu(what);
    }

    private void closeIn(double lat, double lon) {
        view.center(lat, lon);
        if (view.metersPerPixel() > CLOSE_MPP)
            view.setMetersPerPixel(CLOSE_MPP);
    }

    /** Pins are named "Pin 1", "Pin 2"... (the desktop's own naming). */
    @Override
    public void place(Pin pin) {
        Marker m = new Marker("Pin " + ++pins, null, pin.remarks, pin.type,
                null, pin.lat, pin.lon, pin.color, true, true);
        markers.add(PIN_GROUP, m);
        listener.changed();
        if (pin.showDetails)
            listener.openMenu(m);
    }
}
