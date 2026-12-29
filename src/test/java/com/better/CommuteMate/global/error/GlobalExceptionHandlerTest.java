package com.better.CommuteMate.global.error;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.better.CommuteMate.global.response.Response;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("요청이 성공하면 기존 공통 응답 형식으로 반환한다")
    void success_whenRequested_returnsResponse() throws Exception {
        mockMvc.perform(get("/test/success"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.message").value("완료"))
                .andExpect(jsonPath("$.details.name").value("이순신"));
    }

    @Test
    @DisplayName("도메인 예외가 발생하면 오류 코드의 상태와 메시지를 반환한다")
    void error_whenDomainExceptionThrown_returnsErrorResponse() throws Exception {
        mockMvc.perform(get("/test/error"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.message").value("요청한 대상을 찾을 수 없습니다."))
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    @DisplayName("입력값 검증에 실패하면 필드별 메시지와 400을 반환한다")
    void error_whenValidationFails_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.message").value("입력값이 올바르지 않습니다."))
                .andExpect(jsonPath("$.details.name").value("이름을 입력해주세요."));
    }

    @Test
    @DisplayName("예상하지 못한 예외가 발생하면 내부 정보를 숨긴 500 응답을 반환한다")
    void error_whenUnexpectedExceptionThrown_returnsInternalServerError() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."));
    }

    record TestRequest(@NotBlank(message = "이름을 입력해주세요.") String name) {
    }

    record TestDetails(String name) {
    }

    @RestController
    static class TestController {
        @GetMapping("/test/success")
        Response<TestDetails> success() {
            return Response.of(true, "완료", new TestDetails("이순신"));
        }

        @GetMapping("/test/error")
        void error() {
            throw new DomainException(GlobalErrorCode.NOT_FOUND);
        }

        @PostMapping("/test/validation")
        void validate(@Valid @RequestBody TestRequest request) {
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("internal details");
        }
    }
}
