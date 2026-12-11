package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.host.ImportedFile;
import com.atakmap.android.quicksearch.plugin.host.Placemark;
import com.atakmap.android.quicksearch.plugin.swing.Symbols;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.Locale;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/**
 * The desktop host's map: no tiles (it works offline), a latitude /
 * longitude grid with the markers, your position and the imported files'
 * placemarks drawn on it. Drag to pan, wheel to zoom, double-click to
 * zoom in, click a marker or point for its menu, right-click the map for
 * the map menu.
 */
final class MapPanel extends JComponent {

    private static final long serialVersionUID = 1L;

    static final Color BG = new Color(0x1B1F23), GRID = new Color(0x2F363D),
            GRID_TEXT = new Color(0x7A8691), LABEL = new Color(0xEEEEEE);
    /** Grid spacings in degrees, finest first. */
    private static final double[] STEPS = {
            0.0001, 0.0002, 0.0005, 0.001, 0.002, 0.005, 0.01, 0.02, 0.05, 0.1,
            0.2, 0.5, 1, 2, 5, 10, 15, 30, 45, 90
    };
    /** Placemark names show when closer than this (metres per pixel). */
    private static final double NAMES_MPP = 60;
    /** How close a click must be to a marker or point (pixels). */
    private static final int PICK_PX = 10;
    /**
     * Most opacity an area's fill is drawn with, so the grid and what lies
     * under it stay visible (KML's default fill is opaque white).
     */
    private static final int MAX_FILL_ALPHA = 0x40;

    /** What the window does with the map's mouse events. */
    interface Host {
        /** The pointer is over this {lat, lon} (null: left the map). */
        void pointer(double[] latLon);

        /** A marker or placemark was clicked. */
        void clicked(Object what, Point at);

        /** The map was right-clicked here. */
        void mapMenu(double[] latLon, Point at);
    }

    private final Viewport view;
    private final Markers markers;
    private final Imports imports;
    private final DesktopMap map;
    private final Host host;

