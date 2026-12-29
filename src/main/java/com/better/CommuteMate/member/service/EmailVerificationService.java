package com.better.CommuteMate.member.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.controller.dto.response.VerificationCodeResponse;
import com.better.CommuteMate.member.entity.EmailVerificationCode;
import com.better.CommuteMate.member.entity.SchoolEmail;
import com.better.CommuteMate.member.exception.MemberErrorCode;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final EmailVerificationCodeService emailVerificationCodeService;
    private final VerificationMailSender verificationMailSender;

    /** 메일 서버를 기다리는 동안 DB 연결을 잡고 있지 않도록 트랜잭션 밖에서 메일을 보낸다. */
    public VerificationCodeResponse sendCode(String email) {
        if (!SchoolEmail.isValid(email)) {
            throw new DomainException(MemberErrorCode.NOT_SCHOOL_EMAIL,
                    Map.of("email", SchoolEmail.INVALID_MESSAGE));
        }
        String normalizedEmail = SchoolEmail.normalize(email);
        String code = emailVerificationCodeService.createCode(normalizedEmail);
        try {
            verificationMailSender.sendCode(normalizedEmail, code);
        } catch (DomainException exception) {
            emailVerificationCodeService.removeUnsentCode(normalizedEmail, code);
            throw exception;
        }
        return new VerificationCodeResponse(EmailVerificationCode.VALIDITY.toSeconds());
    }
}
