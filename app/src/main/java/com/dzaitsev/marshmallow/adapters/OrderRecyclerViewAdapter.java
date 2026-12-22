package com.dzaitsev.marshmallow.adapters;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderLine;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.utils.MoneyUtils;
import com.dzaitsev.marshmallow.utils.ScreenStyle;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public class OrderRecyclerViewAdapter extends AbstractRecyclerViewAdapter<Order, OrderRecyclerViewAdapter.RecycleViewHolder> {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMMM", new java.util.Locale("ru"));

    @Override
    public void onBindViewHolder(@NonNull RecycleViewHolder holder, int position) {
        super.onBindViewHolder(holder, position);
        holder.getView().setBackgroundColor(Color.TRANSPARENT);
        LocalDate deadline = getShowItems().get(position).getDeadline();
        boolean showDate = position == 0 || !Objects.equals(deadline, getShowItems().get(position - 1).getDeadline());
        holder.showDate(deadline, showDate);
    }

    public static class RecycleViewHolder extends AbstractRecyclerViewHolder<Order> {
        private final TextView date;
        private final TextView reference;
        private final TextView client;
        private final TextView total;
        private final TextView contents;
        private final TextView status;

        public RecycleViewHolder(@NonNull View view) {
            super(view);
            date = view.findViewById(R.id.orderDateGroup);
            reference = view.findViewById(R.id.orderItemId);
            client = view.findViewById(R.id.orderItemClientName);
            total = view.findViewById(R.id.orderTotal);
            contents = view.findViewById(R.id.orderContents);
            status = view.findViewById(R.id.ordertemStatus);
        }

        void showDate(LocalDate deadline, boolean visible) {
            date.setVisibility(visible ? View.VISIBLE : View.GONE);
            if (!visible) return;
            if (deadline == null) {
                date.setText(R.string.order_no_date);
            } else if (deadline.equals(LocalDate.now())) {
                date.setText(date.getContext().getString(R.string.date_today, DATE_FORMAT.format(deadline)));
            } else {
                date.setText(DATE_FORMAT.format(deadline));
            }
        }

        @Override
        public void bind(Order item) {
            super.bind(item);
            var context = getView().getContext();
            reference.setText(context.getString(R.string.list_reference, item.getId(),
                    context.getString(item.isNeedDelivery() ? R.string.order_delivery : R.string.order_pickup)));
            client.setText(Optional.ofNullable(item.getClient()).map(Client::getName)
                    .orElseGet(() -> context.getString(R.string.unknown_client)));
            double amount = item.getOrderLines().stream()
                    .mapToDouble(line -> Optional.ofNullable(line.getPrice()).orElse(0d)
                            * Optional.ofNullable(line.getCount()).orElse(0)).sum();
            total.setText(MoneyUtils.moneyWithCurrencyToString(amount));
            String lines = item.getOrderLines().stream()
                    .filter(line -> line.getGood() != null)
                    .map(line -> context.getString(R.string.order_contents_client, line.getGood().getName(), line.getCount()))
                    .collect(Collectors.joining(" · "));
            contents.setText(lines);
            contents.setVisibility(lines.isEmpty() ? View.GONE : View.VISIBLE);
            OrderStatus value = Optional.ofNullable(item.getOrderStatus()).orElse(OrderStatus.IN_LINE);
            status.setText(value.getText());
            switch (value) {
                case DONE, SHIPPED, ISSUED -> ScreenStyle.badge(status, R.color.done_bg, R.color.green);
                case IN_PROGRESS -> ScreenStyle.badge(status, R.color.marsh_amber_container, R.color.marsh_amber);
                case IN_DELIVERY -> ScreenStyle.badge(status, R.color.marsh_blue_container, R.color.marsh_blue);
                default -> ScreenStyle.badge(status, R.color.marsh_container, R.color.marsh_accent);
            }
        }
    }

    @NonNull
    @Override
    public RecycleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new RecycleViewHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.order_list_item, parent, false));
    }
}