    MapPanel(DesktopMap map, Markers markers, Imports imports, Host host) {
        this.view = map.view();
        this.map = map;
        this.markers = markers;
        this.imports = imports;
        this.host = host;
        setOpaque(true);
        setBackground(BG);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                view.setSize(getWidth(), getHeight());
            }
        });
        Mouse m = new Mouse();
        addMouseListener(m);
        addMouseMotionListener(m);
        addMouseWheelListener(m);
    }

    /** Where a marker or placemark is on screen (its first point). */
    Point screenPoint(Object what) {
        double[] p;
        if (what instanceof Marker)
            p = view.toScreen(((Marker) what).lat, ((Marker) what).lon);
        else if (what instanceof Placemark) {
            Placemark pm = (Placemark) what;
            p = view.toScreen((pm.minLat + pm.maxLat) / 2,
                    (pm.minLon + pm.maxLon) / 2);
        } else
            p = new double[] {
                    getWidth() / 2.0, getHeight() / 2.0
            };
        return new Point((int) Math.round(p[0]), (int) Math.round(p[1]));
    }

    // ---- drawing --------------------------------------------------------

    @Override
    protected void paintComponent(Graphics g0) {
        view.setSize(getWidth(), getHeight());
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(BG);
        g.fillRect(0, 0, getWidth(), getHeight());
        grid(g);
        Object selected = map.selected();
        boolean names = view.metersPerPixel() < NAMES_MPP;
        List<ImportedFile> files = imports.snapshot().files;
        for (boolean points : new boolean[] {
                false, true
        }) // lines and areas first, points on top
            for (ImportedFile f : files)
                for (Placemark p : f.placemarks())
                    placemark(g, p, p == selected, names, points);
        for (Marker m : markers.all()) {
            if (!m.visible || !m.placed())
                continue;
            double[] s = view.toScreen(m.lat, m.lon);
            if (!onScreen(s, 200))
                continue;
            Symbols.marker(g, s[0], s[1], 7, m.color);
            if (m == selected)
                Symbols.ring(g, s[0], s[1], 13);
            label(g, m.label(), s[0] + 11, s[1] + 4);
        }
        double[] self = map.self();
        if (self != null) {
            double[] s = view.toScreen(self[0], self[1]);
            Symbols.self(g, s[0], s[1]);
            label(g, "You", s[0] + 12, s[1] + 4);
        }
        g.setFont(getFont().deriveFont(11f));
        g.setColor(GRID_TEXT);
        g.drawString(String.format(Locale.US,
                "%s m/px   No map tiles: grid only (offline test harness)",
                view.metersPerPixel() < 10
                        ? String.format(Locale.US, "%.1f",
                                view.metersPerPixel())
                        : String.format(Locale.US, "%.0f",
                                view.metersPerPixel())),
                8, getHeight() - 8);
        g.dispose();
    }

    private void grid(Graphics2D g) {
        double dpp = view.degreesPerPixel();
        double step = STEPS[STEPS.length - 1];
        for (double s : STEPS)
            if (s / dpp >= 90) {
                step = s;
                break;
            }
        int w = getWidth(), h = getHeight();
        double[] c = view.center();
        double west = c[1] - dpp * w / 2, east = c[1] + dpp * w / 2;
        double north = view.toLatLon(0, 0)[0];
        double south = view.toLatLon(0, h)[0];
        int decimals = (int) Math.max(0, Math.ceil(-Math.log10(step) - 1e-9));
        g.setFont(getFont().deriveFont(10f));
        g.setStroke(new BasicStroke(1f));
        for (double lon = Math.floor(west / step) * step; lon <= east;
                lon += step) {
            double x = w / 2.0 + (lon - c[1]) / dpp;
            g.setColor(GRID);
            g.drawLine((int) x, 0, (int) x, h);
            g.setColor(GRID_TEXT);
            g.drawString(degrees(wrap(lon), decimals, 'E', 'W'), (int) x + 3,
                    12);
        }
        for (double lat = Math.floor(south / step) * step; lat <= north;
                lat += step) {
            if (lat < -85 || lat > 85)
                continue;
            double y = view.toScreen(lat, c[1])[1];
            g.setColor(GRID);
            g.drawLine(0, (int) y, w, (int) y);
            g.setColor(GRID_TEXT);
            g.drawString(degrees(lat, decimals, 'N', 'S'), 3, (int) y - 3);
        }
    }

    private static double wrap(double lon) {
        while (lon > 180)
            lon -= 360;
        while (lon < -180)
            lon += 360;
        return lon;
    }

    private static String degrees(double v, int decimals, char pos,
            char neg) {
        double a = Math.abs(v) < 1e-12 ? 0 : v;
        return String.format(Locale.US, "%." + decimals + "f°%s",
                Math.abs(a), a == 0 ? "" : String.valueOf(a > 0 ? pos : neg));
    }

    private void placemark(Graphics2D g, Placemark p, boolean selected,
            boolean names, boolean points) {
        double[] a = view.toScreen(p.maxLat, p.minLon);
        double[] b = view.toScreen(p.minLat, p.maxLon);
        if (b[0] < -50 || a[0] > getWidth() + 50 || b[1] < -50
                || a[1] > getHeight() + 50)
            return;
        double[] first = null;
        for (Placemark.Part part : p.parts) {
            double[] ll = part.lonLat;
            if ((part.kind == Placemark.Part.Kind.POINT) != points)
                continue;
            if (part.kind == Placemark.Part.Kind.POINT) {
                double[] s = view.toScreen(ll[1], ll[0]);
                Symbols.diamond(g, s[0], s[1], 7, p.iconColor);
                if (selected)
                    Symbols.ring(g, s[0], s[1], 13);
                if (first == null)
                    first = s;
                continue;
            }
            Path2D path = new Path2D.Double();
            for (int i = 0; i + 1 < ll.length; i += 2) {
                double[] s = view.toScreen(ll[i + 1], ll[i]);
                if (i == 0)
                    path.moveTo(s[0], s[1]);
                else
                    path.lineTo(s[0], s[1]);
                if (first == null)
                    first = s;
            }
            if (part.kind == Placemark.Part.Kind.RING) {
                path.closePath();
                int alpha = Math.min(p.fillColor >>> 24, MAX_FILL_ALPHA);
                g.setColor(new Color(alpha << 24 | p.fillColor & 0xFFFFFF,
                        true));
                g.fill(path);
            }
            g.setColor(selected ? Symbols.SELECTED
                    : new Color(p.lineColor | 0xFF000000));
            g.setStroke(new BasicStroke(selected ? 3f : 2f));
            g.draw(path);
        }
        if (names && first != null && p.name != null)
            label(g, p.name, first[0] + 10, first[1] - 6);
    }

    private void label(Graphics2D g, String text, double x, double y) {
        if (text == null || text.isEmpty())
            return;
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        g.setColor(Color.BLACK);
        g.drawString(text, (float) x + 1, (float) y + 1);
        g.setColor(LABEL);
        g.drawString(text, (float) x, (float) y);
    }

    private boolean onScreen(double[] s, int margin) {
        return s[0] > -margin && s[0] < getWidth() + margin && s[1] > -margin
                && s[1] < getHeight() + margin;
    }

    // ---- picking --------------------------------------------------------

    /** The marker or point placemark nearest a pixel, or null. */
    private Object pick(int x, int y) {
        Object best = null;
        double bestD = PICK_PX * PICK_PX;
        List<Marker> all = markers.all();
        for (Marker m : all) {
            if (!m.visible || !m.placed())
                continue;
            double[] s = view.toScreen(m.lat, m.lon);
            double d = (s[0] - x) * (s[0] - x) + (s[1] - y) * (s[1] - y);
            if (d <= bestD) {
                bestD = d;
                best = m;
            }
        }
        for (ImportedFile f : imports.snapshot().files) {
            for (Placemark p : f.placemarks()) {
                for (Placemark.Part part : p.parts) {
                    if (part.kind != Placemark.Part.Kind.POINT)
                        continue;
                    double[] s = view.toScreen(part.lonLat[1],
                            part.lonLat[0]);
                    double d = (s[0] - x) * (s[0] - x)
                            + (s[1] - y) * (s[1] - y);
                    if (d < bestD) {
                        bestD = d;
                        best = p;
                    }
                }
            }
        }
        return best;
    }

    private final class Mouse extends MouseAdapter {
        private Point last;

        @Override
        public void mousePressed(MouseEvent e) {
            last = e.getPoint();
            requestFocusInWindow();
            popup(e);
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            popup(e);
        }

        private void popup(MouseEvent e) {
            if (e.isPopupTrigger())
                host.mapMenu(view.toLatLon(e.getX(), e.getY()), e.getPoint());
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (last != null && SwingUtilities.isLeftMouseButton(e)) {
                view.pan(e.getX() - last.x, e.getY() - last.y);
                last = e.getPoint();
                repaint();
            }
            host.pointer(view.toLatLon(e.getX(), e.getY()));
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            host.pointer(view.toLatLon(e.getX(), e.getY()));
        }

        @Override
        public void mouseExited(MouseEvent e) {
            host.pointer(null);
        }

        @Override
        public void mouseClicked(MouseEvent e) {
            if (!SwingUtilities.isLeftMouseButton(e))
                return;
            if (e.getClickCount() == 2) {
                view.zoom(2, e.getX(), e.getY());
                repaint();
                return;
            }
            Object what = pick(e.getX(), e.getY());
            if (what != null)
                host.clicked(what, e.getPoint());
        }

        @Override
        public void mouseWheelMoved(MouseWheelEvent e) {
            view.zoom(Math.pow(1.25, -e.getPreciseWheelRotation()), e.getX(),
                    e.getY());
            repaint();
        }
    }
}
