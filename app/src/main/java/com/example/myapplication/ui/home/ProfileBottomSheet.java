package com.example.myapplication.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.ui.auth.LoginActivity;
import com.example.myapplication.ui.auth.RegisterActivity;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ProfileBottomSheet extends BottomSheetDialogFragment implements EditProfileBottomSheet.ProfileUpdateListener {

    private TextView tvName, tvAvatar, tvStatus, tvUsername, tvBio, tvPhone, tvEmail;
    private android.widget.ImageView ivPhoto;
    private TasksRepository repository;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_profile, container, false);
        repository = new TasksRepository();

        view.findViewById(R.id.btn_close_profile).setOnClickListener(v -> dismiss());

        tvName = view.findViewById(R.id.tv_profile_name);
        tvAvatar = view.findViewById(R.id.tv_profile_avatar);
        tvStatus = view.findViewById(R.id.tv_profile_status);
        tvUsername = view.findViewById(R.id.tv_profile_username);
        tvBio = view.findViewById(R.id.tv_profile_bio);
        tvPhone = view.findViewById(R.id.tv_profile_phone);
        tvEmail = view.findViewById(R.id.tv_profile_email);
        ivPhoto = view.findViewById(R.id.iv_profile_photo);

        view.findViewById(R.id.btn_edit_profile).setOnClickListener(v -> {
            EditProfileBottomSheet editSheet = new EditProfileBottomSheet();
            editSheet.show(getChildFragmentManager(), "EditProfileBottomSheet");
        });

        view.findViewById(R.id.btn_logout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(getActivity(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            dismiss();
        });

        view.findViewById(R.id.btn_theme_toggle).setOnClickListener(v -> {
            android.content.SharedPreferences prefs = getActivity().getSharedPreferences("theme_prefs", android.content.Context.MODE_PRIVATE);
            boolean isNight = prefs.getBoolean("is_night", true);
            boolean newMode = !isNight;
            
            prefs.edit().putBoolean("is_night", newMode).apply();
            
            if (newMode) {
                androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES);
            } else {
                androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
            }
            Toast.makeText(getContext(), newMode ? "Giao diện Tối" : "Giao diện Sáng", Toast.LENGTH_SHORT).show();
        });

        loadProfileData();
        return view;
    }

    private void loadProfileData() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String name = user.getDisplayName();
            tvName.setText(name != null ? name : "User");
            tvEmail.setText(user.getEmail());
            
            if (name != null) {
                tvAvatar.setText(RegisterActivity.getInitials(name));
            }

            // Sync all fields from Firestore
            repository.getUser(user.getUid()).addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    String status = doc.getString("status");
                    String username = doc.getString("username");
                    String bio = doc.getString("bio");
                    String phone = doc.getString("phone");
                    String photoUrl = doc.getString("photoUrl");

                    if (status != null) tvStatus.setText(status);
                    if (username != null) tvUsername.setText("@" + username);
                    if (bio != null) tvBio.setText(bio);
                    if (phone != null) tvPhone.setText(phone);
                    
                    if (photoUrl != null) {
                        ivPhoto.setVisibility(View.VISIBLE);
                        loadAvatar(ivPhoto, photoUrl);
                    } else if (user.getPhotoUrl() != null) {
                        ivPhoto.setVisibility(View.VISIBLE);
                        loadAvatar(ivPhoto, user.getPhotoUrl().toString());
                    } else {
                        ivPhoto.setVisibility(View.GONE);
                    }
                }
            });
        }
    }

    private void loadAvatar(ImageView imageView, String urlOrBase64) {
        if (urlOrBase64.startsWith("data:image/")) {
            try {
                String base64Data = urlOrBase64.substring(urlOrBase64.indexOf(",") + 1);
                byte[] decodedString = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT);
                Glide.with(this).asBitmap().load(decodedString).circleCrop().into(imageView);
            } catch (Exception e) {
                imageView.setVisibility(View.GONE);
            }
        } else {
            Glide.with(this).load(urlOrBase64).circleCrop().into(imageView);
        }
    }

    @Override
    public void onProfileUpdated() {
        loadProfileData();
    }
}
