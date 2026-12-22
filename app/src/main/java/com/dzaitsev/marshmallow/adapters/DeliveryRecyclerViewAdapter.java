package com.dzaitsev.marshmallow.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.dto.Delivery;
import com.dzaitsev.marshmallow.dto.DeliveryStatus;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.dto.User;
import com.dzaitsev.marshmallow.utils.ScreenStyle;

import java.time.format.DateTimeFormatter;
import java.util.Optional;

public class DeliveryRecyclerViewAdapter extends AbstractRecyclerViewAdapter<Delivery, DeliveryRecyclerViewAdapter.RecycleViewHolder> {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMMM", new java.util.Locale("ru"));
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    public static class RecycleViewHolder extends AbstractRecyclerViewHolder<Delivery> {
        private final TextView reference;
        private final TextView hours;
        private final TextView status;
        private final TextView progress;
        private final TextView executor;

        public RecycleViewHolder(@NonNull View view) {
            super(view);
            reference = view.findViewById(R.id.deliveryItemId);
            hours = view.findViewById(R.id.deliveryHours);
            status = view.findViewById(R.id.deliveryStatus);
            progress = view.findViewById(R.id.ordersCountText);
            executor = view.findViewById(R.id.txtExecutor);
        }

        @Override
        public void bind(Delivery item) {
            super.bind(item);
            var context = getView().getContext();
            String date = Optional.ofNullable(item.getDeliveryDate()).map(DATE_FORMAT::format).orElse("");
            reference.setText(context.getString(R.string.list_reference, item.getId(), date));
            String start = Optional.ofNullable(item.getStart()).map(TIME_FORMAT::format).orElse("");
            String end = Optional.ofNullable(item.getEnd()).map(TIME_FORMAT::format).orElse("");
            hours.setText(start + "–" + end);
            int delivered = (int) item.getOrders().stream().filter(order -> order.getOrderStatus() == OrderStatus.SHIPPED).count();
            progress.setText(context.getString(R.string.delivery_progress, delivered, item.getOrders().size()));
            executor.setText(Optional.ofNullable(item.getExecutor()).map(User::getFullName)
                    .orElseGet(() -> context.getString(R.string.executor_unassigned)));
            DeliveryStatus value = Optional.ofNullable(item.getDeliveryStatus()).orElse(DeliveryStatus.NEW);
            status.setText(value.getText());
            switch (value) {
                case DONE -> ScreenStyle.badge(status, R.color.done_bg, R.color.green);
                case IN_PROGRESS -> ScreenStyle.badge(status, R.color.marsh_amber_container, R.color.marsh_amber);
                default -> ScreenStyle.badge(status, R.color.marsh_container, R.color.marsh_accent);
            }
        }
    }

    @NonNull
    @Override
    public RecycleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RecycleViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.delivery_list_item, parent, false));
    }
}
