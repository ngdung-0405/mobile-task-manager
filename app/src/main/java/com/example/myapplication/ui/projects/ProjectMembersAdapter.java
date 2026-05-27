package com.example.myapplication.ui.projects;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.ProjectMemberRow;

import java.util.List;

public class ProjectMembersAdapter extends RecyclerView.Adapter<ProjectMembersAdapter.ViewHolder> {

    private final List<ProjectMemberRow> members;

    public ProjectMembersAdapter(List<ProjectMemberRow> members) {
        this.members = members;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_project_member, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ProjectMemberRow member = members.get(position);
        holder.tvName.setText(member.name);
        holder.tvRole.setText(member.role);
        
        if (member.name != null && !member.name.isEmpty()) {
            holder.tvAvatar.setText(member.name.substring(0, 1).toUpperCase());
        } else {
            holder.tvAvatar.setText("?");
        }
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvAvatar, tvName, tvRole;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tv_member_avatar);
            tvName = itemView.findViewById(R.id.tv_member_name);
            tvRole = itemView.findViewById(R.id.tv_member_role);
        }
    }
}
