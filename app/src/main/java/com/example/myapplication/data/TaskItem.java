package com.example.myapplication.data;

import androidx.annotation.Nullable;

public class TaskItem {
    @Nullable
    public String id;
    public java.util.List<String> userId; // Persons ASSIGNED to this task
    public String creatorId; // The person who created this task
    public String projectId;

    public String title;
    public String description;

    /** epoch millis */
    public long startAt;
    /** epoch millis */
    public long endAt;

    public Priority priority;

    /** epoch millis */
    public long createdAt;
    /** epoch millis */
    public long updatedAt;

    public boolean completed;
    public java.util.List<String> completedUserIds; // Who already ticked it
    public boolean isMyPriority;

    /** ID của sự kiện trên Google Calendar (để cập nhật/xóa) */
    public long googleEventId;

    /** epoch millis */
    public long reminderBeforeMillis;
    /** Trạng thái đã gửi thông báo chưa */
    public boolean reminded;
    /** Thời điểm hoàn thành (epoch millis) */
    public long completedAt;

    // Required public no-arg constructor for Firestore
    public TaskItem() {
        this.userId = new java.util.ArrayList<>();
        this.completedUserIds = new java.util.ArrayList<>();
    }

    public TaskItem(@Nullable String id,
                    java.util.List<String> userId,
                    String title,
                    String description,
                    long startAt,
                    long endAt,
                    Priority priority,
                    long createdAt,
                    long updatedAt,
                    boolean completed,
                    boolean isMyPriority,
                    long reminderBeforeMillis,
                    boolean reminded) {
        this.id = id;
        this.userId = userId != null ? userId : new java.util.ArrayList<>();
        this.completedUserIds = new java.util.ArrayList<>();
        this.title = title;
        this.description = description;
        this.startAt = startAt;
        this.endAt = endAt;
        this.priority = priority;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.completed = completed;
        this.isMyPriority = isMyPriority;
        this.reminderBeforeMillis = reminderBeforeMillis;
        this.reminded = reminded;
        this.completedAt = 0;
        this.projectId = null;
        this.creatorId = null;
    }

    public TaskItem(@Nullable String id,
                    java.util.List<String> userId,
                    String title,
                    String description,
                    long startAt,
                    long endAt,
                    Priority priority,
                    long createdAt,
                    long updatedAt,
                    boolean completed,
                    boolean isMyPriority,
                    long reminderBeforeMillis,
                    boolean reminded,
                    long completedAt) {
        this.id = id;
        this.userId = userId != null ? userId : new java.util.ArrayList<>();
        this.completedUserIds = new java.util.ArrayList<>();
        this.title = title;
        this.description = description;
        this.startAt = startAt;
        this.endAt = endAt;
        this.priority = priority;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.completed = completed;
        this.isMyPriority = isMyPriority;
        this.reminderBeforeMillis = reminderBeforeMillis;
        this.reminded = reminded;
        this.completedAt = completedAt;
        this.projectId = null;
        this.creatorId = null;
    }
}
