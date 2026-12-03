package com.example.kaching;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Small helpers for the two "pick one" controls used on many screens:
 *  - chips   (Today / Yesterday / This week ...)
 *  - tabs    (Stock-in | Adjustment, Day | Week | Month ...)
 */
public class UiHelper {

    /** Makes chips[selected] green and all other chips white. */
    public static void selectChip(TextView[] chips, int selected) {
        for (int i = 0; i < chips.length; i++) {
            if (i == selected) {
                chips[i].setBackgroundResource(R.drawable.bg_chip_on);
                chips[i].setTextColor(ContextCompat.getColor(chips[i].getContext(), R.color.white));
            } else {
                chips[i].setBackgroundResource(R.drawable.bg_chip);
                chips[i].setTextColor(ContextCompat.getColor(chips[i].getContext(), R.color.ink));
            }
        }
    }

    /** Gives tabs[selected] the white "raised" look; the others become plain grey text. */
    public static void selectTab(TextView[] tabs, int selected) {
        for (int i = 0; i < tabs.length; i++) {
            if (i == selected) {
                tabs[i].setBackgroundResource(R.drawable.bg_segment_on);
                tabs[i].setTextColor(ContextCompat.getColor(tabs[i].getContext(), R.color.green));
            } else {
                tabs[i].setBackground(null);
                tabs[i].setTextColor(ContextCompat.getColor(tabs[i].getContext(), R.color.muted));
            }
        }
    }

    /**
     * Keeps the screen away from the phone's status bar (top) and navigation bar (bottom).
     *
     * New Android versions draw the app BEHIND the status bar (edge-to-edge),
     * so the title would overlap the clock and battery. This adds exactly the
     * status bar's height as extra top padding to the green bar (id: appBar),
     * so the green color still fills behind the clock but the text sits below it.
     *
     * Call it in onCreate, right after setContentView:  UiHelper.fitSystemBars(this);
     */
    public static void fitSystemBars(Activity activity) {
        // The outermost view of the layout
        View root = ((ViewGroup) activity.findViewById(android.R.id.content)).getChildAt(0);

        // Top: the green bar if the screen has one, otherwise the whole screen (Splash)
        View top = activity.findViewById(R.id.appBar);
        if (top == null) top = root;

        // Bottom: the bottom menu if the screen has one, otherwise the whole screen
        View bottom = activity.findViewById(R.id.navContainer);
        if (bottom == null) bottom = root;

        // Remember the padding from the XML so we only ADD the bar heights to it
        final View topView = top;
        final View bottomView = bottom;
        final int topStart = topView.getPaddingTop();
        final int bottomStart = bottomView.getPaddingBottom();

        // EVENT: Android tells us how tall the system bars (and keyboard) are
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets keyboard = insets.getInsets(WindowInsetsCompat.Type.ime());

            topView.setPadding(topView.getPaddingLeft(), topStart + bars.top,
                    topView.getPaddingRight(), topView.getPaddingBottom());

            // when the keyboard is open, push the screen up above it
            int bottomInset = Math.max(bars.bottom, keyboard.bottom);
            bottomView.setPadding(bottomView.getPaddingLeft(), bottomView.getPaddingTop(),
                    bottomView.getPaddingRight(), bottomStart + bottomInset);
            return insets;
        });
    }

    /**
     * Shows or hides the offline banner and disables/enables the primary action button.
     */
    public static void setOfflineBannerVisible(Activity activity, boolean isOffline, int primaryButtonId) {
        View banner = activity.findViewById(R.id.offlineBanner);
        if (banner != null) {
            banner.setVisibility(isOffline ? View.VISIBLE : View.GONE);
        }
        View primaryBtn = activity.findViewById(primaryButtonId);
        if (primaryBtn != null) {
            primaryBtn.setEnabled(!isOffline);
            primaryBtn.setAlpha(isOffline ? 0.5f : 1.0f);
        }
    }
}
