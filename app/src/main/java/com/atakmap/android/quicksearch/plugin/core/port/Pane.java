package com.atakmap.android.quicksearch.plugin.core.port;

/** Host service: the search pane itself. */
public interface Pane {

    void hideKeyboard();

    /** Searches again now for the box's text (and redraws). */
    void searchAgain();

    /** Searches again once the current work is done (posted). */
    void searchAgainSoon();
}
