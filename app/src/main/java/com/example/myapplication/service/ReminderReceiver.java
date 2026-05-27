package com.example.myapplication.service;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.example.myapplication.R;
import com.example.myapplication.MainActivity;
import com.example.myapplication.TaskEditorActivity;
import com.example.myapplication.data.TasksRepository;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "deadline_reminders_v2";
    public static final String EXTRA_TASK_TITLE = "task_title";
    public static final String EXTRA_TASK_ID = "task_id";
    public static final String EXTRA_REPEAT_COUNT = "repeat_count";

    public static final String ACTION_SHOW_NOTIFICATION = "com.example.myapplication.ACTION_SHOW_NOTIFICATION";
    public static final String ACTION_COMPLETE_TASK = "com.example.myapplication.ACTION_COMPLETE_TASK";
    public static final String EXTRA_TYPE = "notification_type"; // START, DUE, OVERDUE

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        String taskId = intent.getStringExtra(EXTRA_TASK_ID);
        String title = intent.getStringExtra(EXTRA_TASK_TITLE);
        String type = intent.getStringExtra(EXTRA_TYPE);
        int repeatCount = intent.getIntExtra(EXTRA_REPEAT_COUNT, 0);

        if (type == null) type = "DUE"; // Default for backward compatibility

        if (ACTION_COMPLETE_TASK.equals(action)) {
            handleCompleteAction(context, taskId);
        } else {
            handleShowNotification(context, title, taskId, type, repeatCount);
        }
    }

    private void handleCompleteAction(Context context, String taskId) {
        if (taskId == null) return;

        // 1. Cập nhật Firestore
        new TasksRepository().updateTaskStatus(taskId, true, false, null);
        
        // 2. Hủy các báo thức lặp lại (nếu có)
        ReminderManager.cancelTaskReminders(context, taskId);

        // 3. Xóa thông báo hiện tại
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.cancel(taskId.hashCode());
    }

    private void handleShowNotification(Context context, String taskTitle, String taskId, String type, int repeatCount) {
        if (taskId == null) return;

        TasksRepository repo = new TasksRepository();
        repo.getById(taskId).addOnSuccessListener(doc -> {
            Boolean completed = doc.getBoolean("completed");
            if (completed != null && completed) {
                ReminderManager.cancelTaskReminders(context, taskId);
                return;
            }

            // 1. Save to Notification Center (Firestore)
            String currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            if (currentUid != null) {
                com.example.myapplication.data.Notification n = new com.example.myapplication.data.Notification(
                    currentUid, taskId, taskTitle, getNotificationMessage(type), type
                );
                repo.addNotification(n);
            }

            // 2. Local System Notification
            showNotification(context, taskTitle, taskId, type, repeatCount);

            // Repeat logic (only for DUE alerts)
            if ("DUE".equals(type) && repeatCount < 3) {
                scheduleNextRepeat(context, taskTitle, taskId, type, repeatCount + 1);
            }
        });
    }

    private String getNotificationMessage(String type) {
        if ("START".equals(type)) return "Nhiệm vụ sắp bắt đầu. Chuẩn bị nhé!";
        if ("OVERDUE".equals(type)) return "Nhiệm vụ đã quá hạn! Hãy xử lý ngay.";
        return "Nhiệm vụ của bạn sắp đến hạn.";
    }

    private void scheduleNextRepeat(Context context, String title, String taskId, String type, int nextCount) {
        android.app.AlarmManager am = (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_SHOW_NOTIFICATION); 
        intent.putExtra(EXTRA_TASK_TITLE, title);
        intent.putExtra(EXTRA_TASK_ID, taskId);
        intent.putExtra(EXTRA_TYPE, type);
        intent.putExtra(EXTRA_REPEAT_COUNT, nextCount);

        PendingIntent pi = PendingIntent.getBroadcast(
                context, 
                taskId.hashCode() + nextCount, 
                intent, 
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        long triggerAt = System.currentTimeMillis() + 5 * 60 * 1000L; 
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else {
                am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        } else {
            am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    private void showNotification(Context context, String taskTitle, String taskId, String type, int repeatCount) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        Uri alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Task Notifications",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Reminders for starting, due, and overdue tasks");
            channel.enableVibration(true);
            
            AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
            channel.setSound(alarmSound, audioAttributes);
            
            notificationManager.createNotificationChannel(channel);
        }

        Intent mainIntent = new Intent(context, MainActivity.class);
        mainIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent mainPi = PendingIntent.getActivity(context, taskId.hashCode(), mainIntent, PendingIntent.FLAG_IMMUTABLE);

        Intent editIntent = TaskEditorActivity.newIntentEdit(context, taskId);
        editIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent editPi = PendingIntent.getActivity(context, taskId.hashCode() + 100, editIntent, PendingIntent.FLAG_IMMUTABLE);

        Intent completeIntent = new Intent(context, ReminderReceiver.class);
        completeIntent.setAction(ACTION_COMPLETE_TASK);
        completeIntent.putExtra(EXTRA_TASK_ID, taskId);
        PendingIntent completePi = PendingIntent.getBroadcast(context, taskId.hashCode() + 200, completeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title;
        if ("START".equals(type)) title = "Sắp bắt đầu: " + taskTitle;
        else if ("OVERDUE".equals(type)) title = "Quá hạn: " + taskTitle;
        else title = "Sắp đến hạn: " + taskTitle;

        if (repeatCount > 0) title += " (Lần " + repeatCount + ")";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_card_reminders)
                .setContentTitle(title)
                .setContentText(getNotificationMessage(type))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setSound(alarmSound)
                .setContentIntent(mainPi)
                .setAutoCancel(true)
                .addAction(R.drawable.ic_card_priority, "CHỈNH SỬA", editPi)
                .addAction(android.R.drawable.checkbox_on_background, "HOÀN THÀNH", completePi);

        notificationManager.notify(taskId.hashCode(), builder.build());
    }
}
