package com.example.myapplication.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import java.util.ArrayList;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class UnifiedScheduleAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private final List<UnifiedEvent> items = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public void setItems(List<UnifiedEvent> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == UnifiedEvent.TYPE_GOOGLE_EVENT) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_unified_event, parent, false);
            return new GoogleEventViewHolder(v);
        } else {
            // For simplicity, we can reuse item_task_row or create a slim version. 
            // Here, we'll use a specialized version or the existing one if it fits.
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task_row, parent, false);
            return new TaskViewHolder(v);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        UnifiedEvent item = items.get(position);
        if (holder instanceof GoogleEventViewHolder) {
            ((GoogleEventViewHolder) holder).bind(item);
        } else if (holder instanceof TaskViewHolder) {
            ((TaskViewHolder) holder).bind(item);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class GoogleEventViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvTime, tvDesc;

        GoogleEventViewHolder(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tv_event_title);
            tvTime = v.findViewById(R.id.tv_event_time);
            tvDesc = v.findViewById(R.id.tv_event_desc);
        }

        void bind(UnifiedEvent item) {
            tvTitle.setText(item.title);
            String timeStr = timeFormat.format(new Date(item.startAt)) + " - " + timeFormat.format(new Date(item.endAt));
            tvTime.setText(timeStr);
            tvDesc.setText(item.description != null && !item.description.isEmpty() ? item.description : "Google Calendar Event");
        }
    }

    class TaskViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvTime, tvPriority;
        View priorityIndicator, checkbox, commentsBtn;

        TaskViewHolder(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.task_title);
            tvTime = v.findViewById(R.id.task_meta);
            tvPriority = v.findViewById(R.id.task_priority);
            priorityIndicator = v.findViewById(R.id.priority_indicator);
            checkbox = v.findViewById(R.id.task_checkbox);
            commentsBtn = v.findViewById(R.id.btn_task_comments);
            
            // Adjust visibility for mini-dashboard view
            if (checkbox != null) checkbox.setVisibility(View.GONE);
            if (commentsBtn != null) commentsBtn.setVisibility(View.GONE);
        }

        void bind(UnifiedEvent item) {
            tvTitle.setText(item.title);
            String timeStr = timeFormat.format(new Date(item.startAt)) + " - " + timeFormat.format(new Date(item.endAt));
            tvTime.setText(timeStr);
            
            if (item.nebulaTask != null) {
                if (tvPriority != null) tvPriority.setText(item.nebulaTask.priority);
                if (priorityIndicator != null) {
                    priorityIndicator.setVisibility(View.VISIBLE);
                    // Match indicator color logic if possible
                }
            }
        }
    }
}
