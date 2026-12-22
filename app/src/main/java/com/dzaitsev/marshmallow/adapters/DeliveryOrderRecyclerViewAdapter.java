package com.dzaitsev.marshmallow.adapters;

import android.annotation.SuppressLint;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.components.AlertDialogComponent;
import com.dzaitsev.marshmallow.components.LinkChannelPicker;
import com.dzaitsev.marshmallow.components.MoneyPicker;
import com.dzaitsev.marshmallow.components.OrderSimpleDialog;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.service.CallPhoneService;
import com.dzaitsev.marshmallow.service.SendSmsService;
import com.dzaitsev.marshmallow.service.SendWhatsappService;
import com.dzaitsev.marshmallow.utils.MoneyUtils;
import com.google.android.material.button.MaterialButton;

import java.util.Objects;
import java.util.Optional;

import lombok.Setter;

@Setter
public class DeliveryOrderRecyclerViewAdapter extends AbstractRecyclerViewAdapter<Order, DeliveryOrderRecyclerViewAdapter.RecycleViewHolder> {
    private DeleteItemListener deleteItemListener;
    private SaveOrderListener saveOrderListener;

    public interface DeleteItemListener {
        void deleteItem(Order item);
    }

    public interface SaveOrderListener {
        void save(Order original, Order updated);
    }

    public class RecycleViewHolder extends AbstractRecyclerViewHolder<Order> {
        private final TextView deliveryOrderId;
        private final TextView deliveryOrderClientName;
        private final TextView deliveryOrderAddress;
        private final TextView deliveryOrderPhone;
        private final TextView deliveryOrderSum;
        private final TextView deliveryOrderToPay;
        private final ImageButton deliveryOrderItemDelete;
        private final MaterialButton deliveryOrderShipped;
        private final MaterialButton deliveryOrderConnect;


        @SuppressLint("ResourceAsColor")
        public RecycleViewHolder(@NonNull View itemView) {
            super(itemView);
            deliveryOrderId = itemView.findViewById(R.id.deliveryOrderId);
            deliveryOrderClientName = itemView.findViewById(R.id.deliveryOrderClientName);
            deliveryOrderAddress = itemView.findViewById(R.id.deliveryOrderAddress);
            deliveryOrderPhone = itemView.findViewById(R.id.deliveryOrderPhone);
            deliveryOrderSum = itemView.findViewById(R.id.deliveryOrderSum);
            deliveryOrderToPay = itemView.findViewById(R.id.deliveryOrderToPay);
            deliveryOrderItemDelete = itemView.findViewById(R.id.deliveryOrderItemDelete);
            MaterialButton deliveryOrderListGoods = itemView.findViewById(R.id.deliveryOrderListGoods);
            deliveryOrderConnect = itemView.findViewById(R.id.deliveryOrderConnect);
            deliveryOrderShipped = itemView.findViewById(R.id.deliveryOrderShipped);
            deliveryOrderListGoods.setOnClickListener(v -> OrderSimpleDialog.builder(getView().getContext())
                    .setTitle("Содержимое заказа")
                    .setItems(getItem().getOrderLines())
                    .build()
                    .show());
            deliveryOrderConnect.setOnClickListener(v -> LinkChannelPicker.builder(v.getContext())
                    .setTitle("Выберите канал связи")
                    .setAction((alertDialog, linkChannel) -> {
                        String phone = String.format("+7%s", getItem().getPhone());
                        switch (linkChannel) {
                            case PHONE ->
                                    CallPhoneService.getInstance().call(getView().getContext(), phone);
                            case WHATSAPP ->
                                    SendWhatsappService.getInstance().send(getView().getContext(), phone, "");
                            case SMS ->
                                    SendSmsService.getInstance().sendSms(getView().getContext(), phone, "");
                        }
                        alertDialog.dismiss();
                    }).build()
                    .show());
            deliveryOrderShipped.setOnClickListener(v -> {
                Order order = getItem();
                if (saveOrderListener != null && order.getOrderStatus() == OrderStatus.IN_DELIVERY) {
                    double remaining = calcToPay(order);
                    if (remaining > 0) {
                        AlertDialogComponent.showDialog(getView().getContext(), "Оплата", "Деньги получены?",
                                new AlertDialogComponent.Action() {
                                    @Override
                                    public void doIn() {
                                        MoneyPicker.builder(getView().getContext())
                                                .setTitle("Укажите сумму")
                                                .setInitialValue(remaining)
                                                .setMinValue(0.01)
                                                .setMaxValue(remaining)
                                                .positiveButton(value -> markDeliveryOrder(order, value))
                                                .build()
                                                .show();
                                    }

                                    @Override
                                    public ActionType getAction() {
                                        return ActionType.POSITIVE;
                                    }
                                }, new AlertDialogComponent.Action() {
                                    @Override
                                    public void doIn() {
                                        markDeliveryOrder(order, 0d);
                                    }

                                    @Override
                                    public ActionType getAction() {
                                        return ActionType.NEGATIVE;
                                    }
                                });
                    } else {
                        markDeliveryOrder(order, 0d);
                    }
                }
            });
        }

