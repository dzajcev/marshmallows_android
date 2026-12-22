package com.dzaitsev.marshmallow.fragments;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.dzaitsev.marshmallow.R;
import com.dzaitsev.marshmallow.adapters.InviteRequestsRecyclerViewAdapter;
import com.dzaitsev.marshmallow.databinding.FragmentInviteRequestsBinding;
import com.dzaitsev.marshmallow.dto.InviteRequestDirection;
import com.dzaitsev.marshmallow.dto.UserRole;
import com.dzaitsev.marshmallow.dto.request.AcceptInviteRequest;
import com.dzaitsev.marshmallow.dto.request.AddInviteRequest;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.service.api.InviteRequestsApi;
import com.dzaitsev.marshmallow.utils.authorization.AuthorizationHelper;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;
import java.util.Locale;

import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Collectors;

public class InviteRequestsFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "inviteRequestsFragment";

    private FragmentInviteRequestsBinding binding;

    private InviteRequestsRecyclerViewAdapter mAdapter;


    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentInviteRequestsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    private int requestNumber;

    private void fillItems() {
        if (binding == null) return;
        int number = ++requestNumber;
        Boolean val = determineRequestValue();
        InviteRequestDirection direction = determineDirection();
        InviteRequestsApi usersApi = NetworkService.getInstance().getInviteRequestsApi();
        new NetworkExecutorHelper<>(requireActivity(), usersApi.getInviteRequests(direction, val))
                .invoke(response -> {
                    if (binding == null || requestNumber != number || response.body() == null) return;
                    mAdapter.setItems(response.body().getData().stream()
                            .peek(m -> m.setDirection(direction))
                            .sorted(Comparator.comparing(invite -> invite.getUser().getFullName()))
                            .collect(Collectors.toList()));
                    mAdapter.filter(binding.searchInviteRequests.getText().toString());
                });
    }

    protected Boolean determineRequestValue() {
        return Optional.of(binding.chkInviteRequestStatus.getState()).map(m -> {
            if (m == 1) {
                binding.chkInviteRequestStatus.setText("Принятые");
                return true;
            } else if (m == 0) {
                binding.chkInviteRequestStatus.setText("Не принятые");
                return false;
            } else {
                binding.chkInviteRequestStatus.setText("Все");
                return null;
            }
        }).orElse(null);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);


        binding.listInviteRequests.setLayoutManager(new LinearLayoutManager(view.getContext()));
        mAdapter = new InviteRequestsRecyclerViewAdapter();
        mAdapter.setFilterPredicate(query -> invite -> {
            var user = invite.getUser();
            String text = user.getFullName() + " " + Optional.ofNullable(user.getEmail()).orElse("");
            return text.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));
        });
        if (AuthorizationHelper.getInstance().getUserRole() == UserRole.DELIVERYMAN) {
            binding.inviteRequestsGroup.setVisibility(View.GONE);
            requireActivity().setTitle("Входящие приглашения");
            binding.btnInviteRequestsNewRequest.setVisibility(View.GONE);
        } else {
            requireActivity().setTitle("Исходящие приглашения");
            binding.inviteRequestsGroup.check(R.id.rbtnOutgoing);
            binding.inviteRequestsGroup.setOnCheckedChangeListener((group, checkedId) -> {
                if (checkedId == R.id.rbtnIncoming) {
                    requireActivity().setTitle("Входящие приглашения");
                } else {
                    requireActivity().setTitle("Исходящие приглашения");
                }
                fillItems();
            });
            binding.btnInviteRequestsNewRequest.setOnClickListener(v -> {
                EditText editText = new EditText(requireContext());
                new AlertDialog.Builder(requireContext())
                        .setTitle("Электронная почта исполнителя")
                        .setView(editText)
                        .setNegativeButton("Отмена", (dialog, which) -> dialog.cancel())
                        .setPositiveButton("Ок", (dialog, which) -> new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance()
                                .getInviteRequestsApi().addInviteRequest(new AddInviteRequest(editText.getText().toString().trim())))
                                .setOnErrorListener(new NetworkExecutorHelper.OnErrorListener() {
                                    @Override
                                    public void onError(String code, String message) {
                                        if (binding != null) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .invoke(objectResponse -> fillItems()))
                        .create().show();
            });
        }
        fillItems();
        binding.chkInviteRequestStatus.setOnCheckedChangeListener((buttonView, isChecked) -> fillItems());

        mAdapter.setOnAcceptListener(request -> new AlertDialog.Builder(requireContext())
                .setTitle("Принятие приглашения")
                .setMessage("Вы уверены?")
                .setNegativeButton("Нет", (dialog, which) -> dialog.cancel())
                .setPositiveButton("Да", (dialog, which) -> new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance()
                        .getInviteRequestsApi().acceptInviteRequest(new AcceptInviteRequest(request.getId())))
                        .setOnErrorListener(new NetworkExecutorHelper.OnErrorListener() {
                            @Override
                            public void onError(String code, String message) {
                                if (binding != null) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        })
                        .invoke(objectResponse -> fillItems()))
                .create().show());
        mAdapter.setOnDeleteListener(request -> new AlertDialog.Builder(requireContext())
                .setTitle("Удаление приглашения")
                .setMessage("Вы уверены?")
                .setNegativeButton("Нет", (dialog, which) -> dialog.cancel())
                .setPositiveButton("Да", (dialog, which) -> new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance()
                        .getInviteRequestsApi().deleteInviteRequest(request.getId()))
                        .setOnErrorListener(new NetworkExecutorHelper.OnErrorListener() {
                            @Override
                            public void onError(String code, String message) {
                                if (binding != null) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        })
                        .invoke(objectResponse -> fillItems()))
                .create().show());
        binding.searchInviteRequests.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                mAdapter.filter(s.toString());
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });

        binding.listInviteRequests.setAdapter(mAdapter);
        binding.btnInviteRequestsBack.setOnClickListener(v -> Navigation.getNavigation().back());
    }

    private InviteRequestDirection determineDirection() {
        if (AuthorizationHelper.getInstance().getUserRole() == UserRole.DELIVERYMAN || binding.inviteRequestsGroup.getCheckedRadioButtonId() == R.id.rbtnIncoming) {
            return InviteRequestDirection.INCOMING;
        } else {
            return InviteRequestDirection.OUTGOING;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        mAdapter.setEditItemListener(null);
    }

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }
}