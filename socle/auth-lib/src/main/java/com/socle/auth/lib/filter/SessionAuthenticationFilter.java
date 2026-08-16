package com.socle.auth.lib.filter;

import com.socle.auth.lib.client.AuthClient;
import com.socle.auth.lib.config.AuthProperties;
import com.socle.auth.lib.model.UserSession;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Extrait le jeton de session du cookie, le fait valider par le service d'authentification,
 * puis remplit le SecurityContext.
 *
 * <p>En cas d'echec le filtre laisse simplement passer sans authentifier : c'est la chaine
 * Spring Security qui decide ensuite (typiquement {@code anyRequest().authenticated()}).
 */
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final AuthClient client;
    private final AuthProperties properties;

    public SessionAuthenticationFilter(AuthClient client, AuthProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = extractSessionToken(request);
            if (token != null) {
                client.validateSession(token).ifPresent(this::populateSecurityContext);
            }
        }
        filterChain.doFilter(request, response);
    }

    private String extractSessionToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (properties.getCookieName().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void populateSecurityContext(UserSession session) {
        List<SimpleGrantedAuthority> authorities = session.backRightsCodes().stream()
            .map(code -> new SimpleGrantedAuthority("RIGHT_" + code))
            .toList();

        var authentication = new UsernamePasswordAuthenticationToken(session, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
