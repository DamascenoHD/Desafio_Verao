package br.com.cuiudo.desafio.security;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import br.com.cuiudo.desafio.domain.UserAccount;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;

@Component
public class JwtTokenProvider {

    private final String configuredSecret;
    private final long expirationMinutes;
    private SecretKey signingKey;

    public JwtTokenProvider(
            @Value("${JWT_SECRET:}") String configuredSecret,
            @Value("${JWT_EXPIRATION_MINUTES:480}") long expirationMinutes) {
        this.configuredSecret = configuredSecret;
        this.expirationMinutes = expirationMinutes;
    }

    @PostConstruct
    void initializeKey() {
        if (configuredSecret == null || configuredSecret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET é obrigatório e deve estar codificado em Base64.");
        }
        final byte[] secretBytes;
        try {
            secretBytes = Decoders.BASE64.decode(configuredSecret.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("JWT_SECRET deve ser uma chave Base64 válida.", exception);
        }
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET deve possuir no mínimo 32 bytes após decodificação Base64.");
        }
        if (expirationMinutes <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION_MINUTES deve ser maior que zero.");
        }
        this.signingKey = Keys.hmacShaKeyFor(secretBytes);
    }

    public String generateToken(UserAccount user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(expirationMinutes * 60);
        return Jwts.builder()
                .subject(user.username())
                .claim("userId", user.id())
                .claim("username", user.username())
                .claim("displayName", user.displayName())
                .claim("role", user.role())
                .claim("status", user.status())
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public TokenClaims parseToken(String token) {
        Jws<Claims> parsed = Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token);
        Claims claims = parsed.getPayload();
        Number userId = claims.get("userId", Number.class);
        String username = claims.get("username", String.class);
        String role = claims.get("role", String.class);
        String status = claims.get("status", String.class);
        if (claims.getSubject() == null || username == null || userId == null || role == null || status == null
                || !claims.getSubject().equals(username)) {
            throw new IllegalArgumentException("Token JWT sem os claims obrigatórios de identificação e perfil.");
        }
        return new TokenClaims(username, userId.longValue(), role, status);
    }

    public record TokenClaims(String username, Long userId, String role, String status) {
    }
}
