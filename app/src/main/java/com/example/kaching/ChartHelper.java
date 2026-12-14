package com.example.kaching;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.Locale;

/**
 * Builds the charts and lists on the Admin Home and Reports screens from real report data.
 * Each chart lives in a "card" (the white box). We keep the card's heading row and rebuild the rest.
 */
final class ChartHelper {
    private ChartHelper() { }

    /** The card a heading sits in: heading -> header row -> card. */
    static LinearLayout cardOf(View heading) {
        return (LinearLayout) ((View) heading.getParent()).getParent();
    }

    /** Removes everything in the card except its header row (child 0). */
    static void clear(LinearLayout card) {
        while (card.getChildCount() > 1) card.removeViewAt(1);
    }

    static void empty(LinearLayout card, String message) {
        TextView tv = new TextView(card.getContext());
        tv.setText(message);
        tv.setTextSize(13);
        tv.setTextColor(ContextCompat.getColor(card.getContext(), R.color.muted));
        card.addView(tv);
    }

    /** "▲ 8.4% vs yesterday" in green, "▼" in red. pct == null -> nothing to compare with. */
    static void changeText(TextView tv, Double pct, String vs) {
        Context ctx = tv.getContext();
        if (pct == null) {
            tv.setText("No sales " + vs + " to compare");
            tv.setTextColor(ContextCompat.getColor(ctx, R.color.muted));
            return;
        }
        boolean up = pct >= 0;
        tv.setText((up ? "▲ " : "▼ ") + String.format(Locale.US, "%.1f", Math.abs(pct)) + "% vs " + vs);
        tv.setTextColor(ContextCompat.getColor(ctx, up ? R.color.green : R.color.red));
    }

    /** Column chart. labels and values must be the same length. */
    static void bars(LinearLayout card, List<String> labels, List<Double> values, int heightDp) {
        Context ctx = card.getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        int frameH = Math.round(heightDp * d);
        int minBar = Math.round(2 * d);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boolean many = values.size() > 12;
        if (!many) {
            row.setDividerDrawable(ContextCompat.getDrawable(ctx, R.drawable.divider_space));
            row.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        }

        double max = 0;
        for (double v : values) max = Math.max(max, v);

        LayoutInflater inflater = LayoutInflater.from(ctx);
        for (int i = 0; i < values.size(); i++) {
            View col = inflater.inflate(R.layout.item_bar_col, row, false);
            FrameLayout frame = col.findViewById(R.id.barFrame);
            frame.getLayoutParams().height = frameH;
            View bar = col.findViewById(R.id.barView);
            int h = max <= 0 ? minBar : Math.max(minBar, (int) Math.round(values.get(i) / max * frameH));
            bar.getLayoutParams().height = h;
            TextView label = col.findViewById(R.id.barLabel);
            label.setText((!many || i % 5 == 0) ? labels.get(i) : "");
            row.addView(col);
        }
        card.addView(row);
    }

    /** "Drinks  34%" with a progress bar under it. */
    static void percentRows(LinearLayout card, List<String> names, List<Double> values) {
        double total = 0;
        for (double v : values) total += v;
        LayoutInflater inflater = LayoutInflater.from(card.getContext());
        for (int i = 0; i < names.size(); i++) {
            View row = inflater.inflate(R.layout.item_percent_row, card, false);
            int pct = total <= 0 ? 0 : (int) Math.round(values.get(i) / total * 100);
            ((TextView) row.findViewById(R.id.txtRowName)).setText(names.get(i));
            ((TextView) row.findViewById(R.id.txtRowValue)).setText(pct + "%  ·  " + Fmt.peso(values.get(i)));
            ((ProgressBar) row.findViewById(R.id.barPercent)).setProgress(pct);
            card.addView(row);
        }
    }

    /** "Maria S.   ₱92,410.50" */
    static void moneyRows(LinearLayout card, List<String> names, List<Double> values) {
        LayoutInflater inflater = LayoutInflater.from(card.getContext());
        for (int i = 0; i < names.size(); i++) {
            View row = inflater.inflate(R.layout.item_money_row, card, false);
            ((TextView) row.findViewById(R.id.txtRowName)).setText(names.get(i));
            ((TextView) row.findViewById(R.id.txtRowValue)).setText(Fmt.peso(values.get(i)));
            card.addView(row);
        }
    }

    /** Ranked list: 1. Siopao Asado - 86 sold - ₱3,870.00 */
    static void bestSellers(LinearLayout card, List<Models.BestSeller> list, int limit) {
        Context ctx = card.getContext();
        LayoutInflater inflater = LayoutInflater.from(ctx);
        for (int i = 0; i < list.size() && i < limit; i++) {
            Models.BestSeller b = list.get(i);
            View row = inflater.inflate(R.layout.item_best_seller, card, false);
            TextView rank = row.findViewById(R.id.txtRank);
            rank.setText(String.valueOf(i + 1));
            if (i == 0) {
                rank.setBackgroundTintList(ContextCompat.getColorStateList(ctx, R.color.orange_tint));
                rank.setTextColor(ContextCompat.getColor(ctx, R.color.orange_text));
            }
            ((TextView) row.findViewById(R.id.txtName)).setText(b.name);
            ((TextView) row.findViewById(R.id.txtSold)).setText(b.qty + " sold");
            ((TextView) row.findViewById(R.id.txtRevenue)).setText(Fmt.peso(b.revenue));
            card.addView(row);
        }
    }
}
