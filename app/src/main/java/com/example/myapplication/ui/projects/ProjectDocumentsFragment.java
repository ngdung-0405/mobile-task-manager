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
import com.example.myapplication.data.Comment;
import com.example.myapplication.data.TasksRepository;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.List;

public class ProjectDocumentsFragment extends Fragment {

    private String projectId;
    private RecyclerView recyclerView;
    private DocumentsAdapter adapter;
    private View emptyState;
    private TasksRepository repo;
    private ListenerRegistration registration;

    public static ProjectDocumentsFragment newInstance(String projectId) {
        ProjectDocumentsFragment f = new ProjectDocumentsFragment();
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
        View v = inflater.inflate(R.layout.fragment_project_documents, container, false);
        recyclerView = v.findViewById(R.id.rv_documents);
        emptyState = v.findViewById(R.id.empty_state);

        adapter = new DocumentsAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);

        return v;
    }

    @Override
    public void onStart() {
        super.onStart();
        if (projectId == null) return;
        registration = repo.queryProjectDocuments(projectId).addSnapshotListener((snap, err) -> {
            if (err != null) {
                android.util.Log.e("ProjectDocumentsFr", "Error sub to docs", err);
                if (getContext() != null) {
                    android.widget.Toast.makeText(getContext(), R.string.msg_error_loading_docs, android.widget.Toast.LENGTH_SHORT).show();
                }
                return;
            }
            if (snap == null) return;
            
            List<Comment> list = snap.toObjects(Comment.class);
            adapter.setDocuments(list);
            emptyState.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    @Override
    public void onStop() {
        super.onStop();
        if (registration != null) {
            registration.remove();
        }
    }
}
