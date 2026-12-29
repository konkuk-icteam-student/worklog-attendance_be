package com.better.CommuteMate.member.controller.dto.response;

import java.time.OffsetDateTime;

import com.better.CommuteMate.global.security.IssuedToken;

/** expiresAt은 accessToken의 만료 시각이다. */
public record TokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        OffsetDateTime expiresAt
) {
    public static TokenResponse of(IssuedToken accessToken, IssuedToken refreshToken) {
        return new TokenResponse(
                accessToken.value(),
                refreshToken.value(),
                LoginResponse.TOKEN_TYPE,
                accessToken.expiresAt().atZone(LoginResponse.SEOUL).toOffsetDateTime()
        );
    }
}
