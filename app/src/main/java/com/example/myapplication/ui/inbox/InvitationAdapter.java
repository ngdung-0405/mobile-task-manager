package com.example.myapplication.ui.inbox;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Invitation;
import com.example.myapplication.ui.auth.RegisterActivity;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class InvitationAdapter extends RecyclerView.Adapter<InvitationAdapter.InvitationViewHolder> {

    private List<Invitation> invitations = new ArrayList<>();
    private final OnInvitationActionListener listener;

    public interface OnInvitationActionListener {
        void onAccept(Invitation invitation);
        void onDecline(Invitation invitation);
    }

    public InvitationAdapter(OnInvitationActionListener listener) {
        this.listener = listener;
    }

    public void setInvitations(List<Invitation> invitations) {
        this.invitations = invitations;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public InvitationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_invitation, parent, false);
        return new InvitationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull InvitationViewHolder holder, int position) {
        Invitation invitation = invitations.get(position);
        holder.bind(invitation, listener);
    }

    @Override
    public int getItemCount() {
        return invitations.size();
    }

    static class InvitationViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvAvatar;
        private final TextView tvName;
        private final MaterialButton btnAccept;
        private final MaterialButton btnDecline;

        public InvitationViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tv_inviter_avatar);
            tvName = itemView.findViewById(R.id.tv_inviter_name);
            btnAccept = itemView.findViewById(R.id.btn_accept_invite);
            btnDecline = itemView.findViewById(R.id.btn_decline_invite);
        }

        public void bind(Invitation invitation, OnInvitationActionListener listener) {
            tvName.setText(invitation.fromName);
            tvAvatar.setText(RegisterActivity.getInitials(invitation.fromName));

            btnAccept.setOnClickListener(v -> listener.onAccept(invitation));
            btnDecline.setOnClickListener(v -> listener.onDecline(invitation));
        }
    }
}
