package com.dzaitsev.marshmallow.fragments;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.components.LinkChannelPicker;
import com.dzaitsev.marshmallow.components.MoneyPicker;
import com.dzaitsev.marshmallow.components.OrderSharedViewModel;
import com.dzaitsev.marshmallow.databinding.FragmentOrderInfoBinding;
import com.dzaitsev.marshmallow.dto.Delivery;
import com.dzaitsev.marshmallow.dto.NsiItem;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.dto.bundles.OrderCardBundle;
import com.dzaitsev.marshmallow.service.CallPhoneService;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.service.SendSmsService;
import com.dzaitsev.marshmallow.service.SendWhatsappService;
import com.dzaitsev.marshmallow.utils.EditTextUtil;
import com.dzaitsev.marshmallow.utils.GsonHelper;
import com.dzaitsev.marshmallow.utils.MoneyUtils;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Locale;
import java.util.Optional;

import lombok.Getter;

@Getter
public class OrderInfoFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "orderCardInfoFragment";
    private FragmentOrderInfoBinding binding;
    private final static DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private final static DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm");

    private Delivery currentDelivery;

    public OrderInfoFragment() {
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    private void updateUI() {
        Order order = getOrderCardBundle().getOrder();
        OrderSharedViewModel viewModel = new ViewModelProvider(requireParentFragment())
                .get(OrderSharedViewModel.class);

        viewModel.getSumsChanged().observe(getViewLifecycleOwner(), unused -> bindSums());
        boolean editable = getOrderCardBundle().getOrder().getOrderStatus().isEditable();
        binding.etIssueDate.setEnabled(editable);
        binding.phoneNumber.setEnabled(editable);
        binding.tvAddress.setEnabled(editable);
        binding.cbDelivery.setEnabled(editable);
        binding.etComment.setEnabled(editable);
        binding.etPrePay.setEnabled(editable);
        binding.addressLayout.setVisibility(order.isNeedDelivery() ? View.VISIBLE : View.GONE);

        if (editable) {
            binding.tvClient.setOnClickListener(v -> {
                Bundle bundle = new Bundle();
                bundle.putString("orderCardBundle", GsonHelper.serialize(getOrderCardBundle()));
                ((OrderFragment) requireParentFragment()).openSelector(ClientsFragment.IDENTITY, bundle);
            });
        }
        binding.tvClient.setText(Optional.ofNullable(order.getClient())
                .map(NsiItem::getName)
                .orElse(null));

        EditTextUtil.setText(binding.phoneNumber, order.getPhone());
        EditTextUtil.setText(binding.etComment, order.getComment());
        EditTextUtil.setText(binding.tvAddress, order.getDeliveryAddress());
        binding.tvCreated.setText(Optional.ofNullable(order.getCreateDate()).map(dateTimeFormatter::format).orElse("—"));
        binding.etIssueDate.setText(Optional.ofNullable(order.getDeadline())
                .map(dateTimeFormatter::format).orElse(""));
        binding.cbDelivery.setChecked(order.isNeedDelivery());
        binding.etPrePay.setText(MoneyUtils.moneyToString(Optional.ofNullable(order.getPrePaymentSum()).orElse(0d)));
        bindSums();

        binding.btnPaid.setOnClickListener(v -> {
            double remaining = calcToPay(getOrderCardBundle());
            if (remaining <= 0) return;
            MoneyPicker.builder(requireContext())
                    .setTitle(getString(R.string.payment_amount))
                    .setInitialValue(remaining)
                    .setMinValue(0.01)
                    .setMaxValue(remaining)
                    .positiveButton(amount -> {
                        order.setPaySum(MoneyUtils.addPayment(order.getPaySum(), amount));
                        bindSums();
                    }).build().show();
        });

        binding.contactCard.setVisibility(order.getId() == null ? View.GONE : View.VISIBLE);
        binding.btnShare.setOnClickListener(v -> showContactPicker(order));
        updateNotification(order);
        binding.btnNotify.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.confirm_notification)
                .setNegativeButton(R.string.cancel_label, null)
                .setPositiveButton(R.string.order_notify_action, (dialog, which) -> notifyClient(order))
                .show());

        binding.etIssueDate.setOnClickListener(v -> {
            Calendar calendar = Calendar.getInstance();
            DatePickerDialog dialog = new DatePickerDialog(requireContext(),
                    (view, year, month, dayOfMonth) -> {
                        binding.etIssueDate.setText(String.format(Locale.getDefault(), "%02d.%02d.%d", dayOfMonth, month + 1, year));
                        order.setDeadline(LocalDate.of(year, month + 1, dayOfMonth));
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH));
            dialog.show();
        });

        binding.phoneNumber.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                getOrderCardBundle().getOrder().setPhone(binding.phoneNumber.getRawText());
                updateNotification(order);
                binding.phoneLayout.setError(null);
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });

        binding.etComment.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                getOrderCardBundle().getOrder().setComment(s.toString());
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });

        binding.tvAddress.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                getOrderCardBundle().getOrder().setDeliveryAddress(s.toString());
                binding.addressLayout.setError(null);
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });

        binding.cbDelivery.setOnCheckedChangeListener((buttonView, isChecked) -> {
            getOrderCardBundle().getOrder().setNeedDelivery(isChecked);
            viewModel.notifyDeliveryChanged();
            binding.deliveryCard.setVisibility(isChecked && order.getId() != null ? View.VISIBLE : View.GONE);
            binding.addressLayout.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (isChecked) checkDeliveryStatus();
        });

        binding.btnBindDelivery.setOnClickListener(v -> {
            if (currentDelivery != null) {
                Bundle bundle = new Bundle();
                bundle.putString("delivery", GsonHelper.serialize(currentDelivery));
                ((OrderFragment) requireParentFragment()).openSelector(DeliveryCardFragment.IDENTITY, bundle);
            } else {
                Bundle bundle = new Bundle();
                bundle.putString("orderCardBundle", GsonHelper.serialize(getOrderCardBundle()));
                if (order.getId() == null || order.getOrderStatus() != OrderStatus.DONE
                        || ((OrderFragment) requireParentFragment()).hasChanges()) {
                    Toast.makeText(requireContext(), "Сначала сохраните выполненный заказ",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                ((OrderFragment) requireParentFragment()).openSelector(DeliverySelectorFragment.IDENTITY, bundle);
            }
        });

        binding.etPrePay.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                Double prepay = MoneyUtils.stringToDouble(s.toString());
                if (s.length() > 0 && (prepay == null || prepay < 0)) return;
                order.setPrePaymentSum(prepay == null ? 0d : prepay);
                bindSums();
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });

        binding.deliveryCard.setVisibility(order.isNeedDelivery() && order.getId() != null ? View.VISIBLE : View.GONE);
        if (order.isNeedDelivery()) checkDeliveryStatus();
    }

    private void showContactPicker(Order order) {
        String phone = order.getPhone();
        if (phone == null || phone.trim().isEmpty()) return;
        String number = phone.matches("[0-9]{10}") ? "+7" + phone : phone;
        LinkChannelPicker.builder(requireContext()).setTitle(getString(R.string.order_contact))
                .setAction((dialog, channel) -> {
                    switch (channel) {
                        case PHONE -> CallPhoneService.getInstance().call(requireContext(), number);
                        case SMS -> SendSmsService.getInstance().sendSms(requireContext(), number, "");
                        case WHATSAPP -> SendWhatsappService.getInstance().send(requireContext(), number, "");
                    }
                    dialog.dismiss();
                }).build().show();
    }

    private void updateNotification(Order order) {
        binding.btnShare.setEnabled(order.getPhone() != null && !order.getPhone().trim().isEmpty());
        binding.btnNotify.setEnabled(order.getId() != null && !order.isClientNotificated());
        binding.btnNotify.setText(order.isClientNotificated() ? R.string.order_notified : R.string.order_notify_action);
    }

    private void notifyClient(Order order) {
        var ordersApi = NetworkService.getInstance().getOrdersApi();
        new NetworkExecutorHelper<>(requireActivity(), ordersApi.setClientIsNotificated(order.getId())).invoke(response -> {
            if (binding == null) return;
            order.setClientNotificated(true);
            updateNotification(order);
            new NetworkExecutorHelper<>(requireActivity(), ordersApi.getOrder(order.getId())).invoke(updated -> {
                if (binding != null && updated.body() != null && updated.body().getData() != null) {
                    order.setVersion(updated.body().getData().getVersion());
                }
            });
        });
    }

    private void checkDeliveryStatus() {
        Order order = getOrderCardBundle().getOrder();
        if (order.getId() == null) return;

        new NetworkExecutorHelper<>(requireActivity(),
                NetworkService.getInstance().getDeliveryApi().getDeliveryByOrderId(order.getId()))
                .invoke(response -> {
                    if (binding != null && response.body() != null) {
                        currentDelivery = response.body().getData();
                        updateDeliveryCardUI();
                    }
                });
    }

    private void updateDeliveryCardUI() {
        if (currentDelivery != null) {
            String info = String.format("Привязан к доставке #%d\nДата: %s\nВремя: %s - %s\nИсполнитель: %s",
                    currentDelivery.getId(),
                    Optional.ofNullable(currentDelivery.getDeliveryDate()).map(dateTimeFormatter::format).orElse("—"),
                    Optional.ofNullable(currentDelivery.getStart()).map(timeFormatter::format).orElse("—"),
                    Optional.ofNullable(currentDelivery.getEnd()).map(timeFormatter::format).orElse("—"),
                    currentDelivery.getExecutor() != null ? currentDelivery.getExecutor().getFullName() : "Не назначен");
            binding.tvDeliveryInfo.setText(info);
            binding.tvDeliveryInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.black));
            binding.btnBindDelivery.setText("Перейти к доставке");
            binding.btnBindDelivery.setIcon(ContextCompat.getDrawable(requireContext(), R.drawable.ic_expand_more_24));
        } else {
            binding.tvDeliveryInfo.setText("Заказ не привязан к доставке");
            binding.tvDeliveryInfo.setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_400));
            binding.btnBindDelivery.setText("Добавить в доставку");
            binding.btnBindDelivery.setIcon(ContextCompat.getDrawable(requireContext(), R.drawable.ic_add_24));
        }
    }

    private OrderCardBundle getOrderCardBundle() {
        Fragment parent = getParentFragment();
        if (parent instanceof OrderFragment orderFragment) {
            return orderFragment.getOrderCardBundle();
        }
        return GsonHelper.deserialize(requireArguments().getString("orderCardBundle"), OrderCardBundle.class);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentOrderInfoBinding.bind(view);
        updateUI();
    }

    private void bindSums() {
        var orderCard = getOrderCardBundle();
        Order order = orderCard.getOrder();
        binding.tvTotal.setText(MoneyUtils.moneyWithCurrencyToString(calcTotalSum(orderCard)));
        binding.tvReceived.setText(MoneyUtils.moneyWithCurrencyToString(
                Optional.ofNullable(order.getPrePaymentSum()).orElse(0d) + Optional.ofNullable(order.getPaySum()).orElse(0d)));
        double remaining = Math.max(0d, calcToPay(orderCard));
        binding.tvToPay.setText(MoneyUtils.moneyWithCurrencyToString(remaining));
        binding.tvToPay.setTextColor(ContextCompat.getColor(requireContext(), remaining == 0d ? R.color.green : R.color.marsh_ink));
        binding.btnPaid.setText(remaining > 0d ? R.string.order_pay_remaining : R.string.order_paid);
        binding.btnPaid.setEnabled(remaining > 0d);
    }

    public static Double calcTotalSum(OrderCardBundle orderCardBundle) {
        return orderCardBundle.getOrderLines().stream()
                .mapToDouble(m -> Optional.ofNullable(m.getPrice()).orElse(0d) * Optional.ofNullable(m.getCount()).orElse(0))
                .sum();
    }

    public static Double calcToPay(OrderCardBundle orderCardBundle) {
        return MoneyUtils.remaining(calcTotalSum(orderCardBundle), orderCardBundle.getOrder().getPrePaymentSum(),
                orderCardBundle.getOrder().getPaySum());
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_order_info, container, false);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }
}
