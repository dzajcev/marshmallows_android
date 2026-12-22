package com.dzaitsev.marshmallow.utils.authorization;

import android.content.SharedPreferences;

import com.dzaitsev.marshmallow.dto.User;
import com.dzaitsev.marshmallow.dto.UserRole;
import com.dzaitsev.marshmallow.dto.authorization.request.SignInRequest;
import com.dzaitsev.marshmallow.utils.GsonExt;

import java.util.Optional;

public class AuthorizationHelper {
    private final static String authorizationData = "protected-login";
    private SignInRequest pending;
    private final static String userData = "user-data";

    private static AuthorizationHelper authorizationHelper;
    private SharedPreferences preferences;

    public static AuthorizationHelper getInstance() {
        if (authorizationHelper == null) {
            authorizationHelper = new AuthorizationHelper();
        }
        return authorizationHelper;
    }

    protected void setPreferences(SharedPreferences preferences) {
        this.preferences = preferences;
        preferences.edit().remove("authorization-data").apply();
    }

    public void rememberPending(String login, String password) {
        pending = new SignInRequest(login, password);
    }

    public Optional<SignInRequest> pendingLogin() {
        return Optional.ofNullable(pending);
    }

    public void confirmPending(String email) {
        if (pending != null && pending.getEmail().equals(email)) updateSignInRequest(pending);
    }

    public Optional<SignInRequest> getSignInRequest() {
        String data = preferences.getString(authorizationData, null);
        if (data == null) return Optional.empty();
        try {
            return Optional.ofNullable(GsonExt.getGson().fromJson(CredentialStore.open(data), SignInRequest.class));
        } catch (Exception unavailable) {
            preferences.edit().remove(authorizationData).apply();
            return Optional.empty();
        }
    }

    public void updateSignInRequest(SignInRequest request) {
        pending = null;
        SharedPreferences.Editor editor = preferences.edit().remove(authorizationData);
        if (request != null) {
            try {
                editor.putString(authorizationData, CredentialStore.seal(GsonExt.getGson().toJson(request)));
            } catch (Exception unavailable) {
                // Keep this session in memory only if the device keystore is unavailable.
            }
        }
        editor.apply();
    }

    public Optional<User> getUserData() {
        return Optional.ofNullable(GsonExt.getGson()
                .fromJson(preferences.getString(userData, ""), User.class));
    }

    public UserRole getUserRole() {
        return getUserData().map(User::getRole).orElse(UserRole.DELIVERYMAN);
    }

    public void updateUserData(User user) {
        preferences.edit()
                .putString(userData, GsonExt.getGson().toJson(user))
                .apply();
    }
}
