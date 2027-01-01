package com.billing.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.billing.gateway.security.TenantClaimValidator;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(GatewaySecurityTest.TestJwtConfig.class)
class GatewaySecurityTest {

    private static final String TEST_ISSUER = "http://localhost:8180/realms/billing";
    private static final AtomicReference<String> CAPTURED_TENANT_HEADER = new AtomicReference<>();
    private static final AtomicReference<String> CAPTURED_AUTH_HEADER = new AtomicReference<>();
    private static HttpServer downstream;

    @LocalServerPort
    int port;

    @Autowired
    TestJwtConfig jwtConfig;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void registerDownstream(DynamicPropertyRegistry registry) throws IOException {
        downstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        downstream.createContext("/api/tenants/me", exchange -> {
            CAPTURED_TENANT_HEADER.set(exchange.getRequestHeaders().getFirst("X-Tenant-Id"));
            CAPTURED_AUTH_HEADER.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{\"id\":\"tenant-alpha\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        downstream.start();
        registry.add("TENANT_SERVICE_URL", () -> "http://127.0.0.1:" + downstream.getAddress().getPort());
    }

    @AfterAll
    static void stopDownstream() {
        if (downstream != null) {
            downstream.stop(0);
        }
    }

    @Test
    void rejectsRequestWithoutBearerToken() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/tenants/me"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }

    @Test
    void rejectsTokenMissingTenantIdClaim() throws Exception {
        String token = jwtConfig.mintToken("user-1", null, List.of("MEMBER"));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/tenants/me"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void forwardsAuthorizationAndStripsUntrustedTenantHeader() throws Exception {
        CAPTURED_TENANT_HEADER.set("sentinel");
        CAPTURED_AUTH_HEADER.set(null);
        String token = jwtConfig.mintToken("user-1", "tenant-alpha", List.of("ORG_ADMIN"));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + "/api/tenants/me"))
                .header("Authorization", "Bearer " + token)
                .header("X-Tenant-Id", "tenant-other")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(CAPTURED_TENANT_HEADER.get()).isNull();
        assertThat(CAPTURED_AUTH_HEADER.get()).isEqualTo("Bearer " + token);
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
        ReactiveJwtDecoder testReactiveJwtDecoder() {
            NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withPublicKey(publicKey).build();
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
