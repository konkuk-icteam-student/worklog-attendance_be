package com.better.CommuteMate.member.controller.dto.request;

/** 명세의 오류 메시지가 공통 입력 오류와 달라서 메일 검증은 Service에서 한다. */
public record SendVerificationCodeRequest(String email) {
}
