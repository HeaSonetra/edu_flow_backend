package com.school.api.auth;

import com.school.api.common.ResourceNotFoundException;
import com.school.api.dto.*;
import com.school.api.entity.RefreshToken;
import com.school.api.entity.User;
import com.school.api.mapper.UserMapper;
import com.school.api.repository.RefreshTokenRepository;
import com.school.api.repository.UserRepository;
import com.school.api.security.CustomUserDetails;
import com.school.api.service.EmailService;
import com.school.api.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Random;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

        private final AuthenticationManager authenticationManager;
        private final JwtTokenProvider tokenProvider;
        private final UserRepository userRepository;
        private final RefreshTokenRepository refreshTokenRepository;
        private final PasswordEncoder passwordEncoder;
        private final UserMapper userMapper;
        private final EmailService emailService;
        private final com.school.api.repository.TeacherRepository teacherRepository;
        private final com.school.api.repository.StudentRepository studentRepository;

        // Simple in-memory cache to replace Redis naturally
        private final Map<String, String> otpCache = new ConcurrentHashMap<>();

        @Value("${app.jwt.refresh-expiration-sec:604800}") // 7 days in seconds
        private long refreshTokenDurationSec;

        private static final String OTP_PREFIX = "OTP:";
        private static final long OTP_VALIDITY_MINUTES = 5;

        private UserDto enrichUserDto(User user) {
                UserDto dto = userMapper.toDto(user);
                if (user.getRole() == com.school.api.entity.Role.TEACHER) {
                        teacherRepository.findByUser_Id(user.getId()).ifPresent(t -> dto.setGender(t.getGender()));
                } else if (user.getRole() == com.school.api.entity.Role.STUDENT) {
                        studentRepository.findByUser_Id(user.getId()).ifPresent(s -> dto.setGender(s.getGender()));
                }
                return dto;
        }

        @Override
        public AuthResponse login(LoginRequest request) {
                Authentication authentication = authenticationManager.authenticate(
                                new UsernamePasswordAuthenticationToken(request.getEmailOrPhone(),
                                                request.getPassword()));

                SecurityContextHolder.getContext().setAuthentication(authentication);

                CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
                User user = userRepository.findById(userDetails.getId())
                                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userDetails.getId()));

                String jwt = tokenProvider.generateAccessToken(authentication);
                RefreshToken refreshToken = createRefreshToken(user.getId());

                return AuthResponse.builder()
                                .accessToken(jwt)
                                .refreshToken(refreshToken.getId())
                                .expiresIn(900000L) // Fixed 15 minutes as requested
                                .user(enrichUserDto(user))
                                .build();
        }

        @Override
        public AuthResponse refreshToken(RefreshTokenRequest request) {
                return refreshTokenRepository.findById(request.getRefreshToken())
                                .map(refreshToken -> {
                                        User user = userRepository.findById(refreshToken.getUserId())
                                                        .orElseThrow(() -> new ResourceNotFoundException("User", "id",
                                                                        refreshToken.getUserId()));

                                        // Delete old refresh token since it's one-time use (token rotation)
                                        refreshTokenRepository.delete(refreshToken);

                                        // Re-authenticate silently without password
                                        CustomUserDetails userDetails = CustomUserDetails.build(user);
                                        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                                        userDetails,
                                                        null, userDetails.getAuthorities());

                                        String newJwt = tokenProvider.generateAccessToken(auth);
                                        RefreshToken newRefreshToken = createRefreshToken(user.getId());

                                        return AuthResponse.builder()
                                                        .accessToken(newJwt)
                                                        .refreshToken(newRefreshToken.getId())
                                                        .expiresIn(900000L)
                                                        .user(enrichUserDto(user))
                                                        .build();
                                })
                                .orElseThrow(() -> new RuntimeException(
                                                "Refresh token is not in database or expired!"));
        }

        @Override
        public void sendOtp(OtpRequest request) {
                // Search by email to verify user existence
                User user = userRepository.findByEmail(request.getEmail())
                                .orElseThrow(() -> new ResourceNotFoundException("User", "email", request.getEmail()));

                // Generate 6 digit OTP
                String otp = String.format("%06d", new Random().nextInt(999999));

                // Save to InMemory Cache instead of Redis!
                otpCache.put(OTP_PREFIX + request.getEmail(), otp);

                // Send OTP via EmailService
                emailService.sendOtpEmail(user.getEmail(), otp);
        }

        @Override
        public AuthResponse verifyOtp(OtpVerifyRequest request) {
                String cachedOtp = otpCache.get(OTP_PREFIX + request.getEmail());

                if (cachedOtp == null || !cachedOtp.equals(request.getOtp())) {
                        throw new RuntimeException("Invalid or expired OTP");
                }

                // OTP Valid - authenticate user
                User user = userRepository.findByEmail(request.getEmail())
                                .orElseThrow(() -> new ResourceNotFoundException("User", "email", request.getEmail()));

                // Do not invalidate here! We must keep it alive for the final /reset-password
                // endpoint.

                CustomUserDetails userDetails = CustomUserDetails.build(user);
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(userDetails, null,
                                userDetails.getAuthorities());

                String jwt = tokenProvider.generateAccessToken(auth);
                RefreshToken refreshToken = createRefreshToken(user.getId());

                return AuthResponse.builder()
                                .accessToken(jwt)
                                .refreshToken(refreshToken.getId())
                                .expiresIn(900000L)
                                .user(userMapper.toDto(user))
                                .build();
        }

        @Override
        public void resetPassword(ResetPasswordRequest request) {
                String cachedOtp = otpCache.get(OTP_PREFIX + request.getEmail());

                if (cachedOtp == null || !cachedOtp.equals(request.getOtp())) {
                        throw new RuntimeException("Invalid or expired OTP");
                }

                User user = userRepository.findByEmail(request.getEmail())
                                .orElseThrow(() -> new ResourceNotFoundException("User", "email", request.getEmail()));

                user.setPassword(passwordEncoder.encode(request.getNewPassword()));
                userRepository.save(user);

                otpCache.remove(OTP_PREFIX + request.getEmail()); // invalidate once used
        }

        @Override
        public void logout(String userId) {
                refreshTokenRepository.deleteByUserId(UUID.fromString(userId));
        }

        private RefreshToken createRefreshToken(UUID userId) {
                RefreshToken refreshToken = RefreshToken.builder()
                                .id(UUID.randomUUID().toString())
                                .userId(userId)
                                .expiration(refreshTokenDurationSec)
                                .build();

                return refreshTokenRepository.save(refreshToken);
        }
}
