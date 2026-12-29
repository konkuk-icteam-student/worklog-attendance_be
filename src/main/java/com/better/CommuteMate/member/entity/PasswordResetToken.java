package com.better.CommuteMate.member.entity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import org.hibernate.annotations.CreationTimestamp;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.exception.MemberErrorCode;

/** 메일 링크에 넣는 1회용 토큰. DB가 유출돼도 링크를 만들 수 없도록 원문 대신 해시만 저장한다. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long passwordResetTokenId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(length = 64, nullable = false)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;

    /** 아직 쓰지 않았으면 null이다. */
    private Instant usedAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** 토큰 원문의 SHA-256 해시를 소문자 16진수 64자로 만든다. 토큰을 발급할 때도 이 값을 저장해야 한다. */
    public static String createHash(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    /** 토큰을 쓴 것으로 표시한다. 이미 썼거나 만료됐으면 예외를 던진다. */
    public void use(Instant now) {
        if (usedAt != null) {
            throw new DomainException(MemberErrorCode.PASSWORD_RESET_TOKEN_INVALID);
        }
        if (!now.isBefore(expiresAt)) {
            throw new DomainException(MemberErrorCode.PASSWORD_RESET_TOKEN_EXPIRED);
        }
        usedAt = now;
    }
}
