package com.dzaitsev.marshmallow.fragments;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.dzaitsev.marshmallow.databinding.FragmentConfirmRegistrationBinding;
import com.dzaitsev.marshmallow.dto.authorization.request.SignInRequest;
import com.dzaitsev.marshmallow.dto.authorization.request.VerificationCodeRequest;
import com.dzaitsev.marshmallow.dto.authorization.response.JwtAuthenticationResponse;
import com.dzaitsev.marshmallow.dto.response.ResultResponse;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.utils.authorization.AuthorizationHelper;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;

import java.util.Objects;
import java.util.Optional;

import retrofit2.Response;

public class ConfirmRegistrationFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "confirmRegistrationFragment";
    private FragmentConfirmRegistrationBinding binding;

    private CountDownTimer timer;

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentConfirmRegistrationBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        requireActivity().setTitle("");
        int ttlCode = requireArguments().getInt("ttlCode");
        String token = requireArguments().getString("token");
        String login = requireArguments().getString("login");
        binding.subtitleText.setText(getString(com.dzaitsev.marshmallow.R.string.code_sent_to, login, ttlCode / 60));
        int cooldown = requireArguments().getInt("cooldown", 60);
        timer = new CountDownTimer(cooldown * 1000L, 1000) {

            @Override
            public void onTick(long millisUntilFinished) {
                binding.btnRequestCode.setText(String.format("Через %s сек", (millisUntilFinished + 999) / 1000));
            }

            @Override
            public void onFinish() {
                binding.btnRequestCode.setText("Запросить");
                binding.btnRequestCode.setEnabled(true);

            }
        };
        binding.btnCancel.setOnClickListener(v -> {
            AuthorizationHelper.getInstance().updateSignInRequest(null);
            NetworkService.getInstance().refreshToken(null);
            Navigation.getNavigation().forward(LoginFragment.IDENTITY, null);
        });
        binding.btnRequestCode.setEnabled(false);
        timer.start();
        binding.btnRequestCode.setOnClickListener(v -> {
            binding.btnRequestCode.setEnabled(false);
            timer.start();
            NetworkService.getInstance().refreshToken(token);
            new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getAuthorizationApi()
                    .sendCode()).invoke(jwtAuthenticationResponseResponse -> {
                if (jwtAuthenticationResponseResponse.isSuccessful()) {
                    Toast.makeText(requireContext(), "Код отправлен", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(requireContext(), "Код не отправлен", Toast.LENGTH_SHORT).show();
                }
            });
        });
        binding.txtCode.setOnEditorActionListener((field, action, event) ->
                action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE && binding.btnSend.performClick());
        binding.btnSend.setOnClickListener(v -> {
            if (binding.txtCode.length() != 6) {
                binding.txtCode.setError("Введите 6 цифр из письма");
                return;
            }
            NetworkService.getInstance().refreshToken(token);
            new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getAuthorizationApi()
                    .verify(new VerificationCodeRequest(Objects.requireNonNull(binding.txtCode.getText()).toString())))
                    .invoke(jwtAuthenticationResponseResponse -> {
                        if (jwtAuthenticationResponseResponse.isSuccessful()) {
                            Optional.ofNullable(jwtAuthenticationResponseResponse.body())
                                    .map(JwtAuthenticationResponse::getToken)
                                    .ifPresent(s -> {
                                        AuthorizationHelper.getInstance().confirmPending(login);
                                        NetworkService.getInstance().refreshToken(s);
                                        if (binding == null) return;
                                        timer.cancel();
                                        new NetworkExecutorHelper<>(requireActivity(), NetworkService.getInstance().getUsersApi()
                                                .getMyInfo()).invoke(userInfoResponseResponse ->
                                                Optional.ofNullable(userInfoResponseResponse)
                                                        .map(Response::body)
                                                        .map(ResultResponse::getData)
                                                        .ifPresent(user -> {
                                                            AuthorizationHelper.getInstance().updateUserData(user);
                                                            switch (user.getRole()) {
                                                                case DEVELOPER ->
                                                                        Navigation.getNavigation().forward(OrdersFragment.IDENTITY);
                                                                case DELIVERYMAN ->
                                                                        Navigation.getNavigation().forward(DeliveriesFragment.IDENTITY);
                                                            }
                                                        }));

                                    });
                        }
                    });
        });
    }


    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (timer != null) timer.cancel();
        binding = null;

    }

    @Override
    public String getUniqueName() {
        return IDENTITY;
    }
}