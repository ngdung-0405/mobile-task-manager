package com.example.myapplication.ui.projects;

import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.example.myapplication.R;
import com.example.myapplication.data.Project;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.firestore.FirebaseFirestore;

public class ProjectDetailsActivity extends AppCompatActivity {

    private String projectId;
    private Project project;
    
    private TextView tvTitle;
    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private ProjectPagerAdapter pagerAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_project_details);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        projectId = getIntent().getStringExtra("PROJECT_ID");
        if (projectId == null) {
            finish();
            return;
        }

        tvTitle = findViewById(R.id.title);
        tabLayout = findViewById(R.id.tab_layout);
        viewPager = findViewById(R.id.view_pager);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        pagerAdapter = new ProjectPagerAdapter(this, projectId);
        viewPager.setAdapter(pagerAdapter);

        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            switch (position) {
                case 0: tab.setText(R.string.tab_board); break;
                case 1: tab.setText(R.string.tab_stats); break;
                case 2: tab.setText(R.string.tab_members); break;
                case 3: tab.setText(R.string.tab_docs); break;
            }
        }).attach();

        loadProjectDetails();
    }

    private void loadProjectDetails() {
        FirebaseFirestore.getInstance().collection("projects").document(projectId)
            .get()
            .addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    project = doc.toObject(Project.class);
                    if (project != null) {
                        project.id = doc.getId();
                        tvTitle.setText(project.name);
                        // Update pager with project name for invitations
                        pagerAdapter.setProjectName(project.name);
                    }
                }
            });
    }

    private static class ProjectPagerAdapter extends FragmentStateAdapter {
        private final String projectId;
        private String projectName = "";

        public ProjectPagerAdapter(@NonNull FragmentActivity fragmentActivity, String projectId) {
            super(fragmentActivity);
            this.projectId = projectId;
        }

        public void setProjectName(String name) {
            this.projectName = name;
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            switch (position) {
                case 0: return ProjectBoardFragment.newInstance(projectId);
                case 1: return ProjectStatisticsFragment.newInstance(projectId);
                case 2: return ProjectMembersFragment.newInstance(projectId, projectName);
                default: return ProjectDocumentsFragment.newInstance(projectId);
            }
        }

        @Override
        public int getItemCount() {
            return 4;
        }
    }
}
