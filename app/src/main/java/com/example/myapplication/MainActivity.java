package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.annotation.NonNull;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            String notificationPermission = android.Manifest.permission.POST_NOTIFICATIONS;
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, notificationPermission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{notificationPermission}, 1001);
            }
        }
        super.onCreate(savedInstanceState);

        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new android.content.Intent(this, com.example.myapplication.ui.auth.LoginActivity.class));
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // Cleanup old completed tasks (30+ days)
        new com.example.myapplication.data.TasksRepository().cleanupOldTasks();

        View root = findViewById(R.id.root);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                androidx.core.graphics.Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        NavHostFragment navHostFragment =
                (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();
            BottomNavigationView bottomNav = findViewById(R.id.bottom_nav);
            NavigationUI.setupWithNavController(bottomNav, navController);

            // Force manual handling for stubborn navigation issues if needed
            bottomNav.setOnItemSelectedListener(item -> {
                if (item.getItemId() == R.id.nav_home) {
                    navController.popBackStack(R.id.nav_home, false);
                    return true;
                }
                return NavigationUI.onNavDestinationSelected(item, navController);
            });
        }

        FloatingActionButton fab = findViewById(R.id.fab_add_task);
        if (navHostFragment != null && navHostFragment.getNavController() != null) {
            NavController navController = navHostFragment.getNavController();
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                if (destination.getId() == R.id.nav_projects || destination.getId() == R.id.nav_inbox) {
                    fab.hide();
                } else {
                    fab.show();
                    if (destination.getId() == R.id.nav_home) {
                        fab.setImageResource(R.drawable.ic_sparkles);
                        fab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                                android.graphics.Color.parseColor("#8A2BE2"))); // Purple
                    } else {
                        fab.setImageResource(R.drawable.ic_add);
                        fab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                                androidx.core.content.ContextCompat.getColor(this, R.color.brand_primary)));
                    }
                }
            });

            fab.setOnClickListener(v -> {
                if (navController.getCurrentDestination() != null && 
                    navController.getCurrentDestination().getId() == R.id.nav_home) {
                    new com.example.myapplication.ui.home.QuickAISheet().show(getSupportFragmentManager(), "QUICK_AI");
                } else {
                    startActivity(TaskEditorActivity.newIntentCreate(this));
                }
            });
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            logout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void logout() {
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut();
        Intent intent = new Intent(this, com.example.myapplication.ui.auth.LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}