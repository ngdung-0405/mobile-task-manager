package com.example.myapplication.ui.home;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.myapplication.R;
import com.example.myapplication.data.Invitation;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class InviteMembersBottomSheet extends BottomSheetDialogFragment {

    private EditText etEmail;
    private MaterialButton btnInvite;
    private FirebaseFirestore db;
    private String projectId;
    private String projectName;

    public static InviteMembersBottomSheet newInstanceForProject(String projectId, String projectName) {
        InviteMembersBottomSheet fragment = new InviteMembersBottomSheet();
        Bundle args = new Bundle();
        args.putString("PROJECT_ID", projectId);
        args.putString("PROJECT_NAME", projectName);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_invite_members, container, false);
        db = FirebaseFirestore.getInstance();

        if (getArguments() != null) {
            projectId = getArguments().getString("PROJECT_ID");
            projectName = getArguments().getString("PROJECT_NAME");
        }

        etEmail = view.findViewById(R.id.et_invite_email);
        btnInvite = view.findViewById(R.id.btn_send_invite);

        view.findViewById(R.id.btn_close_invite).setOnClickListener(v -> dismiss());

        etEmail.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateInviteButtonState();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnInvite.setOnClickListener(v -> sendInvitation());

        return view;
    }

    private void updateInviteButtonState() {
        String email = etEmail.getText().toString().trim();
        if (android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            btnInvite.setEnabled(true);
            btnInvite.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getContext().getResources().getColor(R.color.brand_primary)));
            btnInvite.setTextColor(getContext().getResources().getColor(R.color.white));
        } else {
            btnInvite.setEnabled(false);
            btnInvite.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getContext().getResources().getColor(R.color.surface_variant)));
            btnInvite.setTextColor(getContext().getResources().getColor(R.color.text_secondary));
        }
    }

    private void sendInvitation() {
        String email = etEmail.getText().toString().trim();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        if (email.equals(currentUser.getEmail())) {
            Toast.makeText(getContext(), R.string.msg_cannot_invite_self, Toast.LENGTH_SHORT).show();
            return;
        }

        btnInvite.setEnabled(false);
        
        // Search for user with this email
        db.collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        Toast.makeText(getContext(), R.string.msg_user_not_found, Toast.LENGTH_SHORT).show();
                        btnInvite.setEnabled(true);
                        return;
                    }

                    String toUid = queryDocumentSnapshots.getDocuments().get(0).getId();
                    String fromName = currentUser.getDisplayName();
                    
                    Invitation invitation = new Invitation();
                    invitation.fromUid = currentUser.getUid();
                    invitation.fromEmail = currentUser.getEmail();
                    invitation.fromName = fromName != null ? fromName : getString(R.string.invite_fallback_name);
                    invitation.toEmail = email;
                    invitation.toUid = toUid;
                    invitation.status = "pending";
                    invitation.timestamp = System.currentTimeMillis();
                    invitation.projectId = this.projectId;
                    invitation.projectName = this.projectName;
                    invitation.role = "MEMBER"; // Default role when invited

                    db.collection("invitations")
                            .add(invitation)
                            .addOnSuccessListener(documentReference -> {
                                Toast.makeText(getContext(), getString(R.string.msg_invite_sent, email), Toast.LENGTH_SHORT).show();
                                dismiss();
                            })
                            .addOnFailureListener(e -> {
                                Toast.makeText(getContext(), getString(R.string.msg_invite_failed, e.getMessage()), Toast.LENGTH_SHORT).show();
                                btnInvite.setEnabled(true);
                            });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), getString(R.string.msg_search_error, e.getMessage()), Toast.LENGTH_SHORT).show();
                    btnInvite.setEnabled(true);
                });
    }

    @Override
    public int getTheme() {
        return R.style.CustomBottomSheetDialog;
    }
}
