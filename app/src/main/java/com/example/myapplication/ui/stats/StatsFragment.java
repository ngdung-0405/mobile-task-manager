package com.example.myapplication.ui.stats;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.myapplication.R;
import com.example.myapplication.data.Priority;
import com.example.myapplication.data.TaskItem;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StatsFragment extends Fragment {

    private CircularProgressIndicator progressEfficiency;
    private TextView tvEfficiencyPercent;
    private LinearLayout chartContainer;
    private HorizontalScrollView scrollWeekly;

    private final TasksRepository repository = new TasksRepository();

    // Helper class for stacked data
    private static class DayStats {
        int completed = 0;
        int overdue = 0;
        int total = 0;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_stats, container, false);

        progressEfficiency = view.findViewById(R.id.progress_efficiency);
        tvEfficiencyPercent = view.findViewById(R.id.tv_efficiency_percent);
        chartContainer = view.findViewById(R.id.chart_container);
        scrollWeekly = view.findViewById(R.id.scroll_weekly);

        loadStats();

        return view;
    }

    private void loadStats() {
        repository.queryAllTasks().get().addOnSuccessListener(queryDocumentSnapshots -> {
            List<TaskItem> allTasks = new ArrayList<>();
            for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                TaskItem item = doc.toObject(TaskItem.class);
                if (item != null) allTasks.add(item);
            }
            updateStatsUI(allTasks);
        });
    }

    private void updateStatsUI(List<TaskItem> tasks) {
        if (getContext() == null) return;

        long now = System.currentTimeMillis();
        long startOfToday = getStartOfDay(now);
        long endOfToday = startOfToday + 86400000L;

        int todayTotal = 0;
        int todayDone = 0;
        int high = 0, medium = 0, low = 0;
        Map<Integer, DayStats> dailyHistory = new HashMap<>(); 

        // Initialize last 21 days for scrolling history
        for (int i = 0; i < 21; i++) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, -i);
            dailyHistory.put(c.get(Calendar.DAY_OF_YEAR), new DayStats());
        }

        String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();

        for (TaskItem task : tasks) {
            boolean isDone = task.completed || (task.completedUserIds != null && task.completedUserIds.contains(uid));

            // 1. Today Efficiency & Priority Distribution
            if (task.startAt >= startOfToday && task.startAt < endOfToday) {
                todayTotal++;
                if (isDone) {
                    todayDone++;
                }
            }

            // 3. Historical Pulse (Based on original Schedule StartAt)
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(task.startAt);
            int dayOfYear = c.get(Calendar.DAY_OF_YEAR);
            
            if (dailyHistory.containsKey(dayOfYear)) {
                DayStats ds = dailyHistory.get(dayOfYear);
                ds.total++;
                if (isDone) {
                    ds.completed++;
                } else if (task.endAt < now) {
                    // Overdue if not completed and endAt is in the past
                    ds.overdue++;
                }
            }
        }

        // Apply Today Efficiency
        int percent = todayTotal > 0 ? (todayDone * 100 / todayTotal) : 0;
        progressEfficiency.setProgress(percent, true);
        tvEfficiencyPercent.setText(percent + "%");

        // Apply Advanced Scrollable Stacked Bars
        drawAdvancedPulse(dailyHistory);
    }

    private void drawAdvancedPulse(Map<Integer, DayStats> stats) {
        chartContainer.removeAllViews();
        int maxTasksInDay = 1;
        for (DayStats ds : stats.values()) {
            if (ds.total > maxTasksInDay) maxTasksInDay = ds.total;
        }

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault());

        // Sort days (Oldest to Newest)
        for (int i = 20; i >= 0; i--) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, -i);
            DayStats ds = stats.getOrDefault(c.get(Calendar.DAY_OF_YEAR), new DayStats());
            String label = sdf.format(c.getTime());

            // Column Container
            LinearLayout column = new LinearLayout(getContext());
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(android.view.Gravity.CENTER_HORIZONTAL | android.view.Gravity.BOTTOM);
            LinearLayout.LayoutParams columnLp = new LinearLayout.LayoutParams(dpToPx(60), ViewGroup.LayoutParams.MATCH_PARENT);
            column.setLayoutParams(columnLp);

            // Stacked Bar Container
            LinearLayout barStack = new LinearLayout(getContext());
            barStack.setOrientation(LinearLayout.VERTICAL);
            barStack.setGravity(android.view.Gravity.BOTTOM);
            int totalPxHeight = dpToPx(140); // Max possible height inside card
            int actualPxHeight = (ds.total * totalPxHeight / maxTasksInDay) + dpToPx(8);
            LinearLayout.LayoutParams stackLp = new LinearLayout.LayoutParams(dpToPx(16), actualPxHeight);
            barStack.setLayoutParams(stackLp);
            barStack.setBackgroundResource(R.drawable.bg_neon_button);
            barStack.setClipToOutline(true);

            // Red Portion (Overdue)
            if (ds.overdue > 0) {
                View overdueBar = new View(getContext());
                LinearLayout.LayoutParams redLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0);
                redLp.weight = ds.overdue;
                overdueBar.setLayoutParams(redLp);
                overdueBar.setBackgroundColor(getContext().getColor(R.color.brand_error));
                barStack.addView(overdueBar);
            }

            // Green Portion (Completed)
            if (ds.completed > 0) {
                View completedBar = new View(getContext());
                LinearLayout.LayoutParams greenLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0);
                greenLp.weight = ds.completed;
                completedBar.setLayoutParams(greenLp);
                completedBar.setBackgroundColor(getContext().getColor(R.color.brand_primary));
                barStack.addView(completedBar);
            }
            
            // Empty/Upcoming portion if neither
            if (ds.total > (ds.completed + ds.overdue)) {
                 View pendingBar = new View(getContext());
                 LinearLayout.LayoutParams greyLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0);
                 greyLp.weight = ds.total - ds.completed - ds.overdue;
                 pendingBar.setLayoutParams(greyLp);
                 pendingBar.setBackgroundColor(getContext().getColor(R.color.app_divider));
                 barStack.addView(pendingBar);
            }

            // Label
            TextView tv = new TextView(getContext());
            tv.setText(label);
            tv.setTextSize(9);
            tv.setTextColor(getContext().getColor(R.color.text_secondary));
            tv.setGravity(android.view.Gravity.CENTER);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvLp.setMargins(0, dpToPx(8), 0, 0);
            tv.setLayoutParams(tvLp);

            column.addView(barStack);
            column.addView(tv);
            chartContainer.addView(column);
        }

        // Auto-scroll to end (most recent day)
        scrollWeekly.post(() -> scrollWeekly.fullScroll(View.FOCUS_RIGHT));
    }

    private long getStartOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round((float) dp * density);
    }
}
