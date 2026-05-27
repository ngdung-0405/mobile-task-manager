package com.example.myapplication.data;

public class Invitation {
    public String fromUid;
    public String fromEmail;
    public String fromName;
    public String toEmail;
    public String toUid;
    public String status; // "pending", "accepted", "declined"
    public long timestamp;
    public String projectId; // null if just generic connection/friend request
    public String projectName;
    public String role;

    public Invitation() {
    }
}
