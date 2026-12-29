package com.better.CommuteMate.member.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.better.CommuteMate.global.error.DomainException;
import com.better.CommuteMate.member.controller.dto.response.OrganizationSummaryResponse;
import com.better.CommuteMate.member.entity.Organization;
import com.better.CommuteMate.member.exception.MemberErrorCode;
import com.better.CommuteMate.member.repository.OrganizationRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganizationService {

    private final OrganizationRepository organizationRepository;

    public List<OrganizationSummaryResponse> findOrganizations() {
        return organizationRepository.findAllByOrderByOrganizationIdAsc().stream()
                .map(OrganizationSummaryResponse::from)
                .toList();
    }

    public Organization loadOrganization(Long organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new DomainException(MemberErrorCode.ORGANIZATION_NOT_FOUND));
    }
}
