package com.dzaitsev.marshmallow.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.adapters.DeliveryRecyclerViewAdapter;
import com.dzaitsev.marshmallow.databinding.FragmentDeliveriesBinding;
import com.dzaitsev.marshmallow.dto.Delivery;
import com.dzaitsev.marshmallow.dto.DeliveryStatus;
import com.dzaitsev.marshmallow.dto.User;
import com.dzaitsev.marshmallow.dto.UserRole;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.utils.EditTextUtil;
import com.dzaitsev.marshmallow.utils.GsonHelper;
import com.dzaitsev.marshmallow.utils.authorization.AuthorizationHelper;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;
import com.dzaitsev.marshmallow.utils.orderfilter.FiltersHelper;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Collectors;

public class DeliveriesFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "deliveriesFragment";

    private FragmentDeliveriesBinding binding;

    private DeliveryRecyclerViewAdapter mAdapter;
    private List<Delivery> deliveries = List.of();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentDeliveriesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    private void fillItems() {
        FiltersHelper.getInstance().getDeliveryFilter().ifPresent(filter ->
                new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getDeliveryApi()
                        .getDeliveries(filter.getStart(), filter.getEnd(), filter.getStatuses()))
                        .invoke(response -> {
                            if (binding == null) return;
                            deliveries = Optional.ofNullable(response.body()).map(ResultResponse::getData).orElse(List.of());
                            applyFilters();
                        }));
    }

    private void applyFilters() {
        String query = binding.deliverySearch.getText().toString().trim().toLowerCase(Locale.ROOT);
        int selected = binding.deliveryQuickFilters.getCheckedChipId();
        DeliveryStatus status = selected == R.id.deliveriesNew ? DeliveryStatus.NEW
                : selected == R.id.deliveriesRunning ? DeliveryStatus.IN_PROGRESS
                : selected == R.id.deliveriesDone ? DeliveryStatus.DONE : null;
        List<Delivery> matches = deliveries.stream()
                .filter(delivery -> status == null || status == delivery.getDeliveryStatus())
                .filter(delivery -> Objects.toString(delivery.getId(), "").contains(query)
                        || Optional.ofNullable(delivery.getExecutor()).map(User::getFullName).orElse("")
                        .toLowerCase(Locale.ROOT).contains(query))
                .collect(Collectors.toList());
        binding.workWeek.showCounts(matches.stream().map(Delivery::getDeliveryDate).collect(Collectors.toList()));
        mAdapter.setItems(matches.stream()
                .filter(item -> binding.workWeek.accepts(item.getDeliveryDate()))
                .sorted(Comparator.comparing(Delivery::getDeliveryDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Delivery::getStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toList()));
        binding.emptyState.setVisibility(mAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        requireActivity().setTitle(R.string.deliveries_label);
        binding.deliveriesList.setLayoutManager(new LinearLayoutManager(view.getContext()));

        if (AuthorizationHelper.getInstance().getUserRole() != UserRole.DELIVERYMAN) {
            binding.deliveryCreate.setOnClickListener(view1 -> {
                Bundle bundle = new Bundle();
                bundle.putString("delivery", GsonHelper.serialize(new Delivery()));
                Navigation.getNavigation().forward(DeliveryCardFragment.IDENTITY, bundle);
            });
        } else {
            binding.deliveryCreate.setVisibility(View.GONE);
        }
        mAdapter = new DeliveryRecyclerViewAdapter();
        mAdapter.setEditItemListener(item -> new NetworkExecutorHelper<>(requireActivity(),
                NetworkService.getInstance().getDeliveryApi().getDelivery(item.getId()))
                .invoke(deliveryResponse -> {
                    if (binding != null && deliveryResponse.body() != null && deliveryResponse.body().getData() != null) {
                        Bundle bundle = new Bundle();
                        bundle.putString("delivery", GsonHelper.serialize(deliveryResponse.body().getData()));
                        Navigation.getNavigation().forward(DeliveryCardFragment.IDENTITY, bundle);
                    }
                }));
        binding.deliveriesList.setAdapter(mAdapter);
        binding.deliveryQuickFilters.check(R.id.deliveriesAll);
        binding.deliveryQuickFilters.setOnCheckedStateChangeListener((group, checked) -> applyFilters());
        EditTextUtil.afterChange(binding.deliverySearch, query -> applyFilters());
        binding.workWeek.bind(this::applyFilters, this::fillItems);
        fillItems();
        binding.deliveryFilter.setOnClickListener(v -> Navigation.getNavigation().forward(DeliveryFilterFragment.IDENTITY, null));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding.deliveriesList.setAdapter(null);
        binding = null;
        mAdapter = null;
    }

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }
}
