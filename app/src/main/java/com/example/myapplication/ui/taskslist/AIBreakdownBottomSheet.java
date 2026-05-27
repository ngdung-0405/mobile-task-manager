package com.example.myapplication.ui.taskslist;

import android.os.Bundle;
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
import com.example.myapplication.service.GeminiApiClient;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import java.util.ArrayList;
import java.util.List;

public class AIBreakdownBottomSheet extends BottomSheetDialogFragment {

    public interface OnStepsSelected {
        void onStepsSelected(List<String> steps);
    }

    private static final String ARG_TITLE = "arg_title";
    private String taskTitle;
    private OnStepsSelected listener;

    private ProgressBar loading;
    private RecyclerView rv;
    private MaterialButton btnAdd;
    private TextView tvError;
    private SuggestionAdapter adapter;

    public static AIBreakdownBottomSheet newInstance(String title, OnStepsSelected listener) {
        AIBreakdownBottomSheet f = new AIBreakdownBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_TITLE, title);
        f.setArguments(args);
        f.listener = listener;
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.layout_ai_breakdown, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        taskTitle = getArguments().getString(ARG_TITLE);

        loading = view.findViewById(R.id.progress_loading);
        rv = view.findViewById(R.id.rv_ai_suggestions);
        btnAdd = view.findViewById(R.id.btn_add_to_task);
        tvError = view.findViewById(R.id.tv_error);

        rv.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new SuggestionAdapter();
        rv.setAdapter(adapter);

        btnAdd.setOnClickListener(v -> {
            if (listener != null) {
                listener.onStepsSelected(adapter.getSelectedSteps());
            }
            dismiss();
        });

        generateAISuggestions();
    }

    private void generateAISuggestions() {
        GeminiApiClient client = new GeminiApiClient();
        String prompt = "Tôi có một nhiệm vụ là: \"" + taskTitle + "\". " +
                "Hãy phân tách nó thành khoảng 5-7 bước nhỏ thực thi (sub-tasks). " +
                "Trả về duy nhất một mảng JSON các chuỗi ký tự (ví dụ: [\"Step 1\", \"Step 2\"]). " +
                "Không thêm bất kỳ văn bản giải thích nào khác.";

        client.generateContent(prompt, new GeminiApiClient.GeminiCallback() {
            @Override
            public void onSuccess(String response) {
                if (!isAdded()) return;
                try {
                    // Gemini might wrap JSON in ```json markdown blocks
                    String cleanJson = response.replaceAll("```json", "").replaceAll("```", "").trim();
                    JSONArray array = new JSONArray(cleanJson);
                    List<String> steps = new ArrayList<>();
                    for (int i = 0; i < array.length(); i++) {
                        steps.add(array.getString(i));
                    }
                    displaySuggestions(steps);
                } catch (Exception e) {
                    showError();
                }
            }

            @Override
            public void onError(Throwable throwable) {
                if (!isAdded()) return;
                showError();
            }
        });
    }

    private void displaySuggestions(List<String> steps) {
        loading.setVisibility(View.GONE);
        rv.setVisibility(View.VISIBLE);
        btnAdd.setVisibility(View.VISIBLE);
        adapter.setData(steps);
    }

    private void showError() {
        loading.setVisibility(View.GONE);
        tvError.setVisibility(View.VISIBLE);
    }

    static class SuggestionAdapter extends RecyclerView.Adapter<SuggestionAdapter.VH> {
        private List<String> items = new ArrayList<>();
        private List<Boolean> selected = new ArrayList<>();

        void setData(List<String> data) {
            this.items = data;
            this.selected = new ArrayList<>();
            for (int i = 0; i < data.size(); i++) selected.add(true);
            notifyDataSetChanged();
        }

        List<String> getSelectedSteps() {
            List<String> res = new ArrayList<>();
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
            holder.tv.setText(items.get(position));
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
