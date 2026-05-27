package com.example.myapplication;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.myapplication.data.Priority;
import com.example.myapplication.data.TaskItem;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.service.CalendarSyncHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class TaskEditorActivity extends AppCompatActivity {
    private static final String EXTRA_TASK_ID = "extra_task_id";

    private final TasksRepository repo = new TasksRepository();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy, HH:mm", Locale.getDefault());

    private @Nullable String taskId;
    private long startAt;
    private long endAt;
    private boolean completed;
    private boolean isMyPriority;
    private long reminderBeforeMillis = 3600000L; // Mặc định 1 giờ
    private boolean reminded;
    private long createdAt;
    private long completedAt;
    private long customReminderTime = 0; // Thời gian nhắc nhở tùy chọn (epoch millis)
    private String projectId;
    private java.util.List<String> assigneeIds = new java.util.ArrayList<>();
    private java.util.List<String> completedUserIds = new java.util.ArrayList<>();

    private TextInputEditText etTitle;
    private TextInputEditText etDesc;
    private MaterialButton btnStartDate;
    private MaterialButton btnStartTime;
    private MaterialButton btnEndDate;
    private MaterialButton btnEndTime;
    private com.google.android.material.chip.ChipGroup chipGroupReminder;
    private MaterialButton btnSave;
    private MaterialButton btnDelete;
    private MaterialButtonToggleGroup togglePriority;
    private android.widget.TextView tvReminderSummary;
    private com.google.android.material.card.MaterialCardView cardAssignee;
    private MaterialButton btnSelectAssignee;
    private java.util.List<String> memberIds = new java.util.ArrayList<>();
    private java.util.Map<String, String> memberNames = new java.util.HashMap<>();

    public static Intent newIntentCreate(Context ctx) {
        return new Intent(ctx, TaskEditorActivity.class);
    }

    public static Intent newIntentEdit(Context ctx, String taskId) {
        Intent i = new Intent(ctx, TaskEditorActivity.class);
        i.putExtra(EXTRA_TASK_ID, taskId);
        return i;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_editor);

        android.view.View root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        taskId = getIntent().getStringExtra(EXTRA_TASK_ID);
        long now = System.currentTimeMillis();
        startAt = now;
        endAt = now + 60 * 60 * 1000L;

        etTitle = findViewById(R.id.et_title);
        etDesc = findViewById(R.id.et_desc);
        btnStartDate = findViewById(R.id.btn_start_date);
        btnStartTime = findViewById(R.id.btn_start_time);
        btnEndDate = findViewById(R.id.btn_end_date);
        btnEndTime = findViewById(R.id.btn_end_time);
        chipGroupReminder = findViewById(R.id.chip_group_reminder);
        btnSave = findViewById(R.id.btn_save);
        btnDelete = findViewById(R.id.btn_delete);
        togglePriority = findViewById(R.id.toggle_priority);
        tvReminderSummary = findViewById(R.id.tv_reminder_summary);
        cardAssignee = findViewById(R.id.card_assignee);
        btnSelectAssignee = findViewById(R.id.btn_select_assignee);

        // default selection
        togglePriority.check(R.id.priority_medium);

        btnStartDate.setOnClickListener(v -> pickDate(true));
        btnStartTime.setOnClickListener(v -> pickTime(true));
        btnEndDate.setOnClickListener(v -> pickDate(false));
        btnEndTime.setOnClickListener(v -> pickTime(false));

        chipGroupReminder.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chip_1h) {
                reminderBeforeMillis = 3600000L;
                customReminderTime = 0;
            } else if (checkedId == R.id.chip_1d) {
                reminderBeforeMillis = 86400000L;
                customReminderTime = 0;
            } else if (checkedId == R.id.chip_1w) {
                reminderBeforeMillis = 604800000L;
                customReminderTime = 0;
            } else if (checkedId == R.id.chip_custom) {
                if (customReminderTime == 0) pickCustomReminder();
            }
            updateReminderUI();
        });

        findViewById(R.id.btn_custom_reminder_time).setOnClickListener(v -> pickCustomReminder());

        btnSave.setOnClickListener(v -> onSave());
        btnDelete.setOnClickListener(v -> onDelete());
        btnSelectAssignee.setOnClickListener(v -> pickAssignee());
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        syncTimeButtons();

        TextView tvHeader = findViewById(R.id.title);
        if (!TextUtils.isEmpty(taskId)) {
            tvHeader.setText(R.string.task_edit_title);
            btnDelete.setVisibility(android.view.View.VISIBLE);
            loadTask(taskId);
        } else {
            tvHeader.setText(R.string.task_create_btn);
            btnDelete.setVisibility(android.view.View.GONE);
            isMyPriority = false; 
            togglePriority.check(R.id.priority_high); 
            projectId = getIntent().getStringExtra("EXTRA_PROJECT_ID");
            if (projectId != null) {
                cardAssignee.setVisibility(android.view.View.VISIBLE);
                loadProjectMembers();
            }
        }
    }

    private void loadProjectMembers() {
        if (projectId == null) return;
        repo.getProject(projectId).addOnSuccessListener(doc -> {
            if (doc.exists()) {
                com.example.myapplication.data.Project p = doc.toObject(com.example.myapplication.data.Project.class);
                if (p != null) {
                    if (p.memberIds != null) {
                        this.memberIds = p.memberIds;
                        fetchMemberNames();
                    }
                    
                    // Permission Check: Only LEADERS can edit project tasks
                    String currentUid = FirebaseAuth.getInstance().getUid();
                    String role = "MEMBER";
                    if (p.roles != null) {
                        role = p.roles.getOrDefault(currentUid, "MEMBER");
                    }
                    
                    boolean isLeader = "LEADER".equalsIgnoreCase(role);
                    if (!isLeader) {
                        setReadOnlyMode(true);
                    }
                }
            }
        });
    }

    private void setReadOnlyMode(boolean readOnly) {
        if (!readOnly) return;

        TextView tvHeader = findViewById(R.id.title);
        tvHeader.setText(R.string.task_details_title);
        
        etTitle.setEnabled(false);
        etDesc.setEnabled(false);
        btnStartDate.setEnabled(false);
        btnStartTime.setEnabled(false);
        btnEndDate.setEnabled(false);
        btnEndTime.setEnabled(false);
        btnSelectAssignee.setEnabled(false);
        
        for (int i = 0; i < chipGroupReminder.getChildCount(); i++) {
            chipGroupReminder.getChildAt(i).setEnabled(false);
        }
        findViewById(R.id.btn_custom_reminder_time).setEnabled(false);
        
        for (int i = 0; i < togglePriority.getChildCount(); i++) {
            togglePriority.getChildAt(i).setEnabled(false);
        }
        
        btnDelete.setVisibility(android.view.View.GONE);
        
        Toast.makeText(this, R.string.msg_read_only_mode, Toast.LENGTH_LONG).show();
    }

    private void fetchMemberNames() {
        com.google.firebase.firestore.FirebaseFirestore db = com.google.firebase.firestore.FirebaseFirestore.getInstance();
        for (String uid : memberIds) {
            db.collection("users").document(uid).get().addOnSuccessListener(userDoc -> {
                if (userDoc.exists()) {
                    String name = userDoc.getString("name");
                    memberNames.put(uid, name != null ? name : uid);
                    updateAssigneeButtonText();
                }
            });
        }
    }

    private void updateAssigneeButtonText() {
        if (assigneeIds == null || assigneeIds.isEmpty()) {
            btnSelectAssignee.setText(R.string.select_assignees);
        } else if (assigneeIds.size() == 1) {
            String uid = assigneeIds.get(0);
            btnSelectAssignee.setText(memberNames.getOrDefault(uid, uid));
        } else {
            btnSelectAssignee.setText(getString(R.string.members_assigned_count, assigneeIds.size()));
        }
    }

    private void pickAssignee() {
        if (memberIds.isEmpty()) {
            Toast.makeText(this, R.string.msg_loading_members, Toast.LENGTH_SHORT).show();
            return;
        }

        String[] names = new String[memberIds.size()];
        boolean[] checked = new boolean[memberIds.size()];
        for (int i = 0; i < memberIds.size(); i++) {
            String uid = memberIds.get(i);
            names[i] = memberNames.getOrDefault(uid, uid);
            checked[i] = assigneeIds.contains(uid);
        }

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.msg_assign_to_dialog)
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) -> {
                    String uid = memberIds.get(which);
                    if (isChecked) {
                        if (!assigneeIds.contains(uid)) assigneeIds.add(uid);
                    } else {
                        assigneeIds.remove(uid);
                    }
                })
                .setPositiveButton(R.string.msg_done, (dialog, which) -> updateAssigneeButtonText())
                .show();
    }

    private void loadTask(String id) {
        repo.getById(id).addOnSuccessListener(snapshot -> applySnapshot(snapshot))
                .addOnFailureListener(e -> Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void applySnapshot(DocumentSnapshot snapshot) {
        if (!snapshot.exists()) return;
        String title = snapshot.getString("title");
        String desc = snapshot.getString("description");
        Long s = snapshot.getLong("startAt");
        Long e = snapshot.getLong("endAt");
        String p = snapshot.getString("priority");
        Boolean c = snapshot.getBoolean("completed");
        Boolean imp = snapshot.getBoolean("isMyPriority");

        if (title != null) etTitle.setText(title);
        if (desc != null) etDesc.setText(desc);
        if (s != null) startAt = s;
        if (e != null) endAt = e;
        completed = c != null && c;
        isMyPriority = imp != null && imp;

        java.util.List<String> done = (java.util.List<String>) snapshot.get("completedUserIds");
        if (done != null) this.completedUserIds = done;

        Long rbm = snapshot.getLong("reminderBeforeMillis");
        if (rbm != null) reminderBeforeMillis = rbm;
        Boolean rem = snapshot.getBoolean("reminded");
        reminded = rem != null && rem;
        
        Long ca = snapshot.getLong("createdAt");
        if (ca != null) createdAt = ca;
        Long compA = snapshot.getLong("completedAt");
        if (compA != null) completedAt = compA;
        projectId = snapshot.getString("projectId");
        Object rawAssignees = snapshot.get("userId");
        this.assigneeIds = new java.util.ArrayList<>();
        if (rawAssignees instanceof java.util.List) {
            this.assigneeIds.addAll((java.util.List<String>) rawAssignees);
        } else if (rawAssignees instanceof String) {
            this.assigneeIds.add((String) rawAssignees);
        }
        updateAssigneeButtonText();

        if (reminderBeforeMillis != 3600000L && reminderBeforeMillis != 86400000L && reminderBeforeMillis != 604800000L && reminderBeforeMillis > 0) {
            customReminderTime = endAt - reminderBeforeMillis;
        } else {
            customReminderTime = 0;
        }

        Priority pr = Priority.MEDIUM;
        if ("LOW".equals(p)) pr = Priority.LOW;
        else if ("HIGH".equals(p)) pr = Priority.HIGH;

        if (pr == Priority.LOW) togglePriority.check(R.id.priority_low);
        else if (pr == Priority.HIGH) togglePriority.check(R.id.priority_high);
        else togglePriority.check(R.id.priority_medium);

        syncTimeButtons();
        if (projectId != null) {
            cardAssignee.setVisibility(android.view.View.VISIBLE);
            loadProjectMembers();
        }
    }

    private final SimpleDateFormat dayFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private void syncTimeButtons() {
        btnStartDate.setText(dayFormat.format(new Date(startAt)));
        btnStartTime.setText(timeFormat.format(new Date(startAt)));
        btnEndDate.setText(dayFormat.format(new Date(endAt)));
        btnEndTime.setText(timeFormat.format(new Date(endAt)));
        updateReminderUI();
    }

    private void updateReminderUI() {
        android.widget.Button btnCustom = findViewById(R.id.btn_custom_reminder_time);
        String summary;

        if (reminderBeforeMillis == 3600000L && customReminderTime == 0) {
            chipGroupReminder.check(R.id.chip_1h);
            summary = getString(R.string.msg_reminder_before_deadline, getString(R.string.task_1h));
        } else if (reminderBeforeMillis == 86400000L && customReminderTime == 0) {
            chipGroupReminder.check(R.id.chip_1d);
            summary = getString(R.string.msg_reminder_before_deadline, getString(R.string.task_1d));
        } else if (reminderBeforeMillis == 604800000L && customReminderTime == 0) {
            chipGroupReminder.check(R.id.chip_1w);
            summary = getString(R.string.msg_reminder_before_deadline, getString(R.string.task_1w));
        } else {
            chipGroupReminder.check(R.id.chip_custom);
            if (customReminderTime > 0) {
                summary = getString(R.string.msg_reminder_at, dateFormat.format(new Date(customReminderTime)));
            } else {
                summary = getString(R.string.msg_no_custom_reminder);
            }
        }

        tvReminderSummary.setText(summary);

        if (chipGroupReminder.getCheckedChipId() == R.id.chip_custom) {
            btnCustom.setVisibility(android.view.View.VISIBLE);
            if (customReminderTime > 0) {
                btnCustom.setText(dateFormat.format(new Date(customReminderTime)));
            } else {
                btnCustom.setText(R.string.msg_pick_date_time);
            }
        } else {
            btnCustom.setVisibility(android.view.View.GONE);
        }
    }

    private void pickCustomReminder() {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.msg_select_date)
                .setSelection(customReminderTime > 0 ? customReminderTime : System.currentTimeMillis())
                .build();

        datePicker.addOnPositiveButtonClickListener(selection -> {
            Calendar dateCal = Calendar.getInstance();
            dateCal.setTimeInMillis(selection);
            
            MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                    .setTimeFormat(TimeFormat.CLOCK_12H)
                    .setHour(10)
                    .setMinute(0)
                    .setTitleText(R.string.msg_select_time)
                    .build();
            
            timePicker.addOnPositiveButtonClickListener(v -> {
                dateCal.set(Calendar.HOUR_OF_DAY, timePicker.getHour());
                dateCal.set(Calendar.MINUTE, timePicker.getMinute());
                
                customReminderTime = dateCal.getTimeInMillis();
                if (customReminderTime > endAt) {
                    Toast.makeText(this, R.string.msg_reminder_error_deadline, Toast.LENGTH_SHORT).show();
                    customReminderTime = 0;
                    chipGroupReminder.check(R.id.chip_1h);
                    reminderBeforeMillis = 3600000L;
                } else {
                    reminderBeforeMillis = endAt - customReminderTime;
                }
                updateReminderUI();
            });
            timePicker.show(getSupportFragmentManager(), "REMINDER_TIME_PICKER");
        });
        datePicker.show(getSupportFragmentManager(), "REMINDER_DATE_PICKER");
    }

    private void pickDate(boolean isStart) {
        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.msg_select_date)
                .setSelection(isStart ? startAt : endAt)
                .build();

        datePicker.addOnPositiveButtonClickListener(selection -> {
            Calendar dateCal = Calendar.getInstance();
            dateCal.setTimeInMillis(selection);

            Calendar currentCal = Calendar.getInstance();
            currentCal.setTimeInMillis(isStart ? startAt : endAt);

            Calendar finalCal = Calendar.getInstance();
            finalCal.set(dateCal.get(Calendar.YEAR), dateCal.get(Calendar.MONTH), dateCal.get(Calendar.DAY_OF_MONTH),
                    currentCal.get(Calendar.HOUR_OF_DAY), currentCal.get(Calendar.MINUTE));

            if (isStart) startAt = finalCal.getTimeInMillis();
            else {
                endAt = finalCal.getTimeInMillis();
                if (customReminderTime > 0) {
                    reminderBeforeMillis = endAt - customReminderTime;
                }
            }

            if (endAt < startAt) endAt = startAt;
            syncTimeButtons();
        });
        datePicker.show(getSupportFragmentManager(), "DATE_PICKER");
    }

    private void pickTime(boolean isStart) {
        Calendar currentCal = Calendar.getInstance();
        currentCal.setTimeInMillis(isStart ? startAt : endAt);

        MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(currentCal.get(Calendar.HOUR_OF_DAY))
                .setMinute(currentCal.get(Calendar.MINUTE))
                .setTitleText(R.string.msg_select_time)
                .build();

        timePicker.addOnPositiveButtonClickListener(v -> {
            currentCal.set(Calendar.HOUR_OF_DAY, timePicker.getHour());
            currentCal.set(Calendar.MINUTE, timePicker.getMinute());

            if (isStart) startAt = currentCal.getTimeInMillis();
            else {
                endAt = currentCal.getTimeInMillis();
                if (customReminderTime > 0) {
                    reminderBeforeMillis = endAt - customReminderTime;
                }
            }

            if (endAt < startAt) endAt = startAt;
            syncTimeButtons();
        });
        timePicker.show(getSupportFragmentManager(), "TIME_PICKER");
    }

    private Priority readPriority() {
        int checkedId = togglePriority.getCheckedButtonId();
        if (checkedId == R.id.priority_low) return Priority.LOW;
        if (checkedId == R.id.priority_high) return Priority.HIGH;
        return Priority.MEDIUM;
    }

    private void onSave() {
        String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
        String desc = etDesc.getText() != null ? etDesc.getText().toString().trim() : "";
        if (title.isEmpty()) {
            Toast.makeText(this, R.string.msg_title_required, Toast.LENGTH_SHORT).show();
            return;
        }

        long now = System.currentTimeMillis();
        // Nếu task đã hoàn thành nhưng người dùng đặt deadline mới ở tương lai
        if (completed && endAt > now) {
            completed = false;
            createdAt = now;
            completedAt = 0;
            reminded = false;
            this.completedUserIds = new java.util.ArrayList<>(); // Reset completions for new timeline
        }

        TaskItem item = new TaskItem(
                taskId,
                this.assigneeIds,
                title,
                desc,
                startAt,
                endAt,
                readPriority(),
                createdAt,
                System.currentTimeMillis(), // updatedAt
                completed,
                isMyPriority,
                reminderBeforeMillis,
                reminded,
                completed ? System.currentTimeMillis() : 0 // completedAt
        );
        item.projectId = this.projectId;
        item.userId = this.assigneeIds;
        item.completedUserIds = this.completedUserIds;

        if (TextUtils.isEmpty(taskId)) {
            repo.create(item)
                    .addOnSuccessListener(ref -> {
                        taskId = ref.getId();
                        item.id = taskId;
                        com.example.myapplication.service.ReminderManager.scheduleTaskReminders(this, item);
                        
                        // Sync to Google Calendar and store the ID
                        long gEventId = CalendarSyncHelper.syncTaskToCalendar(this, item);
                        if (gEventId > 0) {
                            item.googleEventId = gEventId;
                            repo.update(taskId, item); // Final update to save the gEventId
                        }

                        Toast.makeText(this, R.string.msg_created, Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, getString(R.string.msg_auth_failed, e.getMessage()), Toast.LENGTH_LONG).show());
        } else {
            repo.update(taskId, item)
                    .addOnSuccessListener(unused -> {
                        com.example.myapplication.service.ReminderManager.scheduleTaskReminders(this, item);
                        
                        // Sync and update ID if it changes (though usually doesn't on update)
                        long gEventId = CalendarSyncHelper.syncTaskToCalendar(this, item);
                        if (gEventId > 0 && item.googleEventId != gEventId) {
                            item.googleEventId = gEventId;
                            repo.update(taskId, item);
                        }

                        Toast.makeText(this, R.string.msg_saved, Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, getString(R.string.msg_auth_failed, e.getMessage()), Toast.LENGTH_LONG).show());
        }
    }
    private void onDelete() {
        if (TextUtils.isEmpty(taskId)) return;
        
        // Fetch the current item to get the googleEventId before deleting
        repo.getById(taskId).addOnSuccessListener(doc -> {
            TaskItem item = doc.toObject(TaskItem.class);
            if (item != null) {
                // 1. Cancel local reminders
                com.example.myapplication.service.ReminderManager.cancelTaskReminders(this, taskId);
                
                // 2. Delete from Google Calendar
                CalendarSyncHelper.deleteTaskFromCalendar(this, item.googleEventId);
                
                // 3. Delete from Firestore
                repo.delete(taskId)
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, R.string.msg_deleted, Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Lỗi xóa: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }
}
