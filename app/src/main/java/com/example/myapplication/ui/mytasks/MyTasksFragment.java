package com.example.myapplication.ui.mytasks;

import android.os.Bundle;
import android.os.Handler;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.ui.calendar.CalendarActivity;
import com.example.myapplication.ui.taskslist.TasksListActivity;
import com.example.myapplication.ui.taskslist.TasksListMode;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

public class MyTasksFragment extends Fragment {
    private final TasksRepository repo = new TasksRepository();
    private final Handler handler = new Handler();
    private @Nullable ListenerRegistration countsReg;

    private @Nullable MyTasksCardsAdapter adapter;
    private @Nullable List<MyTasksCard> cards;
    
    private android.widget.ProgressBar overallProgress;
    private android.widget.TextView tvOverallPercent;
    private android.widget.TextView tvProgressSubtitle;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_my_tasks, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        overallProgress = view.findViewById(R.id.overall_progress_bar);
        tvOverallPercent = view.findViewById(R.id.tv_overall_percent);
        tvProgressSubtitle = view.findViewById(R.id.tv_progress_subtitle);

        RecyclerView rv = view.findViewById(R.id.cards);
        rv.setLayoutManager(new GridLayoutManager(requireContext(), 2));

        cards = new ArrayList<>();
        cards.add(new MyTasksCard("Today", "0", R.drawable.ic_card_today, ContextCompat.getColor(requireContext(), R.color.accent_today)));
        cards.add(new MyTasksCard("Overdue", "0", R.drawable.ic_card_overdue, ContextCompat.getColor(requireContext(), R.color.accent_overdue)));
        cards.add(new MyTasksCard("Upcoming", "0", R.drawable.ic_card_upcoming, ContextCompat.getColor(requireContext(), R.color.accent_upcoming)));
        cards.add(new MyTasksCard("My Priorities", "0", R.drawable.ic_card_priority, ContextCompat.getColor(requireContext(), R.color.accent_priorities)));
        cards.add(new MyTasksCard("Reminders", "0", R.drawable.ic_card_reminders, ContextCompat.getColor(requireContext(), R.color.brand_orange)));
        cards.add(new MyTasksCard("AI Planner", "AI", R.drawable.ic_sparkles, ContextCompat.getColor(requireContext(), R.color.brand_purple)));

        adapter = new MyTasksCardsAdapter(cards, card -> {
            if ("Today".equals(card.title)) {
                startActivity(TasksListActivity.newIntent(requireContext(), TasksListMode.TODAY));
            } else if ("Overdue".equals(card.title)) {
                startActivity(TasksListActivity.newIntent(requireContext(), TasksListMode.OVERDUE));
            } else if ("Upcoming".equals(card.title)) {
                startActivity(TasksListActivity.newIntent(requireContext(), TasksListMode.UPCOMING));
            } else if ("My Priorities".equals(card.title)) {
                startActivity(TasksListActivity.newIntent(requireContext(), TasksListMode.PRIORITIES));
            } else if ("Reminders".equals(card.title)) {
                startActivity(TasksListActivity.newIntent(requireContext(), TasksListMode.REMINDERS));
            } else if ("AI Planner".equals(card.title)) {
                com.example.myapplication.ui.taskslist.GoalPlannerSheet sheet = new com.example.myapplication.ui.taskslist.GoalPlannerSheet();
                sheet.show(getChildFragmentManager(), "GOAL_PLANNER");
            }
        });
        rv.setAdapter(adapter);
    }

    @Override
    public void onStart() {
        super.onStart();
        startCountListeners();
    }

    @Override
    public void onStop() {
        super.onStop();
        stopCountListeners();
    }

    private void startCountListeners() {
        stopCountListeners();
        countsReg = repo.getCounts((counts, err) -> {
            if (err != null || counts == null) return;
            int total = 0;
            int done = 0;
            // Note: Today counts in repository only count non-completed.
            // But we need total tasks. Let's rely on the counts map names.
            
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                setCount(entry.getKey(), entry.getValue());
            }
            
            updateOverallProgress(counts);
        });
    }

    private void updateOverallProgress(Map<String, Integer> counts) {
        Integer todayRemaining = counts.get("Today");
        Integer todayDone = counts.get("DoneToday");
        
        if (todayRemaining == null) todayRemaining = 0;
        if (todayDone == null) todayDone = 0;
        
        int total = todayRemaining + todayDone;
        int percent = 0;
        if (total > 0) {
            percent = (todayDone * 100) / total;
        }
        
        overallProgress.setProgress(percent);
        tvOverallPercent.setText(percent + "%");
        
        String subtitle;
        if (total == 0) {
            subtitle = getString(R.string.msg_no_tasks_today);
        } else if (percent == 0) {
            subtitle = getString(R.string.msg_first_task);
        } else if (percent < 50) {
            subtitle = getString(R.string.msg_keep_going);
        } else if (percent < 100) {
            subtitle = getString(R.string.msg_almost_there);
        } else {
            subtitle = getString(R.string.msg_all_done);
        }
        tvProgressSubtitle.setText(subtitle);
    }

    private void stopCountListeners() {
        if (countsReg != null) {
            countsReg.remove();
            countsReg = null;
        }
    }

    private void setCount(String title, int count) {
        if (cards == null || adapter == null) return;
        for (MyTasksCard c : cards) {
            if (title.equals(c.title)) {
                c.count = String.valueOf(count);
                adapter.notifyDataSetChanged();
                return;
            }
        }
    }

    private long startOfDayMillis() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}