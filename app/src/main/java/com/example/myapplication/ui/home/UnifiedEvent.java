package com.example.myapplication.ui.home;

import com.example.myapplication.ui.taskslist.TaskRow;

public class UnifiedEvent {
    public static final int TYPE_NEBULA_TASK = 0;
    public static final int TYPE_GOOGLE_EVENT = 1;

    public final int type;
    public final String title;
    public final long startAt;
    public final long endAt;
    public final String description;
    public final TaskRow nebulaTask; // If it's a Nebula Task

    // Constructor for Google Event
    public UnifiedEvent(String title, long startAt, long endAt, String description) {
        this.type = TYPE_GOOGLE_EVENT;
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.description = description;
        this.nebulaTask = null;
    }

    // Constructor for Nebula Task
    public UnifiedEvent(TaskRow task) {
        this.type = TYPE_NEBULA_TASK;
        this.title = task.title;
        this.startAt = task.startAt;
        this.endAt = task.endAt;
        this.description = ""; // We can use task description if we want
        this.nebulaTask = task;
    }
}
