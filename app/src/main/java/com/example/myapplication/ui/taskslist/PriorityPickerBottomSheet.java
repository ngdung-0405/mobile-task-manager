package com.example.myapplication.ui.taskslist;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class PriorityPickerBottomSheet extends BottomSheetDialogFragment {

    private final TasksRepository repo = new TasksRepository();
    private RecyclerView recyclerView;
    private PickerAdapter adapter;

    public static PriorityPickerBottomSheet newInstance() {
        return new PriorityPickerBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_priority_picker, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        recyclerView = view.findViewById(R.id.recycler_picker);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new PickerAdapter();
        recyclerView.setAdapter(adapter);

        view.findViewById(R.id.btn_done).setOnClickListener(v -> dismiss());

        loadTasks();
    }

    private void loadTasks() {
        repo.queryAllTasks().addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) return;
            List<TaskRow> tasks = new ArrayList<>();
            String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            long now = System.currentTimeMillis();
            for (DocumentSnapshot doc : snap.getDocuments()) {
                // Only suggest incomplete tasks
                Boolean done = doc.getBoolean("completed");
                if (done != null && done) continue;

                TaskRow row = parseTaskMinimal(doc, now, uid);
                if (row != null) tasks.add(row);
            }
            adapter.setItems(tasks);
        });
    }

    private TaskRow parseTaskMinimal(DocumentSnapshot doc, long now, String uid) {
        try {
            String id = doc.getId();
            String t = doc.getString("title");
            long sAt = doc.getLong("startAt") != null ? (long) doc.get("startAt") : 0;
            long eAt = doc.getLong("endAt") != null ? (long) doc.get("endAt") : 0;
            Boolean isMyPriority = doc.getBoolean("isMyPriority");
            boolean priority = isMyPriority != null && isMyPriority;
            
            // Minimal TaskRow for picker
            TaskRow row = new TaskRow(id, t, sAt, eAt, "MEDIUM", false, 0, 0, false, null, null, null, false);
            row.isMyPriority = priority; 
            return row;
        } catch (Exception e) { return null; }
    }

    private class PickerAdapter extends RecyclerView.Adapter<PickerVH> {
        private List<TaskRow> items = new ArrayList<>();

        void setItems(List<TaskRow> items) {
            this.items = items;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public PickerVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new PickerVH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_picker_task, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull PickerVH holder, int position) {
            TaskRow row = items.get(position);
            holder.title.setText(row.title);
            
            // Clear listener before changing state to avoid triggering recycled listeners
            holder.checkbox.setOnCheckedChangeListener(null);
            holder.checkbox.setChecked(row.isMyPriority);
            
            holder.checkbox.setOnCheckedChangeListener((btn, isChecked) -> {
                repo.setMyPriority(row.id, isChecked);
                row.isMyPriority = isChecked;
            });
        }

        @Override
        public int getItemCount() { return items.size(); }
    }

    private static class PickerVH extends RecyclerView.ViewHolder {
        TextView title;
        CheckBox checkbox;
        PickerVH(View v) {
            super(v);
            title = v.findViewById(R.id.task_title);
            checkbox = v.findViewById(R.id.task_checkbox);
        }
    }
}
