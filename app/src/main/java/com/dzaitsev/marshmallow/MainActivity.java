package com.dzaitsev.marshmallow;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;

import com.dzaitsev.marshmallow.dto.DeliveryFilter;
import com.dzaitsev.marshmallow.dto.DeliveryStatus;
import com.dzaitsev.marshmallow.dto.OrderStatus;
import com.dzaitsev.marshmallow.dto.UserRole;
import com.dzaitsev.marshmallow.dto.OrdersFilter;
import com.dzaitsev.marshmallow.dto.authorization.request.SignInRequest;
import com.dzaitsev.marshmallow.dto.authorization.request.SignUpRequest;
import com.dzaitsev.marshmallow.fragments.ConfirmRegistrationFragment;
import com.dzaitsev.marshmallow.fragments.IdentityFragment;
import com.dzaitsev.marshmallow.fragments.LoginFragment;
import com.dzaitsev.marshmallow.fragments.UserCardFragment;
import com.dzaitsev.marshmallow.service.NetworkService;
import com.dzaitsev.marshmallow.utils.authorization.AuthorizationHelper;
import com.dzaitsev.marshmallow.utils.authorization.AuthorizationHelperInitializer;
import com.dzaitsev.marshmallow.utils.navigation.Navigation;
import com.dzaitsev.marshmallow.utils.navigation.NavigationInitializer;
import com.dzaitsev.marshmallow.utils.network.NetworkExecutorHelper;
import com.dzaitsev.marshmallow.utils.orderfilter.FiltersHelper;
import com.dzaitsev.marshmallow.utils.orderfilter.FiltersHelperInitializer;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;

public class MainActivity extends AppCompatActivity {
    private void processDeliveryFilter() {
        DeliveryFilter deliveryFilter;
        if (FiltersHelper.getInstance().getDeliveryFilter().isPresent()) {
            deliveryFilter = FiltersHelper.getInstance().getDeliveryFilter().get();
        } else {
            deliveryFilter = new DeliveryFilter();
            deliveryFilter.getStatuses().addAll(Arrays.asList(DeliveryStatus.values()));
        }
        FiltersHelper.getInstance().updateDeliveryFilter(deliveryFilter);
    }

    private void processOrderFilter() {
        OrdersFilter ordersFilter;
        if (FiltersHelper.getInstance().getOrderFilter().isPresent()) {
            ordersFilter = FiltersHelper.getInstance().getOrderFilter().get();
        } else {
            ordersFilter = new OrdersFilter();
            ordersFilter.getStatuses().addAll(Arrays.asList(OrderStatus.values()));
        }
        FiltersHelper.getInstance().updateOrderFilter(ordersFilter);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences preferences = getPreferences(Context.MODE_PRIVATE);
        setContentView(R.layout.activity_main);
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigationView);
        AuthorizationHelperInitializer.init(preferences);
        FiltersHelperInitializer.init(preferences);
        NavigationInitializer.init(this, bottomNavigationView);
        processDeliveryFilter();
        processOrderFilter();
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        View userCard = toolbar.findViewById(R.id.userCard);
        userCard.setOnClickListener(v -> Navigation.getNavigation().forward( UserCardFragment.IDENTITY));

        getSupportFragmentManager().addFragmentOnAttachListener((fragmentManager, fragment) -> {
            if (fragment instanceof IdentityFragment destination) {
                Navigation navigation = Navigation.getNavigation();
                boolean root = navigation.getRootFragments().contains(destination.getUniqueName())
                        && (fragment.getArguments() == null || fragment.getArguments().isEmpty());
                findViewById(R.id.appBar).setVisibility(fragment instanceof LoginFragment ? View.GONE : View.VISIBLE);
                userCard.setVisibility(root ? View.VISIBLE : View.GONE);
                toolbar.setSubtitle(root ? getString(AuthorizationHelper.getInstance().getUserRole() == UserRole.DELIVERYMAN
                        ? R.string.role_courier : R.string.role_production) : null);
                if (getSupportActionBar() != null) {
                    getSupportActionBar().setDisplayHomeAsUpEnabled(!root && navigation.canGoBack());
                }
            }
        });
        toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        NetworkExecutorHelper.setGlobalErrorListener(new NetworkExecutorHelper.OnErrorListener() {
            @Override
            public void onError(String code, String text) {
                switch (code) {
                    case "AUTH001" -> //код неверный
                            Toast.makeText(MainActivity.this, text, Toast.LENGTH_SHORT).show();
                    case "AUTH008" -> {
                        NetworkService.getInstance().refreshToken(null);
                        AuthorizationHelper.getInstance().pendingLogin()
                                .ifPresent(r -> new NetworkExecutorHelper<>(MainActivity.this, NetworkService.getInstance().getAuthorizationApi()
                                        .signUp(new SignUpRequest(r.getEmail(), r.getPassword())))
                                        .invoke(response -> Optional.ofNullable(response.body())
                                                .ifPresent(jwtSignUpResponse -> {
                                                    Bundle bundle = new Bundle();
                                                    bundle.putInt("ttlCode", jwtSignUpResponse.getVerificationCodeTtl());
                                                    bundle.putString("token", jwtSignUpResponse.getToken());
                                                    bundle.putString("login", r.getEmail());
                                                    bundle.putInt("cooldown", jwtSignUpResponse.getResendCooldownSeconds());
                                                    Navigation.getNavigation().forward( ConfirmRegistrationFragment.IDENTITY, bundle);
                                                })));
                    }
                    default -> {
                        Fragment fragmentById = getSupportFragmentManager().findFragmentById(R.id.frame);
                        Toast.makeText(MainActivity.this, text, Toast.LENGTH_SHORT).show();
                        AuthorizationHelper.getInstance().updateSignInRequest(null);
                        AuthorizationHelper.getInstance().updateUserData(null);
                        NetworkService.getInstance().refreshToken(null);
                        if (!(fragmentById instanceof LoginFragment)) {
                            Navigation.getNavigation().forward(LoginFragment.IDENTITY);
                        }
                    }
                }
            }
        });


        Optional<SignInRequest> request = AuthorizationHelper.getInstance().getSignInRequest();
        Navigation.getNavigation().forward(LoginFragment.IDENTITY, new Bundle());
        request.ifPresent(saved -> NetworkExecutorHelper.authorize(this, saved));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.frame);
                if (fragment instanceof IdentityFragment identityFragment) {
                    boolean handled = Navigation.getNavigation().callbackBack();
                    if (!handled) {
                        // Если фрагмент не обработал back — вызываем стандартное поведение
                        setEnabled(false);
                        onBackPressed();
                        setEnabled(true);
                    }
                } else {
                    // Нет активного IdentityFragment — стандартный back
                    setEnabled(false);
                    onBackPressed();
                    setEnabled(true);
                }
            }
        });
    }

}
