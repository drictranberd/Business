package com.socle.auth.service;

import com.socle.auth.config.AuthServerProperties;
import com.socle.auth.domain.AuthSession;
import com.socle.auth.repository.AuthSessionRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cycle de vie des sessions : creation, validation, revocation, purge.
 *
 * <p>Le jeton en clair n'est renvoye qu'une seule fois, au moment de la creation, pour etre
 * pose en cookie. La base ne contient que son empreinte.
 */
@Service
public class SessionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AuthSessionRepository repository;
    private final AuthServerProperties properties;

    public SessionService(AuthSessionRepository repository, AuthServerProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    /**
     * Cree une session et renvoie le jeton en clair, a poser en cookie.
     */
    @Transactional
    public String createSession(String email, String firstName, String lastName, String identityProvider) {
        String token = generateToken();
        Instant now = Instant.now();

        AuthSession session = new AuthSession();
        session.setTokenHash(hash(token));
        session.setUserEmail(email);
        session.setUserFirstName(firstName);
        session.setUserLastName(lastName);
        session.setIdentityProvider(identityProvider);
        session.setCreatedAt(now);
        session.setLastAccessAt(now);
        session.setExpiresAt(now.plus(properties.getSessionTtl()));

        repository.save(session);
        return token;
    }

    /**
     * Renvoie la session correspondant au jeton si elle est valide, en rafraichissant sa date
     * de dernier acces. Une session expiree est supprimee au passage.
     */
    @Transactional
    public Optional<AuthSession> validate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<AuthSession> found = repository.findByTokenHash(hash(token));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        AuthSession session = found.get();
        if (session.isExpired()) {
            repository.delete(session);
            return Optional.empty();
        }
        session.setLastAccessAt(Instant.now());
        return Optional.of(session);
    }

    @Transactional
    public void revoke(String token) {
        if (token != null && !token.isBlank()) {
            repository.deleteByTokenHash(hash(token));
        }
    }

    /** Revoque toutes les sessions d'un utilisateur, par exemple apres desactivation du compte. */
    @Transactional
    public int revokeAllForUser(String email) {
        return repository.deleteAllForUser(email);
    }

    /** Supprime chaque nuit les sessions expirees pour eviter que la table ne grossisse sans fin. */
    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purgeExpired() {
        int deleted = repository.deleteExpired(Instant.now());
        if (deleted > 0) {
            LOGGER.info("Purge des sessions expirees : {} supprimee(s)", deleted);
        }
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible sur cette JVM", e);
        }
    }
}
