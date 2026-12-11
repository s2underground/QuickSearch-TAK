package com.s2underground.quicksearch.takx;

import com.atakmap.android.quicksearch.plugin.core.CoreGrids;
import com.atakmap.android.quicksearch.plugin.host.MgrsFormats;
import com.atakmap.android.quicksearch.plugin.swing.SwingPane;

import gov.tak.api.location.ILocationProviderManager;
import gov.takx.api.globe.IGlobeDelegate;
import gov.takx.api.mapobject.IMapObjectManager;
import gov.takx.api.plugin.annotations.AppPlugin;
import gov.takx.api.plugin.annotations.PluginDescriptor;
import gov.takx.api.plugin.annotations.PluginSpecification;
import gov.takx.api.plugin.app.AAppPlugin;
import gov.takx.api.plugin.support.SupportedPlatformVersion;
import gov.takx.api.pointdropper.IPointDropperService;
import gov.takx.api.ui.ComponentPosition;
import gov.takx.platform.ui.ComponentDescriptor;
import gov.takx.platform.ui.ComponentDescriptorBuilder;

import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.HierarchyEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * QuickSearch for TAK-X: the same core and Swing pane as the desktop
 * harness, docked on the right of TAK-X. It searches TAK-X's map objects
 * and the KML / KMZ files imported into TAK-X, reads pasted coordinates,
 * goes to results on the globe and drops the same pin as on ATAK.
 */
@AppPlugin(
        spec = @PluginSpecification(
                family = QuickSearchTakxPlugin.FAMILY,
                type = "QuickSearch",
                version = QuickSearchTakxPlugin.VERSION,
                iconPath = "quicksearch.png",
                minimumSupportedVersion = SupportedPlatformVersion.V5_8),
        descriptor = @PluginDescriptor(
                name = "QuickSearch",
                description = "Search map objects and imported files, or "
                        + "paste a coordinate to go there",
                longDescription = "One search box for everything on the "
                        + "globe: markers, contacts, shapes and the "
                        + "placemarks of imported KML/KMZ files, by name, "
                        + "remarks, type and group. Paste MGRS, UTM, "
                        + "decimal degrees, degrees-minutes(-seconds) or a "
                        + "map link to go there or drop a pin.",
                vendor = "S2 Underground"))
@SuppressWarnings("UnusedDeclaration")
public class QuickSearchTakxPlugin extends AAppPlugin {

    static final String FAMILY = "com.s2underground.quicksearch";
    static final String VERSION = "0.1.0";

    private static final Logger LOG = LoggerFactory.getLogger(
            QuickSearchTakxPlugin.class);

    /** TAK-X's services; each optional (absent: that part does nothing). */
    @Inject
    private Instance<IMapObjectManager> mapObjects;
    @Inject
    private Instance<ILocationProviderManager> locations;
    @Inject
    private Instance<IPointDropperService> pointDropper;

    private SwingPane pane;
    private JPanel panel;
    private final JLabel status = new JLabel(" ");

    @Override
    public void start() {
        SwingUtilities.invokeLater(this::setupUI);
    }

    @Override
    public void stop() {
        SwingUtilities.invokeLater(this::teardownUI);
    }

    @Override
    public void shutdown() {
        panel = null;
    }

    private void setupUI() {
        try {
            TakxMapItems items = new TakxMapItems(() -> optional(mapObjects));
            TakxMapControl map = new TakxMapControl(delegate, this::globe,
                    () -> optional(locations), () -> optional(pointDropper),
                    items, () -> toast("TAK-X could not place the pin."));
            pane = new SwingPane(CoreGrids.INSTANCE, new MgrsFormats(), map,
                    items, new TakxFiles(items), new TakxIcons(),
                    (message, t) -> LOG.warn(message, t));

            panel = new JPanel(new BorderLayout());
            panel.setBackground(SwingPane.BG);
            panel.add(pane, BorderLayout.CENTER);
            status.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            status.setOpaque(true);
            status.setBackground(new Color(0x111111));
            status.setForeground(SwingPane.STATUS);
            status.setVisible(false);
            panel.add(status, BorderLayout.SOUTH);
            // search again each time the panel is shown, as on ATAK
            panel.addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0
                        && panel != null && panel.isShowing())
                    pane.shown();
            });

            ComponentDescriptor d = new ComponentDescriptorBuilder(panel,
                    "QuickSearch")
                    .setIcon(getClass().getClassLoader().getResource(
                            "quicksearch.png"))
                    .setComponentPosition(ComponentPosition.RIGHT)
                    .build();
            delegate.getUISpaceManager().addComponent(d, panel);
            delegate.getUISpaceManager().showComponent(panel);
        } catch (RuntimeException | LinkageError e) {
            // LinkageError: a TAK-X version without an API QuickSearch uses
            LOG.error("QuickSearch could not start", e);
            if (panel != null)
                toast("QuickSearch could not start fully: see takx.log.");
        }
    }

    private void teardownUI() {
        try {
            if (pane != null)
                pane.dispose();
            if (panel != null)
                delegate.getUISpaceManager().removeComponent(panel);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("QuickSearch did not stop cleanly", e);
        }
    }

    private IGlobeDelegate globe() {
        try {
            return delegate.getGlobeManager().getPrimaryGlobeDelegate();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** A line under the pane for what QuickSearch couldn't do. */
    private void toast(String s) {
        SwingUtilities.invokeLater(() -> {
            status.setText(new SimpleDateFormat("HH:mm:ss", Locale.US)
                    .format(new Date()) + "  " + s);
            status.setVisible(true);
        });
    }

    /** An injected service, or null if TAK-X doesn't offer it. */
    private static <T> T optional(Instance<T> i) {
        try {
            return i != null && i.isResolvable() ? i.get() : null;
        } catch (RuntimeException e) {
            LOG.warn("service not available", e);
            return null;
        }
    }
}
