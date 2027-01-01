package com.billing.tenant.security;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;

public record TenantPrincipal(String subject, String tenantId, Set<String> roles) {

    public static TenantPrincipal from(Jwt jwt) {
        String tenantId = jwt.getClaimAsString(TenantClaimValidator.TENANT_ID_CLAIM);
        if (tenantId == null || tenantId.isBlank()) {
            throw new AccessDeniedException("Missing required tenant_id claim");
        }
        return new TenantPrincipal(jwt.getSubject(), tenantId, extractRoles(jwt));
    }

    public static Set<String> extractRoles(Jwt jwt) {
        Object realmAccess = jwt.getClaim("realm_access");
        if (!(realmAccess instanceof Map<?, ?> realmAccessMap)) {
            return Collections.emptySet();
        }
        Object rawRoles = realmAccessMap.get("roles");
        if (!(rawRoles instanceof Collection<?> roleItems)) {
            return Collections.emptySet();
        }
        Set<String> roles = new LinkedHashSet<>();
        for (Object item : roleItems) {
            if (item instanceof String role && !role.isBlank()) {
                roles.add(role);
            }
        }
        return Collections.unmodifiableSet(roles);
    }
}
