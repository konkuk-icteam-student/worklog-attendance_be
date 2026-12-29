package com.better.CommuteMate.member.entity;

import java.util.Locale;
import java.util.regex.Pattern;

/** 학교 메일 규칙. 같은 메일로 두 번 가입하지 못하게 소문자로 통일해서 쓴다. */
public final class SchoolEmail {

    public static final String REGEX = "[A-Za-z0-9._-]{1,80}@[Kk][Oo][Nn][Kk][Uu][Kk]\\.[Aa][Cc]\\.[Kk][Rr]";
    public static final String INVALID_MESSAGE = "학교 메일만 사용할 수 있습니다.";

    private static final Pattern PATTERN = Pattern.compile(REGEX);

    private SchoolEmail() {
    }

    public static boolean isValid(String email) {
        return email != null && PATTERN.matcher(email).matches();
    }

    public static String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
