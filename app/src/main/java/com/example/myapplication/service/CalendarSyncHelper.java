package com.example.myapplication.service;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.util.Log;

import com.example.myapplication.data.TaskItem;

import java.util.TimeZone;

public class CalendarSyncHelper {

    private static final String TAG = "CalendarSyncHelper";
    public static final String SYNC_PREFIX = "[App công việc] ";

    public static long getPrimaryCalendarId(Context context) {
        String[] projection = new String[]{
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.IS_PRIMARY
        };
        try (Cursor cursor = context.getContentResolver().query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                long googleId = -1;
                while (!cursor.isAfterLast()) {
                    String name = cursor.getString(1);
                    if (cursor.getInt(2) == 1) return cursor.getLong(0);
                    if (name != null && name.contains("@gmail.com")) {
                        googleId = cursor.getLong(0);
                    }
                    cursor.moveToNext();
                }
                if (googleId != -1) return googleId;
                cursor.moveToFirst();
                return cursor.getLong(0);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error finding primary calendar", e);
        }
        return 1; // Fallback to local
    }

    public static long syncTaskToCalendar(Context context, TaskItem item) {
        if (item.startAt <= 0) return 0;

        ContentResolver cr = context.getContentResolver();
        long calendarId = getPrimaryCalendarId(context);

        try {
            ContentValues values = new ContentValues();
            values.put(CalendarContract.Events.DTSTART, item.startAt);
            values.put(CalendarContract.Events.DTEND, item.endAt > 0 ? item.endAt : item.startAt + 3600000);
            values.put(CalendarContract.Events.TITLE, SYNC_PREFIX + item.title);
            values.put(CalendarContract.Events.DESCRIPTION, item.description);
            values.put(CalendarContract.Events.CALENDAR_ID, calendarId);
            values.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
            
            if (item.reminderBeforeMillis > 0) {
                values.put(CalendarContract.Events.HAS_ALARM, 1);
            }

            long assignedEventId = item.googleEventId;
            if (assignedEventId > 0) {
                // Update existing event
                Uri updateUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, assignedEventId);
                int rows = cr.update(updateUri, values, null, null);
                if (rows > 0) {
                    updateReminders(cr, assignedEventId, item.reminderBeforeMillis);
                    return assignedEventId;
                }
                // If rows == 0, the event might have been deleted manually on Google side.
                // Fallthrough to insert new one in that case.
            }

            // Insert new event
            Uri uri = cr.insert(CalendarContract.Events.CONTENT_URI, values);
            if (uri != null) {
                long eventID = Long.parseLong(uri.getLastPathSegment());
                if (item.reminderBeforeMillis > 0) {
                    updateReminders(cr, eventID, item.reminderBeforeMillis);
                }
                return eventID;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing task to calendar", e);
        }
        return 0;
    }

    private static void updateReminders(ContentResolver cr, long eventId, long reminderMillis) {
        try {
            // Clear existing reminders for this event first
            cr.delete(CalendarContract.Reminders.CONTENT_URI, 
                    CalendarContract.Reminders.EVENT_ID + " = ?", 
                    new String[]{String.valueOf(eventId)});

            if (reminderMillis > 0) {
                ContentValues reminders = new ContentValues();
                reminders.put(CalendarContract.Reminders.MINUTES, reminderMillis / 60000);
                reminders.put(CalendarContract.Reminders.EVENT_ID, eventId);
                reminders.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
                cr.insert(CalendarContract.Reminders.CONTENT_URI, reminders);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating reminders", e);
        }
    }

    public static void deleteTaskFromCalendar(Context context, long googleEventId) {
        if (googleEventId <= 0) return;
        try {
            ContentResolver cr = context.getContentResolver();
            Uri deleteUri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, googleEventId);
            cr.delete(deleteUri, null, null);
        } catch (Exception e) {
            Log.e(TAG, "Error deleting task from calendar", e);
        }
    }
}
