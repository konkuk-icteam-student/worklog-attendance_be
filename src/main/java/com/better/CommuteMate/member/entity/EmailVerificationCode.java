package com.better.CommuteMate.member.entity;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.exception.MemberErrorCode;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmailVerificationCode {

    public static final Duration VALIDITY = Duration.ofMinutes(5);
    /** 같은 메일로 다시 보낼 수 있을 때까지의 간격 */
    public static final Duration RESEND_INTERVAL = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPT_COUNT = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long emailVerificationCodeId;

    @Column(length = 100, nullable = false)
    private String email;

    @Column(length = 6, nullable = false)
    private String code;

    @Column(nullable = false)
    private int attemptCount;

    @Column(name = "is_verified", nullable = false)
    private boolean verified;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt;

    /** 다시 보낼 수 있을 때까지 남은 초. 1초가 안 남았어도 1로 올린다. */
    public long calculateResendWaitSeconds(Instant now) {
        long waitMillis = Duration.between(now, createdAt.plus(RESEND_INTERVAL)).toMillis();
        long waitSeconds = (waitMillis + 999) / 1000;
        return Math.max(1, Math.min(waitSeconds, RESEND_INTERVAL.toSeconds()));
    }

    /** 번호가 맞으면 인증 완료로 바꾼다. 틀리면 실패 횟수를 올리고 예외를 던진다. */
    public void verify(String inputCode, Instant now) {
        if (verified) {
            throw new DomainException(MemberErrorCode.VERIFICATION_CODE_NOT_FOUND);
        }
        if (attemptCount >= MAX_ATTEMPT_COUNT) {
            throw new DomainException(MemberErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
        }
        if (!now.isBefore(expiresAt)) {
            throw new DomainException(MemberErrorCode.VERIFICATION_CODE_EXPIRED);
        }
        if (!code.equals(inputCode)) {
            attemptCount++;
            throw new DomainException(attemptCount >= MAX_ATTEMPT_COUNT
                    ? MemberErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED
                    : MemberErrorCode.VERIFICATION_CODE_MISMATCH);
        }
        verified = true;
    }
}
