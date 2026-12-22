package com.dzaitsev.marshmallow.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.components.OrderSharedViewModel;
import com.dzaitsev.marshmallow.databinding.FragmentOrderBinding;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderLine;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.dto.bundles.OrderCardBundle;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.utils.GsonHelper;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;
import com.google.android.material.tabs.TabLayoutMediator;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import lombok.Getter;

public class OrderFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "orderCardFragment";

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }

    private FragmentOrderBinding binding;
    private Order incomingOrder;
    private OrderSharedViewModel viewModel;

    @Getter
    private OrderCardBundle orderCardBundle;
    private TabLayoutMediator tabMediator;

    private final Navigation.OnBackListener backListener = fragment -> {
        if (OrderFragment.IDENTITY.equals(fragment.identity())) {
            if (OrderFragment.this.hasChanges()) {
                AlertDialog.Builder builder = new AlertDialog.Builder(OrderFragment.this.getActivity());
                builder.setTitle("Запись изменена. Сохранить?");
                builder.setPositiveButton("Да", (dialog, id) -> OrderFragment.this.save(false));
                builder.setNeutralButton("Отмена", (dialog, id) -> dialog.cancel());
                builder.setNegativeButton("Нет", (dialog, id) -> Navigation.getNavigation().back());
                builder.create().show();
            } else {
                Navigation.getNavigation().back();
            }
        }
        return false;
    };

    public OrderFragment() {
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
        viewModel = new ViewModelProvider(this).get(OrderSharedViewModel.class);
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        if (orderCardBundle != null && orderCardBundle.getOrder().getId() != null
                && orderCardBundle.getOrder().getOrderStatus() == OrderStatus.IN_PROGRESS) {
            MenuItem deleteOrder = menu.add("Удалить");
            deleteOrder.setOnMenuItemClickListener(item -> {
                double prePay = Optional.ofNullable(orderCardBundle.getOrder().getPrePaymentSum()).orElse(0d);
                if (prePay > 0 || Optional.ofNullable(orderCardBundle.getOrder().getPaySum()).orElse(0d) > 0) {
                    Toast.makeText(requireContext(), "Нельзя удалить оплаченный заказ", Toast.LENGTH_SHORT).show();
                    return false;
                }

                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setTitle("Вы уверены?");
                builder.setPositiveButton("Да", (dialog, id) -> new NetworkExecutorHelper<>(requireActivity(),
                        NetworkService.getInstance().getOrdersApi().deleteOrder(orderCardBundle.getOrder().getId()))
                        .invoke(response -> {
                            if (response.isSuccessful()) {
                                Navigation.getNavigation().back();
                            }
                        }));
                builder.setNegativeButton("Нет", (dialog, id) -> dialog.cancel());
                builder.create().show();
                return false;
            });
        }
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentOrderBinding.inflate(inflater, container, false);
        Bundle args = requireArguments();
        orderCardBundle = GsonHelper.deserialize(args.getString("orderCardBundle"), OrderCardBundle.class);
        incomingOrder = GsonHelper.deserialize(args.getString("orderBaseline"), Order.class);
        if (incomingOrder == null) {
            incomingOrder = orderCardBundle.getOrder().clone();
        }
        viewModel.setOrder(orderCardBundle.getOrder());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        updateUI();
        Order order = orderCardBundle.getOrder();
        if (order.getId() != null && !requireArguments().containsKey("orderBaseline")) {
            new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getOrdersApi().getOrder(order.getId()))
                    .invoke(response -> {
                        if (binding == null || response.body() == null || response.body().getData() == null || hasChanges()) return;
                        Order loadedOrder = response.body().getData();
                        incomingOrder = loadedOrder.clone();
                        orderCardBundle.setOrder(loadedOrder);
                        orderCardBundle.setOrderLines(loadedOrder.getOrderLines());
                        viewModel.setOrder(loadedOrder);
                        bindTabs();
                        updateActions();
                    });
        }
    }

    private List<OrderLine> validLines() {
        return orderCardBundle.getOrderLines().stream()
                .filter(line -> line.getGood() != null && line.getCount() != null && line.getCount() > 0)
                .collect(Collectors.toList());
    }

    boolean hasChanges() {
        Order order = orderCardBundle.getOrder().clone();
        order.setOrderLines(validLines());
        return !incomingOrder.equals(order);
    }

    void openSelector(String identity, Bundle selectorArgs) {
        Bundle draft = new Bundle(requireArguments());
        draft.putString("orderBaseline", GsonHelper.serialize(incomingOrder));
        draft.putString("orderCardBundle", GsonHelper.serialize(new OrderCardBundle(
                orderCardBundle.getOrder(), validLines(), orderCardBundle.getActiveTab())));
        Navigation.getNavigation().updateCurrentArguments(draft);
        Navigation.getNavigation().forward(identity, selectorArgs);
    }

    private boolean canIssue() {
        Order order = orderCardBundle.getOrder();
        List<OrderLine> lines = validLines();
        return incomingOrder.getOrderStatus() == OrderStatus.DONE && !order.isNeedDelivery()
                && !lines.isEmpty() && lines.stream().allMatch(OrderLine::isDone);
    }

    private void save(boolean issue) {
        Order order = orderCardBundle.getOrder();
        if (issue && !canIssue()) return;
        if (!order.getOrderStatus().isEditable()) {
            if (Objects.equals(order.getPaySum(), incomingOrder.getPaySum())) return;
            Order payment = incomingOrder.clone();
            payment.setPaySum(order.getPaySum());
            new NetworkExecutorHelper<>(requireActivity(),
                    NetworkService.getInstance().getOrdersApi().saveOrder(payment)).invoke(response -> {
                if (binding != null) Navigation.getNavigation().back();
            });
            return;
        }

        List<OrderLine> lines = validLines();
        if (order.getClient() == null || lines.isEmpty() || order.getDeadline() == null) {
            Toast.makeText(requireContext(), "Укажите клиента, срок и позиции заказа", Toast.LENGTH_SHORT).show();
            return;
        }
        if (order.isNeedDelivery() && (order.getDeliveryAddress() == null || order.getDeliveryAddress().trim().isEmpty()
                || order.getPhone() == null || order.getPhone().length() != 10)) {
            Toast.makeText(requireContext(), "Укажите адрес и телефон для доставки", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Optional.ofNullable(order.getPaySum()).orElse(0d) < Optional.ofNullable(incomingOrder.getPaySum()).orElse(0d)
                || Optional.ofNullable(order.getPrePaymentSum()).orElse(0d) < Optional.ofNullable(incomingOrder.getPrePaymentSum()).orElse(0d)) {
            Toast.makeText(requireContext(), "Сумма оплаты и предоплаты не может уменьшаться", Toast.LENGTH_LONG).show();
            return;
        }
        Order updatedOrder = order.clone();
        updatedOrder.setOrderLines(lines);
        if (issue) {
            updatedOrder.setOrderStatus(OrderStatus.ISSUED);
        } else if (lines.stream().allMatch(OrderLine::isDone)) {
            updatedOrder.setOrderStatus(OrderStatus.DONE);
        } else if (lines.stream().anyMatch(OrderLine::isDone) || order.getOrderStatus() != OrderStatus.IN_LINE) {
            updatedOrder.setOrderStatus(OrderStatus.IN_PROGRESS);
        }

        new NetworkExecutorHelper<>(requireActivity(),
                NetworkService.getInstance().getOrdersApi().saveOrder(updatedOrder)).invoke(response -> {
            if (binding != null) Navigation.getNavigation().back();
        });
    }

    private void updateUI() {
        Integer orderId = orderCardBundle.getOrder().getId();
        requireActivity().setTitle(orderId == null ? getString(R.string.create_order)
                : getString(R.string.order_number, orderId));
        binding.saveButton.setOnClickListener(v -> save(false));
        binding.btnIssue.setOnClickListener(v -> {
            if (OrderInfoFragment.calcToPay(getOrderCardBundle()) > 0) {
                Toast.makeText(requireContext(), "Невозможно выдать заказ. Не оплачен", Toast.LENGTH_SHORT).show();
            } else {
                save(true);
            }
        });

        updateActions();
        viewModel.getDoneChanged().observe(getViewLifecycleOwner(), unused -> updateActions());
        viewModel.getDeliveryChanged().observe(getViewLifecycleOwner(), unused -> updateActions());

        Navigation.getNavigation().addOnBackListener(backListener);
        bindTabs();
    }

    private void updateActions() {
        binding.btnIssue.setVisibility(canIssue() ? View.VISIBLE : View.GONE);
        boolean editable = orderCardBundle.getOrder().getOrderStatus().isEditable();
        if (!editable) binding.saveButton.setText("Сохранить оплату");
        binding.saveButton.setVisibility(editable || OrderInfoFragment.calcToPay(orderCardBundle) > 0
                ? View.VISIBLE : View.GONE);
    }

    private void bindTabs() {
        if (tabMediator != null) tabMediator.detach();
        OrderTabsPagerAdapter adapter = new OrderTabsPagerAdapter(this);
        binding.viewPager.setAdapter(adapter);
        binding.viewPager.setCurrentItem(orderCardBundle.getActiveTab(), false);
        binding.viewPager.setOffscreenPageLimit(2);

        tabMediator = new TabLayoutMediator(binding.orderTabLayout, binding.viewPager,
                (tab, position) -> tab.setText(position == 0 ? "Информация" : "Позиции")
        );
        tabMediator.attach();
    }

    @Override
    public void onDestroyView() {
        Navigation.getNavigation().removeOnBackListener(backListener);
        tabMediator.detach();
        tabMediator = null;
        super.onDestroyView();
        if (binding != null) {
            binding.viewPager.setAdapter(null);
            binding = null;
        }
    }

    public static class OrderTabsPagerAdapter extends FragmentStateAdapter {
        public OrderTabsPagerAdapter(@NonNull Fragment fragment) {
            super(fragment);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            if (position == 0) return new OrderInfoFragment();
            else return new OrderLinesFragment();
        }

        @Override
        public int getItemCount() {
            return 2;
        }
    }
}
