package com.example.myapplication.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import com.bumptech.glide.Glide;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.TaskEditorActivity;
import com.example.myapplication.data.TaskItem;
import com.example.myapplication.data.TasksRepository;
import com.example.myapplication.ui.auth.RegisterActivity;
import com.example.myapplication.ui.taskslist.CommentsBottomSheet;
import com.example.myapplication.ui.taskslist.TaskRow;
import com.example.myapplication.ui.taskslist.TasksAdapter;
import com.prolificinteractive.materialcalendarview.CalendarDay;
import com.prolificinteractive.materialcalendarview.MaterialCalendarView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;
import com.example.myapplication.ui.projects.ProjectDialogHelper;
import com.example.myapplication.ui.home.WorkspaceBottomSheet;

public class HomeFragment extends Fragment implements EditProfileBottomSheet.ProfileUpdateListener,
        TasksAdapter.OnTaskClick, TasksAdapter.OnTaskStatusChange, TasksAdapter.OnCommentClick {

    private TextView tvWelcome;
    private MaterialCalendarView calendarView;
    private TasksRepository repository;
    private ProgressBar progressBar;
    
    private EditText etSearch;
    private RecyclerView rvSearchResults;
    private View layoutHomeContent;
    private TasksAdapter searchAdapter;
    private List<TaskItem> allTasks = new ArrayList<>();

    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_home, container, false);

        repository = new TasksRepository();
        progressBar = root.findViewById(R.id.progress_home);
        tvWelcome = root.findViewById(R.id.tv_welcome_title);
        calendarView = root.findViewById(R.id.calendar_home);
        
        etSearch = root.findViewById(R.id.et_home_search);
        rvSearchResults = root.findViewById(R.id.rv_home_search_results);
        layoutHomeContent = root.findViewById(R.id.layout_home_content);

        setupSearchUI();
        initHeader(root);
        loadHeatmap();

        TextView tvDate = root.findViewById(R.id.tv_current_date);
        if (tvDate != null) {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("EEEE, dd 'tháng' M", new java.util.Locale("vi", "VN"));
            String currentDate = sdf.format(new java.util.Date());
            if (currentDate.length() > 0) {
                currentDate = currentDate.substring(0, 1).toUpperCase() + currentDate.substring(1);
            }
            tvDate.setText(currentDate);
        }

        calendarView.setOnDateChangedListener((widget, day, selected) -> {
            if (selected) {
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.set(day.getYear(), day.getMonth() - 1, day.getDay(), 0, 0, 0);
                cal.set(java.util.Calendar.MILLISECOND, 0);
                
                long millis = cal.getTimeInMillis();
                Intent intent = com.example.myapplication.ui.taskslist.TasksListActivity.newIntentWithDate(
                        requireContext(), 
                        com.example.myapplication.ui.taskslist.TasksListMode.TODAY, 
                        millis
                );
                startActivity(intent);
            }
        });

        // Setup Quick Action Buttons
        root.findViewById(R.id.btn_quick_add_task).setOnClickListener(v -> {
            startActivity(TaskEditorActivity.newIntentCreate(requireContext()));
        });

        root.findViewById(R.id.btn_quick_new_project).setOnClickListener(v -> {
            ProjectDialogHelper.showCreateProjectDialog(requireContext(), repository, null);
        });

        root.findViewById(R.id.btn_quick_analytics).setOnClickListener(v -> {
            NavController navController = Navigation.findNavController(root);
            NavOptions navOptions = new NavOptions.Builder()
                    .setPopUpTo(R.id.nav_home, false)
                    .setLaunchSingleTop(true)
                    .build();
            navController.navigate(R.id.nav_stats, null, navOptions);
        });

        root.findViewById(R.id.btn_quick_team).setOnClickListener(v -> {
            NavController navController = Navigation.findNavController(root);
            NavOptions navOptions = new NavOptions.Builder()
                    .setPopUpTo(R.id.nav_home, false)
                    .setLaunchSingleTop(true)
                    .build();
            navController.navigate(R.id.nav_projects, null, navOptions);
        });

        return root;
    }

    private void setupSearchUI() {
        rvSearchResults.setLayoutManager(new LinearLayoutManager(getContext()));
        searchAdapter = new TasksAdapter(this, this, this);
        rvSearchResults.setAdapter(searchAdapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().trim();
                if (query.isEmpty()) {
                    layoutHomeContent.setVisibility(View.VISIBLE);
                    rvSearchResults.setVisibility(View.GONE);
                } else {
                    layoutHomeContent.setVisibility(View.GONE);
                    rvSearchResults.setVisibility(View.VISIBLE);
                    performSearch(query);
                }
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void performSearch(String query) {
        List<TaskRow> results = new ArrayList<>();
        String lowerQuery = query.toLowerCase();
        for (TaskItem item : allTasks) {
            if (item.title != null && item.title.toLowerCase().contains(lowerQuery)) {
                results.add(new TaskRow(item.id, item));
            }
        }
        searchAdapter.setSections(new ArrayList<>(), results, new ArrayList<>(), new ArrayList<>());
    }

    private void loadHeatmap() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        
        repository.queryTasksUntil(Long.MAX_VALUE).addSnapshotListener((snapshot, e) -> {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            if (e != null || snapshot == null) return;

            allTasks = snapshot.toObjects(TaskItem.class);
            Map<CalendarDay, Integer> dayCounts = new HashMap<>();

            for (TaskItem item : allTasks) {
                if (item.startAt > 0) {
                    CalendarDay day = timestampToDay(item.startAt);
                    dayCounts.put(day, dayCounts.getOrDefault(day, 0) + 1);
                }
            }

            updateCalendarDecorators(dayCounts);
            
            // If currently searching, refresh results
            String currentQuery = etSearch.getText().toString();
            if (!currentQuery.isEmpty()) {
                performSearch(currentQuery);
            }
        });
    }

    private CalendarDay timestampToDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        return CalendarDay.from(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
    }

    private void updateCalendarDecorators(Map<CalendarDay, Integer> dayCounts) {
        if (!isAdded()) return;

        calendarView.removeDecorators();

        Set<CalendarDay> level1 = new HashSet<>();
        Set<CalendarDay> level2 = new HashSet<>();
        Set<CalendarDay> level3 = new HashSet<>();

        for (Map.Entry<CalendarDay, Integer> entry : dayCounts.entrySet()) {
            int count = entry.getValue();
            if (count == 1) {
                level1.add(entry.getKey());
            } else if (count == 2) {
                level2.add(entry.getKey());
            } else if (count >= 3) {
                level3.add(entry.getKey());
            }
        }

        calendarView.addDecorators(
                new HeatmapDecorator(getContext(), level1, 1),
                new HeatmapDecorator(getContext(), level2, 2),
                new HeatmapDecorator(getContext(), level3, 3)
        );
    }

    @Override
    public void onProfileUpdated() {
        if (getView() != null) initHeader(getView());
    }

    private void initHeader(View root) {
        View cardProfile = root.findViewById(R.id.card_profile);
        TextView profileAvatarText = root.findViewById(R.id.profile_avatar_text);
        ImageView profileAvatarImg = root.findViewById(R.id.profile_avatar_img);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String name = user.getDisplayName();
            if (name != null && !name.isEmpty()) {
                String initials = RegisterActivity.getInitials(name);
                if (profileAvatarText != null) profileAvatarText.setText(initials);
                tvWelcome.setText("Chào " + name + "!");
            }

            repository.getUser(user.getUid()).addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    String photoUrl = doc.getString("photoUrl");
                    if (photoUrl != null && profileAvatarImg != null) {
                        profileAvatarImg.setVisibility(View.VISIBLE);
                        if (profileAvatarText != null) profileAvatarText.setVisibility(View.GONE);
                        loadAvatar(profileAvatarImg, photoUrl);
                    } else if (profileAvatarImg != null) {
                        profileAvatarImg.setVisibility(View.GONE);
                        if (profileAvatarText != null) profileAvatarText.setVisibility(View.VISIBLE);
                    }
                }
            });
        }

        if (cardProfile != null) {
            cardProfile.setOnClickListener(v -> {
                ProfileBottomSheet bottomSheet = new ProfileBottomSheet();
                bottomSheet.show(getChildFragmentManager(), "ProfileBottomSheet");
            });
        }
    }

    private void loadAvatar(ImageView imageView, String urlOrBase64) {
        if (urlOrBase64.startsWith("data:image/")) {
            try {
                String base64Data = urlOrBase64.substring(urlOrBase64.indexOf(",") + 1);
                byte[] decodedString = Base64.decode(base64Data, Base64.DEFAULT);
                Glide.with(this).asBitmap().load(decodedString).circleCrop().into(imageView);
            } catch (Exception e) {
                imageView.setVisibility(View.GONE);
            }
        } else {
            Glide.with(this).load(urlOrBase64).circleCrop().into(imageView);
        }
    }

    // Search Results Listeners
    @Override
    public void onClick(String taskId) {
        Intent intent = new Intent(getActivity(), TaskEditorActivity.class);
        intent.putExtra("TASK_ID", taskId);
        startActivity(intent);
    }

    @Override
    public void onStatusChanged(String taskId, boolean isCompleted, boolean isLeader, List<String> assignedUserIds) {
        repository.updateTaskStatus(taskId, isCompleted, isLeader, assignedUserIds);
    }

    @Override
    public void onCommentClick(String taskId, String projectId) {
        CommentsBottomSheet.newInstance(taskId, projectId).show(getChildFragmentManager(), "CommentsBottomSheet");
    }
}
