package br.com.cuiudo.desafio.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Centraliza a criação dos cookies de autenticação e logout. */
@Component
public class AuthCookieManager {

    private final String cookieName;
    private final boolean secure;
    private final String sameSite;

    public AuthCookieManager(
            @Value("${app.auth.cookie-name:cuiudo_access_token}") String cookieName,
            @Value("${app.auth.cookie-secure:false}") boolean secure,
            @Value("${app.auth.cookie-same-site:Lax}") String sameSite) {
        this.cookieName = cookieName;
        this.secure = secure;
        this.sameSite = sameSite;
    }

    public ResponseCookie createAuthCookie(String jwt, long maxAgeSeconds) {
        return baseCookie(jwt)
                .maxAge(maxAgeSeconds)
                .build();
    }

    public ResponseCookie createLogoutCookie() {
        return baseCookie("")
                .maxAge(0)
                .build();
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie(String value) {
        return ResponseCookie.from(cookieName, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path("/");
    }

    public String getCookieName() {
        return cookieName;
    }
}
