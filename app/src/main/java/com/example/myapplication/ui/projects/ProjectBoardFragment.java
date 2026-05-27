package com.example.myapplication.ui.projects;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.TaskEditorActivity;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.ui.taskslist.CommentsBottomSheet;
import com.example.myapplication.ui.taskslist.TaskRow;
import com.example.myapplication.ui.taskslist.TasksAdapter;
import com.example.myapplication.ui.taskslist.TasksListMode;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ProjectBoardFragment extends Fragment {

    private String projectId;
    private RecyclerView recyclerView;
    private View emptyView;
    private TasksAdapter adapter;
    private TasksRepository repo;
    private ListenerRegistration registration;
    private com.google.android.material.floatingactionbutton.FloatingActionButton fabAdd;
    private String currentUserId;
    private String userRole = "MEMBER"; // Default to MEMBER for safety

    public static ProjectBoardFragment newInstance(String projectId) {
        ProjectBoardFragment f = new ProjectBoardFragment();
        Bundle args = new Bundle();
        args.putString("PROJECT_ID", projectId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_project_board, container, false);
        
        if (getArguments() != null) {
            projectId = getArguments().getString("PROJECT_ID");
        }

        recyclerView = view.findViewById(R.id.recycler);
        emptyView = view.findViewById(R.id.empty_state);
        fabAdd = view.findViewById(R.id.fab_add_task);
        currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();

        fabAdd.setOnClickListener(v -> {
            android.content.Intent i = TaskEditorActivity.newIntentCreate(requireContext());
            i.putExtra("EXTRA_PROJECT_ID", projectId);
            startActivity(i);
        });

        repo = new TasksRepository();
        adapter = new TasksAdapter(
                taskId -> startActivity(TaskEditorActivity.newIntentEdit(requireContext(), taskId)),
                (taskId, isCompleted, isLeader, assignees) -> repo.updateTaskStatus(taskId, isCompleted, isLeader, assignees),
                (taskId, pId) -> CommentsBottomSheet.newInstance(taskId, pId).show(getChildFragmentManager(), "COMMENTS")
        );
        adapter.setMode(TasksListMode.TODAY); // reusing UI design
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (projectId == null || currentUserId == null) return;
        
        // Fetch project to determine role
        repo.getProject(projectId).addOnSuccessListener(doc -> {
            if (doc.exists()) {
                com.example.myapplication.data.Project project = doc.toObject(com.example.myapplication.data.Project.class);
                if (project != null && project.roles != null) {
                    userRole = project.roles.getOrDefault(currentUserId, "MEMBER");
                }
            }
            
            // UI Adjustment based on role
            if ("LEADER".equalsIgnoreCase(userRole)) {
                fabAdd.show();
            } else {
                fabAdd.hide();
            }
            
            // Subscribe to tasks with role-based filtering
            subscribeToTasks();
        });
    }

    private void subscribeToTasks() {
        if (registration != null) {
            registration.remove();
        }

        com.google.firebase.firestore.Query query;
        if ("LEADER".equalsIgnoreCase(userRole)) {
            query = repo.queryTasksForProject(projectId);
        } else {
            query = repo.queryTasksForProject(projectId, currentUserId);
        }

        registration = query.addSnapshotListener((snap, err) -> {
            if (err != null || snap == null) return;

            List<TaskRow> active = new ArrayList<>();
            List<TaskRow> completed = new ArrayList<>();

            for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                String id = doc.getId();
                String t = doc.getString("title");
                long sAt = doc.getLong("startAt") != null ? (long) doc.get("startAt") : 0;
                long eAt = doc.getLong("endAt") != null ? (long) doc.get("endAt") : 0;
                String pr = doc.getString("priority");
                String pId = doc.getString("projectId");
                Boolean completedStatus = doc.getBoolean("completed");
                boolean isDone = completedStatus != null && completedStatus;
                long rBefore = doc.getLong("reminderBeforeMillis") != null ? (long) doc.get("reminderBeforeMillis") : 0;
                boolean isReminded = doc.getBoolean("reminded") != null && (boolean) doc.get("reminded");
                long cAt = doc.getLong("createdAt") != null ? (long) doc.get("createdAt") : 0;
                
                java.util.List<String> assignees = new java.util.ArrayList<>();
                Object uidObj = doc.get("userId");
                if (uidObj instanceof java.util.List) {
                    assignees.addAll((java.util.List<String>) uidObj);
                } else if (uidObj instanceof String) {
                    assignees.add((String) uidObj);
                }
                
                java.util.List<String> done = new java.util.ArrayList<>();
                Object doneObj = doc.get("completedUserIds");
                if (doneObj instanceof java.util.List) {
                    done.addAll((java.util.List<String>) doneObj);
                }

                boolean isLeader = "LEADER".equalsIgnoreCase(userRole);
                String currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                boolean individualDone = done.contains(currentUid);
                
                TaskRow row = new TaskRow(id, t != null ? t : "(untitled)", sAt, eAt, pr != null ? pr : "MEDIUM", isDone, cAt, rBefore, isReminded, pId, assignees, done, isLeader);
                
                // Broad completion check: personal OR global
                if (individualDone || isDone) {
                    completed.add(row);
                } else {
                    active.add(row);
                }
            }

            Comparator<TaskRow> comp = (r1, r2) -> {
                int p1 = priorityValue(r1.priority);
                int p2 = priorityValue(r2.priority);
                return p2 - p1;
            };
            
            Collections.sort(active, comp);
            Collections.sort(completed, comp);

            adapter.setSections(new ArrayList<>(), active, new ArrayList<>(), completed);
            
            boolean isEmpty = active.isEmpty() && completed.isEmpty();
            emptyView.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            recyclerView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        });
    }

    private int priorityValue(String priority) {
        if ("HIGH".equalsIgnoreCase(priority)) return 2;
        if ("MEDIUM".equalsIgnoreCase(priority)) return 1;
        return 0; // LOW
    }

    @Override
    public void onStop() {
        super.onStop();
        if (registration != null) {
            registration.remove();
            registration = null;
        }
    }
}
