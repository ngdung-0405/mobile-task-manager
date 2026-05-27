package com.example.myapplication.ui.home;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.ui.auth.RegisterActivity;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class EditProfileBottomSheet extends BottomSheetDialogFragment {

    private ImageView ivAvatar;
    private android.widget.Button btnSave;
    private TextInputEditText etName, etStatus, etUsername, etBio, etPhone, etEmail;
    private ProgressBar progressBar;
    private Uri selectedImageUri;
    private TasksRepository repository;
    private FirebaseUser currentUser;

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    selectedImageUri = result.getData().getData();
                    Glide.with(this).load(selectedImageUri).circleCrop().into(ivAvatar);
                }
            }
    );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_edit_profile, container, false);
        repository = new TasksRepository();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        ivAvatar = view.findViewById(R.id.iv_edit_avatar);
        etName = view.findViewById(R.id.et_edit_name);
        etStatus = view.findViewById(R.id.et_edit_status);
        etUsername = view.findViewById(R.id.et_edit_username);
        etBio = view.findViewById(R.id.et_edit_bio);
        etPhone = view.findViewById(R.id.et_edit_phone);
        etEmail = view.findViewById(R.id.et_edit_email);
        btnSave = view.findViewById(R.id.btn_save_profile);
        progressBar = view.findViewById(R.id.progress_edit_profile);

        view.findViewById(R.id.btn_close_edit).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.layout_change_avatar).setOnClickListener(v -> openGallery());
        btnSave.setOnClickListener(v -> saveProfile());

        loadCurrentData();
        return view;
    }

    private void loadCurrentData() {
        if (currentUser != null) {
            etName.setText(currentUser.getDisplayName());
            etEmail.setText(currentUser.getEmail());

            repository.getUser(currentUser.getUid()).addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    String status = doc.getString("status");
                    String username = doc.getString("username");
                    String bio = doc.getString("bio");
                    String phone = doc.getString("phone");
                    String photoUrl = doc.getString("photoUrl");
                    
                    if (status != null) etStatus.setText(status);
                    if (username != null) etUsername.setText(username);
                    if (bio != null) etBio.setText(bio);
                    if (phone != null) etPhone.setText(phone);
                    
                    if (photoUrl != null) {
                        loadAvatar(photoUrl);
                    } else if (currentUser.getPhotoUrl() != null) {
                        loadAvatar(currentUser.getPhotoUrl().toString());
                    }
                }
            });
        }
    }

    private void loadAvatar(String urlOrBase64) {
        if (urlOrBase64.startsWith("data:image/")) {
            try {
                String base64Data = urlOrBase64.substring(urlOrBase64.indexOf(",") + 1);
                byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                Glide.with(this).asBitmap().load(decodedString).circleCrop().into(ivAvatar);
            } catch (Exception e) {
                ivAvatar.setImageResource(R.drawable.ic_person);
            }
        } else {
            Glide.with(this).load(urlOrBase64).circleCrop().placeholder(R.drawable.ic_person).into(ivAvatar);
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        pickImageLauncher.launch(intent);
    }

    private void saveProfile() {
        String newName = etName.getText().toString().trim();
        String newStatus = etStatus.getText().toString().trim();
        String newUsername = etUsername.getText().toString().trim();
        String newBio = etBio.getText().toString().trim();
        String newPhone = etPhone.getText().toString().trim();

        if (TextUtils.isEmpty(newName)) {
            etName.setError(getString(R.string.err_name_required));
            return;
        }

        setLoading(true);

        if (selectedImageUri != null) {
            // Encode to Base64 (Firestore Fallback)
            new Thread(() -> {
                String base64 = compressAndEncodeImage(selectedImageUri);
                getActivity().runOnUiThread(() -> {
                    if (base64 != null) {
                        updateProfileFinal(newName, newUsername, newStatus, newBio, newPhone, base64);
                    } else {
                        setLoading(false);
                        Toast.makeText(getContext(), "Lỗi xử lý hình ảnh", Toast.LENGTH_SHORT).show();
                    }
                });
            }).start();
        } else {
            repository.getUser(currentUser.getUid()).addOnSuccessListener(doc -> {
                String existingPhoto = doc.getString("photoUrl");
                updateProfileFinal(newName, newUsername, newStatus, newBio, newPhone, existingPhoto);
            });
        }
    }

    private String compressAndEncodeImage(Uri uri) {
        try {
            InputStream is = getContext().getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(is);
            if (is != null) is.close();

            if (bitmap == null) return null;

            // Resize to 400x400 for profile
            int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
            Bitmap cropped = Bitmap.createBitmap(bitmap, (bitmap.getWidth() - size) / 2, (bitmap.getHeight() - size) / 2, size, size);
            Bitmap resized = Bitmap.createScaledBitmap(cropped, 400, 400, true);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            resized.compress(Bitmap.CompressFormat.JPEG, 70, baos);
            byte[] bytes = baos.toByteArray();
            
            return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    private void updateProfileFinal(String name, String username, String status, String bio, String phone, String photoUrl) {
        UserProfileChangeRequest.Builder builder = new UserProfileChangeRequest.Builder().setDisplayName(name);
        // We don't update Auth PhotoUri with Base64 because it's too long
        
        currentUser.updateProfile(builder.build()).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                Map<String, Object> updates = new HashMap<>();
                updates.put("name", name);
                updates.put("username", username);
                updates.put("status", status);
                updates.put("bio", bio);
                updates.put("phone", phone);
                if (photoUrl != null) updates.put("photoUrl", photoUrl);

                repository.updateUserProfile(currentUser.getUid(), updates)
                        .addOnSuccessListener(v -> {
                            setLoading(false);
                            Toast.makeText(getContext(), R.string.msg_update_profile_success, Toast.LENGTH_SHORT).show();
                            if (getParentFragment() instanceof ProfileUpdateListener) {
                                ((ProfileUpdateListener) getParentFragment()).onProfileUpdated();
                            } else if (getActivity() instanceof ProfileUpdateListener) {
                                ((ProfileUpdateListener) getActivity()).onProfileUpdated();
                            }
                            dismiss();
                        })
                        .addOnFailureListener(e -> {
                            setLoading(false);
                            Toast.makeText(getContext(), "Lỗi cập nhật Firestore: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            } else {
                setLoading(false);
                Toast.makeText(getContext(), "Lỗi cập nhật Profile: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setLoading(boolean isLoading) {
        if (progressBar != null) progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        if (btnSave != null) btnSave.setEnabled(!isLoading);
        etName.setEnabled(!isLoading);
        etStatus.setEnabled(!isLoading);
        etUsername.setEnabled(!isLoading);
        etBio.setEnabled(!isLoading);
        etPhone.setEnabled(!isLoading);
    }

    public interface ProfileUpdateListener {
        void onProfileUpdated();
    }
}
