package com.better.CommuteMate.global.security;

import java.util.Optional;

import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

/** JwtDecoder 빈은 API 인증용 하나만 있어야 하므로, refreshToken용 디코더는 빈으로 등록하지 않고 여기에 둔다. */
@Component
public class RefreshTokenReader {

    private final JwtDecoder refreshTokenDecoder;

    public RefreshTokenReader(JwtProperties properties) {
        this.refreshTokenDecoder = JwtConfig.createDecoder(properties, TokenProvider.REFRESH_TYPE);
    }

    /** 서명, 만료, 토큰 종류가 모두 맞을 때만 회원 ID를 반환한다. */
    public Optional<Long> findMemberId(String refreshToken) {
        try {
            return Optional.of(Long.valueOf(refreshTokenDecoder.decode(refreshToken).getSubject()));
        } catch (JwtException exception) {
            return Optional.empty();
        }
    }
}
