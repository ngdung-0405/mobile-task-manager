package com.example.myapplication.service;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

import com.example.myapplication.data.TaskItem;

public class ReminderManager {
    public static void scheduleTaskReminders(Context context, TaskItem item) {
        if (item.id == null || item.completed) {
            cancelTaskReminders(context, item.id);
            return;
        }

        // 1. START Reminder
        if (item.startAt > 0 && item.reminderBeforeMillis > 0) {
            long trigger = item.startAt - item.reminderBeforeMillis;
            scheduleAlarm(context, item, trigger, "START");
        }

        // 2. DUE Reminder
        if (item.endAt > 0 && item.reminderBeforeMillis > 0) {
            long trigger = item.endAt - item.reminderBeforeMillis;
            scheduleAlarm(context, item, trigger, "DUE");
        }

        // 3. OVERDUE Reminder
        if (item.endAt > 0) {
            scheduleAlarm(context, item, item.endAt, "OVERDUE");
        }
    }

    private static void scheduleAlarm(Context context, TaskItem item, long triggerTime, String type) {
        if (triggerTime <= System.currentTimeMillis()) {
            if (!item.completed) {
                com.example.myapplication.data.TasksRepository repo = new com.example.myapplication.data.TasksRepository();
                String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                if (uid != null) {
                    String msg = "OVERDUE".equals(type) ? "Nhiệm vụ đã quá hạn! Hãy xử lý ngay." : 
                                 "START".equals(type) ? "Nhiệm vụ sắp bắt đầu. Chuẩn bị nhé!" : 
                                 "Nhiệm vụ của bạn sắp đến hạn.";
                    com.example.myapplication.data.Notification n = new com.example.myapplication.data.Notification(
                        uid, item.id, item.title, msg, type
                    );
                    n.timestamp = System.currentTimeMillis();
                    repo.addNotification(n);
                }
            }
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ReminderReceiver.ACTION_SHOW_NOTIFICATION);
        intent.putExtra(ReminderReceiver.EXTRA_TASK_TITLE, item.title);
        intent.putExtra(ReminderReceiver.EXTRA_TASK_ID, item.id);
        intent.putExtra(ReminderReceiver.EXTRA_TYPE, type);

        int requestCode = generateRequestCode(item.id, type);
        PendingIntent pi = PendingIntent.getBroadcast(
                context, requestCode, intent, 
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
        }
    }

    public static void cancelTaskReminders(Context context, String taskId) {
        if (taskId == null) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, ReminderReceiver.class);
        
        String[] types = {"START", "DUE", "OVERDUE"};
        for (String type : types) {
            PendingIntent pi = PendingIntent.getBroadcast(
                    context, generateRequestCode(taskId, type), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            am.cancel(pi);
        }
    }

    private static int generateRequestCode(String taskId, String type) {
        return (taskId + "_" + type).hashCode();
    }
}
