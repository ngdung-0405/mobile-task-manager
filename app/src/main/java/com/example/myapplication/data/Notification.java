package com.example.myapplication.data;

public class Notification {
    public static final String TYPE_INVITATION = "INVITATION";
    public static final String TYPE_START = "START";
    public static final String TYPE_DUE = "DUE";
    public static final String TYPE_OVERDUE = "OVERDUE";

    public String id;
    public String toUid;
    public String taskId;
    public String title;
    public String message;
    public long timestamp;
    public String type; // INVITATION, START, DUE, OVERDUE
    public boolean isRead;
    
    // Optional fields for invitation
    public String fromUid;
    public String projectId;
    public String projectName;

    public Notification() {
    }

    public Notification(String toUid, String taskId, String title, String message, String type) {
        this.toUid = toUid;
        this.taskId = taskId;
        this.title = title;
        this.message = message;
        this.type = type;
        this.timestamp = System.currentTimeMillis();
        this.isRead = false;
    }
}
