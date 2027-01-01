package com.billing.tenant.api;

import com.billing.tenant.domain.PlanTier;
import com.billing.tenant.domain.TenantEntity;
import com.billing.tenant.domain.TenantStatus;
import java.time.Instant;

public record TenantResponse(
        String id,
        String name,
        PlanTier planTier,
        TenantStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static TenantResponse from(TenantEntity entity) {
        return new TenantResponse(
                entity.getId(),
                entity.getName(),
                entity.getPlanTier(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}
