package com.atakmap.android.quicksearch.plugin.swing;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.app.FileSearch;
import com.atakmap.android.quicksearch.plugin.core.app.QuickSearchApp;
import com.atakmap.android.quicksearch.plugin.core.port.Formats;
import com.atakmap.android.quicksearch.plugin.core.port.GridDecoder;
import com.atakmap.android.quicksearch.plugin.core.port.Log;
import com.atakmap.android.quicksearch.plugin.core.port.MapControl;
import com.atakmap.android.quicksearch.plugin.core.port.MapItems;
import com.atakmap.android.quicksearch.plugin.core.port.Pane;
import com.atakmap.android.quicksearch.plugin.core.screen.Item;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchBox;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * QuickSearch's pane in Swing: the search box, the status line and the
 * result list, in the ATAK pane's dark style. What a search does and what
 * the pane shows is the core's ({@link QuickSearchApp}); this class is the
 * Swing side of it, the desktop twin of the ATAK plugin's SearchPane: the
 * components, the 200 ms debounce and the background thread that searches
 * imported files. TAK-X panels are Swing, so a TAK-X QuickSearch reuses it.
 *
 * <p>Make it and call everything on the Swing event thread.
 *
 * <p>Desktop differences: a right-click on a row does what holding it does
 * on a phone (go there and open its menu), and there is no on-screen
 * keyboard to hide.
 */
public final class SwingPane extends JPanel implements Pane {

    private static final long serialVersionUID = 1L;

    /** As the ATAK pane: search this long after the last keystroke. */
    static final int DEBOUNCE_MS = 200;

    // The ATAK pane's colours (search_pane.xml, search_result_row.xml).
    public static final Color BG = new Color(0x121212),
            TITLE = Color.WHITE, DETAIL = new Color(0xA0A0A0),
            STATUS = new Color(0xB0B0B0), DISTANCE = new Color(0xC8C8C8),
            DIVIDER = new Color(0x33FFFFFF, true), HOVER = new Color(0x2A2A2A),
            FIELD = new Color(0x1E1E1E), BUTTON = new Color(0x3C3C3C);

