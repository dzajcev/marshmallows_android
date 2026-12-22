package com.dzaitsev.marshmallow.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.adapters.OrderRecyclerViewAdapter;
import com.dzaitsev.marshmallow.databinding.FragmentOrdersBinding;
import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.dto.Order;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.dto.bundles.OrderCardBundle;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.utils.EditTextUtil;
import com.dzaitsev.marshmallow.utils.GsonHelper;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;
import com.dzaitsev.marshmallow.utils.orderfilter.FiltersHelper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Collectors;

public class OrdersFragment extends Fragment implements IdentityFragment {

    public static final String IDENTITY = "ordersFragment";

    private FragmentOrdersBinding binding;

    private OrderRecyclerViewAdapter mAdapter;
    private List<Order> orders = List.of();

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    private void fillItems() {
        FiltersHelper.getInstance().getOrderFilter().ifPresent(filter ->
                new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getOrdersApi()
                        .getOrders(filter.getStart(), filter.getEnd(), filter.getStatuses()))
                        .invoke(response -> {
                            if (binding == null) return;
                            orders = Optional.ofNullable(response.body()).map(ResultResponse::getData).orElse(List.of());
                            applyFilters();
                        }));
    }

    private void applyFilters() {
        String query = binding.orderSearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int selected = binding.orderQuickFilters.getCheckedChipId();
        List<Order> matches = orders.stream()
                .filter(order -> selected != R.id.ordersReady || order.getOrderStatus() == OrderStatus.DONE)
                .filter(order -> selected != R.id.ordersActive
                        || order.getOrderStatus() != OrderStatus.ISSUED && order.getOrderStatus() != OrderStatus.SHIPPED)
                .filter(order -> Objects.toString(order.getId(), "").contains(query)
                        || Objects.toString(order.getPhone(), "").contains(query)
                        || Optional.ofNullable(order.getClient()).map(Client::getName).orElse("")
                        .toLowerCase(Locale.ROOT).contains(query))
                .collect(Collectors.toList());
        binding.workWeek.showCounts(matches.stream().map(Order::getDeadline).collect(Collectors.toList()));
        mAdapter.setItems(matches.stream()
                .filter(item -> binding.workWeek.accepts(item.getDeadline()))
                .sorted(Comparator.comparing(Order::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Order::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList()));
        binding.emptyState.setVisibility(mAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        requireActivity().setTitle(R.string.orders_fragment_label);
        binding.ordersList.setLayoutManager(new LinearLayoutManager(view.getContext()));

        binding.orderCreate.setOnClickListener(view1 -> {
            Bundle bundle = new Bundle();
            bundle.putString("orderCardBundle", GsonHelper.serialize((new OrderCardBundle(Order.builder()
                    .orderStatus(OrderStatus.IN_LINE)
                    .createDate(LocalDateTime.now())
                    .deadline(LocalDate.now().plusDays(1))
                    .build(), new ArrayList<>(), 0))));
            Navigation.getNavigation().forward(OrderFragment.IDENTITY, bundle);
        });

        mAdapter = new OrderRecyclerViewAdapter();
        mAdapter.setEditItemListener(item -> {
            Bundle bundle = new Bundle();
            bundle.putString("orderCardBundle", GsonHelper.serialize(new OrderCardBundle(item, item.getOrderLines(), 0)));
            Navigation.getNavigation().forward(OrderFragment.IDENTITY, bundle);
        });
        binding.orderListFilter.setOnClickListener(v -> Navigation.getNavigation().forward(OrderFilterFragment.IDENTITY));
        binding.ordersList.setAdapter(mAdapter);
        binding.orderQuickFilters.check(R.id.ordersActive);
        binding.orderQuickFilters.setOnCheckedStateChangeListener((group, checked) -> applyFilters());
        EditTextUtil.afterChange(binding.orderSearch, query -> applyFilters());
        binding.workWeek.bind(this::applyFilters, this::fillItems);
        fillItems();

    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding.ordersList.setAdapter(null);
        binding = null;
        mAdapter = null;
    }

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }
}
