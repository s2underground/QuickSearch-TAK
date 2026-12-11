package com.atakmap.android.quicksearch.plugin;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;

import com.atak.plugins.impl.PluginLayoutInflater;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.preference.UnitPreferences;
import com.atakmap.android.quicksearch.plugin.atak.AtakFormats;
import com.atakmap.android.quicksearch.plugin.atak.AtakGrids;
import com.atakmap.android.quicksearch.plugin.atak.AtakMapControl;
import com.atakmap.android.quicksearch.plugin.atak.AtakMapItems;
import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.app.FileSearch;
import com.atakmap.android.quicksearch.plugin.core.app.QuickSearchApp;
import com.atakmap.android.quicksearch.plugin.core.port.Pane;
import com.atakmap.android.quicksearch.plugin.core.screen.Item;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.quicksearch.plugin.core.screen.Screen;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchBox;
import com.atakmap.android.quicksearch.plugin.core.screen.SearchScreen;
import com.atakmap.android.quicksearch.plugin.core.screen.Text;
import com.atakmap.coremap.log.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * The search panel: a text box, a status line and a results list. What
 * a search does and what the pane shows is the core's
 * ({@link QuickSearchApp}); this class is the Android side of it: the
 * views, the 200 ms debounce, the keyboard, and the background thread
 * that searches imported files.
 *
 * Typing searches map items right away on the UI thread, and features in
 * imported files (KML/KMZ, shapefiles, GPX, GeoJSON) on a background
 * thread; their results are merged when they arrive.
 */
final class SearchPane implements Pane {

    private static final String TAG = "QuickSearch.SearchPane";

    private static final long DEBOUNCE_MS = 200;

    private final MapView mapView;
    private final FeatureIndex featureIndex = new FeatureIndex();
    private final QuickSearchApp app;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            new ThreadFactory() {
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "QuickSearch-files");
                    t.setDaemon(true);
                    t.setPriority(Thread.MIN_PRIORITY);
                    return t;
                }
            });

    private final View root;
    private final EditText input;
    private final ImageButton clear;
    private final TextView status;
    private final ResultAdapter adapter;

    private final Runnable runSearch = new Runnable() {
        @Override
        public void run() {
            refresh();
        }
    };
    private final Runnable showKeyboardTask = new Runnable() {
        @Override
        public void run() {
            showKeyboard();
        }
    };

    SearchPane(Context pluginContext, MapView mapView) {
        this.mapView = mapView;
        this.app = new QuickSearchApp(AtakGrids.INSTANCE,
                new AtakFormats(new UnitPreferences(mapView.getContext())),
                new AtakMapControl(mapView), new AtakMapItems(mapView),
                featureIndex, this,
                new com.atakmap.android.quicksearch.plugin.core.port.Log() {
                    @Override
                    public void warn(String message, Throwable t) {
                        Log.w(TAG, message, t);
                    }
                });

        root = PluginLayoutInflater.inflate(pluginContext,
                R.layout.search_pane, null);
        input = root.findViewById(R.id.search_input);
        clear = root.findViewById(R.id.search_clear);
        status = root.findViewById(R.id.search_status);
        ListView list = root.findViewById(R.id.search_results);

        SearchBox box = SearchScreen.box("");
        input.setHint(box.hint);
        clear.setContentDescription(box.clearLabel);

        adapter = new ResultAdapter(pluginContext, mapView,
                new ResultAdapter.Actions() {
                    @Override
                    public void run(String action) {
                        app.run(action);
                    }
                });
        list.setAdapter(adapter);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view,
                    int position, long id) {
                app.run(adapter.getItem(position).tap);
            }
        });
        list.setOnItemLongClickListener(
                new AdapterView.OnItemLongClickListener() {
                    @Override
                    public boolean onItemLongClick(AdapterView<?> parent,
                            View view, int position, long id) {
                        app.run(adapter.getItem(position).longPress);
                        return true;
                    }
                });

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c,
                    int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int st, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                clear.setVisibility(SearchScreen.box(s.toString()).clearShown
                        ? View.VISIBLE
                        : View.INVISIBLE);
                handler.removeCallbacks(runSearch);
                handler.postDelayed(runSearch, DEBOUNCE_MS);
            }
        });

        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId,
                    KeyEvent event) {
                return onEnter(actionId, event);
            }
        });

        clear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                input.setText("");
                input.requestFocus();
                showKeyboard();
            }
        });
        clear.setVisibility(View.INVISIBLE);

        refresh();
    }

    /** Enter / Search on the keyboard: go to the coordinate or top hit. */
    private boolean onEnter(int actionId, KeyEvent event) {
        boolean enter = actionId == EditorInfo.IME_ACTION_SEARCH
                || actionId == EditorInfo.IME_ACTION_GO
                || actionId == EditorInfo.IME_ACTION_DONE
                || (event != null
                        && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN);
        if (!enter)
            return false;
        handler.removeCallbacks(runSearch);
        app.enter(input.getText().toString());
        return true;
    }

    View getView() {
        return root;
    }

    /** Called each time the pane is shown. */
    void onShown() {
        refresh(); // the map may have changed since last time
        input.requestFocus();
        input.selectAll();
        handler.postDelayed(showKeyboardTask, 150);
    }

    void onHidden() {
        handler.removeCallbacks(runSearch);
        hideKeyboard();
    }

    void dispose() {
        handler.removeCallbacksAndMessages(null);
        app.cancel(); // drop any result still in flight
        worker.shutdownNow();
        featureIndex.dispose();
    }

    // ---- searching ------------------------------------------------------

    private void refresh() {
        final FileSearch job = app.begin(input.getText().toString());
        if (job != null) {
            try {
                featureIndex.refreshSources(mapView);
            } catch (RuntimeException e) {
                Log.w(TAG, "could not list imported files", e);
            }
            try {
                worker.execute(new Runnable() {
                    @Override
                    public void run() {
                        searchFiles(job);
                    }
                });
            } catch (RuntimeException e) {
                app.filesNotSearched(job); // worker shut down
            }
        }
        showResults();
    }

    /** Worker thread. */
    private void searchFiles(final FileSearch job) {
        if (!app.isCurrent(job))
            return; // a newer search is already queued
        List<Hit> found;
        try {
            found = Features.search(featureIndex.ensureBuilt(), job.query,
                    job.originLat, job.originLon);
        } catch (Throwable t) {
            Log.e(TAG, "imported file search failed", t);
            found = Collections.emptyList();
        }
        final List<Hit> result = found;
        handler.post(new Runnable() {
            @Override
            public void run() {
                if (app.filesFound(job, result))
                    showResults();
            }
        });
    }

    private void showResults() {
        Screen screen = app.screen();
        List<ResultRow> rows = new ArrayList<>();
        for (Item it : screen.items())
            if (it instanceof ResultRow)
                rows.add((ResultRow) it);
        adapter.setRows(rows, app.shown());
        status.setText(((Text) screen.slot(SearchScreen.SLOT_STATUS)).text);
    }

    // ---- Pane (the core asks) -------------------------------------------

    @Override
    public void searchAgain() {
        refresh();
    }

    @Override
    public void searchAgainSoon() {
        mapView.post(runSearch);
    }

    // ---- keyboard -------------------------------------------------------

    private InputMethodManager imm() {
        return (InputMethodManager) mapView.getContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    private void showKeyboard() {
        InputMethodManager imm = imm();
        if (imm != null && input.isShown())
            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }

    @Override
    public void hideKeyboard() {
        InputMethodManager imm = imm();
        if (imm != null)
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }
}
