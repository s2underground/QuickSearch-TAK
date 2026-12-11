package com.atakmap.android.quicksearch.plugin.swing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

/** Shapes the Swing hosts draw on their maps and in result rows. */
public final class Symbols {

    public static final Color OUTLINE = new Color(0x101010), SELF = new Color(0x2196F3),
            SELECTED = new Color(0x00E5FF);

    private Symbols() {
    }

    /** A marker: a filled circle with a dark edge. */
    public static void marker(Graphics2D g, double x, double y, double r,
            int argb) {
        Ellipse2D e = new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r);
        g.setColor(new Color(argb | 0xFF000000));
        g.fill(e);
        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(e);
    }

    /** A point from a file: a diamond. */
    public static void diamond(Graphics2D g, double x, double y, double r,
            int argb) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, y - r);
        p.lineTo(x + r, y);
        p.lineTo(x, y + r);
        p.lineTo(x - r, y);
        p.closePath();
        g.setColor(new Color(argb | 0xFF000000));
        g.fill(p);
        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(p);
    }

    /** A line or area from a file, as a row icon: an outlined square. */
    public static void area(Graphics2D g, double x, double y, double r, int argb) {
        Color c = new Color(argb | 0xFF000000);
        g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 70));
        g.fill(new java.awt.geom.Rectangle2D.Double(x - r, y - r, 2 * r,
                2 * r));
        g.setColor(c);
        g.setStroke(new BasicStroke(2f));
        g.draw(new java.awt.geom.Rectangle2D.Double(x - r, y - r, 2 * r,
                2 * r));
    }

    /** A position: a crosshair in a circle. */
    public static void position(Graphics2D g, double x, double y, double r,
            Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(x - r * 0.6, y - r * 0.6, r * 1.2,
                r * 1.2));
        Path2D p = new Path2D.Double();
        p.moveTo(x - r, y);
        p.lineTo(x - r * 0.35, y);
        p.moveTo(x + r * 0.35, y);
        p.lineTo(x + r, y);
        p.moveTo(x, y - r);
        p.lineTo(x, y - r * 0.35);
        p.moveTo(x, y + r * 0.35);
        p.lineTo(x, y + r);
        g.draw(p);
    }

    /** Your position: a blue dot with a white ring. */
    public static void self(Graphics2D g, double x, double y) {
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(x - 9, y - 9, 18, 18));
        g.setColor(SELF);
        g.fill(new Ellipse2D.Double(x - 6.5, y - 6.5, 13, 13));
    }

    /** A ring around what was last gone to. */
    public static void ring(Graphics2D g, double x, double y, double r) {
        g.setColor(SELECTED);
        g.setStroke(new BasicStroke(2.5f));
        g.draw(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
    }
}
