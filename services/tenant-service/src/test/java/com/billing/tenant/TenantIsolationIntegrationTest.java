package com.billing.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import com.billing.tenant.security.TenantClaimValidator;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Import(TenantIsolationIntegrationTest.TestJwtConfig.class)
class TenantIsolationIntegrationTest {

    private static final String TEST_ISSUER = "http://localhost:8180/realms/billing";
    private static final String TENANT_PRIMARY = "tenant-alpha";
    private static final String TENANT_OTHER = "tenant-other";
    private static final String PRIMARY_ADMIN_SUB = "aaaaaaaa-0000-4000-8000-000000000001";
    private static final String PRIMARY_MEMBER_SUB = "aaaaaaaa-0000-4000-8000-000000000002";
    private static final String OTHER_ADMIN_SUB = "bbbbbbbb-0000-4000-8000-000000000001";
    private static final String OTHER_ADMIN_MEMBER_ID = "bbbbbbbb-0000-4000-8000-000000000011";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @LocalServerPort
    int port;

    @Autowired
    TestJwtConfig jwtConfig;

    @Autowired
    JsonMapper jsonMapper;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void seedTestTenants() {
        jdbcTemplate.update("""
                INSERT INTO tenants (id, name, plan_tier, status)
                VALUES (?, ?, 'PRO', 'ACTIVE'), (?, ?, 'FREE', 'ACTIVE')
                ON CONFLICT (id) DO NOTHING
                """, TENANT_PRIMARY, "Alpha Corp", TENANT_OTHER, "Other Corp");

        jdbcTemplate.update("""
                INSERT INTO tenant_members (id, tenant_id, user_subject, email, display_name, role)
                VALUES
                    ('aaaaaaaa-0000-4000-8000-000000000011', ?, ?, 'admin@alpha.test', 'Alpha Admin', 'ORG_ADMIN'),
                    ('aaaaaaaa-0000-4000-8000-000000000012', ?, ?, 'member@alpha.test', 'Alpha Member', 'MEMBER'),
                    (?::uuid, ?, ?, 'admin@other.test', 'Other Admin', 'ORG_ADMIN')
                ON CONFLICT DO NOTHING
                """,
                TENANT_PRIMARY, PRIMARY_ADMIN_SUB,
                TENANT_PRIMARY, PRIMARY_MEMBER_SUB,
                OTHER_ADMIN_MEMBER_ID, TENANT_OTHER, OTHER_ADMIN_SUB);
    }

    @Test
    void primaryTokenReadsOnlyOwnTenantAndMembers() throws Exception {
        String token = jwtConfig.mintToken(PRIMARY_ADMIN_SUB, TENANT_PRIMARY, List.of("ORG_ADMIN"));

        HttpResponse<String> tenantRes = get("/api/tenants/me", token, null);
        assertThat(tenantRes.statusCode()).isEqualTo(200);
        JsonNode tenant = jsonMapper.readTree(tenantRes.body());
        assertThat(tenant.get("id").asString()).isEqualTo(TENANT_PRIMARY);
        assertThat(tenant.get("planTier").asString()).isEqualTo("PRO");

        HttpResponse<String> membersRes = get("/api/tenants/me/members", token, null);
        assertThat(membersRes.statusCode()).isEqualTo(200);
        JsonNode members = jsonMapper.readTree(membersRes.body());
        assertThat(members).hasSizeGreaterThanOrEqualTo(2);
        for (JsonNode member : members) {
            assertThat(member.get("tenantId").asString()).isEqualTo(TENANT_PRIMARY);
        }
    }

    @Test
    void primaryTokenCannotReadOtherTenantById() throws Exception {
        String token = jwtConfig.mintToken(PRIMARY_ADMIN_SUB, TENANT_PRIMARY, List.of("ORG_ADMIN"));

        HttpResponse<String> response = get("/api/tenants/" + TENANT_OTHER, token, null);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode problem = jsonMapper.readTree(response.body());
        assertThat(problem.get("status").asInt()).isEqualTo(403);
    }

