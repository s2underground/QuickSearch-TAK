package com.s2underground.quicksearch.takx;

import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.swing.BasicIcons;
import com.atakmap.android.quicksearch.plugin.swing.RowIcons;

import gov.takx.api.mapobject.IMapObject;

import javax.swing.Icon;

/** Row icons in TAK-X: a map object shows TAK-X's own icon for it. */
final class TakxIcons extends BasicIcons {

    @Override
    protected Icon other(Hit hit) {
        if (!(hit.ref instanceof IMapObject))
            return null;
        try {
            return ((IMapObject) hit.ref).getSizedIcon(RowIcons.SIZE);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }
}
