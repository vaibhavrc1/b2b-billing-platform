package com.billing.tenant.service;

import com.billing.tenant.api.AddMemberRequest;
import com.billing.tenant.api.DuplicateMemberException;
import com.billing.tenant.api.ResourceNotFoundException;
import com.billing.tenant.api.TenantMemberResponse;
import com.billing.tenant.api.TenantResponse;
import com.billing.tenant.domain.TenantMemberEntity;
import com.billing.tenant.repository.TenantMemberRepository;
import com.billing.tenant.repository.TenantRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantQueryService {

    private final TenantRepository tenantRepository;
    private final TenantMemberRepository memberRepository;

    public TenantQueryService(
            TenantRepository tenantRepository,
            TenantMemberRepository memberRepository) {
        this.tenantRepository = tenantRepository;
        this.memberRepository = memberRepository;
    }

    @Transactional(readOnly = true)
    public TenantResponse getTenant(String tenantId) {
        return tenantRepository.findById(tenantId)
                .map(TenantResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));
    }

    @Transactional(readOnly = true)
    public List<TenantMemberResponse> listMembers(String tenantId) {
        return memberRepository.findAllByTenantIdOrderByCreatedAtAscEmailAsc(tenantId).stream()
                .map(TenantMemberResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TenantMemberResponse getMember(String tenantId, UUID memberId) {
        return memberRepository.findByIdAndTenantId(memberId, tenantId)
                .map(TenantMemberResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
    }

    @Transactional
    public TenantMemberResponse addMember(String tenantId, AddMemberRequest request) {
        if (!tenantRepository.existsById(tenantId)) {
            throw new ResourceNotFoundException("Tenant not found");
        }
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (memberRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, normalizedEmail)) {
            throw new DuplicateMemberException("A member with this email already belongs to the tenant");
        }

        TenantMemberEntity member = new TenantMemberEntity(
                UUID.randomUUID(),
                tenantId,
                null,
                normalizedEmail,
                request.displayName().trim(),
                request.role(),
                Instant.now());
        return TenantMemberResponse.from(memberRepository.save(member));
    }
}
