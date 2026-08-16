package com.socle.auth.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Pose et retire le cookie de session.
 *
 * <p>Le cookie est {@code HttpOnly} : le JavaScript du front ne peut pas le lire, ce qui limite
 * la portee d'une injection de script. {@code SameSite=Lax} laisse passer le retour de redirection
 * du fournisseur d'identite tout en bloquant les requetes inter-sites.
 */
@Component
public class SessionCookie {

    private final AuthServerProperties properties;

    public SessionCookie(AuthServerProperties properties) {
        this.properties = properties;
    }

    public void write(HttpServletResponse response, String token) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(properties.getCookieName(), token)
            .httpOnly(true)
            .secure(properties.isCookieSecure())
            .sameSite("Lax")
            .path("/")
            .maxAge(properties.getSessionTtl());

        if (properties.getCookieDomain() != null && !properties.getCookieDomain().isBlank()) {
            builder.domain(properties.getCookieDomain());
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    public void clear(HttpServletResponse response) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(properties.getCookieName(), "")
            .httpOnly(true)
            .secure(properties.isCookieSecure())
            .sameSite("Lax")
            .path("/")
            .maxAge(0);

        if (properties.getCookieDomain() != null && !properties.getCookieDomain().isBlank()) {
            builder.domain(properties.getCookieDomain());
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    public String name() {
        return properties.getCookieName();
    }
}
