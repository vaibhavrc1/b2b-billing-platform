package com.billing.tenant.repository;

import com.billing.tenant.domain.TenantMemberEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantMemberRepository extends JpaRepository<TenantMemberEntity, UUID> {

    List<TenantMemberEntity> findAllByTenantIdOrderByCreatedAtAscEmailAsc(String tenantId);

    Optional<TenantMemberEntity> findByIdAndTenantId(UUID id, String tenantId);

    boolean existsByTenantIdAndEmailIgnoreCase(String tenantId, String email);
}
