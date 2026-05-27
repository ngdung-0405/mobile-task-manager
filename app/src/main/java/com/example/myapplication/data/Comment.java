package com.example.myapplication.data;

public class Comment {
    public String id;
    public String taskId;
    public String projectId; // Useful for the general Documents tab
    public String userId;
    public String userName;
    public String userPhotoUrl;
    public String content;
    public long timestamp;
    
    // Attachment info
    public String fileUrl;
    public String fileName;
    public long fileSize;

    public Comment() {
    }
}
