package com.socle.auth.config;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Limite les tentatives de connexion locale, par application et par identifiant.
 *
 * <p>Le compteur vit en memoire : il est donc remis a zero au redemarrage et n'est pas partage
 * entre plusieurs instances. C'est suffisant pour freiner une attaque par force brute sur un
 * deploiement a instance unique, qui est le mode de fonctionnement prevu. Un deploiement en
 * plusieurs exemplaires demanderait un compteur partage.
 */
@Component
public class LoginRateLimiter {

    private final AuthServerProperties properties;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public LoginRateLimiter(AuthServerProperties properties) {
        this.properties = properties;
    }

    /** Renvoie vrai si une tentative supplementaire est autorisee pour cette cle. */
    public boolean tryAcquire(String key) {
        purgeIfLarge();
        Window window = windows.compute(key, (ignored, existing) ->
            existing == null || existing.isExpired() ? new Window(properties.getLoginWindow()) : existing);
        return window.attempts().incrementAndGet() <= properties.getLoginMaxAttempts();
    }

    /** Efface le compteur apres une connexion reussie. */
    public void reset(String key) {
        windows.remove(key);
    }

    private void purgeIfLarge() {
        if (windows.size() > 10_000) {
            windows.values().removeIf(Window::isExpired);
        }
    }

    private record Window(Instant expiresAt, AtomicInteger attempts) {
        Window(Duration duration) {
            this(Instant.now().plus(duration), new AtomicInteger());
        }

        boolean isExpired() {
            return Instant.now().isAfter(expiresAt);
        }
    }
}
