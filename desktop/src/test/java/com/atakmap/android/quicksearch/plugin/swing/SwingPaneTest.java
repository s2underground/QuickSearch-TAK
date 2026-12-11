package com.atakmap.android.quicksearch.plugin.swing;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.atakmap.android.quicksearch.plugin.core.CoreGrids;
import com.atakmap.android.quicksearch.plugin.core.Texts;
import com.atakmap.android.quicksearch.plugin.desktop.DesktopFormats;
import com.atakmap.android.quicksearch.plugin.desktop.DesktopIcons;
import com.atakmap.android.quicksearch.plugin.desktop.DesktopMap;
import com.atakmap.android.quicksearch.plugin.desktop.FeatureIndex;
import com.atakmap.android.quicksearch.plugin.desktop.Imports;
import com.atakmap.android.quicksearch.plugin.desktop.Marker;
import com.atakmap.android.quicksearch.plugin.desktop.Markers;
import com.atakmap.android.quicksearch.plugin.desktop.Samples;
import com.atakmap.android.quicksearch.plugin.desktop.Viewport;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The Swing pane over the desktop host, without a screen: what it shows
 * and what its clicks do.
 */
public class SwingPaneTest {

    private Markers markers;
    private Viewport view;
    private DesktopMap map;
    private SwingPane pane;
    private final List<Object> menus = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    private interface EdtTask {
        void run() throws Exception;
    }

