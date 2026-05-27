package com.example.myapplication.ui.taskslist;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Priority;
import com.example.myapplication.data.TaskItem;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.service.GeminiApiClient;
import com.example.myapplication.service.ReminderManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

public class GoalPlannerSheet extends BottomSheetDialogFragment {
    
    // Internal class to hold AI suggested step with schedule
    static class TaskStep {
        String title;
        int offset; // Days from now
        int duration; // Days to complete
        
        TaskStep(String title, int offset, int duration) {
            this.title = title;
            this.offset = offset;
            this.duration = Math.max(1, duration);
        }
    }

    private TextInputEditText etGoal;
    private MaterialButton btnGenerate;
    private MaterialButton btnCreateTasks;
    private ProgressBar progress;
    private RecyclerView rv;
    private TextView tvEmpty;
    private SuggestionAdapter adapter;
    private final TasksRepository repo = new TasksRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_goal_planner, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etGoal = view.findViewById(R.id.et_goal);
        btnGenerate = view.findViewById(R.id.btn_generate);
        btnCreateTasks = view.findViewById(R.id.btn_create_tasks);
        progress = view.findViewById(R.id.progress_loading);
        rv = view.findViewById(R.id.rv_suggestions);
        tvEmpty = view.findViewById(R.id.tv_empty);

        rv.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new SuggestionAdapter();
        rv.setAdapter(adapter);

