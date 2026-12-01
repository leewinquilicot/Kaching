package com.example.kaching;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

/**
 * NavHelper builds the bottom menu for every screen.
 *
 * Why a helper? 10 screens have the same bottom menu. Writing the same
 * click code 10 times would be long and easy to break, so it lives here once.
 *
 * How to use (inside onCreate, after setContentView):
 *     NavHelper.setup(this);
 */
public class NavHelper {

    // The 5 screens of each menu, in the same order as the tabs (left to right)
    private static final Class<?>[] EMPLOYEE_SCREENS = {
            EmployeeHomeActivity.class,
            CheckoutActivity.class,
            StockInActivity.class,
            SalesHistoryActivity.class,
            ProfileActivity.class
    };

    private static final Class<?>[] ADMIN_SCREENS = {
            AdminHomeActivity.class,
            ProductsActivity.class,
            InventoryActivity.class,
            ReportsActivity.class,
            UsersActivity.class
    };

    // The ids of the 5 tabs (they are the same in nav_employee.xml and nav_admin.xml)
    private static final int[] TAB_IDS = {R.id.nav1, R.id.nav2, R.id.nav3, R.id.nav4, R.id.nav5};

    public static void setup(final Activity activity) {
        // 1. Pick the menu that matches the logged-in role
        int layout;
        Class<?>[] screens;
        if (Session.isAdmin) {
            layout = R.layout.nav_admin;
            screens = ADMIN_SCREENS;
        } else {
            layout = R.layout.nav_employee;
            screens = EMPLOYEE_SCREENS;
        }

        // 2. Put that menu inside the empty FrameLayout at the bottom of the screen
        FrameLayout container = activity.findViewById(R.id.navContainer);
        container.removeAllViews();
        activity.getLayoutInflater().inflate(layout, container, true);

        int green = ContextCompat.getColor(activity, R.color.green);

        // 3. Go through the 5 tabs
        for (int i = 0; i < TAB_IDS.length; i++) {
            LinearLayout tab = activity.findViewById(TAB_IDS[i]);
            ImageView icon = (ImageView) tab.getChildAt(0);   // first child = icon
            TextView label = (TextView) tab.getChildAt(1);    // second child = text

            final Class<?> target = screens[i];

            if (activity.getClass() == target) {
                // This tab is the screen we are on: make it green
                icon.setBackgroundResource(R.drawable.bg_nav_active);
                icon.setImageTintList(ColorStateList.valueOf(green));
                label.setTextColor(green);
                label.setTypeface(null, Typeface.BOLD);
            } else {
                // Other tabs: open that screen when tapped
                tab.setOnClickListener(v -> {
                    Intent intent = new Intent(activity, target);
                    activity.startActivity(intent);
                    activity.overridePendingTransition(0, 0); // no slide animation, feels like tabs
                    activity.finish();                         // close this screen so they don't pile up
                });
            }
        }
    }
}
