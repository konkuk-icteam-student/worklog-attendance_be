package com.better.CommuteMate.member.controller.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.better.CommuteMate.member.entity.SchoolEmail;

public record RegisterRequest(
        @NotNull(message = SchoolEmail.INVALID_MESSAGE)
        @Pattern(regexp = SchoolEmail.REGEX, message = SchoolEmail.INVALID_MESSAGE)
        String email,

        // bcrypt는 72바이트까지만 받으므로 1바이트 문자(영문, 숫자, 기호)만 허용한다.
        @NotNull(message = PASSWORD_MESSAGE)
        @Pattern(regexp = "(?=.*[A-Za-z])(?=.*[0-9])[ -~]{8,64}", message = PASSWORD_MESSAGE)
        String password,

        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(max = 50, message = "이름은 50자까지 입력할 수 있습니다.")
        String name,

        @NotNull(message = STUDENT_ID_MESSAGE)
        @Pattern(regexp = "[0-9]{9}", message = STUDENT_ID_MESSAGE)
        String studentId,

        @NotBlank(message = "학과를 입력해 주세요.")
        @Size(max = 100, message = "학과는 100자까지 입력할 수 있습니다.")
        String department,

        // 5는 화면의 "5학년 이상"이다.
        @NotNull(message = GRADE_MESSAGE)
        @Min(value = 1, message = GRADE_MESSAGE)
        @Max(value = 5, message = GRADE_MESSAGE)
        Integer grade,

        @NotNull(message = PHONE_NUMBER_MESSAGE)
        @Pattern(regexp = "010-[0-9]{4}-[0-9]{4}", message = PHONE_NUMBER_MESSAGE)
        String phoneNumber,

        @NotNull(message = "근무 부서를 골라 주세요.")
        Long organizationId
) {
    private static final String PASSWORD_MESSAGE = "영문과 숫자를 섞어 8자 이상으로 정해 주세요.";
    private static final String STUDENT_ID_MESSAGE = "학번은 숫자 9자리로 입력해 주세요.";
    private static final String GRADE_MESSAGE = "학년을 골라 주세요.";
    private static final String PHONE_NUMBER_MESSAGE = "연락처 형식이 올바르지 않아요.";
}