        btnGenerate.setOnClickListener(v -> generateAISuggestions());
        btnCreateTasks.setOnClickListener(v -> createSelectedTasks());
    }

    private void generateAISuggestions() {
        String goal = etGoal.getText().toString().trim();
        if (TextUtils.isEmpty(goal)) return;

        setLoading(true);
        GeminiApiClient client = new GeminiApiClient();
        
        String prompt = "Phân tích ý tưởng sau và đưa ra khoảng 5-8 bước thực thi cụ thể: \"" + goal + "\". " +
                "Trả về kết quả dưới dạng mảng JSON các đối tượng. Mỗi đối tượng gồm: " +
                "'t' (tiêu đề nhiệm vụ), " +
                "'o' (số ngày bắt đầu tính từ hôm nay, ví dụ: 0 là hôm nay, 1 là mai), " +
                "'d' (số ngày dự kiến thực hiện, ít nhất là 1). " +
                "Ví dụ: [{\"t\":\"Nghiên cứu\", \"o\":0, \"d\":1}, {\"t\":\"Thực hành\", \"o\":1, \"d\":2}]. " +
                "Chỉ trả về mảng JSON thô, không thêm văn bản giải thích.";

        client.generateContent(prompt, new GeminiApiClient.GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                if (!isAdded()) return;
                try {
                    android.util.Log.d("GoalPlanner", "AI Raw: " + response);
                    
                    // Find the start and end of the JSON array if AI returned markdown or extra text
                    int start = response.indexOf("[");
                    int end = response.lastIndexOf("]");
                    
                    if (start == -1 || end == -1 || end <= start) {
                        // If no array found, treat the whole response as a single item or error
                        List<TaskStep> list = new ArrayList<>();
                        list.add(new TaskStep(response.trim(), 0, 1));
                        displaySuggestions(list);
                        return;
                    }
                    
                    String jsonPart = response.substring(start, end + 1);
                    JSONArray array = new JSONArray(jsonPart);
                    List<TaskStep> steps = new ArrayList<>();
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject obj = array.optJSONObject(i);
                        if (obj != null) {
                            String t = obj.optString("t", "Nhiệm vụ không tên");
                            int o = obj.optInt("o", 0);
                            int d = obj.optInt("d", 1);
                            steps.add(new TaskStep(t, o, d));
                        } else {
                            // Fallback if AI returned simple strings
                            steps.add(new TaskStep(array.getString(i), steps.size(), 1));
                        }
                    }
                    displaySuggestions(steps);
                } catch (Exception e) {
                    android.util.Log.e("GoalPlanner", "Parse Error", e);
                    showError("Lỗi xử lý kết quả: " + e.getMessage());
                }
            }

            @Override
            public void onError(Throwable throwable) {
                if (!isAdded()) return;
                android.util.Log.e("GoalPlanner", "AI Error", throwable);
                showError("Lỗi kết nối AI: " + throwable.getMessage());
            }
        });
    }

    private void createSelectedTasks() {
        List<TaskStep> selected = adapter.getSelectedSteps();
        if (selected.isEmpty()) {
            Toast.makeText(getContext(), "Vui lòng chọn ít nhất một bước.", Toast.LENGTH_SHORT).show();
            return;
        }

        btnCreateTasks.setEnabled(false);
        btnCreateTasks.setText("Đang tạo...");

        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        cal.set(Calendar.HOUR_OF_DAY, 9); // Start at 9 AM
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long baseStartTime = cal.getTimeInMillis();

        int total = selected.size();
        final int[] successCount = {0};

        for (TaskStep step : selected) {
            long taskStart = baseStartTime + (step.offset * 86400000L);
            long taskEnd = taskStart + (step.duration * 86400000L) - 1000L; // End before next day

            TaskItem item = new TaskItem();
            item.title = step.title;
            item.priority = Priority.MEDIUM;
            item.startAt = taskStart;
            item.endAt = taskEnd;
            item.createdAt = now;
            item.updatedAt = now;
            item.completed = false;
            item.userId = new ArrayList<>();

            repo.create(item).addOnSuccessListener(ref -> {
                item.id = ref.getId();
                ReminderManager.scheduleTaskReminders(requireContext(), item);
                successCount[0]++;
                if (successCount[0] == total) {
                    Toast.makeText(getContext(), "Đã tạo " + total + " nhiệm vụ mới!", Toast.LENGTH_SHORT).show();
                    dismiss();
                }
            }).addOnFailureListener(e -> {
                android.util.Log.e("GoalPlanner", "Create Task Error", e);
                Toast.makeText(getContext(), "Lỗi khi tạo Task: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                btnCreateTasks.setEnabled(true);
                btnCreateTasks.setText("Tạo các nhiệm vụ đã chọn");
            });
        }
    }

    private void setLoading(boolean isLoading) {
        progress.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        btnGenerate.setEnabled(!isLoading);
        tvEmpty.setVisibility(View.GONE);
        rv.setVisibility(isLoading ? View.GONE : View.VISIBLE);
    }

    private void displaySuggestions(List<TaskStep> steps) {
        setLoading(false);
        adapter.setData(steps);
        btnCreateTasks.setVisibility(View.VISIBLE);
    }

    private void showError(String msg) {
        setLoading(false);
        tvEmpty.setVisibility(View.VISIBLE);
        tvEmpty.setText(msg);
    }

    static class SuggestionAdapter extends RecyclerView.Adapter<SuggestionAdapter.VH> {
        private List<TaskStep> items = new ArrayList<>();
        private List<Boolean> selected = new ArrayList<>();

        void setData(List<TaskStep> data) {
            this.items = data;
            this.selected = new ArrayList<>();
            for (int i = 0; i < data.size(); i++) selected.add(true);
            notifyDataSetChanged();
        }

        List<TaskStep> getSelectedSteps() {
            List<TaskStep> res = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                if (selected.get(i)) res.add(items.get(i));
            }
            return res;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ai_suggestion, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            TaskStep step = items.get(position);
            String display = step.title;
            if (step.offset > 0) {
                display += " (Sau " + step.offset + " ngày)";
            } else {
                display += " (Hôm nay)";
            }
            display += " - Dự kiến " + step.duration + " ngày";
            
            holder.tv.setText(display);
            holder.cb.setChecked(selected.get(position));
            holder.cb.setOnCheckedChangeListener((btn, isChecked) -> {
                selected.set(position, isChecked);
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            CheckBox cb;
            TextView tv;
            VH(View v) {
                super(v);
                cb = v.findViewById(R.id.checkbox);
                tv = v.findViewById(R.id.tv_text);
            }
        }
    }
}
