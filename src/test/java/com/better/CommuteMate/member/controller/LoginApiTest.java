package com.better.CommuteMate.member.controller;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginApiTest extends AuthApiTestSupport {

    private static final String PROTECTED_PATH = "/api/v1/not-existing";

    @Test
    @DisplayName("승인된 회원이 로그인하면 토큰과 회원 정보를 반환하고 refreshToken을 저장한다")
    void login_whenMemberIsApproved_returnsTokens() throws Exception {
        insertMember("APPROVED");

        String body = login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.message").value("로그인 성공"))
                .andExpect(jsonPath("$.details.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.details.memberId").isNumber())
                .andExpect(jsonPath("$.details.name").value("홍길동"))
                .andExpect(jsonPath("$.details.email").value(EMAIL))
                .andExpect(jsonPath("$.details.role").value("STUDENT"))
                .andExpect(jsonPath("$.details.organizationId").value(organizationId))
                .andExpect(jsonPath("$.details.organizationName").value("정보운영팀"))
                .andReturn().getResponse().getContentAsString();

        String expiresAt = JsonPath.read(body, "$.details.expiresAt");
        assertThat(expiresAt).endsWith("+09:00");
        assertThat(OffsetDateTime.parse(expiresAt))
                .isCloseTo(OffsetDateTime.now(ZoneOffset.UTC).plusHours(1), within(Duration.ofMinutes(1)));
        String refreshToken = JsonPath.read(body, "$.details.refreshToken");
        assertThat(jdbcTemplate.queryForObject("SELECT refresh_token FROM member", String.class))
                .isEqualTo(refreshToken);
    }

    @Test
    @DisplayName("accessToken으로는 인증되지만 refreshToken이나 토큰 없이는 401을 반환한다")
    void authenticate_whenTokenTypeDiffers_acceptsOnlyAccessToken() throws Exception {
        insertMember("APPROVED");
        String body = login(EMAIL, PASSWORD).andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(body, "$.details.accessToken");
        String refreshToken = JsonPath.read(body, "$.details.refreshToken");

        // 인증을 통과하면 없는 경로라서 404가 된다.
        mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false));
        mockMvc.perform(get(PROTECTED_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("인증이 필요합니다."));
    }

    @Test
    @DisplayName("잘못된 토큰이 헤더에 남아 있어도 다시 로그인할 수 있다")
    void login_whenInvalidTokenIsAttached_succeeds() throws Exception {
        insertMember("APPROVED");

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("Authorization", "Bearer invalid.token.value")
                        .contentType("application/json")
                        .content(createBody(EMAIL, PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("메일이 없거나 비밀번호가 틀리면 같은 메시지로 401을 반환한다")
    void login_whenCredentialsAreWrong_returnsUnauthorized() throws Exception {
        insertMember("PENDING");

        login("nobody@konkuk.ac.kr", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 틀렸습니다."));
        login(EMAIL, "wrong1234")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 틀렸습니다."));
    }

    @Test
    @DisplayName("승인 대기 중인 회원이 로그인하면 403을 반환한다")
    void login_whenApprovalIsPending_returnsForbidden() throws Exception {
        insertMember("PENDING");

        login(EMAIL, PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("가입 승인을 기다리고 있습니다."));
    }

    @Test
    @DisplayName("메일 형식이 아니면 필드 메시지와 함께 400을 반환한다")
    void login_whenEmailIsMalformed_returnsBadRequest() throws Exception {
        login("gildong", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력값이 올바르지 않습니다."))
                .andExpect(jsonPath("$.details.email").value("이메일 형식이 아닙니다."));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/login", createBody(email, password));
    }

    private String createBody(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }
}
