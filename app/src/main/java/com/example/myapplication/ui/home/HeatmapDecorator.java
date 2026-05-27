package com.example.myapplication.ui.home;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

import androidx.core.content.ContextCompat;

import com.example.myapplication.R;
import com.prolificinteractive.materialcalendarview.CalendarDay;
import com.prolificinteractive.materialcalendarview.DayViewDecorator;
import com.prolificinteractive.materialcalendarview.DayViewFacade;

import java.util.HashSet;
import java.util.Set;

public class HeatmapDecorator implements DayViewDecorator {

    private final Set<CalendarDay> dates;
    private final GradientDrawable drawable;

    public HeatmapDecorator(Context context, Set<CalendarDay> dates, int level) {
        this.dates = new HashSet<>(dates);
        this.drawable = new GradientDrawable();
        this.drawable.setShape(GradientDrawable.OVAL);
        
        int color = ContextCompat.getColor(context, R.color.brand_primary);
        
        // Adjust alpha based on task density level
        // Level 1: 1 task (20% opacity ~51)
        // Level 2: 2 tasks (50% opacity ~128)
        // Level 3: 3+ tasks (100% opacity 255)
        int alpha = 51;
        if (level == 2) {
            alpha = 128;
        } else if (level >= 3) {
            alpha = 255;
        }
        
        // To apply alpha to an integer color:
        int colorWithAlpha = androidx.core.graphics.ColorUtils.setAlphaComponent(color, alpha);
        this.drawable.setColor(colorWithAlpha);
    }

    @Override
    public boolean shouldDecorate(CalendarDay day) {
        return dates.contains(day);
    }

    @Override
    public void decorate(DayViewFacade view) {
        view.setBackgroundDrawable(drawable);
    }
}
