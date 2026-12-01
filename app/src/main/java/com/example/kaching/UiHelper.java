package com.example.kaching;

import android.widget.TextView;

import androidx.core.content.ContextCompat;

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
}