    private static void onEdt(EdtTask t) throws Exception {
        Exception[] failed = new Exception[1];
        Error[] error = new Error[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                t.run();
            } catch (Exception e) {
                failed[0] = e;
            } catch (Error e) {
                error[0] = e;
            }
        });
        if (failed[0] != null)
            throw failed[0];
        if (error[0] != null)
            throw error[0];
    }

    @Before
    public void setUp() throws Exception {
        onEdt(() -> {
            markers = new Markers();
            Samples.addMarkers(markers);
            Imports imports = new Imports();
            imports.add(Samples.kml());
            view = new Viewport();
            view.setSize(800, 600);
            view.center(39.01, -105.5);
            view.setMetersPerPixel(20);
            map = new DesktopMap(view, markers, new DesktopMap.Listener() {
                @Override
                public void changed() {
                }

                @Override
                public void openMenu(Object what) {
                    menus.add(what);
                }
            });
            pane = new SwingPane(CoreGrids.INSTANCE, new DesktopFormats(),
                    map, markers, new FeatureIndex(imports),
                    new DesktopIcons(), (m, t) -> warnings.add(m));
        });
    }

    @After
    public void tearDown() throws Exception {
        onEdt(() -> pane.dispose());
    }

    /** Types text and lets the search finish, files included. */
    private void type(String text) throws Exception {
        onEdt(() -> {
            pane.field().setText(text);
            pane.refresh(); // as the debounce would
        });
        settle();
    }

    /** Waits for the file search and the redraw it posts. */
    private void settle() throws Exception {
        pane.awaitFiles();
        onEdt(() -> {
        });
        onEdt(() -> {
        });
    }

    private List<String[]> rows() throws Exception {
        List<List<String[]>> out = new ArrayList<>();
        onEdt(() -> out.add(pane.rowTexts()));
        return out.get(0);
    }

    private String status() throws Exception {
        String[] s = new String[1];
        onEdt(() -> s[0] = pane.statusText());
        return s[0];
    }

    @Test
    public void startsWithTheHint() throws Exception {
        assertEquals(Texts.STATUS_HINT, status());
        assertTrue(rows().isEmpty());
        onEdt(() -> assertFalse(pane.clearButton().isVisible()));
    }

    @Test
    public void showsMarkersAndFeatures() throws Exception {
        type("helispot");
        assertEquals("1 match.  " + Texts.FROM_CENTER, status());
        List<String[]> rows = rows();
        assertEquals(1, rows.size());
        assertEquals(Arrays.asList("Helispot H-1",
                "QuickSearch Test › Division Alpha · Landing zone on the"
                        + " ridge. Bucket dips from Lake Pine. Helitack 7"
                        + " Open",
                "2.1 km"), Arrays.asList(rows.get(0)));
        onEdt(() -> assertTrue(pane.clearButton().isVisible()));

        type("engine 22");
        List<String> titles = new ArrayList<>();
        for (String[] r : rows())
            titles.add(r[0]);
        assertTrue(titles.toString(), titles.contains("Engine 22"));
        assertTrue(titles.toString(), titles.contains("Drop Point 4"));
    }

    @Test
    public void clickGoesThereAndRightClickOpensTheMenu() throws Exception {
        type("helispot");
        onEdt(() -> click(pane.rowComponent(0), MouseEvent.BUTTON1));
        assertEquals(39.02, view.center()[0], 1e-9);
        assertTrue(menus.isEmpty());

        type("icp");
        onEdt(() -> click(pane.rowComponent(0), MouseEvent.BUTTON3));
        assertEquals(1, menus.size());
        assertEquals("ICP", ((Marker) menus.get(0)).title);
        assertEquals(39.0402, view.center()[0], 1e-9);
    }

    private static void click(Component c, int button) {
        boolean right = button == MouseEvent.BUTTON3;
        int mask = right ? InputEvent.BUTTON3_DOWN_MASK
                : InputEvent.BUTTON1_DOWN_MASK;
        long now = System.currentTimeMillis();
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, now, mask,
                5, 5, 1, right, button));
        c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, now, 0,
                5, 5, 1, false, button));
        if (!right)
            c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_CLICKED, now, 0,
                    5, 5, 1, false, button));
    }

    @Test
    public void enterGoesToTheTopResult() throws Exception {
        type("water source");
        onEdt(() -> pane.field().postActionEvent());
        assertEquals(39.0061, view.center()[0], 1e-9);
    }

    @Test
    public void dropPinButtonPlacesAPinAndSearchesAgain() throws Exception {
        type("39.005, -105.49");
        List<String[]> rows = rows();
        assertEquals("[" + Texts.ROW_PIN + "]",
                rows.get(0)[rows.get(0).length - 1]);
        onEdt(() -> button(pane.rowComponent(0)).doClick());
        settle(); // the search the core asked for "soon"
        List<String> placed = new ArrayList<>();
        onEdt(() -> markers.all().forEach(m -> placed.add(m.title)));
        assertTrue(placed.toString(), placed.contains("Pin 1"));
        assertEquals(39.005, view.center()[0], 1e-6);
        // the pane searched again: the pin is listed under the Go to row
        List<String> titles = new ArrayList<>();
        for (String[] r : rows())
            titles.add(r[0]);
        assertTrue(titles.toString(), titles.contains("Pin 1"));
    }

    private static JButton button(JComponent c) {
        for (Component k : c.getComponents()) {
            if (k instanceof JButton)
                return (JButton) k;
            if (k instanceof JComponent) {
                JButton b = button((JComponent) k);
                if (b != null)
                    return b;
            }
        }
        return null;
    }

    @Test
    public void textFromItemsIsNeverReadAsHtml() throws Exception {
        onEdt(() -> markers.add("Markers", Marker.of("<html><b>Boldname",
                "<HTML>remark", "b-m-p-s-m", 39.0, -105.5, 0xFFFFFFFF)));
        type("boldname");
        String[] r = rows().get(0);
        assertEquals("\u200B<html><b>Boldname", r[0]);
        assertEquals("Markers · <HTML>remark", r[1]);
        assertEquals("\u200B<html>x", SwingPane.plain("<html>x"));
        assertEquals("plain", SwingPane.plain("plain"));
        onEdt(() -> {
            for (Component c : pane.rowComponent(0).getComponents())
                if (c instanceof JLabel)
                    assertFalse(((JLabel) c).getText().startsWith("<"));
        });
    }

    @Test
    public void noMatchesCountsWhatWasSearched() throws Exception {
        type("zzqx");
        assertEquals(Texts.none(9, 5), status());
        assertTrue(warnings.isEmpty());
    }
}
