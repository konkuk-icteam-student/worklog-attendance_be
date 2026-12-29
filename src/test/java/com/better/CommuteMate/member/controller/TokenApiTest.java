package com.better.CommuteMate.member.controller;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TokenApiTest extends AuthApiTestSupport {

    private String accessToken;
    private String refreshToken;

    @BeforeEach
    void loginApprovedMember() throws Exception {
        insertMember("APPROVED");
        String body = login();
        accessToken = JsonPath.read(body, "$.details.accessToken");
        refreshToken = JsonPath.read(body, "$.details.refreshToken");
    }

    @Test
    @DisplayName("refreshToken으로 재발급하면 새 토큰 두 개를 반환하고 새 accessToken으로 인증된다")
    void refresh_whenRefreshTokenIsValid_returnsNewTokens() throws Exception {
        String body = postWithToken("/refresh", refreshToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.message").value("토큰 재발급 성공"))
                .andExpect(jsonPath("$.details.length()").value(4))
                .andExpect(jsonPath("$.details.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();

        String newAccessToken = JsonPath.read(body, "$.details.accessToken");
        String newRefreshToken = JsonPath.read(body, "$.details.refreshToken");
        String expiresAt = JsonPath.read(body, "$.details.expiresAt");
        assertThat(newAccessToken).isNotEqualTo(accessToken);
        assertThat(newRefreshToken).isNotEqualTo(refreshToken).isEqualTo(findSavedRefreshToken());
        assertThat(expiresAt).endsWith("+09:00");
        assertThat(OffsetDateTime.parse(expiresAt))
                .isCloseTo(OffsetDateTime.now(ZoneOffset.UTC).plusHours(1), within(Duration.ofMinutes(1)));
        // 인증을 통과하면 없는 경로라서 404가 된다.
        mockMvc.perform(get("/api/v1/not-existing").header("Authorization", "Bearer " + newAccessToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("이미 재발급에 쓴 refreshToken은 401을 반환하고 새 토큰은 계속 쓸 수 있다")
    void refresh_whenTokenWasAlreadyRotated_returnsUnauthorized() throws Exception {
        postWithToken("/refresh", refreshToken).andExpect(status().isOk());
        String newRefreshToken = findSavedRefreshToken();

        expectLoginRequired(postWithToken("/refresh", refreshToken));

        postWithToken("/refresh", newRefreshToken).andExpect(status().isOk());
    }

    @Test
    @DisplayName("토큰이 없거나 위조됐거나 accessToken이면 401을 반환한다")
    void refresh_whenTokenIsNotValidRefreshToken_returnsUnauthorized() throws Exception {
        expectLoginRequired(mockMvc.perform(post("/api/v1/auth/refresh")));
        expectLoginRequired(postWithToken("/refresh", ""));
        expectLoginRequired(postWithToken("/refresh", "invalid.token.value"));
        expectLoginRequired(postWithToken("/refresh", accessToken));
    }

    @Test
    @DisplayName("만료된 refreshToken은 저장된 값과 같아도 401을 반환한다")
    void refresh_whenTokenIsExpired_returnsUnauthorized(@Autowired JwtEncoder jwtEncoder) throws Exception {
        Long memberId = jdbcTemplate.queryForObject("SELECT member_id FROM member", Long.class);
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(memberId.toString())
                .issuedAt(now.minus(Duration.ofDays(8)))
                .expiresAt(now.minus(Duration.ofDays(1)))
                .claim("token_type", "refresh")
                .build();
        String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        jdbcTemplate.update("UPDATE member SET refresh_token = ?", expiredToken);

        expectLoginRequired(postWithToken("/refresh", expiredToken));
    }

    @Test
    @DisplayName("같은 refreshToken으로 동시에 재발급해도 한 번만 성공한다")
    void refresh_whenRequestedConcurrently_succeedsOnlyOnce() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int request = 0; request < 8; request++) {
            futures.add(executor.submit(
                    () -> postWithToken("/refresh", refreshToken).andReturn().getResponse().getStatus()));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        executor.shutdown();

        assertThat(statuses).containsOnly(200, 401).containsOnlyOnce(200);
    }

    @Test
    @DisplayName("로그아웃하면 refreshToken이 지워져 재발급할 수 없고, 다시 로그아웃해도 성공한다")
    void logout_whenLoggedIn_removesRefreshToken() throws Exception {
        postWithToken("/logout", accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.message").value("로그아웃되었습니다."));

        assertThat(findSavedRefreshToken()).isNull();
        expectLoginRequired(postWithToken("/refresh", refreshToken));
        postWithToken("/logout", accessToken).andExpect(status().isOk());
    }

    @Test
    @DisplayName("accessToken 없이 로그아웃하면 401을 반환하고 refreshToken을 지우지 않는다")
    void logout_whenAccessTokenIsMissing_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout")).andExpect(status().isUnauthorized());
        postWithToken("/logout", refreshToken).andExpect(status().isUnauthorized());

        assertThat(findSavedRefreshToken()).isEqualTo(refreshToken);
    }

    private String login() throws Exception {
        return postJson("/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions postWithToken(String path, String token) throws Exception {
        return mockMvc.perform(post("/api/v1/auth" + path).header("Authorization", "Bearer " + token));
    }

    private void expectLoginRequired(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.message").value("다시 로그인해 주세요."));
    }

    private String findSavedRefreshToken() {
        return jdbcTemplate.queryForObject("SELECT refresh_token FROM member", String.class);
    }
}
