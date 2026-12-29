package com.better.CommuteMate.member.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.better.CommuteMate.member.entity.Member;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);

    boolean existsByEmail(String email);
}
