package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.CoordinateParser;
import com.atakmap.android.quicksearch.plugin.core.CoreGrids;
import com.atakmap.android.quicksearch.plugin.core.FeatureText;
import com.atakmap.android.quicksearch.plugin.core.port.Log;
import com.atakmap.android.quicksearch.plugin.host.ImportedFile;
import com.atakmap.android.quicksearch.plugin.host.MgrsFormats;
import com.atakmap.android.quicksearch.plugin.host.Placemark;
import com.atakmap.android.quicksearch.plugin.swing.SwingPane;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * QuickSearch Desktop: a test harness for QuickSearch's core on a plain
 * desktop JVM, not a product. The core runs unchanged with the Swing pane
 * (meant for TAK-X), an offline grid map, markers and imported KML / KMZ
 * files. Grid references are read with the core's own MGRS / UTM reader
 * (no ATAK). Opens the files named on the command line, else sample data.
 */
public final class QuickSearchDesktop {

    static final String TITLE =
            "QuickSearch Desktop (test harness: not for release)";
    private static final Logger LOG = Logger.getLogger("QuickSearch");

    private final Markers markers = new Markers();
    private final Imports imports = new Imports();
    private final Viewport view = new Viewport();
    private final MgrsFormats formats = new MgrsFormats();
    private final JFrame frame = new JFrame(TITLE);
    private final JLabel statusBar = new JLabel(" ");
    private final DesktopMap map;
    private final MapPanel mapPanel;
    private final SwingPane pane;
    private double[] pointer;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new QuickSearchDesktop(args));
    }

    private QuickSearchDesktop(String[] args) {
        map = new DesktopMap(view, markers, new DesktopMap.Listener() {
            @Override
            public void changed() {
                mapPanel.repaint();
                updateStatus();
            }

            @Override
            public void openMenu(Object what) {
                menu(what, mapPanel.screenPoint(what));
            }
        });
        mapPanel = new MapPanel(map, markers, imports, new MapPanel.Host() {
            @Override
            public void pointer(double[] latLon) {
                pointer = latLon;
                updateStatus();
            }

            @Override
            public void clicked(Object what, Point at) {
                map.select(what);
                menu(what, at);
            }

            @Override
            public void mapMenu(double[] latLon, Point at) {
                QuickSearchDesktop.this.mapMenu(latLon, at);
            }
        });
        pane = new SwingPane(CoreGrids.INSTANCE, formats, map, markers,
                new FeatureIndex(imports), new DesktopIcons(), new Log() {
                    @Override
                    public void warn(String message, Throwable t) {
                        LOG.log(Level.WARNING, message, t);
                    }
                });
        pane.setPreferredSize(new Dimension(420, 700));
        pane.setMinimumSize(new Dimension(300, 200));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                mapPanel, pane);
        split.setResizeWeight(1.0);
        split.setBorder(BorderFactory.createEmptyBorder());

        statusBar.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));

        frame.setJMenuBar(menus());
        frame.getContentPane().add(split, BorderLayout.CENTER);
        frame.getContentPane().add(statusBar, BorderLayout.SOUTH);
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                pane.dispose();
            }
        });
        frame.setSize(1280, 800);
        frame.setLocationByPlatform(true);
        frame.setVisible(true);
        view.setSize(mapPanel.getWidth(), mapPanel.getHeight());

        List<File> files = new ArrayList<>();
        for (String a : args)
            files.add(new File(a));
        if (files.isEmpty())
            loadSamples();
        else
            open(files);
        pane.shown();
    }

    // ---- menus ----------------------------------------------------------

    private JMenuBar menus() {
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File");
        file.add(item("Open KML / KMZ…", KeyEvent.VK_O, this::chooseFiles));
        file.add(item("Load sample data", 0, this::loadSamples));
        file.add(item("Close imported files", 0, () -> {
            imports.closeAll();
            mapPanel.repaint();
            pane.searchAgain();
        }));
        file.addSeparator();
        file.add(item("Quit", KeyEvent.VK_Q, frame::dispose));
        bar.add(file);

        JMenu m = new JMenu("Map");
        m.add(item("My position…", 0, this::askSelf));
        m.add(item("Clear my position", 0, () -> {
            map.setSelf(null);
            pane.searchAgain();
        }));
        m.add(item("Show everything", 0, this::showEverything));
        bar.add(m);
        return bar;
    }

    private static JMenuItem item(String label, int key, Runnable r) {
        JMenuItem i = new JMenuItem(label);
        if (key != 0)
            i.setAccelerator(KeyStroke.getKeyStroke(key,
                    Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        i.addActionListener(e -> r.run());
        return i;
    }

    /** A marker's or placemark's menu: what it is, and a few actions. */
    private void menu(Object what, Point at) {
        JPopupMenu p = new JPopupMenu();
        final double lat, lon;
        if (what instanceof Marker) {
            final Marker mk = (Marker) what;
            lat = mk.lat;
            lon = mk.lon;
            info(p, mk.label());
            if (mk.type != null)
                info(p, "Type: " + mk.type);
            if (mk.remarks != null && !mk.remarks.isEmpty())
                info(p, cut(mk.remarks, 90));
            info(p, formats.point(lat, lon));
            p.addSeparator();
            JMenuItem del = new JMenuItem("Delete marker");
            del.addActionListener(e -> {
                markers.remove(mk);
                if (map.selected() == mk)
                    map.select(null);
                mapPanel.repaint(); // the pane keeps its list until it
                                    // searches again, as ATAK's does
            });
            p.add(del);
        } else if (what instanceof Placemark) {
            Placemark pm = (Placemark) what;
            lat = (pm.minLat + pm.maxLat) / 2;
            lon = (pm.minLon + pm.maxLon) / 2;
            info(p, pm.name == null ? "(no name)" : pm.name);
            info(p, pm.file.title + (pm.folderPath.isEmpty() ? ""
                    : " › " + pm.folderPath.replace("/", " › ")));
            String text = FeatureText.searchableText(pm.attributes);
            if (!text.isEmpty())
                info(p, cut(text, 90));
            info(p, formats.point(lat, lon));
            p.addSeparator();
        } else {
            return;
        }
        JMenuItem copy = new JMenuItem("Copy grid reference");
        copy.addActionListener(e -> copy(formats.point(lat, lon)));
        p.add(copy);
        p.show(mapPanel, at.x + 8, at.y + 8);
    }

    private void mapMenu(final double[] latLon, Point at) {
        JPopupMenu p = new JPopupMenu();
        info(p, formats.point(latLon[0], latLon[1]));
        p.addSeparator();
        JMenuItem self = new JMenuItem("Set my position here");
        self.addActionListener(e -> {
            map.setSelf(latLon);
            pane.searchAgain();
        });
        p.add(self);
        JMenuItem search = new JMenuItem("Search this grid reference");
        search.addActionListener(
                e -> pane.setText(formats.point(latLon[0], latLon[1])));
        p.add(search);
        JMenuItem copy = new JMenuItem("Copy grid reference");
        copy.addActionListener(
                e -> copy(formats.point(latLon[0], latLon[1])));
        p.add(copy);
        p.show(mapPanel, at.x, at.y);
    }

    private static void info(JPopupMenu p, String text) {
        JMenuItem i = new JMenuItem(text.regionMatches(true, 0, "<html", 0, 5)
                ? "\u200B" + text : text);
        i.setEnabled(false);
        p.add(i);
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private static void copy(String s) {
        Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(s), null);
    }

    // ---- actions --------------------------------------------------------

    private void chooseFiles() {
        JFileChooser c = new JFileChooser();
        c.setMultiSelectionEnabled(true);
        c.setFileFilter(new FileNameExtensionFilter("KML and KMZ files",
                "kml", "kmz"));
        if (c.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION)
            return;
        List<File> files = new ArrayList<>();
        for (File f : c.getSelectedFiles())
            files.add(f);
        open(files);
    }

    private void open(List<File> files) {
        List<String> failed = new ArrayList<>();
        for (File f : files) {
            try {
                imports.open(f);
            } catch (IOException | RuntimeException e) {
                LOG.log(Level.WARNING, "could not open " + f, e);
                failed.add(f.getName() + ": " + e.getMessage());
            }
        }
        if (!failed.isEmpty())
            JOptionPane.showMessageDialog(frame, String.join("\n", failed),
                    "Could not open", JOptionPane.WARNING_MESSAGE);
        showEverything();
        pane.searchAgain();
    }

    private void loadSamples() {
        markers.clear();
        Samples.addMarkers(markers);
        try {
            imports.add(Samples.kml());
        } catch (IOException e) {
            LOG.log(Level.WARNING, "could not read the sample KML", e);
        }
        showEverything();
        pane.searchAgain();
    }

    private void askSelf() {
        String s = JOptionPane.showInputDialog(frame,
                "Your position (grid reference or latitude, longitude):",
                "My position", JOptionPane.QUESTION_MESSAGE);
        if (s == null || s.trim().isEmpty())
            return;
        CoordinateParser.Result r = CoordinateParser.parse(s,
                CoreGrids.INSTANCE);
        if (r == null) {
            JOptionPane.showMessageDialog(frame, "Not a position: " + s,
                    "My position", JOptionPane.WARNING_MESSAGE);
            return;
        }
        map.setSelf(new double[] {
                r.latitude, r.longitude
        });
        pane.searchAgain();
    }

    /** Fits the view to every marker and placemark. */
    private void showEverything() {
        double s = 90, w = 180, n = -90, e = -180;
        for (Marker m : markers.all()) {
            if (!m.placed())
                continue;
            s = Math.min(s, m.lat);
            n = Math.max(n, m.lat);
            w = Math.min(w, m.lon);
            e = Math.max(e, m.lon);
        }
        for (ImportedFile f : imports.snapshot().files) {
            for (Placemark p : f.placemarks()) {
                if (Double.isNaN(p.minLat))
                    continue;
                s = Math.min(s, p.minLat);
                n = Math.max(n, p.maxLat);
                w = Math.min(w, p.minLon);
                e = Math.max(e, p.maxLon);
            }
        }
        if (s > n)
            return; // nothing on the map
        view.setSize(mapPanel.getWidth(), mapPanel.getHeight());
        if (s == n && w == e) {
            view.center(s, w);
            view.setMetersPerPixel(DesktopMap.CLOSE_MPP);
        } else if (!view.fit(s, w, n, e)) {
            view.center((s + n) / 2, (w + e) / 2);
        }
        mapPanel.repaint();
        updateStatus();
    }

    private void updateStatus() {
        double[] self = map.self();
        String you = self == null ? "My position: not set (Map ▸ My position…"
                + " or right-click the map)"
                : "My position: " + formats.point(self[0], self[1]);
        String at = pointer == null ? ""
                : formats.point(pointer[0], pointer[1])
                        + String.format(Locale.US, "   %.5f, %.5f      ",
                                pointer[0], pointer[1]);
        statusBar.setText(at + you);
    }
}
