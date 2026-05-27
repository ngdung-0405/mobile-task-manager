package com.example.myapplication.ui.calendar;

import com.prolificinteractive.materialcalendarview.CalendarDay;
import com.prolificinteractive.materialcalendarview.DayViewDecorator;
import com.prolificinteractive.materialcalendarview.DayViewFacade;
import com.prolificinteractive.materialcalendarview.spans.DotSpan;

import java.util.HashSet;
import java.util.Set;

public class TaskDaysDecorator implements DayViewDecorator {
    private final int color;
    private final HashSet<CalendarDay> dates;

    public TaskDaysDecorator(int color, Set<CalendarDay> dates) {
        this.color = color;
        this.dates = new HashSet<>(dates);
    }

    public void setDates(Set<CalendarDay> dates) {
        this.dates.clear();
        this.dates.addAll(dates);
    }

    @Override
    public boolean shouldDecorate(CalendarDay day) {
        return dates.contains(day);
    }

    @Override
    public void decorate(DayViewFacade view) {
        view.addSpan(new DotSpan(6f, color));
    }
}

