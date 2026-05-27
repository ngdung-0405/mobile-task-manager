package com.example.myapplication.ui.taskslist;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.data.Comment;
import com.google.firebase.auth.FirebaseAuth;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CommentsAdapter extends RecyclerView.Adapter<CommentsAdapter.CommentViewHolder> {

    private final List<Comment> comments = new ArrayList<>();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("MMM dd, h:mm a", Locale.getDefault());

    public void setComments(List<Comment> newComments) {
        comments.clear();
        comments.addAll(newComments);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CommentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new CommentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommentViewHolder holder, int position) {
        Comment c = comments.get(position);
        String currentUid = FirebaseAuth.getInstance().getUid();
        boolean isMe = c.userId != null && c.userId.equals(currentUid);

        holder.tvAuthor.setText(c.userName != null ? c.userName : "User");
        holder.tvAuthor.setVisibility(isMe ? View.GONE : View.VISIBLE);
        holder.tvTime.setText(timeFormat.format(new Date(c.timestamp)));
        holder.tvContent.setText(c.content);

        // --- Alignment using RelativeLayout.LayoutParams ---
        RelativeLayout.LayoutParams avatarParams = (RelativeLayout.LayoutParams) holder.ivUserAvatar.getLayoutParams();
        RelativeLayout.LayoutParams bubbleParams = (RelativeLayout.LayoutParams) holder.layoutBubble.getLayoutParams();

        // Reset all rules before applying new ones (critical for RecyclerView reuse)
        avatarParams.removeRule(RelativeLayout.ALIGN_PARENT_START);
        avatarParams.removeRule(RelativeLayout.ALIGN_PARENT_END);
        bubbleParams.removeRule(RelativeLayout.ALIGN_PARENT_START);
        bubbleParams.removeRule(RelativeLayout.ALIGN_PARENT_END);
        bubbleParams.removeRule(RelativeLayout.END_OF);
        bubbleParams.removeRule(RelativeLayout.START_OF);

        if (isMe) {
            // My message: bubble on the RIGHT, no avatar
            holder.ivUserAvatar.setVisibility(View.GONE);
            bubbleParams.addRule(RelativeLayout.ALIGN_PARENT_END);
            bubbleParams.setMarginStart(64); // Push away from left edge
            bubbleParams.setMarginEnd(0);
            holder.layoutBubble.setBackgroundResource(R.drawable.bg_chat_bubble_me);
            holder.tvContent.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.white));
            holder.tvTime.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.white));
            holder.tvAuthor.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.white));
        } else {
            // Others: avatar on the LEFT, bubble to the right of avatar
            holder.ivUserAvatar.setVisibility(View.VISIBLE);
            avatarParams.addRule(RelativeLayout.ALIGN_PARENT_START);

            bubbleParams.addRule(RelativeLayout.END_OF, R.id.iv_user_avatar);
            bubbleParams.setMarginStart(8);
            bubbleParams.setMarginEnd(64); // Push away from right edge
            bubbleParams.addRule(RelativeLayout.ALIGN_PARENT_START, 0); // clear

            if (c.userPhotoUrl != null && !c.userPhotoUrl.isEmpty()) {
                loadAvatarIntoView(holder.ivUserAvatar, c.userPhotoUrl);
            } else {
                holder.ivUserAvatar.setImageResource(R.drawable.ic_person);
            }

            holder.layoutBubble.setBackgroundResource(R.drawable.bg_chat_bubble_other);
            holder.tvContent.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_primary));
            holder.tvTime.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary));
            holder.tvAuthor.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.brand_primary));
        }

        holder.ivUserAvatar.setLayoutParams(avatarParams);
        holder.layoutBubble.setLayoutParams(bubbleParams);

        // Attachments
        if (c.fileUrl != null) {
            holder.cardAttachment.setVisibility(View.VISIBLE);
            holder.tvFileName.setText(c.fileName);
            holder.tvFileSize.setText(formatFileSize(c.fileSize));

            if (c.fileUrl.startsWith("data:image/")) {
                holder.ivPreview.setVisibility(View.VISIBLE);
                holder.ivIcon.setVisibility(View.GONE);
                try {
                    String base64Data = c.fileUrl.substring(c.fileUrl.indexOf(",") + 1);
                    byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                    Bitmap decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
                    holder.ivPreview.setImageBitmap(decodedByte);
                } catch (Exception e) {
                    holder.ivPreview.setVisibility(View.GONE);
                    holder.ivIcon.setVisibility(View.VISIBLE);
                }
            } else {
                holder.ivPreview.setVisibility(View.GONE);
                holder.ivIcon.setVisibility(View.VISIBLE);
            }

            holder.itemView.setOnClickListener(v -> {
                if (c.fileUrl.startsWith("data:image/")) {
                    showImagePreview(v.getContext(), c.fileUrl);
                } else {
                    try {
                        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW);
                        i.setData(android.net.Uri.parse(c.fileUrl));
                        v.getContext().startActivity(i);
                    } catch (Exception e) {
                        android.widget.Toast.makeText(v.getContext(), R.string.msg_cannot_open_file, android.widget.Toast.LENGTH_SHORT).show();
                    }
                }
            });
        } else {
            holder.cardAttachment.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(null);
        }
    }

    private void showImagePreview(android.content.Context context, String base64Url) {
        try {
            String base64Data = base64Url.substring(base64Url.indexOf(",") + 1);
            byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
            Bitmap decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);

            ImageView imageView = new ImageView(context);
            imageView.setImageBitmap(decodedByte);
            imageView.setAdjustViewBounds(true);
            imageView.setPadding(16, 16, 16, 16);

            new MaterialAlertDialogBuilder(context)
                .setView(imageView)
                .setPositiveButton("Close", null)
                .show();
        } catch (Exception e) {
            android.widget.Toast.makeText(context, R.string.msg_cannot_preview_image, android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public int getItemCount() {
        return comments.size();
    }

    private void loadAvatarIntoView(ImageView imageView, String urlOrBase64) {
        if (urlOrBase64 == null || urlOrBase64.isEmpty()) {
            imageView.setImageResource(R.drawable.ic_person);
            return;
        }
        if (urlOrBase64.startsWith("data:image/")) {
            // Base64 encoded image (how profile photos are stored)
            try {
                String base64Data = urlOrBase64.substring(urlOrBase64.indexOf(",") + 1);
                byte[] decodedBytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT);
                Glide.with(imageView.getContext())
                        .asBitmap()
                        .load(decodedBytes)
                        .circleCrop()
                        .placeholder(R.drawable.ic_person)
                        .into(imageView);
            } catch (Exception e) {
                imageView.setImageResource(R.drawable.ic_person);
            }
        } else {
            // Regular URL
            Glide.with(imageView.getContext())
                    .load(urlOrBase64)
                    .circleCrop()
                    .placeholder(R.drawable.ic_person)
                    .into(imageView);
        }
    }

    private String formatFileSize(long size) {
        if (size <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(size) / Math.log10(1024));
        return new java.text.DecimalFormat("#,##0.#").format(size / Math.pow(1024, digitGroups)) + " " + units[digitGroups];
    }

    static class CommentViewHolder extends RecyclerView.ViewHolder {
        TextView tvAuthor, tvTime, tvContent, tvFileName, tvFileSize;
        ImageView ivPreview, ivIcon, ivUserAvatar;
        View cardAttachment, layoutBubble;

        public CommentViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAuthor = itemView.findViewById(R.id.tv_author);
            tvTime = itemView.findViewById(R.id.tv_time);
            tvContent = itemView.findViewById(R.id.tv_content);
            tvFileName = itemView.findViewById(R.id.tv_file_name);
            tvFileSize = itemView.findViewById(R.id.tv_file_size);
            ivPreview = itemView.findViewById(R.id.iv_attachment_preview);
            ivIcon = itemView.findViewById(R.id.iv_attachment_icon);
            cardAttachment = itemView.findViewById(R.id.card_attachment);
            layoutBubble = itemView.findViewById(R.id.layout_bubble);
            ivUserAvatar = itemView.findViewById(R.id.iv_user_avatar);
        }
    }
}