    private final QuickSearchApp app;
    private final FeatureSource files;
    private final RowIcons icons;
    private final Log log;
    private final ExecutorService worker = Executors
            .newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "QuickSearch-files");
                t.setDaemon(true);
                t.setPriority(Thread.MIN_PRIORITY);
                return t;
            });
    private final Timer debounce;

    private final HintField input;
    private final JButton clear;
    private final JLabel status;
    private final Rows list;
    private final JScrollPane scroll;
    private String rendered; // the query the list was last drawn for

    public SwingPane(GridDecoder grids, Formats formats, MapControl map,
            MapItems items, FeatureSource files, RowIcons icons, Log log) {
        super(new BorderLayout());
        this.files = files;
        this.icons = icons;
        this.log = log;
        this.app = new QuickSearchApp(grids, formats, map, items, files, this,
                log);

        setBackground(BG);
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        SearchBox box = SearchScreen.box("");
        input = new HintField(box.hint);
        input.setFont(input.getFont().deriveFont(16f));
        input.setBackground(FIELD);
        input.setForeground(TITLE);
        input.setCaretColor(TITLE);
        input.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        clear = new JButton(new ClearIcon());
        clear.setMargin(new java.awt.Insets(0, 0, 0, 0));
        clear.setToolTipText(box.clearLabel);
        clear.getAccessibleContext().setAccessibleName(box.clearLabel);
        clear.setFocusable(false);
        clear.setBorderPainted(false);
        clear.setContentAreaFilled(false);
        clear.setPreferredSize(new Dimension(44, 44));
        clear.setVisible(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(input, BorderLayout.CENTER);
        top.add(clear, BorderLayout.EAST);

        status = new JLabel(" ");
        status.setForeground(STATUS);
        status.setFont(status.getFont().deriveFont(Font.PLAIN, 13f));
        status.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(top, BorderLayout.NORTH);
        head.add(status, BorderLayout.SOUTH);
        add(head, BorderLayout.NORTH);

        list = new Rows();
        scroll = new JScrollPane(list,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BG);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);

        debounce = new Timer(DEBOUNCE_MS, e -> refresh());
        debounce.setRepeats(false);

        input.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                typed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                typed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        // Enter: go to the coordinate or the top result
        input.addActionListener(e -> {
            debounce.stop();
            app.enter(input.getText());
        });
        clear.addActionListener(e -> {
            input.setText("");
            input.requestFocusInWindow();
        });

        refresh();
    }

    private void typed() {
        clear.setVisible(SearchScreen.box(input.getText()).clearShown);
        debounce.restart();
    }

    // ---- the host's calls -----------------------------------------------

    /** Each time the pane is shown: search again, ready to type. */
    public void shown() {
        refresh(); // the map may have changed since last time
        input.requestFocusInWindow();
        input.selectAll();
    }

    /** Puts text in the box (searched after the usual pause). */
    public void setText(String text) {
        input.setText(text);
        input.requestFocusInWindow();
    }

    public String getText() {
        return input.getText();
    }

    /** The pane is going away: stop searching. */
    public void dispose() {
        debounce.stop();
        app.cancel(); // drop any result still in flight
        worker.shutdownNow();
    }

    // ---- searching ------------------------------------------------------

    void refresh() {
        debounce.stop();
        final FileSearch job = app.begin(input.getText());
        if (job != null) {
            try {
                files.refreshSources();
            } catch (RuntimeException e) {
                log.warn("could not list imported files", e);
            }
            try {
                worker.execute(() -> searchFiles(job));
            } catch (RejectedExecutionException e) {
                app.filesNotSearched(job); // worker shut down
            }
        }
        showResults();
    }

    /** Background thread. */
    private void searchFiles(final FileSearch job) {
        if (!app.isCurrent(job))
            return; // a newer search is already queued
        List<Hit> found;
        try {
            found = Features.search(files.ensureBuilt(), job.query,
                    job.originLat, job.originLon);
        } catch (RuntimeException | OutOfMemoryError e) {
            log.warn("imported file search failed", e);
            found = Collections.emptyList();
        }
        final List<Hit> result = found;
        SwingUtilities.invokeLater(() -> {
            if (app.filesFound(job, result))
                showResults();
        });
    }

    private void showResults() {
        Screen screen = app.screen();
        List<Hit> shown = app.shown();
        status.setText(plain(((Text) screen.slot(SearchScreen.SLOT_STATUS))
                .text));
        list.removeAll();
        for (Item it : screen.items()) {
            if (!(it instanceof ResultRow))
                continue;
            ResultRow r = (ResultRow) it;
            Hit hit = r.hit >= 0 && r.hit < shown.size() ? shown.get(r.hit)
                    : null;
            list.add(row(r, hit));
        }
        list.revalidate();
        list.repaint();
        String q = input.getText().trim();
        if (!q.equals(rendered)) {
            rendered = q;
            list.scrollRectToVisible(new Rectangle(0, 0, 1, 1));
        }
    }

    private JComponent row(final ResultRow r, Hit hit) {
        final RowPanel p = new RowPanel();

        JLabel icon = new JLabel();
        Icon ic = icons.icon(r, hit);
        icon.setIcon(ic);
        icon.setPreferredSize(new Dimension(RowIcons.SIZE, RowIcons.SIZE));
        icon.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(icon, BorderLayout.WEST);

        JPanel text = new JPanel(new GridLayout(0, 1));
        text.setOpaque(false);
        JLabel title = new JLabel(plain(r.title));
        title.setForeground(TITLE);
        title.setFont(title.getFont().deriveFont(Font.PLAIN, 15f));
        text.add(title);
        if (r.detailShown) {
            JLabel detail = new JLabel(plain(r.detail));
            detail.setForeground(DETAIL);
            detail.setFont(detail.getFont().deriveFont(Font.PLAIN, 12f));
            text.add(detail);
        }
        p.add(text, BorderLayout.CENTER);

        JPanel end = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        end.setOpaque(false);
        if (!r.distance.isEmpty()) {
            JLabel d = new JLabel(plain(r.distance));
            d.setForeground(DISTANCE);
            d.setFont(d.getFont().deriveFont(Font.PLAIN, 13f));
            end.add(d);
        }
        if (r.button != null && r.button.visible) {
            JButton b = new JButton(plain(r.button.label));
            b.setEnabled(r.button.enabled);
            b.setFocusable(false);
            b.setBackground(BUTTON);
            b.setForeground(TITLE);
            b.setFont(b.getFont().deriveFont(Font.PLAIN, 13f));
            final String action = r.button.action;
            b.addActionListener(e -> app.run(action));
            end.add(b);
        }
        p.add(end, BorderLayout.EAST);

        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)
                        && !e.isPopupTrigger())
                    app.run(r.tap);
            }

            @Override
            public void mousePressed(MouseEvent e) {
                popup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                popup(e);
            }

            private void popup(MouseEvent e) {
                if (e.isPopupTrigger())
                    app.run(r.longPress);
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                p.setBackground(HOVER);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                p.setBackground(BG);
            }
        };
        p.addMouseListener(m);
        return p;
    }

    // ---- Pane (the core asks) -------------------------------------------

    /** Nothing to do: a desktop keyboard doesn't cover the map. */
    @Override
    public void hideKeyboard() {
    }

    @Override
    public void searchAgain() {
        refresh();
    }

    @Override
    public void searchAgainSoon() {
        SwingUtilities.invokeLater(this::refresh);
    }

    // ---- for tests ------------------------------------------------------

    /** Waits until the background thread has finished what it was given. */
    void awaitFiles() throws Exception {
        worker.submit(() -> {
        }).get();
    }

    String statusText() {
        return status.getText();
    }

    /** Each row's title, detail and distance, and its button's label. */
    List<String[]> rowTexts() {
        List<String[]> out = new ArrayList<>();
        for (java.awt.Component c : list.getComponents()) {
            List<String> t = new ArrayList<>();
            collect((JComponent) c, t);
            out.add(t.toArray(new String[0]));
        }
        return out;
    }

    private static void collect(JComponent c, List<String> out) {
        for (java.awt.Component k : c.getComponents()) {
            if (k instanceof JLabel && ((JLabel) k).getText() != null
                    && !((JLabel) k).getText().isEmpty())
                out.add(((JLabel) k).getText());
            else if (k instanceof JButton)
                out.add("[" + ((JButton) k).getText() + "]");
            else if (k instanceof JComponent)
                collect((JComponent) k, out);
        }
    }

    JComponent rowComponent(int i) {
        return (JComponent) list.getComponent(i);
    }

    JTextField field() {
        return input;
    }

    JButton clearButton() {
        return clear;
    }

    // ---- helpers --------------------------------------------------------

    /**
     * Text shown as typed: Swing renders text that starts with "&lt;html&gt;"
     * as HTML (loading any images it names), and names and remarks come
     * from map items and files. A zero-width space in front stops that.
     */
    static String plain(String s) {
        if (s == null || s.isEmpty())
            return " ";
        return s.regionMatches(true, 0, "<html", 0, 5) ? "\u200B" + s : s;
    }

    /** One result row: never taller than it needs to be. */
    private static final class RowPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        RowPanel() {
            super(new BorderLayout(8, 0));
            setBackground(BG);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, DIVIDER),
                    BorderFactory.createEmptyBorder(4, 4, 4, 4)));
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(d.height, 52));
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE,
                    getPreferredSize().height);
        }
    }

    /** The list: as wide as the pane, so long names end in "...". */
    private static final class Rows extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        Rows() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBackground(BG);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return Math.max(16, r.height - 52);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /** The clear button's icon: an X (drawn, so no font needs the glyph). */
    private static final class ClearIcon implements Icon {
        @Override
        public void paintIcon(java.awt.Component c, Graphics g0, int x,
                int y) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(STATUS);
            g.setStroke(new java.awt.BasicStroke(2f));
            g.drawLine(x + 3, y + 3, x + 13, y + 13);
            g.drawLine(x + 13, y + 3, x + 3, y + 13);
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }

    /** The search field, showing its hint while empty. */
    private static final class HintField extends JTextField {
        private static final long serialVersionUID = 1L;
        private final String hint;

        HintField(String hint) {
            this.hint = hint;
            getAccessibleContext().setAccessibleDescription(hint);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (!getText().isEmpty())
                return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setColor(DETAIL);
            g2.setFont(getFont());
            java.awt.Insets in = getInsets();
            int y = in.top + (getHeight() - in.top - in.bottom
                    + g2.getFontMetrics().getAscent()
                    - g2.getFontMetrics().getDescent()) / 2;
            g2.drawString(hint, in.left + 2, y);
            g2.dispose();
        }
    }
}
