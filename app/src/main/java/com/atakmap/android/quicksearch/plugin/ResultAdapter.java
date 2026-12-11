package com.atakmap.android.quicksearch.plugin;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import com.atak.plugins.impl.PluginLayoutInflater;
import com.atakmap.android.maps.MapItem;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.quicksearch.plugin.core.Features;
import com.atakmap.android.quicksearch.plugin.core.Hit;
import com.atakmap.android.quicksearch.plugin.core.screen.ResultRow;
import com.atakmap.android.util.ATAKUtilities;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Draws the core's result rows (an optional "Go to" row, then the
 * results) with search_result_row.xml.
 */
final class ResultAdapter extends BaseAdapter {

    /** Runs a row's actions. */
    interface Actions {
        void run(String action);
    }

    private final Context pluginContext;
    private final MapView mapView;
    private final Actions actions;
    private final List<ResultRow> rows = new ArrayList<>();
    private List<Hit> hits = Collections.emptyList();

    ResultAdapter(Context pluginContext, MapView mapView, Actions actions) {
        this.pluginContext = pluginContext;
        this.mapView = mapView;
        this.actions = actions;
    }

    /** New rows, and the results their {@link ResultRow#hit} points at. */
    void setRows(List<ResultRow> newRows, List<Hit> newHits) {
        rows.clear();
        rows.addAll(newRows);
        hits = newHits;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public ResultRow getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).hit < 0 ? 0 : 1;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        if (v == null)
            v = PluginLayoutInflater.inflate(pluginContext,
                    R.layout.search_result_row, parent, false);

        ImageView icon = v.findViewById(R.id.row_icon);
        TextView title = v.findViewById(R.id.row_title);
        TextView detail = v.findViewById(R.id.row_detail);
        TextView distance = v.findViewById(R.id.row_distance);
        Button button = v.findViewById(R.id.row_pin);

        final ResultRow row = rows.get(position);
        icon.setImageDrawable(null);
        icon.clearColorFilter();
        if (ResultRow.ICON_POSITION.equals(row.icon)) {
            icon.setImageResource(android.R.drawable.ic_menu_mylocation);
        } else if (row.hit >= 0 && row.hit < hits.size()) {
            try {
                bindIcon(hits.get(row.hit), icon);
            } catch (RuntimeException ignored) {
                // an item with an odd icon shouldn't break the list
            }
        }
        title.setText(row.title);
        detail.setText(row.detail);
        detail.setVisibility(row.detailShown ? View.VISIBLE : View.GONE);
        distance.setText(row.distance);
        if (row.button != null) {
            button.setText(row.button.label);
            button.setVisibility(View.VISIBLE);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View b) {
                    actions.run(row.button.action);
                }
            });
        } else {
            button.setVisibility(View.GONE);
            button.setOnClickListener(null);
        }
        return v;
    }

    /** A result's own icon: the map item's, or the feature's style icon. */
    private void bindIcon(Hit hit, ImageView view) {
        if (hit.ref instanceof MapItem) {
            ATAKUtilities.setIcon(view, (MapItem) hit.ref);
        } else if (hit.ref instanceof Features.Entry) {
            Features.Entry e = (Features.Entry) hit.ref;
            if (e.iconUri != null)
                ATAKUtilities.setIcon(mapView.getContext(), view, e.iconUri,
                        e.iconColor);
        }
    }
}
