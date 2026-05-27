package com.example.myapplication.ui.projects;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Project;
import com.example.myapplication.ui.auth.RegisterActivity; // for getInitials()

import java.util.ArrayList;
import java.util.List;

public class ProjectsAdapter extends RecyclerView.Adapter<ProjectsAdapter.ProjectViewHolder> {

    private List<Project> projects = new ArrayList<>();
    private String currentUserId = "";
    private final OnProjectClickListener listener;

    public interface OnProjectClickListener {
        void onProjectClick(Project project);
    }

    public ProjectsAdapter(String currentUserId, OnProjectClickListener listener) {
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    public void setProjects(List<Project> projects) {
        this.projects = projects;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProjectViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_project, parent, false);
        return new ProjectViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ProjectViewHolder holder, int position) {
        Project p = projects.get(position);
        holder.bind(p, currentUserId, listener);
    }

    @Override
    public int getItemCount() {
        return projects.size();
    }

    static class ProjectViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvAvatar, tvName, tvRole, tvDesc, tvMembersCount;

        public ProjectViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tv_project_avatar);
            tvName = itemView.findViewById(R.id.tv_project_name);
            tvRole = itemView.findViewById(R.id.tv_project_role);
            tvDesc = itemView.findViewById(R.id.tv_project_desc);
            tvMembersCount = itemView.findViewById(R.id.tv_project_members_count);
        }

        public void bind(Project project, String currentUserId, OnProjectClickListener listener) {
            tvName.setText(project.name != null ? project.name : "Untitled Project");
            tvDesc.setText(project.description != null ? project.description : "(No description)");
            
            tvAvatar.setText(RegisterActivity.getInitials(project.name));

            String myRole = "MEMBER";
            if (project.roles != null && project.roles.containsKey(currentUserId)) {
                myRole = project.roles.get(currentUserId);
            }
            tvRole.setText(myRole);
            
            int memberCount = project.memberIds != null ? project.memberIds.size() : 0;
            tvMembersCount.setText(memberCount + (memberCount == 1 ? " member" : " members"));

            itemView.setOnClickListener(v -> listener.onProjectClick(project));
        }
    }
}
