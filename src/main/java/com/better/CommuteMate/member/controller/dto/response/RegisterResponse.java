package com.better.CommuteMate.member.controller.dto.response;

import com.better.CommuteMate.member.entity.Member;

public record RegisterResponse(Long memberId, String email, String name) {

    public static RegisterResponse from(Member member) {
        return new RegisterResponse(member.getMemberId(), member.getEmail(), member.getName());
    }
}
