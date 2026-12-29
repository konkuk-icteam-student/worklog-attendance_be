package com.better.CommuteMate.member.entity;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.exception.MemberErrorCode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailVerificationCodeTest {

    private static final Instant SENT_AT = Instant.parse("2026-12-30T00:00:00Z");
    private static final Instant EXPIRES_AT = SENT_AT.plus(EmailVerificationCode.VALIDITY);
    private static final String CODE = "123456";
    private static final String WRONG_CODE = "000000";

    private EmailVerificationCode verificationCode;

    /** 저장은 Repository의 SQL이 맡아 생성 메서드가 없으므로 필드를 직접 채운다. */
    @BeforeEach
    void setUp() {
        verificationCode = new EmailVerificationCode();
        ReflectionTestUtils.setField(verificationCode, "code", CODE);
        ReflectionTestUtils.setField(verificationCode, "createdAt", SENT_AT);
        ReflectionTestUtils.setField(verificationCode, "expiresAt", EXPIRES_AT);
    }

    @Test
    @DisplayName("만료 직전에 맞는 번호를 넣으면 인증된다")
    void verify_whenCodeMatchesJustBeforeExpiration_marksVerified() {
        verificationCode.verify(CODE, EXPIRES_AT.minusMillis(1));

        assertThat(verificationCode.isVerified()).isTrue();
        assertThat(verificationCode.getAttemptCount()).isZero();
    }

    @Test
    @DisplayName("만료 시각이 되면 맞는 번호도 거절하고 실패 횟수는 올리지 않는다")
    void verify_whenExpirationIsReached_throwsExpired() {
        expectFailure(CODE, EXPIRES_AT, MemberErrorCode.VERIFICATION_CODE_EXPIRED);

        assertThat(verificationCode.isVerified()).isFalse();
        assertThat(verificationCode.getAttemptCount()).isZero();
    }

    @Test
    @DisplayName("4번 틀려도 5번째에 맞는 번호를 넣으면 인증된다")
    void verify_whenCodeMatchesAfterFourFailures_marksVerified() {
        failTimes(4);

        verificationCode.verify(CODE, SENT_AT);

        assertThat(verificationCode.isVerified()).isTrue();
    }

    @Test
    @DisplayName("5번째로 틀리면 횟수 초과가 되고 그 뒤로는 맞는 번호도 거절한다")
    void verify_whenFailedFiveTimes_throwsAttemptsExceeded() {
        failTimes(4);

        expectFailure(WRONG_CODE, SENT_AT, MemberErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
        expectFailure(CODE, SENT_AT, MemberErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);

        assertThat(verificationCode.isVerified()).isFalse();
        assertThat(verificationCode.getAttemptCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("이미 인증에 쓴 번호를 다시 넣으면 받은 번호가 없는 것으로 거절한다")
    void verify_whenAlreadyVerified_throwsNotFound() {
        verificationCode.verify(CODE, SENT_AT);

        expectFailure(CODE, SENT_AT, MemberErrorCode.VERIFICATION_CODE_NOT_FOUND);
    }

    @ParameterizedTest
    @CsvSource({
            "0, 60",
            "20000, 40",
            "20001, 40",
            "59000, 1",
            "59999, 1",
            "60000, 1",
            "-5000, 60"
    })
    @DisplayName("발송 후 지난 시간으로 남은 초를 계산하면 올림해서 1초에서 60초 사이로 반환한다")
    void calculateResendWaitSeconds_whenTimePassed_returnsRoundedUpSeconds(long elapsedMillis, long expectedSeconds) {
        assertThat(verificationCode.calculateResendWaitSeconds(SENT_AT.plusMillis(elapsedMillis)))
                .isEqualTo(expectedSeconds);
    }

    private void failTimes(int count) {
        for (int attempt = 0; attempt < count; attempt++) {
            expectFailure(WRONG_CODE, SENT_AT, MemberErrorCode.VERIFICATION_CODE_MISMATCH);
        }
    }

    private void expectFailure(String inputCode, Instant now, MemberErrorCode errorCode) {
        assertThatThrownBy(() -> verificationCode.verify(inputCode, now))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }
}
