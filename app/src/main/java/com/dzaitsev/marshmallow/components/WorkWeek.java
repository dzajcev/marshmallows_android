package com.dzaitsev.marshmallow.components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.AttributeSet;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import com.dzaitsev.marshmallow.R;
import com.google.android.material.button.MaterialButton;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Select by deadline or route date within the current search and status filter. */
public class WorkWeek extends HorizontalScrollView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EE, d MMM", new Locale("ru"));
    private final LinearLayout row;
    private final List<MaterialButton> buttons = new ArrayList<>();
    private final List<LocalDate> dates = new ArrayList<>();
    private Runnable changed;
    private int selected;

    public WorkWeek(Context context, AttributeSet attrs) {
        super(context, attrs);
        setHorizontalScrollBarEnabled(false);
        row = new LinearLayout(context);
        row.setPadding(dp(16), 0, dp(8), dp(4));
        addView(row);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    public void bind(Runnable onChange, Runnable refresh) {
        changed = onChange;
        var reload = button();
        reload.setIconResource(R.drawable.ic_refresh);
        reload.setIconPadding(0);
        reload.setContentDescription("Обновить список");
        reload.setOnClickListener(v -> refresh.run());
        LocalDate today = LocalDate.now();
        for (int i = 0; i < 9; i++) {
            int index = i;
            dates.add(i < 2 ? null : today.plusDays(i - 2));
            MaterialButton day = button();
            buttons.add(day);
            day.setOnClickListener(v -> {
                selected = selected == index ? 0 : index;
                changed.run();
            });
        }
        showCounts(List.of());
    }

    private MaterialButton button() {
        var b = new MaterialButton(getContext());
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setMinWidth(dp(48));
        b.setMinimumWidth(dp(48));
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setCornerRadius(dp(15));
        b.setTextSize(13);
        b.setPadding(dp(13), dp(5), dp(13), dp(5));
        b.setElevation(0);
        b.setStateListAnimator(null);
        b.setAllCaps(false);
        b.setBackgroundTintList(ColorStateList.valueOf(getContext().getColor(R.color.marsh_container)));
        b.setIconTint(ColorStateList.valueOf(getContext().getColor(R.color.marsh_accent)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMarginEnd(dp(7));
        row.addView(b, params);
        return b;
    }

    public boolean accepts(LocalDate date) {
        return matches(selected, date);
    }

    private boolean matches(int index, LocalDate date) {
        if (index == 0) return true;
        if (index == 1) return date != null && date.isBefore(dates.get(2));
        return Objects.equals(date, dates.get(index));
    }

    public void showCounts(List<LocalDate> values) {
        int[] counts = new int[dates.size()];
        for (LocalDate date : values) {
            for (int i = 0; i < dates.size(); i++) if (matches(i, date)) counts[i]++;
        }
        for (int i = 0; i < buttons.size(); i++) {
            String title = switch (i) {
                case 0 -> "Все даты";
                case 1 -> "Ранее";
                case 2 -> "Сегодня";
                case 3 -> "Завтра";
                default -> DATE.format(dates.get(i));
            };
            MaterialButton b = buttons.get(i);
            b.setText(title + "  ·  " + counts[i]);
            b.setSelected(i == selected);
            b.setBackgroundTintList(ColorStateList.valueOf(getContext().getColor(
                    i == selected ? R.color.marsh_accent : R.color.marsh_container)));
            b.setTextColor(getContext().getColor(i == selected ? R.color.white : R.color.marsh_accent));
        }
    }
}