        private void markDeliveryOrder(Order order, double payment) {
            Order updated = order.clone();
            updated.setPaySum(Optional.ofNullable(order.getPaySum()).orElse(0d) + payment);
            updated.setOrderStatus(OrderStatus.SHIPPED);
            saveOrderListener.save(order, updated);
        }

        @Override
        public void bind(Order item) {
            super.bind(item);
            deliveryOrderId.setText(String.format("#%s", getItem().getId()));
            deliveryOrderClientName.setText(item.getClient() == null ? "" : item.getClient().getName());
            deliveryOrderAddress.setText(getItem().getDeliveryAddress());
            String phone = Objects.toString(item.getPhone(), "");
            deliveryOrderConnect.setEnabled(!phone.trim().isEmpty());
            deliveryOrderPhone.setText(phone.replaceFirst("(\\d{3})(\\d{3})(\\d{2})(\\d+)", "+7($1)-$2-$3-$4"));
            deliveryOrderSum.setText(MoneyUtils.moneyWithCurrencyToString(calcTotalSum(getItem())));
            deliveryOrderToPay.setText(MoneyUtils.moneyWithCurrencyToString(calcToPay(getItem())));
            deliveryOrderItemDelete.setOnClickListener(v -> {
                if (deleteItemListener != null && getItem().getOrderStatus() != OrderStatus.SHIPPED) {
                    deleteItemListener.deleteItem(getItem());
                }
            });
            boolean shipped = item.getOrderStatus() == OrderStatus.SHIPPED;
            boolean canShip = item.getOrderStatus() == OrderStatus.IN_DELIVERY && saveOrderListener != null;
            deliveryOrderShipped.setVisibility(canShip ? View.VISIBLE : View.GONE);
            deliveryOrderItemDelete.setVisibility(!shipped && deleteItemListener != null ? View.VISIBLE : View.GONE);
            itemView.setAlpha(shipped ? 0.5f : 1f);
            int flags = deliveryOrderClientName.getPaintFlags();
            deliveryOrderClientName.setPaintFlags(shipped ? flags | Paint.STRIKE_THRU_TEXT_FLAG
                    : flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
            if (shipped) {
                changeBackgroundTintColor(ContextCompat.getColor(getView().getContext(), R.color.light_green));
            } else {
                changeBackgroundTintColor();
            }
        }

    }

    private Double calcTotalSum(Order order) {
        return order.getOrderLines().stream()
                .mapToDouble(m -> Optional.ofNullable(m.getPrice()).orElse(0d)
                        * Optional.ofNullable(m.getCount()).orElse(0))
                .sum();
    }

    private Double calcToPay(Order order) {
        return MoneyUtils.remaining(calcTotalSum(order), order.getPrePaymentSum(), order.getPaySum());
    }

    @NonNull
    @Override
    public RecycleViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View inflate = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.delivery_order_list_item, parent, false);
        return new RecycleViewHolder(inflate);
    }


}