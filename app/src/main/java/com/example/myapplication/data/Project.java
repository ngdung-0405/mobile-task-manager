package com.example.myapplication.data;

import java.util.Map;

public class Project {
    public String id;
    public String name;
    public String description;
    public long createdAt;
    public long startAt;
    public long endAt;
    public String ownerId;
    public java.util.List<String> memberIds; 
    public Map<String, String> roles; // userId -> role (e.g. "LEADER", "MEMBER")
    
    public Project() {
    }
}
