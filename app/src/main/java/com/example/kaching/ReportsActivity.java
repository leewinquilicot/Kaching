package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Sales reports (Admin). Day / Week / Month tabs load the real numbers from Supabase (admin_report).
 * "View All Transactions" opens the full list.
 */
public class ReportsActivity extends AppCompatActivity {

    private static final String[] PERIODS = {"day", "week", "month"};
    private static final String[] VS = {"yesterday", "last week", "last month"};
    private static final List<String> HOUR_LABELS =
            Arrays.asList("6a", "8a", "10a", "12p", "2p", "4p", "6p", "8p", "10p");

    private KaChingRepository repo;
    private int currentIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports);
        UiHelper.fitSystemBars(this); // keep content below the status bar
        NavHelper.setup(this);
        repo = KaChingRepository.get(this);

        // EVENT: Day / Week / Month tabs
        TextView[] tabs = {findViewById(R.id.tab0), findViewById(R.id.tab1), findViewById(R.id.tab2)};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            tabs[i].setOnClickListener(v -> {
                UiHelper.selectTab(tabs, index);
                load(index);
            });
        }
        UiHelper.selectTab(tabs, 0);

        // EVENT: View All Transactions button -> opens SalesHistoryActivity in Admin mode
        findViewById(R.id.btnViewAllTransactions).setOnClickListener(v -> {
            Session.isAdmin = true;
            startActivity(new Intent(this, SalesHistoryActivity.class));
        });

        // EVENT: share icon
        findViewById(R.id.btnExport).setOnClickListener(v ->
                Toast.makeText(this, "Export as PDF (additional feature)", Toast.LENGTH_SHORT).show());

        load(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load(currentIndex);
    }

    private void load(final int index) {
        currentIndex = index;
        final LocalDate today = Fmt.today();
        ((TextView) findViewById(R.id.txtSubtitle)).setText(rangeText(index, today));

        repo.adminReport(PERIODS[index], new ApiCallback<Models.AdminReport>() {
            @Override
            public void onSuccess(Models.AdminReport r) {
                if (isFinishing() || index != currentIndex) return; // a newer tab was tapped meanwhile
                bind(index, today, r);
            }

            @Override
            public void onError(String message, int status) {
                ApiUi.fail(ReportsActivity.this, message, status);
            }
        });
    }

    private String rangeText(int index, LocalDate today) {
        if (index == 0) {
            return today.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US));
        }
        if (index == 1) {
            LocalDate mon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return mon.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) + " – "
                    + mon.plusDays(6).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US));
        }
        return today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US));
    }

    private void bind(int index, LocalDate today, Models.AdminReport r) {
        ((TextView) findViewById(R.id.txtTotalSales)).setText(Fmt.peso(r.totalSales));
        ((TextView) findViewById(R.id.txtTxnCount)).setText(String.format(Locale.US, "%,d", r.txnCount));
        ((TextView) findViewById(R.id.txtAvg)).setText("Avg " + Fmt.peso(r.avgSale));
        ChartHelper.changeText((TextView) findViewById(R.id.txtChange), r.changePct, VS[index]);

        // ---- chart: hours (Day), days of the week (Week) or days of the month (Month)
        TextView heading = findViewById(R.id.dailyHeading);
        TextView txtBest = findViewById(R.id.txtBestDay);
        LinearLayout chartCard = ChartHelper.cardOf(heading);
        ChartHelper.clear(chartCard);

        List<String> labels = new ArrayList<>();
        List<String> names = new ArrayList<>();   // used for the "best" text
        List<Double> values = new ArrayList<>();

        if (index == 0) {
            heading.setText("Sales by hour");
            double[] buckets = new double[9];
            for (Models.HourPoint h : r.hourly) {
                buckets[Math.min(8, Math.max(0, (h.hour - 6) / 2))] += h.total;
            }
            for (int i = 0; i < 9; i++) {
                labels.add(HOUR_LABELS.get(i));
                names.add(HOUR_LABELS.get(i));
                values.add(buckets[i]);
            }
        } else {
            heading.setText("Daily sales");
            Map<String, Double> byDay = new HashMap<>();
            for (Models.DayPoint p : r.daily) byDay.put(p.day, p.total);

            LocalDate first;
            int days;
            if (index == 1) {
                first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                days = 7;
            } else {
                first = today.withDayOfMonth(1);
                days = today.lengthOfMonth();
            }
            for (int i = 0; i < days; i++) {
                LocalDate d = first.plusDays(i);
                Double v = byDay.get(d.toString());
                values.add(v == null ? 0.0 : v);
                if (index == 1) {
                    String dow = d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US);
                    labels.add(dow);
                    names.add(dow);
                } else {
                    labels.add(String.valueOf(d.getDayOfMonth()));
                    names.add(d.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)));
                }
            }
        }
        ChartHelper.bars(chartCard, labels, values, 120);

        int best = -1;
        double bestVal = 0;
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i) > bestVal) {
                bestVal = values.get(i);
                best = i;
            }
        }
        if (best < 0) {
            txtBest.setText("No sales yet");
        } else {
            txtBest.setText((index == 0 ? "Peak hour: " : "Best day: ") + names.get(best));
        }

        // ---- sales by category
        LinearLayout catCard = ChartHelper.cardOf(findViewById(R.id.categoryHeading));
        ChartHelper.clear(catCard);
        if (r.byCategory == null || r.byCategory.isEmpty()) {
            ChartHelper.empty(catCard, "No sales in this period.");
        } else {
            List<String> n = new ArrayList<>();
            List<Double> v = new ArrayList<>();
            for (Models.NamePoint p : r.byCategory) {
                n.add(p.name);
                v.add(p.total);
            }
            ChartHelper.percentRows(catCard, n, v);
        }

        // ---- sales per employee
        LinearLayout empCard = ChartHelper.cardOf(findViewById(R.id.employeeHeading));
        ChartHelper.clear(empCard);
        if (r.byEmployee == null || r.byEmployee.isEmpty()) {
            ChartHelper.empty(empCard, "No sales in this period.");
        } else {
            List<String> n = new ArrayList<>();
            List<Double> v = new ArrayList<>();
            for (Models.NamePoint p : r.byEmployee) {
                n.add(p.name);
                v.add(p.total);
            }
            ChartHelper.moneyRows(empCard, n, v);
        }
    }
}
