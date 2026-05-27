package com.example.myapplication.data;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import android.net.Uri;

import java.util.HashMap;
import java.util.Map;

public class TasksRepository {
    private static final String COLLECTION = "tasks";

    private final FirebaseFirestore db;
    private final CollectionReference tasks;
    private final CollectionReference projects;

    public TasksRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public TasksRepository(FirebaseFirestore db) {
        this.db = db;
        this.tasks = db.collection(COLLECTION);
        this.projects = db.collection("projects");
    }

    private FirebaseStorage getStorage() {
        return FirebaseStorage.getInstance("gs://mobile-d6c4d.appspot.com");
    }

    public Query queryMyProjects() {
        return projects.whereArrayContains("memberIds", getCurrentUserId());
    }

    public Task<DocumentReference> createProject(Project project) {
        long now = System.currentTimeMillis();
        project.createdAt = now;
        project.ownerId = getCurrentUserId();
        
        if (project.memberIds == null) {
            project.memberIds = new java.util.ArrayList<>();
        }
        if (!project.memberIds.contains(getCurrentUserId())) {
            project.memberIds.add(getCurrentUserId());
        }
        
        if (project.roles == null) {
            project.roles = new java.util.HashMap<>();
        }
        project.roles.put(getCurrentUserId(), "LEADER");
        
        return projects.add(project);
    }

    @NonNull
    public Query queryToday(long startOfDayMillis, long endOfDayMillis) {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .whereGreaterThanOrEqualTo("startAt", startOfDayMillis)
                .whereLessThan("startAt", endOfDayMillis)
                .orderBy("startAt", Query.Direction.ASCENDING);
    }

    @NonNull
    public Query queryUpcoming(long nowMillis) {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .whereGreaterThanOrEqualTo("startAt", nowMillis)
                .orderBy("startAt", Query.Direction.ASCENDING);
    }

    @NonNull
    public Query queryOverdue(long nowMillis) {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .whereLessThan("endAt", nowMillis)
                .orderBy("endAt", Query.Direction.DESCENDING);
    }

    @NonNull
    public Query queryTasksUntil(long endAtMillis) {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .whereLessThan("startAt", endAtMillis)
                .orderBy("startAt", Query.Direction.ASCENDING);
    }

    @NonNull
    public Query queryMyPriorities() {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .whereEqualTo("isMyPriority", true)
                .whereEqualTo("completed", false); // Only show active priorities as per user request
    }

    public void setMyPriority(String taskId, boolean isMyPriority) {
        tasks.document(taskId).update("isMyPriority", isMyPriority);
    }

    @NonNull
    public Query queryAllTasks() {
        return tasks
                .whereArrayContains("userId", getCurrentUserId());
    }

    @NonNull
    public Query queryTasksForSections(long dayStart) {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .orderBy("startAt", Query.Direction.ASCENDING);
    }

    @NonNull
    public Query queryTasksForProject(String projectId) {
        return tasks.whereEqualTo("projectId", projectId);
    }

    @NonNull
    public Query queryTasksForProject(String projectId, String userId) {
        return tasks.whereEqualTo("projectId", projectId).whereArrayContains("userId", userId);
    }

    public Task<DocumentSnapshot> getProject(String projectId) {
        return projects.document(projectId).get();
    }

    @NonNull
    public Query queryReminders() {
        return tasks
                .whereArrayContains("userId", getCurrentUserId());
    }

    public Task<DocumentReference> addComment(Comment comment) {
        comment.timestamp = System.currentTimeMillis();
        comment.userId = getCurrentUserId();
        return db.collection("comments").add(comment);
    }

    public Query queryComments(String taskId) {
        return db.collection("comments")
                .whereEqualTo("taskId", taskId)
                .orderBy("timestamp", Query.Direction.ASCENDING);
    }

    public Query queryProjectDocuments(String projectId) {
        return db.collection("comments")
                .whereEqualTo("projectId", projectId)
                .whereNotEqualTo("fileUrl", null)
                .orderBy("fileUrl") // Firestore requires field in whereNotEqualTo to be first orderBy
                .orderBy("timestamp", Query.Direction.DESCENDING);
    }

