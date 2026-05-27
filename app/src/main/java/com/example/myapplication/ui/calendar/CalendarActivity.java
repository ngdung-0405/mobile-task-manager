package com.example.myapplication.ui.calendar;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.TaskEditorActivity;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.ui.taskslist.TaskRow;
import com.example.myapplication.ui.taskslist.TasksAdapter;
import com.google.firebase.firestore.ListenerRegistration;
import com.prolificinteractive.materialcalendarview.CalendarDay;
import com.prolificinteractive.materialcalendarview.MaterialCalendarView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CalendarActivity extends AppCompatActivity {
    private final TasksRepository repo = new TasksRepository();

    private @Nullable ListenerRegistration monthReg;
    private @Nullable ListenerRegistration dayReg;

    private MaterialCalendarView calendarView;
    private View empty;
    private RecyclerView list;
    private TasksAdapter adapter;

    private final Set<CalendarDay> daysWithTasks = new HashSet<>();
    private @Nullable TaskDaysDecorator decorator;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);

        calendarView = findViewById(R.id.calendar);
        empty = findViewById(R.id.empty_state);
        list = findViewById(R.id.recycler);
        list.setLayoutManager(new LinearLayoutManager(this));

        adapter = new TasksAdapter(
                taskId -> startActivity(TaskEditorActivity.newIntentEdit(this, taskId)),
                (taskId, isCompleted, isLeader, assignees) -> repo.updateTaskStatus(taskId, isCompleted, isLeader, assignees),
                (taskId, pId) -> com.example.myapplication.ui.taskslist.CommentsBottomSheet.newInstance(taskId, pId).show(getSupportFragmentManager(), "COMMENTS")
        );
        list.setAdapter(adapter);

        decorator = new TaskDaysDecorator(getColor(R.color.brand_purple), daysWithTasks);
        calendarView.addDecorator(decorator);

        calendarView.setOnDateChangedListener((widget, date, selected) -> {
            if (selected) subscribeDay(date);
        });

        CalendarDay today = CalendarDay.today();
        calendarView.setSelectedDate(today);
        subscribeMonth(today);
        subscribeDay(today);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (monthReg != null) monthReg.remove();
        if (dayReg != null) dayReg.remove();
    }

    private void subscribeMonth(CalendarDay anchor) {
        if (monthReg != null) monthReg.remove();

        long start = startOfMonthMillis(anchor);
        long end = startOfNextMonthMillis(anchor);

        monthReg = repo.queryToday(start, end)
                .addSnapshotListener((snap, err) -> {
                    if (err != null || snap == null) return;
                    daysWithTasks.clear();
                    for (var doc : snap.getDocuments()) {
                        Long startAt = doc.getLong("startAt");
                        if (startAt == null) continue;
                        Calendar cal = Calendar.getInstance();
                        cal.setTimeInMillis(startAt);
                        daysWithTasks.add(CalendarDay.from(
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH) + 1,
                                cal.get(Calendar.DAY_OF_MONTH)
                        ));
                    }
                    if (decorator != null) {
                        decorator.setDates(daysWithTasks);
                    }
                    calendarView.invalidateDecorators();
                });
    }

    private void subscribeDay(CalendarDay day) {
        if (dayReg != null) dayReg.remove();

        long start = startOfDayMillis(day);
        long end = start + 24 * 60 * 60 * 1000L;

        dayReg = repo.queryToday(start, end).addSnapshotListener((snap, err) -> {
            if (err != null || snap == null) return;
            long now = System.currentTimeMillis();
            List<TaskRow> overdue = new ArrayList<>();
            List<TaskRow> active = new ArrayList<>();
            List<TaskRow> completed = new ArrayList<>();

            for (var doc : snap.getDocuments()) {
                String id = doc.getId();
                String t = doc.getString("title");
                Long startAt = doc.getLong("startAt");
                Long endAt = doc.getLong("endAt");
                String pr = doc.getString("priority");
                Boolean cmp = doc.getBoolean("completed");
                Long createdAt = doc.getLong("createdAt");
                Long remAt = doc.getLong("reminderBeforeMillis");
                Boolean rem = doc.getBoolean("reminded");

                long sAt = startAt != null ? startAt : 0L;
                long eAt = endAt != null ? endAt : 0L;
                boolean isDone = cmp != null && cmp;
                long cAt = createdAt != null ? createdAt : 0L;
                long rBM = remAt != null ? remAt : 0L;
                boolean isRem = rem != null && rem;

                String pId = doc.getString("projectId");
                java.util.List<String> assignees = new java.util.ArrayList<>();
                Object uidObj = doc.get("userId");
                if (uidObj instanceof java.util.List) {
                    assignees.addAll((java.util.List<String>) uidObj);
                } else if (uidObj instanceof String) {
                    assignees.add((String) uidObj);
                }

                java.util.List<String> done = new java.util.ArrayList<>();
                Object doneObj = doc.get("completedUserIds");
                if (doneObj instanceof java.util.List) {
                    done.addAll((java.util.List<String>) doneObj);
                }

                TaskRow row = new TaskRow(id, t != null ? t : "(untitled)", sAt, eAt, pr != null ? pr : "MEDIUM", isDone, cAt, rBM, isRem, pId, assignees, done, false);
                
                String currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                boolean individualDone = done != null && done.contains(currentUid);
                boolean effectivelyDone = row.completed || individualDone;

                if (effectivelyDone) {
                    completed.add(row);
                } else if (eAt < now && eAt != 0) {
                    overdue.add(row);
                } else {
                    active.add(row);
                }
            }
            adapter.setSections(overdue, active, new ArrayList<>(), completed);
            boolean isEmpty = overdue.isEmpty() && active.isEmpty() && completed.isEmpty();
            empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        });
    }

    private long startOfDayMillis(CalendarDay day) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.YEAR, day.getYear());
        c.set(Calendar.MONTH, day.getMonth() - 1);
        c.set(Calendar.DAY_OF_MONTH, day.getDay());
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private long startOfMonthMillis(CalendarDay day) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.YEAR, day.getYear());
        c.set(Calendar.MONTH, day.getMonth() - 1);
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private long startOfNextMonthMillis(CalendarDay day) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.YEAR, day.getYear());
        c.set(Calendar.MONTH, day.getMonth() - 1);
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}