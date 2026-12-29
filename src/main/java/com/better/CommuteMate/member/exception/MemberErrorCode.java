package com.better.CommuteMate.member.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.ErrorCode;
import com.better.CommuteMate.member.entity.SchoolEmail;

@Getter
@RequiredArgsConstructor
public enum MemberErrorCode implements ErrorCode {
    NOT_SCHOOL_EMAIL(HttpStatus.BAD_REQUEST, SchoolEmail.INVALID_MESSAGE),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "이미 가입된 메일입니다."),
    VERIFICATION_EMAIL_NOT_SENT(HttpStatus.INTERNAL_SERVER_ERROR,
            "인증번호 메일을 보내지 못했습니다. 잠시 후 다시 시도해 주세요."),
    VERIFICATION_RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "잠시 후 다시 시도해 주세요."),
    VERIFICATION_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증번호가 맞지 않습니다."),
    VERIFICATION_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "인증번호를 다시 받아 주세요."),
    VERIFICATION_CODE_EXPIRED(HttpStatus.GONE, "인증번호가 만료되었습니다. 다시 받아 주세요."),
    VERIFICATION_ATTEMPTS_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS,
            "인증번호를 여러 번 틀렸습니다. 다시 받아 주세요."),
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "메일 인증을 다시 해 주세요."),
    ORGANIZATION_NOT_FOUND(HttpStatus.NOT_FOUND, "근무 부서를 찾을 수 없습니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 틀렸습니다."),
    REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."),
    PASSWORD_RESET_TOKEN_INVALID(HttpStatus.BAD_REQUEST,
            "사용할 수 없는 링크입니다. 관리자에게 비밀번호 초기화를 다시 요청해 주세요."),
    PASSWORD_RESET_TOKEN_EXPIRED(HttpStatus.GONE,
            "링크가 만료되었습니다. 관리자에게 비밀번호 초기화를 다시 요청해 주세요."),
    APPROVAL_PENDING(HttpStatus.FORBIDDEN, "가입 승인을 기다리고 있습니다.");

    private final HttpStatus status;
    private final String message;
}
