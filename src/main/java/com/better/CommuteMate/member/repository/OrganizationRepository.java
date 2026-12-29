package com.better.CommuteMate.member.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.better.CommuteMate.member.entity.Organization;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    List<Organization> findAllByOrderByOrganizationIdAsc();
}