    @Test
    void primaryTokenCannotReadOtherTenantMemberById() throws Exception {
        String token = jwtConfig.mintToken(PRIMARY_ADMIN_SUB, TENANT_PRIMARY, List.of("ORG_ADMIN"));

        HttpResponse<String> response = get("/api/tenants/me/members/" + OTHER_ADMIN_MEMBER_ID, token, null);

        assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void ignoresSpoofedTenantHeaderAndScopesToJwtClaim() throws Exception {
        String token = jwtConfig.mintToken(PRIMARY_MEMBER_SUB, TENANT_PRIMARY, List.of("MEMBER"));

        HttpResponse<String> response = get("/api/tenants/me", token, TENANT_OTHER);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode tenant = jsonMapper.readTree(response.body());
        assertThat(tenant.get("id").asString()).isEqualTo(TENANT_PRIMARY);
    }

    @Test
    void rejectsTokenMissingTenantIdClaim() throws Exception {
        String token = jwtConfig.mintToken(PRIMARY_ADMIN_SUB, null, List.of("ORG_ADMIN"));

        HttpResponse<String> response = get("/api/tenants/me", token, TENANT_PRIMARY);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    @Test
    void memberRoleCannotAddTenantMember() throws Exception {
        String token = jwtConfig.mintToken(PRIMARY_MEMBER_SUB, TENANT_PRIMARY, List.of("MEMBER"));
        String body = """
                {"email":"blocked@alpha.test","displayName":"Blocked User","role":"MEMBER"}
                """;

        HttpResponse<String> response = post("/api/tenants/me/members", token, body);

        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void orgAdminCreatesMemberScopedToOwnTenantAndRejectsDuplicateEmail() throws Exception {
        String email = "invite-" + UUID.randomUUID() + "@alpha.test";
        String primaryAdmin = jwtConfig.mintToken(PRIMARY_ADMIN_SUB, TENANT_PRIMARY, List.of("ORG_ADMIN"));
        String otherAdmin = jwtConfig.mintToken(OTHER_ADMIN_SUB, TENANT_OTHER, List.of("ORG_ADMIN"));
        String body = """
                {"email":"%s","displayName":"New Member","role":"BILLING_MANAGER"}
                """.formatted(email);

        HttpResponse<String> createdRes = post("/api/tenants/me/members", primaryAdmin, body);
        assertThat(createdRes.statusCode()).isEqualTo(201);
        JsonNode created = jsonMapper.readTree(createdRes.body());
        assertThat(created.get("tenantId").asString()).isEqualTo(TENANT_PRIMARY);

        HttpResponse<String> duplicateRes = post("/api/tenants/me/members", primaryAdmin, body);
        assertThat(duplicateRes.statusCode()).isEqualTo(409);

        HttpResponse<String> otherLookup = get("/api/tenants/me/members/" + created.get("id").asString(), otherAdmin, null);
        assertThat(otherLookup.statusCode()).isEqualTo(404);
    }

    private HttpResponse<String> get(String path, String bearerToken, String spoofedTenantHeader) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + bearerToken)
                .GET();
        if (spoofedTenantHeader != null) {
            builder.header("X-Tenant-Id", spoofedTenantHeader);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String bearerToken, String jsonBody) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + bearerToken)
                .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @TestConfiguration
    static class TestJwtConfig {

        private final RSAPublicKey publicKey;
        private final RSAPrivateKey privateKey;

        TestJwtConfig() throws NoSuchAlgorithmException {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            this.publicKey = (RSAPublicKey) pair.getPublic();
            this.privateKey = (RSAPrivateKey) pair.getPrivate();
        }

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey).build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefaultWithIssuer(TEST_ISSUER),
                    new TenantClaimValidator()));
            return decoder;
        }

        String mintToken(String subject, String tenantId, List<String> roles) throws JOSEException {
            Instant now = Instant.now();
            JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                    .issuer(TEST_ISSUER)
                    .subject(subject)
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(now.plusSeconds(300)))
                    .claim("realm_access", Map.of("roles", roles));
            if (tenantId != null) {
                claims.claim("tenant_id", tenantId);
            }
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
            jwt.sign(new RSASSASigner(privateKey));
            return jwt.serialize();
        }
    }
}
