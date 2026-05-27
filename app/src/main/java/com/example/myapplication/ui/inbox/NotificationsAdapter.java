package com.example.myapplication.ui.inbox;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Invitation;
import com.example.myapplication.data.Notification;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_INVITATION = 0;
    private static final int TYPE_REMINDER = 1;

    public interface OnNotificationActionListener {
        void onAcceptInvite(Invitation invitation);
        void onDeclineInvite(Invitation invitation);
        void onNotificationClick(Notification notification);
    }

    private final List<Object> items = new ArrayList<>();
    private final OnNotificationActionListener listener;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a, MMM dd", Locale.getDefault());

    public NotificationsAdapter(OnNotificationActionListener listener) {
        this.listener = listener;
    }

    public void setData(List<Invitation> invitations, List<Notification> notifications) {
        items.clear();
        if (invitations != null) items.addAll(invitations);
        if (notifications != null) items.addAll(notifications);
        
        // Sort by timestamp descending
        items.sort((o1, o2) -> {
            long t1 = (o1 instanceof Invitation) ? ((Invitation) o1).timestamp : ((Notification) o1).timestamp;
            long t2 = (o2 instanceof Invitation) ? ((Invitation) o2).timestamp : ((Notification) o2).timestamp;
            return Long.compare(t2, t1);
        });
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        if (items.get(position) instanceof Invitation) return TYPE_INVITATION;
        return TYPE_REMINDER;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_INVITATION) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_invitation, parent, false);
            return new InvitationViewHolder(view);
        } else {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
            return new NotificationViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = items.get(position);
        if (holder instanceof InvitationViewHolder) {
            Invitation inv = (Invitation) item;
            InvitationViewHolder h = (InvitationViewHolder) holder;
            h.tvName.setText(inv.fromName != null ? inv.fromName : "Someone");
            h.tvAvatar.setText(inv.fromName != null ? String.valueOf(inv.fromName.charAt(0)).toUpperCase() : "U");
            h.btnAccept.setOnClickListener(v -> listener.onAcceptInvite(inv));
            h.btnDecline.setOnClickListener(v -> listener.onDeclineInvite(inv));
        } else if (holder instanceof NotificationViewHolder) {
            Notification notif = (Notification) item;
            NotificationViewHolder h = (NotificationViewHolder) holder;
            h.tvTitle.setText(notif.title);
            h.tvMessage.setText(notif.message);
            h.tvTime.setText(timeFormat.format(new Date(notif.timestamp)));
            
            int iconRes = android.R.drawable.ic_popup_reminder;
            int color = 0xFF4CAF50; // Green (START)
            
            if (Notification.TYPE_DUE.equals(notif.type)) {
                color = 0xFFFFC107; // Yellow
            } else if (Notification.TYPE_OVERDUE.equals(notif.type)) {
                color = 0xFFF44336; // Red
            }
            
            h.ivIcon.setColorFilter(color);
            h.vUnread.setVisibility(notif.isRead ? View.GONE : View.VISIBLE);
            
            holder.itemView.setOnClickListener(v -> listener.onNotificationClick(notif));
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class InvitationViewHolder extends RecyclerView.ViewHolder {
        TextView tvAvatar, tvName;
        View btnAccept, btnDecline;

        InvitationViewHolder(View v) {
            super(v);
            tvAvatar = v.findViewById(R.id.tv_inviter_avatar);
            tvName = v.findViewById(R.id.tv_inviter_name);
            btnAccept = v.findViewById(R.id.btn_accept_invite);
            btnDecline = v.findViewById(R.id.btn_decline_invite);
        }
    }

    static class NotificationViewHolder extends RecyclerView.ViewHolder {
        android.widget.ImageView ivIcon;
        TextView tvTitle, tvMessage, tvTime;
        View vUnread;

        NotificationViewHolder(View v) {
            super(v);
            ivIcon = v.findViewById(R.id.iv_notif_icon);
            tvTitle = v.findViewById(R.id.tv_notif_title);
            tvMessage = v.findViewById(R.id.tv_notif_message);
            tvTime = v.findViewById(R.id.tv_notif_time);
            vUnread = v.findViewById(R.id.v_unread_dot);
        }
    }
}
