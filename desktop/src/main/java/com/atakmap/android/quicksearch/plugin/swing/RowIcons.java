package com.atakmap.android.quicksearch.plugin.swing;

import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;

import javax.swing.Icon;

/** Host service: the icon at the start of a result row. */
public interface RowIcons {

    /** Icons are drawn this many pixels square. */
    int SIZE = 32;

    /**
     * The icon for a row: the one {@link ResultRow#icon} names (such as
     * {@link ResultRow#ICON_POSITION}), else the result's own, drawn from
     * {@link Hit#ref}.
     *
     * @param hit the result the row shows, null if it shows none
     * @return the icon, or null to leave the space empty
     */
    Icon icon(ResultRow row, Hit hit);
}
