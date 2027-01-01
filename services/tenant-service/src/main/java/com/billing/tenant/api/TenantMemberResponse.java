package com.billing.tenant.api;

import com.billing.tenant.domain.TenantMemberEntity;
import com.billing.tenant.domain.TenantRole;
import java.time.Instant;
import java.util.UUID;

public record TenantMemberResponse(
        UUID id,
        String tenantId,
        String userSubject,
        String email,
        String displayName,
        TenantRole role,
        Instant createdAt) {

    public static TenantMemberResponse from(TenantMemberEntity entity) {
        return new TenantMemberResponse(
                entity.getId(),
                entity.getTenantId(),
                entity.getUserSubject(),
                entity.getEmail(),
                entity.getDisplayName(),
                entity.getRole(),
                entity.getCreatedAt());
    }
}
