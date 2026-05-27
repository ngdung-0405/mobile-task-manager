package com.example.myapplication.ui.projects;

import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageView;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Comment;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DocumentsAdapter extends RecyclerView.Adapter<DocumentsAdapter.DocVH> {

    private final List<Comment> documents = new ArrayList<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());

    public void setDocuments(List<Comment> docs) {
        documents.clear();
        documents.addAll(docs);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DocVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new DocVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull DocVH holder, int position) {
        Comment c = documents.get(position);
        holder.tvAuthor.setText("Uploaded by " + c.userName);
        holder.tvTime.setText(dateFormat.format(new Date(c.timestamp)));
        holder.tvContent.setVisibility(View.GONE); // Only show file card

        holder.cardAttachment.setVisibility(View.VISIBLE);
        holder.tvFileName.setText(c.fileName);
        holder.tvFileSize.setText(formatFileSize(c.fileSize));

        if (c.fileUrl != null && c.fileUrl.startsWith("data:image/")) {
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
            if (c.fileUrl != null && c.fileUrl.startsWith("data:image/")) {
                showImagePreview(v.getContext(), c.fileUrl);
            } else if (c.fileUrl != null) {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setData(Uri.parse(c.fileUrl));
                    v.getContext().startActivity(i);
                } catch (Exception e) {
                    android.widget.Toast.makeText(v.getContext(), R.string.msg_cannot_open_file, android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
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
        return documents.size();
    }

    private String formatFileSize(long size) {
        if (size <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(size) / Math.log10(1024));
        return new java.text.DecimalFormat("#,##0.#").format(size / Math.pow(1024, digitGroups)) + " " + units[digitGroups];
    }

    static class DocVH extends RecyclerView.ViewHolder {
        TextView tvAuthor, tvTime, tvContent, tvFileName, tvFileSize;
        ImageView ivPreview, ivIcon;
        View cardAttachment;

        public DocVH(@NonNull View v) {
            super(v);
            tvAuthor = v.findViewById(R.id.tv_author);
            tvTime = v.findViewById(R.id.tv_time);
            tvContent = v.findViewById(R.id.tv_content);
            tvFileName = v.findViewById(R.id.tv_file_name);
            tvFileSize = v.findViewById(R.id.tv_file_size);
            ivPreview = v.findViewById(R.id.iv_attachment_preview);
            ivIcon = v.findViewById(R.id.iv_attachment_icon);
            cardAttachment = v.findViewById(R.id.card_attachment);
        }
    }
}
