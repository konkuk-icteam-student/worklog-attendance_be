package com.better.CommuteMate.member.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.response.Response;
import com.better.CommuteMate.global.security.LoginMember;
import com.better.CommuteMate.member.controller.dto.request.LoginRequest;
import com.better.CommuteMate.member.controller.dto.request.RegisterRequest;
import com.better.CommuteMate.member.controller.dto.request.ResetPasswordRequest;
import com.better.CommuteMate.member.controller.dto.request.SendVerificationCodeRequest;
import com.better.CommuteMate.member.controller.dto.request.VerifyCodeRequest;
import com.better.CommuteMate.member.controller.dto.response.LoginResponse;
import com.better.CommuteMate.member.controller.dto.response.OrganizationSummaryResponse;
import com.better.CommuteMate.member.controller.dto.response.RegisterResponse;
import com.better.CommuteMate.member.controller.dto.response.TokenResponse;
import com.better.CommuteMate.member.controller.dto.response.VerificationCodeResponse;
import com.better.CommuteMate.member.service.AuthService;
import com.better.CommuteMate.member.service.EmailVerificationCodeService;
import com.better.CommuteMate.member.service.EmailVerificationService;
import com.better.CommuteMate.member.service.OrganizationService;
import com.better.CommuteMate.member.service.PasswordResetService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final EmailVerificationCodeService emailVerificationCodeService;
    private final OrganizationService organizationService;
    private final PasswordResetService passwordResetService;

    @GetMapping("/organizations")
    public ResponseEntity<Response<List<OrganizationSummaryResponse>>> findOrganizations() {
        return ResponseEntity.ok(
                Response.of(true, "근무 부서 목록 조회에 성공했습니다.", organizationService.findOrganizations()));
    }

    @PostMapping("/send-verification-code")
    public ResponseEntity<Response<VerificationCodeResponse>> sendVerificationCode(
            @RequestBody SendVerificationCodeRequest request
    ) {
        VerificationCodeResponse response = emailVerificationService.sendCode(request.email());
        return ResponseEntity.ok(Response.of(true, "인증번호를 보냈습니다.", response));
    }

    @PostMapping("/verify-code")
    public ResponseEntity<Response<Void>> verifyCode(@Valid @RequestBody VerifyCodeRequest request) {
        emailVerificationCodeService.verifyCode(request.email(), request.code());
        return ResponseEntity.ok(Response.of(true, "메일 인증이 완료되었습니다.", null));
    }

    @PostMapping("/register")
    public ResponseEntity<Response<RegisterResponse>> register(@Valid @RequestBody RegisterRequest request) {
        RegisterResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Response.of(true, "회원가입이 완료되었습니다. 관리자 승인 후 로그인할 수 있습니다.", response));
    }

    @PostMapping("/login")
    public ResponseEntity<Response<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(Response.of(true, "로그인 성공", authService.login(request)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Response<TokenResponse>> refresh(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, defaultValue = "") String authorization
    ) {
        String refreshToken = authorization.startsWith(BEARER_PREFIX)
                ? authorization.substring(BEARER_PREFIX.length())
                : "";
        return ResponseEntity.ok(Response.of(true, "토큰 재발급 성공", authService.refresh(refreshToken)));
    }

    @PostMapping("/logout")
    public ResponseEntity<Response<Void>> logout(@AuthenticationPrincipal LoginMember loginMember) {
        authService.logout(loginMember.memberId());
        return ResponseEntity.ok(Response.of(true, "로그아웃되었습니다.", null));
    }

    @PostMapping("/password-reset")
    public ResponseEntity<Response<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
        return ResponseEntity.ok(Response.of(true, "비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.", null));
    }
}
