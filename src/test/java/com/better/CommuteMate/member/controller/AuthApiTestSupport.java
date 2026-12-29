package com.better.CommuteMate.member.controller;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
abstract class AuthApiTestSupport {

    static final String EMAIL = "newcomer@konkuk.ac.kr";
    static final String PASSWORD = "password1592";

    /** 하위 테스트 클래스가 앱 컨텍스트를 같이 쓰므로, 클래스마다 재시작하지 않고 한 번만 띄운다. */
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    static {
        POSTGRES.start();
    }

    @MockitoBean
    JavaMailSenderImpl mailSender;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PasswordEncoder passwordEncoder;

    MockMvc mockMvc;
    Long organizationId;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbcTemplate.update("DELETE FROM email_verification_code");
        jdbcTemplate.update("DELETE FROM password_reset_token");
        jdbcTemplate.update("DELETE FROM member");
        jdbcTemplate.update("DELETE FROM organization");
        organizationId = jdbcTemplate.queryForObject(
                "INSERT INTO organization (name, created_at) VALUES ('정보운영팀', now()) RETURNING organization_id",
                Long.class);
    }

    ResultActions postJson(String path, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/auth" + path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    void insertMember(String approvalStatus) {
        jdbcTemplate.update("""
                INSERT INTO member (organization_id, email, password, name, role, approval_status, created_at, updated_at)
                VALUES (?, ?, ?, '홍길동', 'STUDENT', ?, now(), now())
                """, organizationId, EMAIL, passwordEncoder.encode(PASSWORD), approvalStatus);
    }
}
