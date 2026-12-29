package com.better.CommuteMate.member.controller.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import com.better.CommuteMate.member.entity.PasswordRule;

public record ResetPasswordRequest(
        @NotBlank(message = "메일로 받은 링크로 다시 들어와 주세요.")
        String token,

        @NotNull(message = PasswordRule.INVALID_MESSAGE)
        @Pattern(regexp = PasswordRule.REGEX, message = PasswordRule.INVALID_MESSAGE)
        String newPassword
) {
}
