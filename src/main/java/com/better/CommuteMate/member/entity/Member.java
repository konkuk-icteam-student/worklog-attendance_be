package com.better.CommuteMate.member.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.UpdateTimestamp;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 바뀐 컬럼만 저장한다. 로그인과 비밀번호 재설정이 겹쳐도 로그인이 이전 비밀번호로 되돌려 쓰지 않게 한다.
@DynamicUpdate
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long memberId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(length = 100, nullable = false)
    private String email;

    @Column(length = 255, nullable = false)
    private String password;

    @Column(length = 50, nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private MemberRole role;

    @Column(length = 512)
    private String refreshToken;

    @Enumerated(EnumType.STRING)
    @Column(length = 30, nullable = false)
    private ApprovalStatus approvalStatus;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    /** 가입 신청한 학생을 만든다. 관리자가 승인하기 전까지 로그인할 수 없다. */
    public static Member createPendingStudent(
            Organization organization,
            String email,
            String encodedPassword,
            String name
    ) {
        Member member = new Member();
        member.organization = organization;
        member.email = email;
        member.password = encodedPassword;
        member.name = name.strip();
        member.role = MemberRole.STUDENT;
        member.approvalStatus = ApprovalStatus.PENDING;
        return member;
    }

    public boolean isApproved() {
        return approvalStatus == ApprovalStatus.APPROVED;
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void changeRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    /** 마지막으로 발급한 refreshToken인지 확인한다. 이미 재발급했거나 로그아웃했으면 false다. */
    public boolean hasRefreshToken(String refreshToken) {
        return this.refreshToken != null && this.refreshToken.equals(refreshToken);
    }

    public void removeRefreshToken() {
        this.refreshToken = null;
    }
}
