package com.example.myapplication.ui.mytasks;

public class MyTasksCard {
    public final String title;
    public String count;
    public final int iconRes;
    public final int color;

    public MyTasksCard(String title, String count, int iconRes, int color) {
        this.title = title;
        this.count = count;
        this.iconRes = iconRes;
        this.color = color;
    }
}

