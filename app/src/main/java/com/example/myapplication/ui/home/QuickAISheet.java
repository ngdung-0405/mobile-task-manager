package com.example.myapplication.ui.home;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.myapplication.R;
import com.example.myapplication.data.Priority;
import com.example.myapplication.data.TaskItem;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.service.GeminiApiClient;
import com.example.myapplication.service.ReminderManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;

public class QuickAISheet extends BottomSheetDialogFragment {

    private TextInputEditText etInput;
    private MaterialButton btnCreate;
    private ProgressBar progress;
    private TextView tvError;
    private View cardPreview;
    private android.widget.EditText etPreviewTitle;
    private TextView tvPreviewTime;
    private com.google.android.material.chip.Chip chipPriority;
    private MaterialButton btnConfirm;

    private String pendingDesc = "";
    private long pendingStart = 0;
    private long pendingEnd = 0;
    private Priority pendingPriority = Priority.MEDIUM;

    private final TasksRepository repo = new TasksRepository();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_quick_ai, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etInput = view.findViewById(R.id.et_ai_input);
        btnCreate = view.findViewById(R.id.btn_quick_create);
        progress = view.findViewById(R.id.progress_ai);
        tvError = view.findViewById(R.id.tv_ai_error);
        cardPreview = view.findViewById(R.id.card_preview);
        etPreviewTitle = view.findViewById(R.id.et_preview_title);
        tvPreviewTime = view.findViewById(R.id.tv_preview_time);
        chipPriority = view.findViewById(R.id.chip_preview_priority);
        btnConfirm = view.findViewById(R.id.btn_confirm_save);

        btnCreate.setOnClickListener(v -> processAIInput());
        btnConfirm.setOnClickListener(v -> savePreview());
    }

    private void savePreview() {
        String title = etPreviewTitle.getText().toString().trim();
        if (TextUtils.isEmpty(title)) {
            Toast.makeText(getContext(), "Tiêu đề không được để trống", Toast.LENGTH_SHORT).show();
            return;
        }
        createTask(title, pendingDesc, pendingStart, pendingEnd, pendingPriority);
    }

    private void processAIInput() {
        String input = etInput.getText().toString().trim();
        if (TextUtils.isEmpty(input)) return;

        setLoading(true);
        tvError.setVisibility(View.GONE);

        Calendar cal = Calendar.getInstance();
        String currentTimeStr = cal.get(Calendar.HOUR_OF_DAY) + ":" + cal.get(Calendar.MINUTE) + " ngày " + cal.get(Calendar.DAY_OF_MONTH) + "/" + (cal.get(Calendar.MONTH) + 1) + "/" + cal.get(Calendar.YEAR);

        GeminiApiClient client = new GeminiApiClient();
        String prompt = "Phân tích câu lệnh của người dùng và trả về một đối tượng JSON đại diện cho một Task.\n" +
                "Câu lệnh: \"" + input + "\"\n" +
                "Giờ hiện tại là: " + currentTimeStr + "\n" +
                "Các trường cần có trong JSON:\n" +
                "- title (String): Tiêu đề ngắn gọn\n" +
                "- description (String): Mô tả chi tiết (nếu có)\n" +
                "- startAt (long): Unix timestamp (milliseconds) thời điểm bắt đầu.\n" +
                "- endAt (long): Unix timestamp (milliseconds) thời điểm kết thúc.\n" +
                "- priority (String): \"LOW\", \"MEDIUM\", \"HIGH\".\n" +
                "Chỉ trả về DUY NHẤT một đối tượng JSON, không giải thích, không markdown.";

        client.generateContent(prompt, new GeminiApiClient.GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                if (!isAdded()) return;
                try {
                    String cleanJson = response.replaceAll("```json", "").replaceAll("```", "").trim();
                    JSONObject json = new JSONObject(cleanJson);
                    
                    String title = json.optString("title", "Nhiệm vụ mới");
                    String desc = json.optString("description", "");
                    long start = json.optLong("startAt", System.currentTimeMillis());
                    long end = json.optLong("endAt", start + 3600000L);
                    String priorityStr = json.optString("priority", "MEDIUM");
                    
                    Priority p = Priority.MEDIUM;
                    if ("LOW".equals(priorityStr)) p = Priority.LOW;
                    if ("HIGH".equals(priorityStr)) p = Priority.HIGH;
 
                    showPreview(title, desc, start, end, p);
                } catch (Exception e) {
                    setLoading(false);
                    tvError.setVisibility(View.VISIBLE);
                }
            }

            private void showPreview(String title, String desc, long start, long end, Priority p) {
                getActivity().runOnUiThread(() -> {
                    setLoading(false);
                    pendingDesc = desc;
                    pendingStart = start;
                    pendingEnd = end;
                    pendingPriority = p;

                    etPreviewTitle.setText(title);
                    
                    java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("EEE, d MMM HH:mm", new java.util.Locale("vi", "VN"));
                    tvPreviewTime.setText(sdf.format(new java.util.Date(start)));
                    
                    chipPriority.setText(p.name());
                    int color = getPriorityColor(p);
                    chipPriority.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(color));
                    
                    cardPreview.setVisibility(View.VISIBLE);
                    // Hide original input button to focus on confirmation
                    btnCreate.setVisibility(View.GONE);
                });
            }

            private int getPriorityColor(Priority p) {
                switch (p) {
                    case HIGH: return getResources().getColor(R.color.accent_overdue);
                    case LOW: return getResources().getColor(R.color.accent_upcoming);
                    default: return getResources().getColor(R.color.brand_secondary);
                }
            }

            @Override
            public void onError(Throwable throwable) {
                if (!isAdded()) return;
                setLoading(false);
                tvError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void createTask(String title, String desc, long start, long end, Priority priority) {
        TaskItem item = new TaskItem();
        item.title = title;
        item.description = desc;
        item.startAt = start;
        item.endAt = end;
        item.priority = priority;
        item.completed = false;
        item.createdAt = System.currentTimeMillis();
        item.updatedAt = item.createdAt;
        item.userId = new ArrayList<>();
        // Note: Repository will add current user ID

        repo.create(item).addOnSuccessListener(ref -> {
            if (!isAdded()) return;
            item.id = ref.getId();
            ReminderManager.scheduleTaskReminders(requireContext(), item);
            Toast.makeText(getContext(), "Đã tạo: " + item.title, Toast.LENGTH_SHORT).show();
            dismiss();
        }).addOnFailureListener(e -> {
            if (!isAdded()) return;
            setLoading(false);
            Toast.makeText(getContext(), "Lỗi lưu: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void setLoading(boolean isLoading) {
        btnCreate.setEnabled(!isLoading);
        btnCreate.setText(isLoading ? "" : "Tạo nhiệm vụ (AI)");
        progress.setVisibility(isLoading ? View.VISIBLE : View.GONE);
    }
}
