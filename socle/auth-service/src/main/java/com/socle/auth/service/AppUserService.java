package com.socle.auth.service;

import com.socle.auth.domain.AppUser;
import com.socle.auth.domain.AuthApplication;
import com.socle.auth.domain.RightScope;
import com.socle.auth.dto.UserSessionResponse;
import com.socle.auth.repository.AppUserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gestion des utilisateurs rattaches a une application.
 */
@Service
public class AppUserService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AppUserService.class);

    /**
     * Empreinte factice utilisee quand aucun utilisateur ne correspond, afin que le temps de
     * reponse soit le meme qu'avec un compte existant. Sans cela, la duree de la requete
     * revelerait quels comptes existent.
     */
    private static final String DUMMY_HASH =
        "$2a$10$7EqJtq98hPqEX7fNZaFWoO3Uy3xJmMGGfHOTvfHkQqOaCJ5pJ0kZa";

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;

    public AppUserService(AppUserRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Verifie un couple identifiant / mot de passe pour une application donnee.
     * Renvoie un resultat vide quelle que soit la cause de l'echec : compte absent, inactif,
     * sans mot de passe ou mot de passe errone. Le detail ne doit jamais remonter a l'appelant.
     */
    @Transactional
    public Optional<AppUser> authenticateLocal(String applicationCode, String email, String rawPassword) {
        Optional<AppUser> found = repository.findByApplicationCodeAndEmailIgnoreCase(applicationCode, email);

        if (found.isEmpty() || found.get().getPasswordHash() == null || !found.get().isActive()) {
            passwordEncoder.matches(rawPassword, DUMMY_HASH);
            return Optional.empty();
        }

        AppUser user = found.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            return Optional.empty();
        }
        user.setLastLoginAt(Instant.now());
        return Optional.of(user);
    }

    /**
     * Retrouve l'utilisateur d'une application apres une connexion SSO reussie.
     * Le compte est cree a la volee si l'application autorise l'auto-enregistrement.
     */
    @Transactional
    public Optional<AppUser> resolveAfterSso(AuthApplication application, String email,
                                             String firstName, String lastName) {
        Optional<AppUser> found =
            repository.findByApplicationCodeAndEmailIgnoreCase(application.getCode(), email);

        if (found.isPresent()) {
            AppUser user = found.get();
            if (!user.isActive()) {
                return Optional.empty();
            }
            // Le fournisseur d'identite fait autorite sur l'etat civil.
            user.setFirstName(firstName);
            user.setLastName(lastName);
            user.setLastLoginAt(Instant.now());
            return Optional.of(user);
        }

        if (!application.isOidcAutoProvision()) {
            LOGGER.info("Connexion SSO refusee pour {} : compte absent et auto-enregistrement desactive sur {}",
                email, application.getCode());
            return Optional.empty();
        }

        AppUser user = new AppUser();
        user.setApplication(application);
        user.setEmail(email);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setActive(true);
        user.setLastLoginAt(Instant.now());
        repository.save(user);
        LOGGER.info("Compte cree automatiquement pour {} sur l'application {}", email, application.getCode());
        return Optional.of(user);
    }

    @Transactional(readOnly = true)
    public Optional<AppUser> find(String applicationCode, String email) {
        return repository.findByApplicationCodeAndEmailIgnoreCase(applicationCode, email);
    }

    @Transactional(readOnly = true)
    public List<AppUser> listForApplication(String applicationCode) {
        return repository.findByApplicationCodeOrderByEmailAsc(applicationCode);
    }

    /**
     * Change le mot de passe apres verification du mot de passe actuel.
     * Les sessions ouvertes ne sont pas revoquees ici, c'est a l'appelant de decider.
     */
    @Transactional
    public void changePassword(String applicationCode, String email,
                               String currentPassword, String newPassword) {
        AppUser user = repository.findByApplicationCodeAndEmailIgnoreCase(applicationCode, email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur inconnu"));

        if (user.getPasswordHash() == null
            || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Mot de passe actuel incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
    }

    /** Attribue un mot de passe sans connaitre l'ancien. Reserve a l'administration. */
    @Transactional
    public void setPassword(AppUser user, String newPassword, boolean mustChange) {
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(mustChange);
        repository.save(user);
    }

    /**
     * Batit la session a partir des droits attribues.
     *
     * <p>Les droits sont regroupes par module en base, pour rester administrables. Ils
     * redeviennent ici deux listes plates selon leur portee : c'est ce qui permet
     * d'introduire les modules sans modifier le contrat que consomment les backs metier.
     */
    public UserSessionResponse toResponse(AppUser user, String identityProvider) {
        return new UserSessionResponse(
            user.getEmail(),
            user.getFirstName(),
            user.getLastName(),
            identityProvider,
            user.codesDroits(RightScope.FRONT),
            user.codesDroits(RightScope.BACK),
            user.isMustChangePassword());
    }
}
