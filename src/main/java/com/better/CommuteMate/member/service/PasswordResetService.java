package com.better.CommuteMate.member.service;

import java.time.Instant;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.controller.dto.request.ResetPasswordRequest;
import com.better.CommuteMate.member.entity.Member;
import com.better.CommuteMate.member.entity.PasswordResetToken;
import com.better.CommuteMate.member.exception.MemberErrorCode;
import com.better.CommuteMate.member.repository.PasswordResetTokenRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class PasswordResetService {

    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;

    /** 이전 비밀번호로 로그인해 둔 기기에서 계속 재발급받지 못하도록 refreshToken도 지운다. */
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findWithLockByTokenHash(PasswordResetToken.createHash(request.token()))
                .orElseThrow(() -> new DomainException(MemberErrorCode.PASSWORD_RESET_TOKEN_INVALID));
        resetToken.use(Instant.now());

        Member member = resetToken.getMember();
        member.changePassword(passwordEncoder.encode(request.newPassword()));
        member.removeRefreshToken();
    }
}
