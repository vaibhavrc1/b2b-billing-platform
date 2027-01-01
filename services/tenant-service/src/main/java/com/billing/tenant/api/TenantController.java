package com.billing.tenant.api;

import com.billing.tenant.security.TenantPrincipal;
import com.billing.tenant.service.TenantQueryService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tenants")
public class TenantController {

    private final TenantQueryService tenantQueryService;

    public TenantController(TenantQueryService tenantQueryService) {
        this.tenantQueryService = tenantQueryService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'BILLING_MANAGER', 'MEMBER')")
    public TenantResponse currentTenant(@AuthenticationPrincipal Jwt jwt) {
        TenantPrincipal principal = TenantPrincipal.from(jwt);
        return tenantQueryService.getTenant(principal.tenantId());
    }

    @GetMapping("/{tenantId}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'BILLING_MANAGER', 'MEMBER')")
    public TenantResponse tenantById(@AuthenticationPrincipal Jwt jwt, @PathVariable String tenantId) {
        TenantPrincipal principal = TenantPrincipal.from(jwt);
        // Reject mismatches before querying so callers cannot probe whether another tenant exists.
        if (!principal.tenantId().equals(tenantId)) {
            throw new AccessDeniedException("Token tenant_id does not match requested tenant");
        }
        return tenantQueryService.getTenant(principal.tenantId());
    }

    @GetMapping("/me/members")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'BILLING_MANAGER', 'MEMBER')")
    public List<TenantMemberResponse> listMembers(@AuthenticationPrincipal Jwt jwt) {
        TenantPrincipal principal = TenantPrincipal.from(jwt);
        return tenantQueryService.listMembers(principal.tenantId());
    }

    @GetMapping("/me/members/{memberId}")
    @PreAuthorize("hasAnyRole('ORG_ADMIN', 'BILLING_MANAGER', 'MEMBER')")
    public TenantMemberResponse getMember(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID memberId) {
        TenantPrincipal principal = TenantPrincipal.from(jwt);
        return tenantQueryService.getMember(principal.tenantId(), memberId);
    }

    @PostMapping("/me/members")
    @PreAuthorize("hasRole('ORG_ADMIN')")
    public ResponseEntity<TenantMemberResponse> addMember(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AddMemberRequest request) {
        TenantPrincipal principal = TenantPrincipal.from(jwt);
        TenantMemberResponse created = tenantQueryService.addMember(principal.tenantId(), request);
        return ResponseEntity
                .created(URI.create("/api/tenants/me/members/" + created.id()))
                .body(created);
    }
}
