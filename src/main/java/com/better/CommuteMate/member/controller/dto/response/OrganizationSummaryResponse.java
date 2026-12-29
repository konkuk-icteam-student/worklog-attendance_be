package com.better.CommuteMate.member.controller.dto.response;

import com.better.CommuteMate.member.entity.Organization;

public record OrganizationSummaryResponse(Long organizationId, String name) {

    public static OrganizationSummaryResponse from(Organization organization) {
        return new OrganizationSummaryResponse(organization.getOrganizationId(), organization.getName());
    }
}
