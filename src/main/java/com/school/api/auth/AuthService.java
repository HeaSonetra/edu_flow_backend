package com.school.api.auth;

import com.school.api.dto.AuthResponse;
import com.school.api.dto.LoginRequest;
import com.school.api.dto.OtpRequest;
import com.school.api.dto.OtpVerifyRequest;
import com.school.api.dto.RefreshTokenRequest;
import com.school.api.dto.ResetPasswordRequest;

public interface AuthService {
    AuthResponse login(LoginRequest loginRequest);

    AuthResponse refreshToken(RefreshTokenRequest request);

    void sendOtp(OtpRequest request);

    AuthResponse verifyOtp(OtpVerifyRequest request);

    void resetPassword(ResetPasswordRequest request);

    void logout(String userId);
}
