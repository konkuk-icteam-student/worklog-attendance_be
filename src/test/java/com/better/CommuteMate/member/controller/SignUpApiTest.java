package com.better.CommuteMate.member.controller;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.sql.DataSource;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.zaxxer.hikari.HikariDataSource;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SignUpApiTest extends AuthApiTestSupport {

    @Test
    @DisplayName("메일 인증을 마치고 가입하면 승인 대기 상태의 학생 계정이 생긴다")
    void register_whenEmailIsVerified_createsPendingStudent() throws Exception {
        sendCode(EMAIL)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.message").value("인증번호를 보냈습니다."))
                .andExpect(jsonPath("$.details.expiresInSeconds").value(300));
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertThat(mail.getValue().getTo()).containsExactly(EMAIL);
        assertThat(mail.getValue().getText()).contains(findCode());

        verifyCode(findCode())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("메일 인증이 완료되었습니다."));

        register(PASSWORD, organizationId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("회원가입이 완료되었습니다. 관리자 승인 후 로그인할 수 있습니다."))
                .andExpect(jsonPath("$.details.memberId").isNumber())
                .andExpect(jsonPath("$.details.email").value(EMAIL))
                .andExpect(jsonPath("$.details.name").value("이순신"))
                .andExpect(jsonPath("$.details.password").doesNotExist());

        assertThat(jdbcTemplate.queryForMap("SELECT role, approval_status FROM member"))
                .containsEntry("role", "STUDENT")
                .containsEntry("approval_status", "PENDING");
        assertThat(jdbcTemplate.queryForMap("""
                SELECT student_number, department, grade, phone_number, created_by = member_id AS is_created_by_self
                FROM member_profile"""))
                .containsEntry("student_number", "202212345")
                .containsEntry("department", "컴퓨터공학부")
                .containsEntry("grade", 2)
                .containsEntry("phone_number", "010-1234-5678")
                .containsEntry("is_created_by_self", true);
        String savedPassword = jdbcTemplate.queryForObject("SELECT password FROM member", String.class);
        assertThat(passwordEncoder.matches(PASSWORD, savedPassword)).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM email_verification_code", Long.class)).isZero();
    }

    @Test
    @DisplayName("학년을 선택하지 않아도 가입할 수 있다")
    void register_whenGradeIsNotSelected_savesNullGrade() throws Exception {
        completeVerification();

        postJson("/register", createRegisterBody(PASSWORD, organizationId).replace("\"grade\":2", "\"grade\":null"))
                .andExpect(status().isCreated());

        assertThat(jdbcTemplate.queryForObject("SELECT grade FROM member_profile", Integer.class)).isNull();
    }

    @Test
    @DisplayName("거절되어 계정이 지워진 학생은 같은 메일로 다시 가입할 수 있다")
    void register_whenRejectedMemberWasDeleted_succeedsWithSameEmail() throws Exception {
        completeVerification();
        register(PASSWORD, organizationId).andExpect(status().isCreated());
        jdbcTemplate.update("DELETE FROM member WHERE email = ?", EMAIL);

        completeVerification();
        register(PASSWORD, organizationId).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("메일 인증 없이 가입하면 403을 반환한다")
    void register_whenEmailIsNotVerified_returnsForbidden() throws Exception {
        sendCode(EMAIL);

        register(PASSWORD, organizationId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("메일 인증을 다시 해 주세요."));
    }

    @Test
    @DisplayName("없는 부서로 가입하면 404를 반환하고 메일 인증은 유지한다")
    void register_whenOrganizationDoesNotExist_returnsNotFoundAndKeepsVerification() throws Exception {
        completeVerification();

        register(PASSWORD, -1L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("근무 부서를 찾을 수 없습니다."));

        register(PASSWORD, organizationId).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("이미 가입된 메일이면 대소문자가 달라도 발송과 가입 모두 409를 반환한다")
    void signUp_whenEmailIsAlreadyRegistered_returnsConflict() throws Exception {
        insertMember("PENDING");

        sendCode(EMAIL.toUpperCase())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 가입된 메일입니다."));
        register(PASSWORD, organizationId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 가입된 메일입니다."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"short1", "onlyletters", "1234567890", "비밀번호pass1234"})
    @DisplayName("비밀번호 규칙을 어기면 필드 메시지와 함께 400을 반환한다")
    void register_whenPasswordIsInvalid_returnsBadRequest(String password) throws Exception {
        register(password, organizationId)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("입력값이 올바르지 않습니다."))
                .andExpect(jsonPath("$.details.password").value("영문과 숫자를 섞어 8자 이상으로 정해 주세요."));
    }

    @ParameterizedTest
    @CsvSource({
            "studentId, 2022123, 학번은 숫자 9자리로 입력해 주세요.",
            "studentId, 20221234a, 학번은 숫자 9자리로 입력해 주세요.",
            "studentId, , 학번은 숫자 9자리로 입력해 주세요.",
            "department, ' ', 학과를 입력해 주세요.",
            "grade, 0, 학년을 골라 주세요.",
            "grade, 5, 학년을 골라 주세요.",
            "phoneNumber, 010-1234, 연락처 형식이 올바르지 않아요.",
            "phoneNumber, , 연락처 형식이 올바르지 않아요."
    })
    @DisplayName("학생 정보가 비었거나 형식이 틀리면 그 필드의 메시지와 함께 400을 반환한다")
    void register_whenStudentInformationIsInvalid_returnsBadRequest(String field, String value, String message)
            throws Exception {
        String invalidValue = value == null ? "null" : "\"" + value + "\"";
        String body = createRegisterBody(PASSWORD, organizationId)
                .replaceFirst("\"" + field + "\":(\"[^\"]*\"|[0-9]+)", "\"" + field + "\":" + invalidValue);

        postJson("/register", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.length()").value(1))
                .andExpect(jsonPath("$.details." + field).value(message));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "gildong@gmail.com", "gildong@konkuk.ac.kr.evil.com"})
    @DisplayName("학교 메일이 아니면 인증번호를 보내지 않고 400을 반환한다")
    void sendCode_whenEmailIsNotSchoolEmail_returnsBadRequest(String email) throws Exception {
        sendCode(email)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("학교 메일만 사용할 수 있습니다."))
                .andExpect(jsonPath("$.details.email").value("학교 메일만 사용할 수 있습니다."));
    }

    @Test
    @DisplayName("인증번호 메일을 보내는 동안에는 DB 연결을 잡고 있지 않는다")
    void sendCode_whileSendingMail_doesNotHoldDatabaseConnection(@Autowired DataSource dataSource) throws Exception {
        HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);
        int[] activeConnections = {-1};
        willAnswer(invocation -> {
            activeConnections[0] = hikari.getHikariPoolMXBean().getActiveConnections();
            return null;
        }).given(mailSender).send(any(SimpleMailMessage.class));

        sendCode(EMAIL).andExpect(status().isOk());

        assertThat(activeConnections[0]).isZero();
    }

    @Test
    @DisplayName("메일 발송에 실패하면 500을 반환하고 기다리지 않고 다시 받을 수 있다")
    void sendCode_whenMailServerFails_returnsInternalServerErrorAndAllowsRetry() throws Exception {
        willThrow(new MailSendException("smtp down")).willDoNothing().given(mailSender).send(any(SimpleMailMessage.class));

        sendCode(EMAIL)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("인증번호 메일을 보내지 못했습니다. 잠시 후 다시 시도해 주세요."));

        sendCode(EMAIL).andExpect(status().isOk());
    }

    @Test
    @DisplayName("60초 안에 다시 요청하면 메일을 보내지 않고 남은 초와 함께 429를 반환하며, 먼저 받은 번호는 그대로 쓸 수 있다")
    void sendCode_whenRequestedAgainWithinInterval_returnsTooManyRequests() throws Exception {
        sendCode(EMAIL).andExpect(status().isOk());
        String firstCode = findCode();
        jdbcTemplate.update("UPDATE email_verification_code SET created_at = created_at - interval '20 seconds'");

        String body = sendCode(EMAIL)
                .andExpect(status().isTooManyRequests())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        // 테스트가 느리게 돌아도 실패하지 않도록 40초에서 조금 줄어든 값까지 허용한다.
        int waitSeconds = JsonPath.read(body, "$.details.retryAfterSeconds");
        assertThat(waitSeconds).isBetween(30, 40);
        assertThat(JsonPath.<String>read(body, "$.message")).isEqualTo(waitSeconds + "초 후에 다시 시도해주세요.");

        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
        verifyCode(firstCode).andExpect(status().isOk());
    }

    @Test
    @DisplayName("60초가 지나면 다시 받을 수 있고 다른 메일은 바로 받을 수 있다")
    void sendCode_whenIntervalPassedOrEmailDiffers_sendsMail() throws Exception {
        sendCode(EMAIL).andExpect(status().isOk());
        sendCode("another@konkuk.ac.kr").andExpect(status().isOk());

        passResendInterval();
        sendCode(EMAIL).andExpect(status().isOk());

        verify(mailSender, times(3)).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("같은 메일로 동시에 여러 번 요청해도 메일은 한 통만 보낸다")
    void sendCode_whenRequestedConcurrently_sendsOnlyOneMail() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int request = 0; request < 8; request++) {
            futures.add(executor.submit(() -> sendCode(EMAIL).andReturn().getResponse().getStatus()));
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        executor.shutdown();

        assertThat(statuses).containsOnly(200, 429).containsOnlyOnce(200);
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("인증번호를 5번 틀리면 맞는 번호도 막고, 다시 받으면 인증할 수 있다")
    void verifyCode_whenFailedFiveTimes_blocksUntilResent() throws Exception {
        sendCode(EMAIL);
        String wrongCode = findCode().equals("000000") ? "000001" : "000000";

        for (int attempt = 1; attempt <= 4; attempt++) {
            verifyCode(wrongCode)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("인증번호가 맞지 않습니다."));
        }
        verifyCode(wrongCode).andExpect(status().isTooManyRequests());
        verifyCode(findCode())
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value("인증번호를 여러 번 틀렸습니다. 다시 받아 주세요."));

        passResendInterval();
        sendCode(EMAIL);
        verifyCode(findCode()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("5분이 지난 인증번호는 410을 반환한다")
    void verifyCode_whenCodeIsExpired_returnsGone() throws Exception {
        sendCode(EMAIL);
        jdbcTemplate.update("UPDATE email_verification_code SET expires_at = now() - interval '1 second'");

        verifyCode(findCode())
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("인증번호가 만료되었습니다. 다시 받아 주세요."));
    }

    @Test
    @DisplayName("인증번호를 받지 않았으면 404, 형식이 틀리면 400을 반환한다")
    void verifyCode_whenCodeWasNotSentOrMalformed_returnsError() throws Exception {
        verifyCode("123456")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("인증번호를 다시 받아 주세요."));
        verifyCode("12a")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.code").value("인증번호는 숫자 6자리입니다."));
    }

    @Test
    @DisplayName("로그인하지 않아도 근무 부서 목록을 조회할 수 있다")
    void findOrganizations_whenAnonymous_returnsOrganizations() throws Exception {
        mockMvc.perform(get("/api/v1/auth/organizations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("근무 부서 목록 조회에 성공했습니다."))
                .andExpect(jsonPath("$.details.length()").value(1))
                .andExpect(jsonPath("$.details[0].organizationId").value(organizationId))
                .andExpect(jsonPath("$.details[0].name").value("정보운영팀"));
    }

    private void passResendInterval() {
        jdbcTemplate.update("UPDATE email_verification_code SET created_at = created_at - interval '60 seconds'");
    }

    private void completeVerification() throws Exception {
        sendCode(EMAIL).andExpect(status().isOk());
        verifyCode(findCode()).andExpect(status().isOk());
    }

    private ResultActions sendCode(String email) throws Exception {
        return postJson("/send-verification-code", "{\"email\":\"%s\"}".formatted(email));
    }

    private ResultActions verifyCode(String code) throws Exception {
        return postJson("/verify-code", "{\"email\":\"%s\",\"code\":\"%s\"}".formatted(EMAIL, code));
    }

    private ResultActions register(String password, Long organizationId) throws Exception {
        return postJson("/register", createRegisterBody(password, organizationId));
    }

    private String createRegisterBody(String password, Long organizationId) {
        return """
                {"email":"%s","password":"%s","name":"이순신","studentId":"202212345","department":"컴퓨터공학부",
                "grade":2,"phoneNumber":"010-1234-5678","organizationId":%d}
                """.formatted(EMAIL, password, organizationId);
    }

    private String findCode() {
        return jdbcTemplate.queryForObject("SELECT code FROM email_verification_code", String.class);
    }
}
