package com.example.myapplication.ui.taskslist;

public class TaskRow {
    public final String id;
    public final String title;
    public final long startAt;
    public final long endAt;
    public final String priority;
    public final boolean completed;
    public final long createdAt;
    public final long reminderBeforeMillis;
    public final boolean reminded;
    public final String projectId;
    public final java.util.List<String> assigneeIds;
    public final java.util.List<String> completedUserIds;
    public final boolean isLeader;
    public boolean isMyPriority;

    public TaskRow(String id, String title, long startAt, long endAt, String priority, boolean completed, long createdAt, long reminderBeforeMillis, boolean reminded, String projectId, java.util.List<String> assigneeIds, java.util.List<String> completedUserIds, boolean isLeader) {
        this.id = id;
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.priority = priority;
        this.completed = completed;
        this.createdAt = createdAt;
        this.reminderBeforeMillis = reminderBeforeMillis;
        this.reminded = reminded;
        this.projectId = projectId;
        this.assigneeIds = assigneeIds != null ? assigneeIds : new java.util.ArrayList<>();
        this.completedUserIds = completedUserIds != null ? completedUserIds : new java.util.ArrayList<>();
        this.isLeader = isLeader;
    }

    public TaskRow(String id, com.example.myapplication.data.TaskItem item) {
        this(id, item.title, item.startAt, item.endAt, item.priority != null ? item.priority.name() : "MEDIUM", item.completed, item.createdAt, 
             item.reminderBeforeMillis, item.reminded, item.projectId, item.userId, 
             item.completedUserIds, false); // Default isLeader to false for search view
    }

}

