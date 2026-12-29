package com.better.CommuteMate.global.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** accessToken으로 인증된 회원. Controller에서 @AuthenticationPrincipal로 받는다. */
public record LoginMember(Long memberId) {

    public static LoginMember from(Jwt accessToken) {
        return new LoginMember(Long.valueOf(accessToken.getSubject()));
    }
}
