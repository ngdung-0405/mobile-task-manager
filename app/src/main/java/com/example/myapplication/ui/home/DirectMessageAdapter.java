package com.example.myapplication.ui.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.ui.auth.RegisterActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DirectMessageAdapter extends RecyclerView.Adapter<DirectMessageAdapter.DMViewHolder> {

    private List<Map<String, Object>> users = new ArrayList<>();

    public void setUsers(List<Map<String, Object>> users) {
        this.users = users;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DMViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_direct_message, parent, false);
        return new DMViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DMViewHolder holder, int position) {
        Map<String, Object> user = users.get(position);
        holder.bind(user);
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    static class DMViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvAvatar;
        private final TextView tvName;

        public DMViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tv_dm_avatar);
            tvName = itemView.findViewById(R.id.tv_dm_name);
        }

        public void bind(Map<String, Object> user) {
            String name = (String) user.get("name");
            tvName.setText(name);
            tvAvatar.setText(RegisterActivity.getInitials(name));
        }
    }
}
