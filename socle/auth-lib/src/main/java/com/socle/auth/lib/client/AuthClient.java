package com.socle.auth.lib.client;

import com.socle.auth.lib.config.AuthProperties;
import com.socle.auth.lib.model.UserSession;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

/**
 * Appelle le service d'authentification pour valider un jeton de session.
 *
 * <p>Un cache local de courte duree evite un aller-retour reseau a chaque requete HTTP.
 * Consequence a connaitre : une deconnexion peut mettre jusqu'a {@code cache-seconds}
 * a etre prise en compte par ce back. Mettre la valeur a 0 pour une revocation immediate.
 */
public class AuthClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthClient.class);

    private final RestClient restClient;
    private final AuthProperties properties;
    private final ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public AuthClient(RestClient.Builder builder, AuthProperties properties) {
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.getBaseUrl()).build();
    }

    public Optional<UserSession> validateSession(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return Optional.empty();
        }
        CacheEntry cached = cache.get(sessionToken);
        if (cached != null && cached.isFresh()) {
            return Optional.of(cached.session());
        }
        cache.remove(sessionToken);

        try {
            UserSession session = restClient.post()
                .uri("/api/sessions/validate")
                .header("X-Service-Key", properties.getServiceKey())
                .body(Map.of("sessionToken", sessionToken, "appCode", properties.getAppCode()))
                .retrieve()
                .body(UserSession.class);

            if (session == null) {
                return Optional.empty();
            }
            if (properties.getCacheSeconds() > 0) {
                purgeIfLarge();
                cache.put(sessionToken, new CacheEntry(
                    session, Instant.now().plusSeconds(properties.getCacheSeconds())));
            }
            return Optional.of(session);
        } catch (Exception e) {
            // Session invalide, expiree, ou service d'auth injoignable : on n'authentifie pas.
            LOGGER.debug("Validation de session refusee : {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Retire du cache le jeton indique, par exemple apres une deconnexion. */
    public void evict(String sessionToken) {
        if (sessionToken != null) {
            cache.remove(sessionToken);
        }
    }

    /** Evite que le cache grossisse indefiniment si beaucoup de jetons se succedent. */
    private void purgeIfLarge() {
        if (cache.size() > 1_000) {
            cache.values().removeIf(entry -> !entry.isFresh());
        }
    }

    private record CacheEntry(UserSession session, Instant expiresAt) {
        boolean isFresh() {
            return Instant.now().isBefore(expiresAt);
        }
    }

    /** Duree de validite du cache, exposee pour les tests. */
    public Duration cacheTtl() {
        return Duration.ofSeconds(properties.getCacheSeconds());
    }
}
