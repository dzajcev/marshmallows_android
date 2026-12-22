package com.dzaitsev.marshmallow.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.dzaitsev.marshmallow.databinding.FragmentLoginBinding;
import com.dzaitsev.marshmallow.dto.authorization.request.SignInRequest;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;

public class LoginFragment extends Fragment implements IdentityFragment {
    public static final String IDENTITY = "loginFragment";
    private FragmentLoginBinding binding;

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        binding = FragmentLoginBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        requireActivity().setTitle("");
        binding.txtPassword.setOnEditorActionListener((field, action, event) ->
                action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE && binding.btnLogin.performClick());
        binding.btnLogin.setOnClickListener(v -> {
            String email = binding.txtLogin.getText().toString().trim();
            binding.layoutLogin.setError(null);
            binding.layoutPassword.setError(null);
            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.layoutLogin.setError("Проверьте адрес почты");
                binding.txtLogin.requestFocus();
                return;
            }
            if (binding.txtPassword.length() == 0) {
                binding.layoutPassword.setError("Введите пароль");
                binding.txtPassword.requestFocus();
                return;
            }
            NetworkExecutorHelper.authorize(requireActivity(), new SignInRequest(
                    email,
                    binding.txtPassword.getText().toString()
            ));
        });
        binding.btnRegistration.setOnClickListener(v -> Navigation.getNavigation()
                .forward(RegistrationFragment.IDENTITY));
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