package com.dzaitsev.marshmallow.utils;

import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.core.content.ContextCompat;

public final class ScreenStyle {
    private ScreenStyle() {
    }

    public static void badge(TextView view, @ColorRes int surface, @ColorRes int text) {
        var context = view.getContext();
        var background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(context, surface));
        background.setCornerRadius(8 * context.getResources().getDisplayMetrics().density);
        view.setBackground(background);
        view.setTextColor(ContextCompat.getColor(context, text));
    }
}
