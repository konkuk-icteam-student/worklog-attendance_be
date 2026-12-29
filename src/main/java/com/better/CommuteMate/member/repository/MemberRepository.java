package com.better.CommuteMate.member.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.better.CommuteMate.member.entity.Member;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);

    /** 같은 refreshToken으로 동시에 재발급하거나 로그아웃해도 하나씩 처리되도록 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Member> findWithLockByMemberId(Long memberId);

    boolean existsByEmail(String email);
}
