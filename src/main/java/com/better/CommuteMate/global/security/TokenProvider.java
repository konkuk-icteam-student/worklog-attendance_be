package com.better.CommuteMate.global.security;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TokenProvider {

    public static final String ROLE_CLAIM = "role";
    static final String TOKEN_TYPE_CLAIM = "token_type";
    static final String ACCESS_TYPE = "access";
    private static final String REFRESH_TYPE = "refresh";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;

    public IssuedToken createAccessToken(Long memberId, String role) {
        return createToken(memberId, role, ACCESS_TYPE, properties.accessExpiration());
    }

    public IssuedToken createRefreshToken(Long memberId, String role) {
        return createToken(memberId, role, REFRESH_TYPE, properties.refreshExpiration());
    }

    private IssuedToken createToken(Long memberId, String role, String type, Duration validity) {
        Instant issuedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = issuedAt.plus(validity);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                // 같은 초에 두 번 발급해도 서로 다른 토큰이 되게 한다.
                .id(UUID.randomUUID().toString())
                .subject(memberId.toString())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(ROLE_CLAIM, role)
                .claim(TOKEN_TYPE_CLAIM, type)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(value, expiresAt);
    }
}
