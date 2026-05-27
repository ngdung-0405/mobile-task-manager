package com.example.myapplication.ui.projects;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ProjectStatisticsFragment extends Fragment {

    private String projectId;
    private TasksRepository repo;
    private TextView tvOverallPercent, tvTaskCount;
    private LinearProgressIndicator progressOverall;
    private RecyclerView rvMembers;
    private MemberProgressAdapter adapter;

    public static ProjectStatisticsFragment newInstance(String projectId) {
        ProjectStatisticsFragment f = new ProjectStatisticsFragment();
        Bundle args = new Bundle();
        args.putString("PROJECT_ID", projectId);
        f.setArguments(args);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            projectId = getArguments().getString("PROJECT_ID");
        }
        repo = new TasksRepository();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_project_statistics, container, false);
        tvOverallPercent = v.findViewById(R.id.tv_overall_percent);
        tvTaskCount = v.findViewById(R.id.tv_task_count);
        progressOverall = v.findViewById(R.id.progress_overall);
        rvMembers = v.findViewById(R.id.rv_member_progress);

        adapter = new MemberProgressAdapter();
        rvMembers.setLayoutManager(new LinearLayoutManager(getContext()));
        rvMembers.setAdapter(adapter);

        loadStats();
        return v;
    }

    private void loadStats() {
        if (projectId == null) return;
        repo.getProjectStats(projectId, (result, err) -> {
            if (err != null || result == null) return;

            int total = (int) result.get("totalTasks");
            int completed = (int) result.get("completedTasks");
            Map<String, Integer> assignedMap = (Map<String, Integer>) result.get("assignedCount");
            Map<String, Integer> doneMap = (Map<String, Integer>) result.get("completedCount");

            if (total > 0) {
                int percent = (completed * 100) / total;
                tvOverallPercent.setText(percent + "%");
                progressOverall.setProgress(percent);
            } else {
                tvOverallPercent.setText("0%");
                progressOverall.setProgress(0);
            }
            tvTaskCount.setText(completed + "/" + total + " công việc đã hoàn thành");

            List<MemberStat> stats = new ArrayList<>();
            if (assignedMap != null) {
                for (String uid : assignedMap.keySet()) {
                    int a = assignedMap.get(uid);
                    int d = doneMap != null ? doneMap.getOrDefault(uid, 0) : 0;
                    stats.add(new MemberStat(uid, a, d));
                }
            }
            adapter.setStats(stats);
        });
    }

    static class MemberStat {
        String userId;
        String userName;
        int assigned;
        int completed;

        MemberStat(String userId, int assigned, int completed) {
            this.userId = userId;
            this.userName = userId; // Fallback to ID
            this.assigned = assigned;
            this.completed = completed;
        }
    }

    static class MemberProgressAdapter extends RecyclerView.Adapter<MemberProgressAdapter.VH> {
        private List<MemberStat> stats = new ArrayList<>();

        public void setStats(List<MemberStat> stats) {
            this.stats = stats;
            notifyDataSetChanged();
            resolveNames();
        }

        private void resolveNames() {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            for (MemberStat s : stats) {
                if (s.userName.equals(s.userId)) {
                    db.collection("users").document(s.userId).get().addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String name = doc.getString("name");
                            if (name != null) {
                                s.userName = name;
                                notifyDataSetChanged();
                            }
                        }
                    });
                }
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_member_progress, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            MemberStat s = stats.get(position);
            holder.tvName.setText(s.userName);
            holder.tvRatio.setText(s.completed + "/" + s.assigned + " task");
            int percent = s.assigned > 0 ? (s.completed * 100) / s.assigned : 0;
            holder.progress.setProgress(percent);
            holder.tvPercent.setText(percent + "%");
        }

        @Override
        public int getItemCount() {
            return stats.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvName, tvRatio, tvPercent;
            LinearProgressIndicator progress;

            VH(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_member_name);
                tvRatio = itemView.findViewById(R.id.tv_member_ratio);
                tvPercent = itemView.findViewById(R.id.tv_member_percent);
                progress = itemView.findViewById(R.id.progress_member);
            }
        }
    }
}
