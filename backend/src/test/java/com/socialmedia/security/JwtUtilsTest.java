package com.socialmedia.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.*;

class JwtUtilsTest {

    private static final String VALID_SECRET = "unit-test-secret-key-at-least-32-bytes-long!!";

    private JwtUtils createJwtUtils(String secret, long expirationMs) {
        JwtUtils utils = new JwtUtils();
        ReflectionTestUtils.setField(utils, "jwtSecret", secret);
        ReflectionTestUtils.setField(utils, "jwtExpirationMs", expirationMs);
        utils.init();
        return utils;
    }

    @Test
    void generateAndParseValidToken() {
        JwtUtils jwtUtils = createJwtUtils(VALID_SECRET, 60_000L);
        String token = jwtUtils.generateJwtToken("alice@example.com");

        assertThat(jwtUtils.validateJwtToken(token)).isTrue();
        assertThat(jwtUtils.getUserIdFromJwtToken(token)).isEqualTo("alice@example.com");
    }

    @Test
    void rejectShortSecretOnInit() {
        JwtUtils utils = new JwtUtils();
        ReflectionTestUtils.setField(utils, "jwtSecret", "too-short");
        ReflectionTestUtils.setField(utils, "jwtExpirationMs", 60_000L);

        assertThatThrownBy(utils::init)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    @Test
    void rejectExpiredMalformedBlankAndWrongKeyTokens() {
        JwtUtils jwtUtils = createJwtUtils(VALID_SECRET, 60_000L);

        assertThat(jwtUtils.validateJwtToken(null)).isFalse();
        assertThat(jwtUtils.validateJwtToken("")).isFalse();
        assertThat(jwtUtils.validateJwtToken("not-a-jwt")).isFalse();

        String expired = Jwts.builder()
                .setSubject("alice@example.com")
                .setIssuedAt(new Date(System.currentTimeMillis() - 120_000))
                .setExpiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(VALID_SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
        assertThat(jwtUtils.validateJwtToken(expired)).isFalse();

        JwtUtils otherSigner = createJwtUtils("another-completely-different-secret-32-bytes!", 60_000L);
        String wrongKeyToken = otherSigner.generateJwtToken("alice@example.com");
        assertThat(jwtUtils.validateJwtToken(wrongKeyToken)).isFalse();
    }
}
