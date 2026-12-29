package com.better.CommuteMate.member.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordResetApiTest extends AuthApiTestSupport {

    private static final String TOKEN = "reset-token-in-mail-link";
    private static final String NEW_PASSWORD = "newpass1234";
    private static final String INVALID_LINK_MESSAGE = "사용할 수 없는 링크입니다. 관리자에게 비밀번호 초기화를 다시 요청해 주세요.";

    @BeforeEach
    void insertMemberWithResetToken() {
        insertMember("APPROVED");
        // 해시 방식이 바뀌면 이미 보낸 링크를 못 쓰게 되므로, 앱 코드 대신 PostgreSQL로 해시를 만들어 비교한다.
        jdbcTemplate.update("""
                INSERT INTO password_reset_token (member_id, token_hash, expires_at, created_at)
                SELECT member_id, encode(sha256(convert_to(?, 'UTF8')), 'hex'), now() + interval '24 hours', now()
                FROM member
                """, TOKEN);
    }

    @Test
    @DisplayName("링크의 토큰으로 재설정하면 새 비밀번호로만 로그인되고 기존 refreshToken은 지워진다")
    void resetPassword_whenTokenIsValid_changesPassword() throws Exception {
        login(PASSWORD).andExpect(status().isOk());

        resetPassword(TOKEN, NEW_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.message").value("비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요."));

        assertThat(jdbcTemplate.queryForObject("SELECT refresh_token FROM member", String.class)).isNull();
        login(PASSWORD).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("이미 쓴 토큰이나 없는 토큰이면 400을 반환하고 비밀번호를 바꾸지 않는다")
    void resetPassword_whenTokenIsUsedOrUnknown_returnsBadRequest() throws Exception {
        resetPassword("unknown-token", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK_MESSAGE));
        resetPassword(TOKEN, NEW_PASSWORD).andExpect(status().isOk());

        resetPassword(TOKEN, "another1234")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK_MESSAGE));

        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("만료된 토큰이면 410을 반환하고 비밀번호를 바꾸지 않는다")
    void resetPassword_whenTokenIsExpired_returnsGone() throws Exception {
        jdbcTemplate.update("UPDATE password_reset_token SET expires_at = now() - interval '1 second'");

        resetPassword(TOKEN, NEW_PASSWORD)
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("링크가 만료되었습니다. 관리자에게 비밀번호 초기화를 다시 요청해 주세요."));

        login(PASSWORD).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "short1", "onlyletters", "1234567890"})
    @DisplayName("새 비밀번호가 규칙을 어기면 400을 반환하고 토큰은 다시 쓸 수 있다")
    void resetPassword_whenPasswordIsInvalid_returnsBadRequestAndKeepsToken(String password) throws Exception {
        resetPassword(TOKEN, password)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력값이 올바르지 않습니다."))
                .andExpect(jsonPath("$.details.newPassword").value("영문과 숫자를 섞어 8자 이상으로 정해 주세요."));

        resetPassword(TOKEN, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("토큰이 비었으면 필드 메시지와 함께 400을 반환한다")
    void resetPassword_whenTokenIsBlank_returnsBadRequest() throws Exception {
        resetPassword("", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.token").isNotEmpty());
    }

    @Test
    @DisplayName("같은 토큰으로 동시에 재설정해도 한 번만 성공한다")
    void resetPassword_whenRequestedConcurrently_succeedsOnlyOnce() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int request = 0; request < 8; request++) {
            futures.add(executor.submit(
                    () -> resetPassword(TOKEN, NEW_PASSWORD).andReturn().getResponse().getStatus()));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        executor.shutdown();

        assertThat(statuses).containsOnly(200, 400).containsOnlyOnce(200);
    }

    private ResultActions resetPassword(String token, String newPassword) throws Exception {
        return postJson("/password-reset", "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, newPassword));
    }

    private ResultActions login(String password) throws Exception {
        return postJson("/login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, password));
    }
}
