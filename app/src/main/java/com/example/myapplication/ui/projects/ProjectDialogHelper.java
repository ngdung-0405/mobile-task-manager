package com.example.myapplication.ui.projects;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import com.example.myapplication.R;
import com.example.myapplication.data.Project;
import com.example.myapplication.data.TasksRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class ProjectDialogHelper {

    public interface OnProjectCreatedListener {
        void onProjectCreated(String projectId);
    }

    public static void showCreateProjectDialog(Context context, TasksRepository repo, OnProjectCreatedListener listener) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_create_project, null);
        EditText etName = view.findViewById(R.id.et_project_name);
        EditText etDesc = view.findViewById(R.id.et_project_desc);

        new MaterialAlertDialogBuilder(context)
                .setTitle(context.getString(R.string.projects_title))
                .setView(view)
                .setPositiveButton(context.getString(R.string.project_create_btn), (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    String desc = etDesc.getText().toString().trim();
                    
                    if (name.isEmpty()) {
                        Toast.makeText(context, R.string.msg_project_name_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    
                    Project p = new Project();
                    p.name = name;
                    p.description = desc;
                    
                    repo.createProject(p)
                            .addOnSuccessListener(doc -> {
                                Toast.makeText(context, R.string.msg_project_created, Toast.LENGTH_SHORT).show();
                                if (listener != null) {
                                    listener.onProjectCreated(doc.getId());
                                }
                            })
                            .addOnFailureListener(e -> Toast.makeText(context, "Lỗi: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
