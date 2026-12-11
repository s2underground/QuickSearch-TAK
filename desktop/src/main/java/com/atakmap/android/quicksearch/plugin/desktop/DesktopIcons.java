package com.atakmap.android.quicksearch.plugin.desktop;

import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.swing.BasicIcons;

import javax.swing.Icon;

/** Row icons on the desktop: a marker shows its colour. */
public final class DesktopIcons extends BasicIcons {

    @Override
    protected Icon other(Hit hit) {
        return hit.ref instanceof Marker ? dot(((Marker) hit.ref).color)
                : null;
    }
}
