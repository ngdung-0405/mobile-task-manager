package com.example.myapplication.ui.mytasks;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;

import java.util.List;

public class MyTasksCardsAdapter extends RecyclerView.Adapter<MyTasksCardsAdapter.VH> {
    private final List<MyTasksCard> items;
    private final @NonNull OnCardClick onCardClick;

    public interface OnCardClick {
        void onClick(MyTasksCard card);
    }

    public MyTasksCardsAdapter(@NonNull List<MyTasksCard> items, @NonNull OnCardClick onCardClick) {
        this.items = items;
        this.onCardClick = onCardClick;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_my_tasks_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        MyTasksCard item = items.get(position);
        
        if ("Today".equals(item.title)) {
            holder.title.setText(R.string.tasks_today);
        } else if ("Overdue".equals(item.title)) {
            holder.title.setText(R.string.tasks_overdue);
        } else if ("Upcoming".equals(item.title)) {
            holder.title.setText(R.string.tasks_next);
        } else if ("My Priorities".equals(item.title)) {
            holder.title.setText(R.string.my_priorities);
        } else if ("Reminders".equals(item.title)) {
            holder.title.setText(R.string.task_reminders);
        } else if ("AI Planner".equals(item.title)) {
            holder.title.setText(R.string.ai_planner);
        } else {
            holder.title.setText(item.title);
        }
        
        holder.count.setText(item.count);
        holder.icon.setImageResource(item.iconRes);
        holder.icon.setImageTintList(android.content.res.ColorStateList.valueOf(item.color));
        
        // Pastel touch: soft tinted icon background
        int alphaColor = androidx.core.graphics.ColorUtils.setAlphaComponent(item.color, 40);
        holder.iconContainer.setBackgroundTintList(android.content.res.ColorStateList.valueOf(alphaColor));
        
        if (holder.itemView instanceof com.google.android.material.card.MaterialCardView) {
            ((com.google.android.material.card.MaterialCardView) holder.itemView).setStrokeWidth(0); 
        }
        
        holder.itemView.setOnClickListener(v -> onCardClick.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView count;
        final ImageView icon;
        final View iconContainer;

        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.card_title);
            count = itemView.findViewById(R.id.card_count);
            icon = itemView.findViewById(R.id.card_icon);
            iconContainer = itemView.findViewById(R.id.icon_container);
        }
    }
}

