package com.billing.gateway.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class TenantClaimValidator implements OAuth2TokenValidator<Jwt> {

    public static final String TENANT_ID_CLAIM = "tenant_id";

    private static final OAuth2Error MISSING_TENANT = new OAuth2Error(
            "invalid_token",
            "Token is missing a non-blank tenant_id claim",
            null);

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        String tenantId = token.getClaimAsString(TENANT_ID_CLAIM);
        if (tenantId == null || tenantId.isBlank()) {
            return OAuth2TokenValidatorResult.failure(MISSING_TENANT);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
