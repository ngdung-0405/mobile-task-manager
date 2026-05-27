package com.example.myapplication.ui.projects;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Project;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

public class ProjectsFragment extends Fragment {

    private RecyclerView rvProjects;
    private TextView tvEmpty;
    private FloatingActionButton fabCreate;
    private ProjectsAdapter adapter;
    private TasksRepository repo;
    private ListenerRegistration listReg;
    private String currentUserId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_projects, container, false);

        rvProjects = view.findViewById(R.id.rv_projects);
        tvEmpty = view.findViewById(R.id.tv_empty_projects);
        fabCreate = view.findViewById(R.id.fab_create_project);

        repo = new TasksRepository();
        currentUserId = FirebaseAuth.getInstance().getUid();

        adapter = new ProjectsAdapter(currentUserId, project -> {
            android.content.Intent intent = new android.content.Intent(getContext(), ProjectDetailsActivity.class);
            intent.putExtra("PROJECT_ID", project.id);
            startActivity(intent);
        });

        rvProjects.setLayoutManager(new LinearLayoutManager(getContext()));
        rvProjects.setAdapter(adapter);

        fabCreate.setOnClickListener(v -> showCreateProjectDialog());

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (currentUserId == null) return;
        
        listReg = repo.queryMyProjects().addSnapshotListener((snap, err) -> {
            if (err != null || snap == null) return;
            List<Project> list = new ArrayList<>();
            for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                Project p = doc.toObject(Project.class);
                if (p != null) {
                    p.id = doc.getId();
                    list.add(p);
                }
            }
            adapter.setProjects(list);
            if (list.isEmpty()) {
                rvProjects.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
            } else {
                rvProjects.setVisibility(View.VISIBLE);
                tvEmpty.setVisibility(View.GONE);
            }
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        if (listReg != null) {
            listReg.remove();
            listReg = null;
        }
    }

    private void showCreateProjectDialog() {
        ProjectDialogHelper.showCreateProjectDialog(requireContext(), repo, projectId -> {
            android.content.Intent intent = new android.content.Intent(getContext(), ProjectDetailsActivity.class);
            intent.putExtra("PROJECT_ID", projectId);
            startActivity(intent);
        });
    }
}
