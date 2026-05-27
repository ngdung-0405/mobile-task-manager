package com.example.myapplication.ui.taskslist;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.TaskEditorActivity;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.ui.taskslist.CommentsBottomSheet;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class TasksListActivity extends AppCompatActivity {
    private static final String EXTRA_MODE = "extra_mode";
    private static final String EXTRA_TARGET_DATE = "extra_target_date";

    public static Intent newIntent(Context ctx, TasksListMode mode) {
        Intent i = new Intent(ctx, TasksListActivity.class);
        i.putExtra(EXTRA_MODE, mode.name());
        return i;
    }

    public static Intent newIntentWithDate(Context ctx, TasksListMode mode, long targetDateMillis) {
        Intent i = new Intent(ctx, TasksListActivity.class);
        i.putExtra(EXTRA_MODE, mode.name());
        i.putExtra(EXTRA_TARGET_DATE, targetDateMillis);
        return i;
    }

    private final TasksRepository repo = new TasksRepository();
    private @Nullable ListenerRegistration registration;

    private TextView title;
    private View empty;
    private TextView tvEmptyText;
    private MaterialButton btnAddPriority;
    private RecyclerView list;
    private TasksAdapter adapter;
    private MaterialButton btnFilterOverdue;

    private RecyclerView calendarStrip;
    private HorizontalCalendarAdapter calendarAdapter;
    private final List<Date> calendarDates = new ArrayList<>();
    private long selectedDayStart;
    private TasksListMode mode;

    private final List<TaskRow> allTasksFromFirestore = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tasks_list);

        View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        title = findViewById(R.id.title);
        empty = findViewById(R.id.empty_state);
        tvEmptyText = findViewById(R.id.tv_empty_text);
        btnAddPriority = findViewById(R.id.btn_add_priority);
        list = findViewById(R.id.recycler);
        btnFilterOverdue = findViewById(R.id.btn_filter_overdue);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_ai_planner).setOnClickListener(v -> {
            GoalPlannerSheet sheet = new GoalPlannerSheet();
            sheet.show(getSupportFragmentManager(), "GOAL_PLANNER");
        });

        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TasksAdapter(
                taskId -> startActivity(TaskEditorActivity.newIntentEdit(this, taskId)),
                (taskId, isCompleted, isLeader, assignees) -> {
                    repo.updateTaskStatus(taskId, isCompleted, isLeader, assignees);
                },
                (taskId, projectId) -> CommentsBottomSheet.newInstance(taskId, projectId).show(getSupportFragmentManager(), "COMMENTS")
        );
        list.setAdapter(adapter);

        calendarStrip = findViewById(R.id.calendar_strip);
        calendarStrip.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));

        this.mode = readMode(); 
        adapter.setMode(this.mode);

        long targetMillis = getIntent().getLongExtra(EXTRA_TARGET_DATE, -1);
        Calendar c = Calendar.getInstance();
        if (targetMillis != -1) {
            c.setTimeInMillis(targetMillis);
        }
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        selectedDayStart = c.getTimeInMillis();
        
        if (targetMillis != -1 && this.mode != TasksListMode.PRIORITIES && this.mode != TasksListMode.REMINDERS) {
            updateModeFromDate(new Date(selectedDayStart));
            adapter.setMode(this.mode); // ensure adapter has the correct initial mode via intent
        }
        
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(selectedDayStart); // Center calendar strip around selected date instead of strictly today
        cal.add(Calendar.DAY_OF_YEAR, -15);
        for (int i = 0; i < 31; i++) {
            calendarDates.add(cal.getTime());
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }

        calendarAdapter = new HorizontalCalendarAdapter(calendarDates, date -> {
            selectedDayStart = startOfDay(date);
            updateModeFromDate(date);
            refreshDisplayList(); 
            updateHighlightUI();
        });
        calendarStrip.setAdapter(calendarAdapter);

        btnFilterOverdue.setOnClickListener(v -> {
            this.mode = TasksListMode.OVERDUE;
            selectedDayStart = -1;
            calendarAdapter.setSelectedDate(null);
            refreshDisplayList(); 
            updateHighlightUI();
        });

        btnAddPriority.setOnClickListener(v -> {
            PriorityPickerBottomSheet.newInstance().show(getSupportFragmentManager(), "PRIORITY_PICKER");
        });

        if (mode == TasksListMode.PRIORITIES || mode == TasksListMode.REMINDERS) {
            findViewById(R.id.calendar_nav_container).setVisibility(View.GONE);
        }

        if (mode == TasksListMode.PRIORITIES) {
            findViewById(R.id.fab_add_task).setOnClickListener(v -> {
                PriorityPickerBottomSheet.newInstance().show(getSupportFragmentManager(), "PRIORITY_PICKER");
            });
        } else {
            findViewById(R.id.fab_add_task).setOnClickListener(v -> startActivity(TaskEditorActivity.newIntentCreate(this)));
        }

        syncCalendarScroll();
        updateHighlightUI();
    }

    private void updateHighlightUI() {
        boolean isOverdueActive = (this.mode == TasksListMode.OVERDUE);
        if (isOverdueActive) {
            btnFilterOverdue.setBackgroundTintList(ColorStateList.valueOf(getResources().getColor(R.color.brand_error, null)));
            btnFilterOverdue.setTextColor(getResources().getColor(R.color.white, null));
        } else {
            btnFilterOverdue.setBackgroundTintList(ColorStateList.valueOf(0x15EF233C));
            btnFilterOverdue.setTextColor(getResources().getColor(R.color.brand_error, null));
        }
    }

    private void syncCalendarScroll() {
        if (selectedDayStart == -1) return;
        for (int i = 0; i < calendarDates.size(); i++) {
            if (startOfDay(calendarDates.get(i)) == selectedDayStart) {
                calendarStrip.scrollToPosition(i);
                calendarAdapter.setSelectedDate(calendarDates.get(i));
                break;
            }
        }
    }

    private long startOfDay(Date date) {
        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Override
    protected void onStart() {
        super.onStart();
        subscribeToAllTasks();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }

    private TasksListMode readMode() {
        String raw = getIntent().getStringExtra(EXTRA_MODE);
        if (raw == null) return TasksListMode.TODAY;
        try {
            return TasksListMode.valueOf(raw);
        } catch (Exception ignored) {
            return TasksListMode.TODAY;
        }
    }

    private void subscribeToAllTasks() {
        if (registration != null) return; 

        Query q = repo.queryAllTasks();
        registration = q.addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE, (snap, err) -> {
            if (err != null || snap == null) return;

            final String uid = getCurrentUid();
            final long now = System.currentTimeMillis();

            allTasksFromFirestore.clear();
            for (DocumentSnapshot doc : snap.getDocuments()) {
                TaskRow row = parseTask(doc, now, uid);
                if (row != null) allTasksFromFirestore.add(row);
            }
            refreshDisplayList();
        });
    }

    private void refreshDisplayList() {
        final long now = System.currentTimeMillis();
        final long todayStartLocal = startOfDayMillis(now);
        final String uid = getCurrentUid();

        List<TaskRow> overdue = new ArrayList<>();
        List<TaskRow> active = new ArrayList<>();
        List<TaskRow> upcoming = new ArrayList<>();
        List<TaskRow> completed = new ArrayList<>();

        for (TaskRow row : allTasksFromFirestore) {
            boolean isDone = row.completed || row.completedUserIds.contains(uid);

            if (this.mode == TasksListMode.PRIORITIES) {
                // Focus Mode: Only show what user manually picked, and only if NOT DONE
                if (!isDone && row.isMyPriority) {
                    active.add(row);
                }
                continue;
            } else if (this.mode == TasksListMode.OVERDUE) {
                if (!isDone && row.endAt < now) overdue.add(row);
                continue;
            } else if (this.mode == TasksListMode.REMINDERS) {
                if (!isDone && row.reminderBeforeMillis > 0) {
                    long triggerTime = row.endAt - row.reminderBeforeMillis;
                    long threshold = now + 86400000L; // 24 hours in the future
                    if (triggerTime <= threshold) {
                        if (row.endAt < now) overdue.add(row);
                        else active.add(row);
                    }
                }
                continue;
            } else if (selectedDayStart != -1) {
                long dayEnd = selectedDayStart + 86400000L;
                boolean overlaps = (row.startAt < dayEnd) && (row.endAt >= selectedDayStart);
                if (this.mode == TasksListMode.TODAY) {
                    if (!isDone && row.endAt < todayStartLocal) {
                        overdue.add(row);
                        continue;
                    }
                }
                if (!overlaps) continue;
            }

            if (isDone) {
                completed.add(row);
            } else if (row.endAt < now) {
                overdue.add(row);
            } else {
                active.add(row);
            }
        }

        Collections.sort(overdue, (r1, r2) -> Long.compare(r1.startAt, r2.startAt));
        Collections.sort(active, (r1, r2) -> Long.compare(r1.startAt, r2.startAt));
        Collections.sort(completed, (r2, r1) -> Long.compare(r1.endAt, r2.endAt));

        adapter.setSections(overdue, active, upcoming, completed);
        title.setText(modeTitle(this.mode));
        
        boolean isEmpty = overdue.isEmpty() && active.isEmpty() && completed.isEmpty();
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);

        // Smart Priorities UI adjustment
        android.widget.ImageView ivEmptyImg = findViewById(R.id.iv_empty_img);
        View fab = findViewById(R.id.fab_add_task);
        if (this.mode == TasksListMode.PRIORITIES) {
            if (isEmpty) {
                if (ivEmptyImg != null) ivEmptyImg.setVisibility(View.GONE);
                if (tvEmptyText != null) tvEmptyText.setVisibility(View.GONE);
                if (btnAddPriority != null) btnAddPriority.setVisibility(View.VISIBLE);
                if (fab != null) fab.setVisibility(View.GONE);
            } else {
                if (fab != null) fab.setVisibility(View.VISIBLE);
            }
        } else {
            if (isEmpty) {
                if (ivEmptyImg != null) ivEmptyImg.setVisibility(View.VISIBLE);
                if (tvEmptyText != null) tvEmptyText.setVisibility(View.VISIBLE);
                if (tvEmptyText != null) tvEmptyText.setText(R.string.empty_tasks);
                if (btnAddPriority != null) btnAddPriority.setVisibility(View.GONE);
            }
            if (fab != null) fab.setVisibility(View.VISIBLE);
        }
    }

    private TaskRow parseTask(DocumentSnapshot doc, long now, String uid) {
        try {
            String id = doc.getId();
            String t = doc.getString("title");
            long sAt = doc.getLong("startAt") != null ? (long) doc.get("startAt") : 0;
            long eAt = doc.getLong("endAt") != null ? (long) doc.get("endAt") : 0;
            String p = doc.getString("priority");
            String projectId = doc.getString("projectId");
            Boolean completedStatus = doc.getBoolean("completed");
            boolean isDone = completedStatus != null && completedStatus;
            long rBefore = doc.getLong("reminderBeforeMillis") != null ? (long) doc.get("reminderBeforeMillis") : 0;
            boolean isReminded = doc.getBoolean("reminded") != null && (boolean) doc.get("reminded");
            long cAt = doc.getLong("createdAt") != null ? (long) doc.get("createdAt") : 0;
            Boolean isMyPriority = doc.getBoolean("isMyPriority");
            
            java.util.List<String> assignees = new java.util.ArrayList<>();
            Object uidObj = doc.get("userId");
            if (uidObj instanceof java.util.List) {
                assignees.addAll((java.util.List<String>) uidObj);
            } else if (uidObj instanceof String) {
                assignees.add((String) uidObj);
            }

            java.util.List<String> doneUserIds = new java.util.ArrayList<>();
            Object doneObj = doc.get("completedUserIds");
            if (doneObj instanceof java.util.List) {
                doneUserIds.addAll((java.util.List<String>) doneObj);
            }

            boolean isLeader = (projectId == null); 
            TaskRow row = new TaskRow(id, t != null ? t : "(untitled)", sAt, eAt, p != null ? p : "MEDIUM", isDone, cAt, rBefore, isReminded, projectId, assignees, doneUserIds, isLeader);
            row.isMyPriority = isMyPriority != null && isMyPriority;
            return row;
        } catch (Exception e) {
            return null;
        }
    }

    private String getCurrentUid() {
        return com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
    }

    private void updateModeFromDate(Date date) {
        if (mode == TasksListMode.PRIORITIES || mode == TasksListMode.REMINDERS) return;
        long t = startOfDay(new Date());
        long target = startOfDay(date);
        if (target == t) this.mode = TasksListMode.TODAY;
        else if (target > t) this.mode = TasksListMode.UPCOMING;
        else this.mode = TasksListMode.PAST_DAY;
    }

    private int modeTitle(TasksListMode mode) {
        switch (mode) {
            case TODAY: return R.string.mode_today;
            case OVERDUE: return R.string.mode_overdue_all;
            case UPCOMING: return R.string.mode_upcoming;
            case PRIORITIES: return R.string.mode_priorities;
            case REMINDERS: return R.string.mode_reminders;
            case PAST_DAY: return R.string.mode_past;
            default: return R.string.nav_my_tasks;
        }
    }

    private long startOfDayMillis(long millis) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
