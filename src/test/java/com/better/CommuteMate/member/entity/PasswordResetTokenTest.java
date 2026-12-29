package com.better.CommuteMate.member.entity;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.exception.MemberErrorCode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordResetTokenTest {

    private static final Instant EXPIRES_AT = Instant.parse("2026-12-30T00:00:00Z");

    @Test
    @DisplayName("만료 직전에 토큰을 쓰면 사용 시각이 기록된다")
    void use_whenJustBeforeExpiration_recordsUsedAt() {
        PasswordResetToken token = createToken();
        Instant now = EXPIRES_AT.minusMillis(1);

        token.use(now);

        assertThat(token.getUsedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("만료 시각이 되면 토큰을 쓸 수 없고 사용 시각도 기록되지 않는다")
    void use_whenExpirationIsReached_throwsExpired() {
        PasswordResetToken token = createToken();

        assertThatThrownBy(() -> token.use(EXPIRES_AT))
                .isInstanceOf(DomainException.class)
                .extracting("errorCode").isEqualTo(MemberErrorCode.PASSWORD_RESET_TOKEN_EXPIRED);
        assertThat(token.getUsedAt()).isNull();
    }

    @Test
    @DisplayName("이미 쓴 토큰을 다시 쓰면 만료 여부와 관계없이 잘못된 링크로 거절한다")
    void use_whenAlreadyUsed_throwsInvalid() {
        PasswordResetToken token = createToken();
        Instant firstUsedAt = EXPIRES_AT.minusSeconds(60);
        token.use(firstUsedAt);

        for (Instant now : new Instant[]{firstUsedAt.plusSeconds(1), EXPIRES_AT.plusSeconds(1)}) {
            assertThatThrownBy(() -> token.use(now))
                    .isInstanceOf(DomainException.class)
                    .extracting("errorCode").isEqualTo(MemberErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }
        assertThat(token.getUsedAt()).isEqualTo(firstUsedAt);
    }

    @Test
    @DisplayName("토큰 원문으로 해시를 만들면 SHA-256 소문자 16진수가 된다")
    void createHash_whenTokenIsGiven_returnsSha256Hex() {
        // SHA-256 표준 문서(FIPS 180-2)에 나온 "abc"의 해시
        assertThat(PasswordResetToken.createHash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    /** 토큰 발급은 아직 구현되지 않아 생성 메서드가 없으므로 필드를 직접 채운다. */
    private PasswordResetToken createToken() {
        PasswordResetToken token = new PasswordResetToken();
        ReflectionTestUtils.setField(token, "expiresAt", EXPIRES_AT);
        return token;
    }
}
