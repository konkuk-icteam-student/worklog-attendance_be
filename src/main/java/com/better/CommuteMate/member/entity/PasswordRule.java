package com.better.CommuteMate.member.entity;

/** 회원가입과 비밀번호 재설정이 같이 쓰는 비밀번호 규칙 */
public final class PasswordRule {

    /** bcrypt는 72바이트까지만 받으므로 1바이트 문자(영문, 숫자, 기호)만 허용한다. */
    public static final String REGEX = "(?=.*[A-Za-z])(?=.*[0-9])[ -~]{8,64}";
    public static final String INVALID_MESSAGE = "영문과 숫자를 섞어 8자 이상으로 정해 주세요.";

    private PasswordRule() {
    }
}
