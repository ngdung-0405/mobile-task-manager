package com.example.myapplication.ui.home;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;

import java.util.ArrayList;
import java.util.List;

public class CalendarManager {

    private final Context context;

    public CalendarManager(Context context) {
        this.context = context;
    }

    public List<UnifiedEvent> fetchGoogleEvents(long startMillis, long endMillis) {
        List<UnifiedEvent> events = new ArrayList<>();
        ContentResolver cr = context.getContentResolver();

        // Query CalendarContract.Instances to get recurring and non-recurring events properly
        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        android.content.ContentUris.appendId(builder, startMillis);
        android.content.ContentUris.appendId(builder, endMillis);

        String[] projection = new String[]{
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.DESCRIPTION
        };

        try (Cursor cursor = cr.query(builder.build(), projection, null, null, CalendarContract.Instances.BEGIN + " ASC")) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String title = cursor.getString(0);
                    long start = cursor.getLong(1);
                    long end = cursor.getLong(2);
                    String desc = cursor.getString(3);

                    // Skip events pushed from our app to avoid duplication
                    if (title != null && (title.startsWith("[Nebula]") || title.startsWith("[App công việc]"))) {
                        continue;
                    }

                    events.add(new UnifiedEvent(title, start, end, desc));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return events;
    }
}