    public UploadTask uploadFile(Uri fileUri, String fileName) {
        // Sanitize fileName to prevent illegal path characters
        String safeName = fileName != null ? fileName.replaceAll("[^a-zA-Z0-9.-]", "_") : "file_" + System.currentTimeMillis();
        StorageReference ref = getStorage().getReference().child("attachments/" + System.currentTimeMillis() + "_" + safeName);
        return ref.putFile(fileUri);
    }

    public Task<DocumentReference> create(@NonNull TaskItem item) {
        long now = System.currentTimeMillis();
        item.createdAt = now;
        item.updatedAt = now;
        if (item.userId == null || item.userId.isEmpty()) {
            item.userId = new java.util.ArrayList<>();
            item.userId.add(getCurrentUserId());
        }
        item.creatorId = getCurrentUserId();
        return tasks.add(toMap(item));
    }

    public Task<Void> update(@NonNull String id, @NonNull TaskItem item) {
        long now = System.currentTimeMillis();
        item.updatedAt = now;
        return tasks.document(id).set(toMap(item));
    }

    public Task<Void> delete(@NonNull String id) {
        return tasks.document(id).delete();
    }

    public Task<DocumentSnapshot> getById(@NonNull String id) {
        return tasks.document(id).get();
    }

    public void updateTaskStatus(String id, boolean completed, boolean isLeader, java.util.List<String> assignedUserIds) {
        String uid = getCurrentUserId();
        if (isLeader) {
            // Already confirmed from UI (fast path)
            performForceComplete(id, completed, assignedUserIds);
            return;
        }

        // isLeader is false (from Mixed lists like My Tasks or Calendar)
        tasks.document(id).get().addOnSuccessListener(doc -> {
            if (!doc.exists()) return;
            
            String projectId = doc.getString("projectId");
            if (projectId == null) {
                // Personal task
                handlePersonalTaskUpdate(id, completed, uid);
            } else {
                // Project task: check actual role from the project document
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("projects").document(projectId).get()
                    .addOnSuccessListener(pDoc -> {
                        String role = "MEMBER";
                        if (pDoc.exists() && pDoc.get("roles") instanceof Map) {
                            Map<String, String> roles = (Map) pDoc.get("roles");
                            role = roles.getOrDefault(uid, "MEMBER");
                        }
                        
                        // Extract assignees if not provided
                        java.util.List<String> assignees = assignedUserIds;
                        if (assignees == null || assignees.isEmpty()) {
                            assignees = new java.util.ArrayList<>();
                            Object uidObj = doc.get("userId");
                            if (uidObj instanceof java.util.List) {
                                assignees.addAll((java.util.List<String>) uidObj);
                            } else if (uidObj instanceof String) {
                                assignees.add((String) uidObj);
                            }
                        }

                        if ("LEADER".equalsIgnoreCase(role)) {
                            performForceComplete(id, completed, assignees);
                        } else {
                            performMemberUpdate(id, completed, uid, assignees);
                        }
                    });
            }
        });
    }

