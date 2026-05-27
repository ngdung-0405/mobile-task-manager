package com.example.myapplication.ui.taskslist;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Comment;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.storage.StorageException;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.List;

public class CommentsBottomSheet extends BottomSheetDialogFragment {

    private String taskId;
    private String projectId;
    private RecyclerView rvComments;
    private CommentsAdapter adapter;
    private EditText etComment;
    private ImageButton btnAttach, btnSend;
    private ProgressBar pbUpload;
    private LinearLayout layoutUploading;
    private TasksRepository repo;
    private ListenerRegistration registration;
    private String currentUserName = "User";
    private String currentUserPhotoUrl = null;

    private Uri pendingUploadUri;
    private String pendingFileName;
    private long pendingFileSize;

    public static CommentsBottomSheet newInstance(String taskId, String projectId) {
        CommentsBottomSheet f = new CommentsBottomSheet();
        Bundle args = new Bundle();
        args.putString("TASK_ID", taskId);
        args.putString("PROJECT_ID", projectId);
        f.setArguments(args);
        return f;
    }

    private final ActivityResultLauncher<Intent> filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        checkAndUpload(uri);
                    }
                }
            }
    );

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            taskId = getArguments().getString("TASK_ID");
            projectId = getArguments().getString("PROJECT_ID");
        }
        repo = new TasksRepository();
        fetchCurrentUserName();
    }

    private void fetchCurrentUserName() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String dn = user.getDisplayName();
            if (!TextUtils.isEmpty(dn)) {
                currentUserName = dn;
            }
            currentUserPhotoUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : null;

            // Always try to get latest from Firestore as well
            com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String name = doc.getString("name");
                        if (name != null) currentUserName = name;
                        String photo = doc.getString("photoUrl");
                        if (photo != null) currentUserPhotoUrl = photo;
                    }
                });
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.bottom_sheet_comments, container, false);

        rvComments = v.findViewById(R.id.rv_comments);
        etComment = v.findViewById(R.id.et_comment);
        btnAttach = v.findViewById(R.id.btn_attach);
        btnSend = v.findViewById(R.id.btn_send);
        pbUpload = v.findViewById(R.id.pb_upload);
        layoutUploading = v.findViewById(R.id.layout_uploading);

        adapter = new CommentsAdapter();
        rvComments.setLayoutManager(new LinearLayoutManager(getContext()));
        rvComments.setAdapter(adapter);

        btnSend.setOnClickListener(view -> sendComment());
        btnAttach.setOnClickListener(view -> pickFile());

        subscribeToComments();

        return v;
    }

    private void subscribeToComments() {
        if (taskId == null) return;
        registration = repo.queryComments(taskId).addSnapshotListener((snap, err) -> {
            if (err != null) {
                android.util.Log.e("CommentsBottomSheet", "Error subscribing to comments", err);
                if (getContext() != null) {
                    Toast.makeText(getContext(), R.string.msg_error_loading_comments, Toast.LENGTH_LONG).show();
                }
                return;
            }
            if (snap == null) return;
            
            List<Comment> list = snap.toObjects(Comment.class);
            adapter.setComments(list);
            
            if (!list.isEmpty()) {
                rvComments.post(() -> rvComments.scrollToPosition(adapter.getItemCount() - 1));
            }
        });
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        filePickerLauncher.launch(i);
    }

    private void checkAndUpload(Uri uri) {
        android.database.Cursor cursor = getContext().getContentResolver().query(uri, null, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            int nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
            int sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE);
            String name = cursor.getString(nameIndex);
            long size = cursor.getLong(sizeIndex);
            cursor.close();

            if (size > 10 * 1024 * 1024) { // 10MB
                Toast.makeText(getContext(), R.string.msg_file_too_large, Toast.LENGTH_SHORT).show();
                return;
            }

            // Start local Base64 conversion
            layoutUploading.setVisibility(View.VISIBLE);
            pbUpload.setIndeterminate(true);
            
            new Thread(() -> {
                try {
                    String base64 = compressAndEncodeImage(uri);
                    if (base64 == null) {
                        getActivity().runOnUiThread(() -> {
                            layoutUploading.setVisibility(View.GONE);
                            Toast.makeText(getContext(), R.string.msg_failed_process_image, Toast.LENGTH_SHORT).show();
                        });
                        return;
                    }
                    
                    if (base64.length() > 1000 * 1024) { // Roughly 1MB limit for Firestore
                        getActivity().runOnUiThread(() -> {
                            layoutUploading.setVisibility(View.GONE);
                            Toast.makeText(getContext(), R.string.msg_image_too_large_after_compression, Toast.LENGTH_SHORT).show();
                        });
                        return;
                    }

                    if (getActivity() == null) return;
                    getActivity().runOnUiThread(() -> {
                        layoutUploading.setVisibility(View.GONE);
                        postComment(null, base64, name, base64.length());
                    });
                } catch (Exception e) {
                    if (getActivity() == null) return;
                    getActivity().runOnUiThread(() -> {
                        layoutUploading.setVisibility(View.GONE);
                        Toast.makeText(getContext(), getString(R.string.msg_auth_failed, e.getMessage()), Toast.LENGTH_SHORT).show();
                    });
                }
            }).start();
        }
    }

    private String compressAndEncodeImage(Uri uri) {
        try {
            InputStream is = getContext().getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            if (is != null) is.close();

            if (bitmap == null) return null;

            // Maintain aspect ratio while resizing if too large
            if (bitmap.getWidth() > 1024 || bitmap.getHeight() > 1024) {
               float scale = Math.min(1024f / bitmap.getWidth(), 1024f / bitmap.getHeight());
               bitmap = Bitmap.createScaledBitmap(bitmap, (int)(bitmap.getWidth()*scale), (int)(bitmap.getHeight()*scale), true);
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            // Start with 70% quality
            bitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
            byte[] bytes = baos.toByteArray();
            
            // Return as data URI
            return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    private void sendComment() {
        String content = etComment.getText().toString().trim();
        if (content.isEmpty()) return;
        postComment(content, null, null, 0);
        etComment.setText("");
    }

    private void postComment(String text, String fileUrl, String fileName, long fileSize) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        Comment c = new Comment();
        c.taskId = this.taskId;
        c.projectId = this.projectId;
        c.userId = user.getUid();
        c.userName = this.currentUserName;
        c.userPhotoUrl = this.currentUserPhotoUrl;
        c.content = text != null ? text : "Shared a file: " + fileName;
        c.fileUrl = fileUrl;
        c.fileName = fileName;
        c.fileSize = fileSize;

        repo.addComment(c).addOnFailureListener(e -> {
            Toast.makeText(getContext(), getString(R.string.msg_failed_to_post, e.getMessage()), Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (registration != null) {
            registration.remove();
        }
    }
}
