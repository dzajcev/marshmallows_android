package com.dzaitsev.marshmallow.dto.authorization.response;

public class JwtSignUpResponse {
    private String token;
    private int verificationCodeTtl;
    private int resendCooldownSeconds = 60;

    public int getResendCooldownSeconds() {
        return resendCooldownSeconds;
    }

    public String getToken() {
        return token;
    }


    public int getVerificationCodeTtl() {
        return verificationCodeTtl;
    }

}