    private void performForceComplete(String id, boolean completed, java.util.List<String> assignedUserIds) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("completed", completed);
        updates.put("completedAt", completed ? System.currentTimeMillis() : 0);
        updates.put("updatedAt", System.currentTimeMillis());
        if (completed) {
            updates.put("isMyPriority", false); // Auto-hide from priorities when done
            updates.put("completedUserIds", assignedUserIds != null ? assignedUserIds : new java.util.ArrayList<>());
        } else {
            updates.put("completedUserIds", new java.util.ArrayList<>());
        }
        tasks.document(id).update(updates);
    }

    private void handlePersonalTaskUpdate(String id, boolean completed, String uid) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("completed", completed);
        updates.put("completedAt", completed ? System.currentTimeMillis() : 0);
        updates.put("updatedAt", System.currentTimeMillis());
        if (completed) {
            updates.put("isMyPriority", false); // Auto-hide from priorities when done
            updates.put("completedUserIds", com.google.firebase.firestore.FieldValue.arrayUnion(uid));
        } else {
            updates.put("completedUserIds", com.google.firebase.firestore.FieldValue.arrayRemove(uid));
        }
        tasks.document(id).update(updates);
    }

    private void performMemberUpdate(String id, boolean completed, String uid, java.util.List<String> assignedUserIds) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("updatedAt", System.currentTimeMillis());
        if (completed) {
            updates.put("completedUserIds", com.google.firebase.firestore.FieldValue.arrayUnion(uid));
        } else {
            updates.put("completedUserIds", com.google.firebase.firestore.FieldValue.arrayRemove(uid));
        }

        tasks.document(id).update(updates).addOnSuccessListener(v -> {
            if (assignedUserIds != null && !assignedUserIds.isEmpty()) {
                checkAllDone(id, assignedUserIds);
            }
        });
    }
    private void checkAllDone(String taskId, java.util.List<String> assignees) {
        tasks.document(taskId).get().addOnSuccessListener(doc -> {
            java.util.List<String> done = new java.util.ArrayList<>();
            Object doneObj = doc.get("completedUserIds");
            if (doneObj instanceof java.util.List) {
                done.addAll((java.util.List<String>) doneObj);
            }
            
            if (!done.isEmpty() && done.containsAll(assignees)) {
                tasks.document(taskId).update("completed", true, "completedAt", System.currentTimeMillis(), "updatedAt", System.currentTimeMillis());
            } else {
                tasks.document(taskId).update("completed", false, "completedAt", 0, "updatedAt", System.currentTimeMillis());
            }
        });
    }

    public void updatePriorityStatus(String id, boolean isPriority) {
        tasks.document(id).update("isMyPriority", isPriority);
    }

    public void updateRemindedStatus(String id, boolean reminded) {
        tasks.document(id).update("reminded", reminded);
    }

    public ListenerRegistration getTasksForSections(long dayStart, EventListener<QuerySnapshot> listener) {
        return queryTasksForSections(dayStart).addSnapshotListener(listener);
    }


    @NonNull
    public Query queryEarliestOverdueTask(long nowMillis) {
        return tasks
                .whereArrayContains("userId", getCurrentUserId())
                .whereLessThan("endAt", nowMillis)
                .limit(50);
    }

    public void cleanupOldTasks() {
        long oneMonthAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000);
        tasks.whereArrayContains("userId", getCurrentUserId())
                .whereEqualTo("completed", true)
                .whereLessThan("completedAt", oneMonthAgo)
                .get()
                .addOnSuccessListener(snap -> {
                    for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                        doc.getReference().delete();
                    }
                });
    }

    public ListenerRegistration getCounts(EventListener<Map<String, Integer>> listener) {
        return tasks.whereArrayContains("userId", getCurrentUserId())
                .addSnapshotListener((snap, err) -> {
                    if (err != null || snap == null) return;
                    long now = System.currentTimeMillis();
                    long start = startOfDayMillis(now);
                    long end = start + 24 * 60 * 60 * 1000L;
                    
                    int today = 0, overdue = 0, upcoming = 0, priorities = 0, reminders = 0, doneToday = 0;
                    String uid = getCurrentUserId();
                    for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                        long sAt = doc.getLong("startAt") != null ? doc.getLong("startAt") : 0;
                        long eAt = doc.getLong("endAt") != null ? doc.getLong("endAt") : 0;
                        Boolean globalCompleted = doc.getBoolean("completed");
                        boolean isGlobalDone = globalCompleted != null && globalCompleted;
                        
                        java.util.List<String> doneUsers = (java.util.List<String>) doc.get("completedUserIds");
                        boolean individualDone = doneUsers != null && doneUsers.contains(uid);
                        boolean effectivelyDone = isGlobalDone || individualDone;

                        boolean isPri = doc.getBoolean("isMyPriority") != null && (boolean) doc.get("isMyPriority");
                        long rBefore = doc.getLong("reminderBeforeMillis") != null ? doc.getLong("reminderBeforeMillis") : 0;
                        long cAt = doc.getLong("createdAt") != null ? doc.getLong("createdAt") : 0;
                        long compAt = doc.getLong("completedAt") != null ? doc.getLong("completedAt") : 0;

                        if (!effectivelyDone) {
                            // Task is ACTIVE for this user
                            boolean isOverdue = eAt < now;
                            boolean isActiveToday = sAt < end && eAt >= start;
                            
                            if (isOverdue) {
                                overdue++;
                                today++;
                            } else if (isActiveToday) {
                                today++;
                            }
                            
                            if (sAt >= end) upcoming++;
                            if (isPri) priorities++;
                            if (rBefore > 0) reminders++;
                        } else {
                            // Task is DONE for this user
                            // Use completedAt OR now as a fallback if needed for "DoneToday"
                            if (compAt >= start && compAt < end) {
                                doneToday++;
                            } else if (compAt == 0 && effectivelyDone) {
                                // If it was just completed individually but doesn't have a global compAt yet
                                doneToday++; 
                            }
                        }
                    }
                    Map<String, Integer> counts = new HashMap<>();
                    counts.put("Today", today);
                    counts.put("Overdue", overdue);
                    counts.put("Upcoming", upcoming);
                    counts.put("My Priorities", priorities);
                    counts.put("Reminders", reminders);
                    counts.put("DoneToday", doneToday);
                    listener.onEvent(counts, null);
                });
    }

    private long startOfDayMillis(long millis) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public void getProjectStats(String projectId, EventListener<Map<String, Object>> listener) {
        tasks.whereEqualTo("projectId", projectId).addSnapshotListener((snap, err) -> {
            if (err != null || snap == null) return;
            
            Map<String, Integer> assignedMap = new HashMap<>();
            Map<String, Integer> completedMap = new HashMap<>();
            int totalTasks = snap.size();
            int completedTasks = 0;

            for (DocumentSnapshot doc : snap.getDocuments()) {
                java.util.List<String> assignees = new java.util.ArrayList<>();
                Object uidObj = doc.get("userId");
                if (uidObj instanceof java.util.List) {
                    assignees.addAll((java.util.List<String>) uidObj);
                } else if (uidObj instanceof String) {
                    assignees.add((String) uidObj);
                }

                java.util.List<String> done = new java.util.ArrayList<>();
                Object doneObj = doc.get("completedUserIds");
                if (doneObj instanceof java.util.List) {
                    done.addAll((java.util.List<String>) doneObj);
                }

                Boolean isGlobalDone = doc.getBoolean("completed");
                if (isGlobalDone != null && isGlobalDone) completedTasks++;

                if (assignees != null) {
                    for (String uid : assignees) {
                        assignedMap.put(uid, assignedMap.getOrDefault(uid, 0) + 1);
                        if (done != null && done.contains(uid)) {
                            completedMap.put(uid, completedMap.getOrDefault(uid, 0) + 1);
                        }
                    }
                }
            }

            Map<String, Object> result = new HashMap<>();
            result.put("assignedCount", assignedMap);
            result.put("completedCount", completedMap);
            result.put("totalTasks", totalTasks);
            result.put("completedTasks", completedTasks);
            listener.onEvent(result, null);
        });
    }

    private String getCurrentUserId() {
        return FirebaseAuth.getInstance().getUid();
    }

    private static Map<String, Object> toMap(@NonNull TaskItem item) {
        Map<String, Object> m = new HashMap<>();
        m.put("userId", item.userId);
        m.put("title", item.title);
        m.put("description", item.description);
        m.put("startAt", item.startAt);
        m.put("endAt", item.endAt);
        m.put("priority", item.priority != null ? item.priority.name() : Priority.MEDIUM.name());
        m.put("createdAt", item.createdAt);
        m.put("updatedAt", item.updatedAt);
        m.put("completed", item.completed);
        m.put("completedUserIds", item.completedUserIds != null ? item.completedUserIds : new java.util.ArrayList<>());
        m.put("isMyPriority", item.isMyPriority);
        m.put("reminderBeforeMillis", item.reminderBeforeMillis);
        m.put("reminded", item.reminded);
        m.put("completedAt", item.completedAt);
        m.put("googleEventId", item.googleEventId);
        m.put("projectId", item.projectId);
        m.put("creatorId", item.creatorId);
        return m;
    }

    public com.google.android.gms.tasks.Task<com.google.firebase.firestore.DocumentReference> addNotification(Notification n) {
        if (n.timestamp == 0) n.timestamp = System.currentTimeMillis();
        return db.collection("notifications").add(n);
    }

    public com.google.firebase.firestore.Query queryNotifications(String uid) {
        return db.collection("notifications")
                .whereEqualTo("toUid", uid)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING);
    }

    public void markNotificationAsRead(String id) {
        db.collection("notifications").document(id).update("isRead", true);
    }

    public com.google.android.gms.tasks.Task<Void> updateUserProfile(String uid, java.util.Map<String, Object> updates) {
        updates.put("updatedAt", System.currentTimeMillis());
        return db.collection("users").document(uid).update(updates);
    }

    public com.google.android.gms.tasks.Task<com.google.firebase.firestore.DocumentSnapshot> getUser(String uid) {
        return db.collection("users").document(uid).get();
    }
}

