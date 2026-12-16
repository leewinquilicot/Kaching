package com.example.kaching;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Notification list opened from the bell button on Admin and Employee home screens.
 * Data comes from the get_notifications() Supabase RPC.
 */
public class NotificationsActivity extends AppCompatActivity {

    private KaChingRepository repo;
    private LinearLayout notificationsList;
    private TextView txtSubtitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);
        UiHelper.fitSystemBars(this);

        repo = KaChingRepository.get(this);
        notificationsList = findViewById(R.id.notificationsList);
        txtSubtitle = findViewById(R.id.txtSubtitle);

        ImageButton btnBack = findViewById(R.id.btnBack);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        loadNotifications();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNotifications();
    }

    private void loadNotifications() {
        if (notificationsList == null) return;
        notificationsList.removeAllViews();

        TextView loading = new TextView(this);
        loading.setText("Loading notifications...");
        loading.setTextColor(ContextCompat.getColor(this, R.color.muted));
        loading.setPadding(16, 24, 16, 24);
        notificationsList.addView(loading);

        repo.listNotifications(new ApiCallback<List<Models.NotificationItem>>() {
            @Override
            public void onSuccess(List<Models.NotificationItem> list) {
                if (isFinishing()) return;
                notificationsList.removeAllViews();

                int count = list == null ? 0 : list.size();
                if (txtSubtitle != null) {
                    txtSubtitle.setText(count == 0 ? "No alerts right now"
                            : count + (count == 1 ? " notification" : " notifications"));
                }

                if (count == 0) {
                    TextView empty = new TextView(NotificationsActivity.this);
                    empty.setText("You're all caught up. No notifications to show.");
                    empty.setTextColor(ContextCompat.getColor(NotificationsActivity.this, R.color.muted));
                    empty.setPadding(16, 40, 16, 40);
                    notificationsList.addView(empty);
                    return;
                }

                LayoutInflater inflater = LayoutInflater.from(NotificationsActivity.this);
                for (Models.NotificationItem item : list) {
                    View row = inflater.inflate(R.layout.item_notifications, notificationsList, false);

                    TextView txtBadge = row.findViewById(R.id.txtBadge);
                    TextView txtTitle = row.findViewById(R.id.txtTitle);
                    TextView txtMessage = row.findViewById(R.id.txtMessage);
                    TextView txtTime = row.findViewById(R.id.txtTime);

                    txtTitle.setText(item.title == null ? "Notification" : item.title);
                    txtMessage.setText(item.message == null ? "" : item.message);
                    txtTime.setText(formatTime(item.createdAt));

                    styleBadge(txtBadge, item);

                    row.setOnClickListener(v -> handleNotificationClick(item));
                    notificationsList.addView(row);
                }
            }

            @Override
            public void onError(String message, int status) {
                if (isFinishing()) return;
                notificationsList.removeAllViews();
                TextView err = new TextView(NotificationsActivity.this);
                err.setText("Could not load notifications: " + message);
                err.setTextColor(ContextCompat.getColor(NotificationsActivity.this, R.color.red));
                err.setPadding(16, 24, 16, 24);
                notificationsList.addView(err);
            }
        });
    }

    private void styleBadge(TextView badge, Models.NotificationItem item) {
        String sev = item.severity == null ? "medium" : item.severity.toLowerCase(Locale.ROOT);
        String type = item.type == null ? "" : item.type.toLowerCase(Locale.ROOT);

        if ("high".equals(sev) || "out_of_stock".equals(type) || "voided_sale".equals(type)) {
            badge.setText("!");
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.red_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.red));
        } else if ("inventory".equals(type)) {
            badge.setText("i");
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.blue_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.blue_text));
        } else {
            badge.setText("!");
            badge.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.orange_tint));
            badge.setTextColor(ContextCompat.getColor(this, R.color.orange_text));
        }
    }

    private void handleNotificationClick(Models.NotificationItem item) {
        String type = item.type == null ? "" : item.type.toLowerCase(Locale.ROOT);
        if ("low_stock".equals(type) || "out_of_stock".equals(type)) {
            startActivity(new Intent(this, InventoryActivity.class));
        } else if ("voided_sale".equals(type)) {
            startActivity(new Intent(this, SalesHistoryActivity.class));
        } else if ("inventory".equals(type)) {
            startActivity(new Intent(this, InventoryActivity.class));
        }
    }

    private String formatTime(String iso) {
        if (iso == null || iso.isEmpty()) return "";
        try {
            OffsetDateTime odt = OffsetDateTime.parse(iso)
                    .atZoneSameInstant(ZoneId.of("Asia/Manila")).toOffsetDateTime();
            return odt.format(DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US));
        } catch (Exception e) {
            return iso;
        }
    }
}