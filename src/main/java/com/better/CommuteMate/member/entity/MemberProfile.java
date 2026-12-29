package com.better.CommuteMate.member.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원과 1:1인 학생 정보. 회원 ID를 그대로 PK로 쓴다. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberProfile {

    @Id
    private Long memberId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @Column(length = 30)
    private String studentNumber;

    @Column(length = 100)
    private String department;

    /** 1~4. 선택하지 않았으면 null이다. */
    private Integer grade;

    @Column(length = 30)
    private String phoneNumber;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Column(nullable = false, updatable = false)
    private Long createdBy;

    @Column(nullable = false)
    private Long updatedBy;

    /** 가입하는 학생이 직접 입력한 정보로 만든다. member는 먼저 저장되어 있어야 한다. */
    public static MemberProfile createByStudent(
            Member member,
            String studentNumber,
            String department,
            Integer grade,
            String phoneNumber
    ) {
        MemberProfile profile = new MemberProfile();
        profile.member = member;
        profile.studentNumber = studentNumber;
        profile.department = department.strip();
        profile.grade = grade;
        profile.phoneNumber = phoneNumber;
        profile.createdBy = member.getMemberId();
        profile.updatedBy = member.getMemberId();
        return profile;
    }
}
