package com.example.myapplication.ui.inbox;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.data.Invitation;
import com.example.myapplication.TaskEditorActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.data.Notification;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NotificationsFragment extends Fragment implements NotificationsAdapter.OnNotificationActionListener {

    private RecyclerView rvNotifications;
    private TextView tvEmpty;
    private NotificationsAdapter adapter;
    private FirebaseFirestore db;
    private final TasksRepository repo = new TasksRepository();
    private ListenerRegistration invRev, notifReg;

    private List<Invitation> invitations = new ArrayList<>();
    private List<Notification> notifications = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_inbox, container, false);

        rvNotifications = view.findViewById(R.id.rv_invitations);
        tvEmpty = view.findViewById(R.id.tv_empty_inbox);
        db = FirebaseFirestore.getInstance();

        adapter = new NotificationsAdapter(this);
        rvNotifications.setLayoutManager(new LinearLayoutManager(getContext()));
        rvNotifications.setAdapter(adapter);

        setupListeners();

        return view;
    }

    private void setupListeners() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        // 1. Invitations
        invRev = db.collection("invitations")
                .whereEqualTo("toUid", uid)
                .whereEqualTo("status", "pending")
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        invitations.clear();
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Invitation inv = doc.toObject(Invitation.class);
                            if (inv != null) {
                                // Store ID for actions
                                inv.fromEmail = doc.getId(); // Storing docId in a safe field
                                invitations.add(inv);
                            }
                        }
                        updateUI();
                    }
                });

        // 2. Notifications (Reminders)
        notifReg = repo.queryNotifications(uid).addSnapshotListener((value, error) -> {
            if (value != null) {
                notifications.clear();
                for (DocumentSnapshot doc : value.getDocuments()) {
                    Notification n = doc.toObject(Notification.class);
                    if (n != null) {
                        n.id = doc.getId();
                        notifications.add(n);
                    }
                }
                updateUI();
            }
        });
    }

    private void updateUI() {
        adapter.setData(invitations, notifications);
        tvEmpty.setVisibility((invitations.isEmpty() && notifications.isEmpty()) ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onAcceptInvite(Invitation inv) {
        // Use the docId we stored in fromEmail placeholder (quick hack for now)
        String id = inv.fromEmail;
        if (id == null) return;

        db.collection("invitations").document(id)
                .update("status", "accepted")
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(getContext(), R.string.msg_invitation_accepted, Toast.LENGTH_SHORT).show();
                    createDMConnection(inv);
                });
    }

    private void createDMConnection(Invitation invitation) {
        if (invitation.projectId != null) {
            db.collection("projects").document(invitation.projectId)
                    .update(
                            "memberIds", com.google.firebase.firestore.FieldValue.arrayUnion(invitation.toUid),
                            "roles." + invitation.toUid, "MEMBER"
                    )
                    .addOnSuccessListener(aVoid -> Toast.makeText(getContext(), getString(R.string.msg_join_project_success, invitation.projectName), Toast.LENGTH_SHORT).show());
        } else {
            Map<String, Object> connection = new HashMap<>();
            connection.put("user1", invitation.fromUid);
            connection.put("user2", invitation.toUid);
            connection.put("timestamp", System.currentTimeMillis());
            db.collection("connections").add(connection);
        }
    }

    @Override
    public void onDeclineInvite(Invitation inv) {
        String id = inv.fromEmail;
        if (id == null) return;
        db.collection("invitations").document(id).update("status", "declined");
    }

    @Override
    public void onNotificationClick(Notification n) {
        repo.markNotificationAsRead(n.id);
        if (n.taskId != null) {
            startActivity(TaskEditorActivity.newIntentEdit(requireContext(), n.taskId));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (invRev != null) invRev.remove();
        if (notifReg != null) notifReg.remove();
    }
}
