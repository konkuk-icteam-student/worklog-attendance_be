package com.better.CommuteMate.member.controller.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record VerifyCodeRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        String email,

        @NotNull(message = "인증번호는 숫자 6자리입니다.")
        @Pattern(regexp = "[0-9]{6}", message = "인증번호는 숫자 6자리입니다.")
        String code
) {
}
