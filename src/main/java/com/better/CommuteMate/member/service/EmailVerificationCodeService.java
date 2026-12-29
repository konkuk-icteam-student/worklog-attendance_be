package com.better.CommuteMate.member.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.entity.EmailVerificationCode;
import com.better.CommuteMate.member.entity.SchoolEmail;
import com.better.CommuteMate.member.exception.MemberErrorCode;
import com.better.CommuteMate.member.repository.EmailVerificationCodeRepository;
import com.better.CommuteMate.member.repository.MemberRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class EmailVerificationCodeService {

    private static final int CODE_BOUND = 1_000_000;

    private final EmailVerificationCodeRepository emailVerificationCodeRepository;
    private final MemberRepository memberRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public String createCode(String email) {
        if (memberRepository.existsByEmail(email)) {
            throw new DomainException(MemberErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        String code = "%06d".formatted(secureRandom.nextInt(CODE_BOUND));
        Instant now = Instant.now();
        int savedCount = emailVerificationCodeRepository.saveNewCode(
                email,
                code,
                now.plus(EmailVerificationCode.VALIDITY),
                now,
                now.minus(EmailVerificationCode.RESEND_INTERVAL)
        );
        if (savedCount == 0) {
            throw createResendTooSoonException(email, now);
        }
        return code;
    }

    private DomainException createResendTooSoonException(String email, Instant now) {
        return emailVerificationCodeRepository.findByEmail(email)
                .map(verificationCode -> verificationCode.calculateResendWaitSeconds(now))
                .map(waitSeconds -> new DomainException(
                        MemberErrorCode.VERIFICATION_RESEND_TOO_SOON,
                        waitSeconds + "초 후에 다시 시도해주세요.",
                        Map.of("retryAfterSeconds", waitSeconds)))
                // 그사이 메일 발송 실패로 행이 지워졌으면 바로 다시 받을 수 있어 남은 초가 없다.
                .orElseGet(() -> new DomainException(MemberErrorCode.VERIFICATION_RESEND_TOO_SOON));
    }

    /** 메일로 보내지 못한 번호를 지워, 발송 간격을 기다리지 않고 바로 다시 받을 수 있게 한다. */
    public void removeUnsentCode(String email, String code) {
        emailVerificationCodeRepository.deleteByEmailAndCode(email, code);
    }

    /** 틀린 횟수는 예외를 던져도 저장되어야 하므로 롤백하지 않는다. */
    @Transactional(noRollbackFor = DomainException.class)
    public void verifyCode(String email, String code) {
        emailVerificationCodeRepository.findWithLockByEmail(SchoolEmail.normalize(email))
                .orElseThrow(() -> new DomainException(MemberErrorCode.VERIFICATION_CODE_NOT_FOUND))
                .verify(code, Instant.now());
    }

    /** 인증을 마친 메일인지 확인하고, 한 번만 쓸 수 있게 인증 기록을 지운다. */
    public void removeVerifiedCode(String email) {
        EmailVerificationCode verificationCode = emailVerificationCodeRepository.findWithLockByEmail(email)
                .filter(EmailVerificationCode::isVerified)
                .orElseThrow(() -> new DomainException(MemberErrorCode.EMAIL_NOT_VERIFIED));
        emailVerificationCodeRepository.delete(verificationCode);
    }
}
