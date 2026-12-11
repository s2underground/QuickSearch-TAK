package com.atakmap.android.quicksearch.plugin.core.screen;

/**
 * A one-line search field with a hint and a clear button at its end. The
 * host reports what is typed; the clear button empties the field.
 * (QuickSearch's own generic item; Blast has none like it.)
 */
public final class SearchBox extends Item {

    /** Shown in the empty field. */
    public final String hint;
    /** The clear button's spoken label (it shows an icon). */
    public final String clearLabel;
    /** Whether the clear button is shown (there is text to clear). */
    public final boolean clearShown;

    public SearchBox(String hint, String clearLabel, boolean clearShown) {
        super(null);
        this.hint = hint;
        this.clearLabel = clearLabel;
        this.clearShown = clearShown;
    }
}
