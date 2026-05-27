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
import com.example.myapplication.data.ProjectMemberRow;
import com.example.myapplication.ui.home.InviteMembersBottomSheet;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProjectMembersFragment extends Fragment {

    private String projectId;
    private String projectName;
    private RecyclerView rvMembers;
    private ProjectMembersAdapter adapter;
    private List<ProjectMemberRow> memberList = new ArrayList<>();

    public static ProjectMembersFragment newInstance(String projectId, String projectName) {
        ProjectMembersFragment f = new ProjectMembersFragment();
        Bundle args = new Bundle();
        args.putString("PROJECT_ID", projectId);
        args.putString("PROJECT_NAME", projectName);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_project_members, container, false);

        if (getArguments() != null) {
            projectId = getArguments().getString("PROJECT_ID");
            projectName = getArguments().getString("PROJECT_NAME");
        }

        rvMembers = view.findViewById(R.id.rv_members);
        rvMembers.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new ProjectMembersAdapter(memberList);
        rvMembers.setAdapter(adapter);

        view.findViewById(R.id.btn_invite_member).setOnClickListener(v -> {
            InviteMembersBottomSheet inviteSheet = InviteMembersBottomSheet.newInstanceForProject(projectId, projectName);
            inviteSheet.show(getChildFragmentManager(), "InviteMembersBottomSheet");
        });

        loadProjectMembers();

        return view;
    }

    private void loadProjectMembers() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("projects").document(projectId)
            .get()
            .addOnSuccessListener(projectDoc -> {
                if (projectDoc.exists()) {
                    List<String> memberIds = (List<String>) projectDoc.get("memberIds");
                    Map<String, String> roles = (Map<String, String>) projectDoc.get("roles");
                    if (roles == null) roles = new HashMap<>();
                    
                    if (memberIds != null && !memberIds.isEmpty()) {
                        fetchUserNames(memberIds, roles);
                    }
                }
            });
    }

    private void fetchUserNames(List<String> memberIds, Map<String, String> roles) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        memberList.clear();
        
        for (String userId : memberIds) {
            final String role = roles.getOrDefault(userId, getContext().getString(R.string.role_member));
            db.collection("users").document(userId)
                .get()
                .addOnSuccessListener(userDoc -> {
                    if (userDoc.exists()) {
                        String name = userDoc.getString("name");
                        if (name == null) name = userDoc.getString("email");
                        memberList.add(new ProjectMemberRow(userId, name, role));
                        adapter.notifyDataSetChanged();
                    }
                });
        }
    }
}
