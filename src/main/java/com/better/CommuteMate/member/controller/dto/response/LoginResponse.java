package com.better.CommuteMate.member.controller.dto.response;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import com.better.CommuteMate.global.security.IssuedToken;
import com.better.CommuteMate.member.entity.Member;
import com.better.CommuteMate.member.entity.MemberRole;
import com.better.CommuteMate.member.entity.Organization;

/** expiresAt은 accessToken의 만료 시각이다. */
public record LoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        OffsetDateTime expiresAt,
        Long memberId,
        String name,
        String email,
        MemberRole role,
        Long organizationId,
        String organizationName
) {
    private static final String TOKEN_TYPE = "Bearer";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static LoginResponse of(Member member, IssuedToken accessToken, IssuedToken refreshToken) {
        Organization organization = member.getOrganization();
        return new LoginResponse(
                accessToken.value(),
                refreshToken.value(),
                TOKEN_TYPE,
                accessToken.expiresAt().atZone(SEOUL).toOffsetDateTime(),
                member.getMemberId(),
                member.getName(),
                member.getEmail(),
                member.getRole(),
                organization.getOrganizationId(),
                organization.getName()
        );
    }
}
