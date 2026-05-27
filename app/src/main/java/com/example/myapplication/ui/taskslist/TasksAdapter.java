package com.example.myapplication.ui.taskslist;

import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.google.android.material.checkbox.MaterialCheckBox;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class TasksAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface OnTaskClick {
        void onClick(String taskId);
    }

    public interface OnTaskStatusChange {
        void onStatusChanged(String taskId, boolean isCompleted, boolean isLeader, java.util.List<String> assignedUserIds);
    }

    public interface OnCommentClick {
        void onCommentClick(String taskId, String projectId);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_TASK = 1;

    private final DateFormat dateTime = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private List<Object> displayItems = new ArrayList<>();
    private final OnTaskClick onTaskClick;
    private final OnTaskStatusChange onStatusChange;
    private final OnCommentClick onCommentClick;
    private TasksListMode mode = TasksListMode.TODAY;

    public void setMode(TasksListMode mode) {
        this.mode = mode;
    }

    public TasksAdapter(OnTaskClick onTaskClick, OnTaskStatusChange onStatusChange, OnCommentClick onCommentClick) {
        this.onTaskClick = onTaskClick;
        this.onStatusChange = onStatusChange;
        this.onCommentClick = onCommentClick;
    }

    public void setSections(List<TaskRow> overdue, List<TaskRow> active, List<TaskRow> upcoming, List<TaskRow> completed) {
        displayItems.clear();
        if (!overdue.isEmpty()) {
            displayItems.add(R.string.task_section_overdue);
            displayItems.addAll(overdue);
        }
        if (!active.isEmpty()) {
            int headerRes;
            if (mode == TasksListMode.PRIORITIES) {
                headerRes = R.string.my_priorities;
            } else {
                headerRes = R.string.task_schedule;
            }
            displayItems.add(headerRes);
            displayItems.addAll(active);
        }
        if (upcoming != null && !upcoming.isEmpty()) {
            displayItems.add("Sắp tới"); // Hoặc dùng R.string.task_section_upcoming nếu có
            displayItems.addAll(upcoming);
        }
        if (!completed.isEmpty()) {
            displayItems.add(R.string.task_section_completed);
            displayItems.addAll(completed);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        Object item = displayItems.get(position);
        return (item instanceof String || item instanceof Integer) ? TYPE_HEADER : TYPE_TASK;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_HEADER) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task_header, parent, false);
            return new HeaderVH(v);
        }
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task_row, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (getItemViewType(position) == TYPE_HEADER) {
            Object headerObj = displayItems.get(position);
            if (headerObj instanceof Integer) {
                ((HeaderVH) holder).title.setText((Integer) headerObj);
            } else {
                ((HeaderVH) holder).title.setText(headerObj.toString());
            }
            return;
        }

        VH vh = (VH) holder;
        TaskRow row = (TaskRow) displayItems.get(position);
        vh.title.setText(row.title);
        vh.meta.setText(dateTime.format(new Date(row.startAt)) + " \u2192 " + dateTime.format(new Date(row.endAt)));
        vh.priority.setText(row.priority);
        vh.itemView.setOnClickListener(v -> onTaskClick.onClick(row.id));

        String currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        final boolean effectivelyDone = row.completed || row.completedUserIds.contains(currentUserId);

        vh.checkbox.setChecked(effectivelyDone);
        vh.checkbox.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            
            boolean nextState = !effectivelyDone;
            
            // Immediate visual feedback inside the ViewHolder
            applyDoneUI(vh, nextState);
            
            onStatusChange.onStatusChanged(row.id, nextState, row.isLeader, row.assigneeIds);
        });

        if (row.assigneeIds.size() > 1) {
            String progressText = vh.itemView.getContext().getString(R.string.task_progress_format, 
                    row.completedUserIds.size(), row.assigneeIds.size());
            vh.meta.append("\n" + progressText);
        }

        if (vh.btnComments != null && onCommentClick != null) {
            vh.btnComments.setOnClickListener(v -> onCommentClick.onCommentClick(row.id, row.projectId));
        }

        applyDoneUI(vh, effectivelyDone);

        int pColor = holder.itemView.getContext().getResources().getColor(R.color.brand_purple, null);
        if ("HIGH".equalsIgnoreCase(row.priority)) {
            pColor = holder.itemView.getContext().getResources().getColor(R.color.priority_high, null);
        } else if ("MEDIUM".equalsIgnoreCase(row.priority)) {
            pColor = holder.itemView.getContext().getResources().getColor(R.color.brand_orange, null);
        } else if ("LOW".equalsIgnoreCase(row.priority)) {
            pColor = holder.itemView.getContext().getResources().getColor(R.color.priority_low, null);
        }

        vh.priority.setBackgroundTintList(ColorStateList.valueOf(pColor));
        if (vh.priorityIndicator != null) {
            vh.priorityIndicator.setVisibility(View.VISIBLE);
            vh.priorityIndicator.setBackgroundTintList(ColorStateList.valueOf(pColor));
        }
    }

    private void applyDoneUI(VH vh, boolean done) {
        if (done) {
            vh.title.setPaintFlags(vh.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            vh.title.setTextColor(vh.itemView.getContext().getResources().getColor(R.color.text_secondary, null));
            vh.meta.setTextColor(vh.itemView.getContext().getResources().getColor(R.color.brand_success, null));
            vh.itemView.setAlpha(0.6f);
        } else {
            vh.title.setPaintFlags(vh.title.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            vh.title.setTextColor(vh.itemView.getContext().getResources().getColor(R.color.text_primary, null));
            vh.meta.setTextColor(vh.itemView.getContext().getResources().getColor(R.color.text_secondary, null));
            vh.itemView.setAlpha(1.0f);
        }
    }

    @Override
    public int getItemCount() {
        return displayItems.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, meta, priority;
        MaterialCheckBox checkbox;
        View priorityIndicator;
        ImageButton btnComments;

        VH(View v) {
            super(v);
            title = v.findViewById(R.id.task_title);
            meta = v.findViewById(R.id.task_meta);
            priority = v.findViewById(R.id.task_priority);
            checkbox = v.findViewById(R.id.task_checkbox);
            priorityIndicator = v.findViewById(R.id.priority_indicator);
            btnComments = v.findViewById(R.id.btn_task_comments);
        }
    }

    static class HeaderVH extends RecyclerView.ViewHolder {
        TextView title;
        HeaderVH(View v) {
            super(v);
            title = (TextView) v;
        }
    }
}
