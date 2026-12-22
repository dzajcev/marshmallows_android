package com.dzaitsev.marshmallow.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.adapters.AbstractRecyclerViewAdapter;
import com.dzaitsev.marshmallow.adapters.AbstractRecyclerViewHolder;
import com.dzaitsev.marshmallow.adapters.listeners.EditItemListener;
import com.dzaitsev.marshmallow.adapters.listeners.OnCreateListener;
import com.dzaitsev.marshmallow.adapters.listeners.SelectItemListener;
import com.dzaitsev.marshmallow.databinding.FragmentAbstractNsiBinding;
import com.dzaitsev.marshmallow.dto.Client;
import com.dzaitsev.marshmallow.dto.NsiItem;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;
import com.dzaitsev.marshmallow.utils.EditTextUtil;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import lombok.Setter;
import retrofit2.Call;

public abstract class AbstractNsiFragment<T extends NsiItem,
        A extends AbstractRecyclerViewAdapter<T, AbstractRecyclerViewHolder<T>>>
        extends Fragment implements IdentityFragment {


    private FragmentAbstractNsiBinding binding;

    private A mAdapter;

    private int currentRequest;

    @Setter
    private SelectItemListener<T> selectListener;
    @Setter
    private EditItemListener<T> editItemListener;

    @Setter
    private OnCreateListener onCreateListener;

    public void setAdapter(A mAdapter) {
        this.mAdapter = mAdapter;
    }

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentAbstractNsiBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    protected Boolean determineRequestValue() {
        int selected = binding.catalogFilters.getCheckedChipId();
        if (selected == R.id.catalogAll) return null;
        return selected != R.id.catalogArchive;
    }

    protected abstract Call<ResultResponse<List<T>>> getCall(Boolean active);

    private void refresh() {
        int request = ++currentRequest;
        new NetworkExecutorHelper<>(requireActivity(), getCall(determineRequestValue())).invoke(response -> {
            if (binding == null || request != currentRequest) return;
            List<T> items = Optional.ofNullable(response.body()).map(ResultResponse::getData).orElse(List.of());
            mAdapter.setItems(items.stream().sorted(Comparator.comparing(NsiItem::getName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).collect(Collectors.toList()));
            applySearch();
        });
    }

    private void applySearch() {
        mAdapter.filter(binding.searchField.getText().toString().trim().toLowerCase(Locale.ROOT));
        binding.emptyState.setVisibility(mAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        final RecyclerView recyclerView = view.findViewById(R.id.abstractNsiListView);
        recyclerView.setLayoutManager(new LinearLayoutManager(view.getContext()));
        boolean isClients = ClientsFragment.IDENTITY.equals(getUniqueName());
        binding.catalogSearchLayout.setHint(isClients ? R.string.search_clients : R.string.search_by_name);
        binding.nsiCreate.setText(isClients ? R.string.create_client : R.string.create_good);
        binding.catalogFilters.check(R.id.catalogActive);
        boolean isSelecting = selectListener != null;
        binding.catalogFilters.setVisibility(isSelecting ? View.GONE : View.VISIBLE);
        binding.catalogFilters.setOnCheckedStateChangeListener((group, checked) -> refresh());

        if (selectListener == null) {
            binding.abstractNsiListBack.setVisibility(View.GONE);
        }
        if (selectListener != null) {
            mAdapter.setSelectItemListener(item -> {
                if (selectListener != null) {
                    selectListener.selectItem(item);
                }
            });
        }
        if (editItemListener != null) {
            mAdapter.setEditItemListener(item -> {
                if (editItemListener != null) {
                    editItemListener.edit(item);
                }
            });
        }
        binding.abstractNsiListBack.setOnClickListener(v -> Navigation.getNavigation().back());
        mAdapter.setFilterPredicate(query -> item -> Objects.toString(item.getName(), "").toLowerCase(Locale.ROOT).contains(query)
                || item instanceof Client client && Objects.toString(client.getPhone(), "").contains(query));
        recyclerView.setAdapter(mAdapter);
        EditTextUtil.afterChange(binding.searchField, query -> applySearch());
        binding.nsiCreate.setOnClickListener(view1 -> {
            if (onCreateListener != null) {
                onCreateListener.onCreateItem();
            }
        });

        refresh();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding.abstractNsiListView.setAdapter(null);
        binding = null;
    }
}
