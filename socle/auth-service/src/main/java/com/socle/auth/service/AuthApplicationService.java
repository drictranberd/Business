package com.socle.auth.service;

import com.socle.auth.domain.AuthApplication;
import com.socle.auth.repository.AuthApplicationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Acces a la configuration des applications declarees.
 */
@Service
public class AuthApplicationService {

    private final AuthApplicationRepository repository;
    private final PasswordEncoder passwordEncoder;

    public AuthApplicationService(AuthApplicationRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AuthApplication requireByCode(String code) {
        return repository.findByCode(code)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Application inconnue : " + code));
    }

    /**
     * Verifie la cle de service presentee par un back metier.
     * La comparaison passe par l'encodeur, la base ne contient qu'une empreinte.
     */
    @Transactional(readOnly = true)
    public boolean matchesServiceKey(AuthApplication application, String presentedKey) {
        if (presentedKey == null || presentedKey.isBlank() || application.getServiceKeyHash() == null) {
            return false;
        }
        return passwordEncoder.matches(presentedKey, application.getServiceKeyHash());
    }
}
