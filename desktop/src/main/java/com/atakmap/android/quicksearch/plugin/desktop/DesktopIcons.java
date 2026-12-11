package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.quicksearch.plugin.swing.RowIcons;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Icon;

/**
 * Row icons on the desktop: a crosshair for a coordinate, the marker's
 * colour for a marker, a diamond (point) or square (line, area) in the
 * style's colour for a feature from a file.
 */
public final class DesktopIcons implements RowIcons {

    @Override
    public Icon icon(ResultRow row, Hit hit) {
        if (ResultRow.ICON_POSITION.equals(row.icon))
            return new Drawn(0, 0);
        if (hit == null)
            return null;
        if (hit.ref instanceof Marker)
            return new Drawn(1, ((Marker) hit.ref).color);
        if (hit.ref instanceof Features.Entry) {
            Features.Entry e = (Features.Entry) hit.ref;
            int c = e.iconColor == 0 ? KmlReader.WHITE : e.iconColor;
            return new Drawn(e.isPoint ? 2 : 3, c);
        }
        return null;
    }

    private static final class Drawn implements Icon {
        final int kind, argb;

        Drawn(int kind, int argb) {
            this.kind = kind;
            this.argb = argb;
        }

        @Override
        public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            double cx = x + SIZE / 2.0, cy = y + SIZE / 2.0;
            switch (kind) {
                case 0:
                    Symbols.position(g, cx, cy, 12, Color.WHITE);
                    break;
                case 1:
                    Symbols.marker(g, cx, cy, 9, argb);
                    break;
                case 2:
                    Symbols.diamond(g, cx, cy, 10, argb);
                    break;
                default:
                    Symbols.area(g, cx, cy, 9, argb);
            }
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }
    }
}
