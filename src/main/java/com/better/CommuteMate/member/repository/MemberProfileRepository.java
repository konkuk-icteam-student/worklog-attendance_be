package com.better.CommuteMate.member.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.better.CommuteMate.member.entity.MemberProfile;

public interface MemberProfileRepository extends JpaRepository<MemberProfile, Long> {
}
