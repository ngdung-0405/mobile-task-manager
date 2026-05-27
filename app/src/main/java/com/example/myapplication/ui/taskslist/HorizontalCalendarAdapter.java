package com.example.myapplication.ui.taskslist;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;

import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HorizontalCalendarAdapter extends RecyclerView.Adapter<HorizontalCalendarAdapter.ViewHolder> {
    private final List<Date> dates;
    private final OnDateSelectedListener listener;
    private Date selectedDate;

    public interface OnDateSelectedListener {
        void onDateSelected(Date date);
    }

    public HorizontalCalendarAdapter(List<Date> dates, OnDateSelectedListener listener) {
        this.dates = dates;
        this.listener = listener;
        
        Calendar today = Calendar.getInstance();
        this.selectedDate = today.getTime();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_day, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Date date = dates.get(position);
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);

        String dayName = new java.text.SimpleDateFormat("EEE", java.util.Locale.ENGLISH).format(date).substring(0, 1);
        holder.tvDayName.setText(dayName);
        holder.tvDayNumber.setText(String.valueOf(cal.get(Calendar.DAY_OF_MONTH)));

        boolean isSelected = false;
        if (selectedDate != null) {
            Calendar selCal = Calendar.getInstance();
            selCal.setTime(selectedDate);
            isSelected = isSameDay(cal, selCal);
        }
        holder.itemView.setSelected(isSelected);

        if (isSelected) {
            holder.tvDayName.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.white, null));
            holder.tvDayNumber.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.white, null));
        } else {
            holder.tvDayName.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_secondary, null));
            holder.tvDayNumber.setTextColor(holder.itemView.getContext().getResources().getColor(R.color.text_primary, null));
        }

        holder.itemView.setOnClickListener(v -> {
            selectedDate = date;
            listener.onDateSelected(date);
            notifyDataSetChanged();
        });
    }

    @Override
    public int getItemCount() {
        return dates.size();
    }

    public void setSelectedDate(Date date) {
        this.selectedDate = date;
        notifyDataSetChanged();
    }

    private boolean isSameDay(Calendar c1, Calendar c2) {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
               c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDayName, tvDayNumber;
        ViewHolder(View itemView) {
            super(itemView);
            tvDayName = itemView.findViewById(R.id.tv_day_name);
            tvDayNumber = itemView.findViewById(R.id.tv_day_number);
        }
    }
}
