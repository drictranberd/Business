package com.socle.auth.service;

import com.socle.auth.config.LoginRateLimiter;
import com.socle.auth.domain.AppUser;
import com.socle.auth.domain.AuthApplication;
import com.socle.auth.domain.AuthMode;
import com.socle.auth.domain.AuthSession;
import com.socle.auth.dto.UserSessionResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Orchestration de la connexion, quel que soit le mode utilise.
 *
 * <p>Les deux modes convergent vers la meme session : un back metier valide un jeton sans
 * jamais savoir si l'utilisateur s'est connecte par mot de passe ou par SSO.
 */
@Service
public class AuthService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    static final String SESSION_STATE_KEY = "oidcState";
    static final String SESSION_REDIRECT_KEY = "redirectAfterLogin";

    private final AuthApplicationService applicationService;
    private final AppUserService userService;
    private final SessionService sessionService;
    private final OidcClient oidcClient;
    private final LoginRateLimiter rateLimiter;

    public AuthService(AuthApplicationService applicationService,
                       AppUserService userService,
                       SessionService sessionService,
                       OidcClient oidcClient,
                       LoginRateLimiter rateLimiter) {
        this.applicationService = applicationService;
        this.userService = userService;
        this.sessionService = sessionService;
        this.oidcClient = oidcClient;
        this.rateLimiter = rateLimiter;
    }

    /** Jeton de session a poser en cookie, accompagne de l'identite obtenue. */
    public record LoginResult(String sessionToken, UserSessionResponse user, String redirectUrl) {}

    /**
     * Modes de connexion proposes par une application, destines a la page de connexion du front.
     * Pour le SSO la valeur est l'URL vers laquelle envoyer le navigateur ; pour le mode local
     * c'est un simple marqueur, le formulaire etant gere par le front.
     */
    @Transactional
    public Map<String, String> availableProviders(String appCode, HttpSession httpSession) {
        AuthApplication application = applicationService.requireByCode(appCode);
        Map<String, String> providers = new LinkedHashMap<>();

        if (application.supports(AuthMode.LOCAL)) {
            providers.put(AuthMode.LOCAL.name(), "enabled");
        }
        if (application.supports(AuthMode.OIDC)) {
            String state = randomState();
            httpSession.setAttribute(SESSION_STATE_KEY, state);
            providers.put(AuthMode.OIDC.name(), oidcClient.buildAuthorizeUrl(application, state));
        }
        return providers;
    }

    /** Connexion par identifiant et mot de passe. */
    @Transactional
    public LoginResult loginLocal(String appCode, String email, String password) {
        AuthApplication application = applicationService.requireByCode(appCode);
        if (!application.supports(AuthMode.LOCAL)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Le mode de connexion local n'est pas active sur cette application");
        }

        String rateLimitKey = appCode + "|" + email.toLowerCase();
        if (!rateLimiter.tryAcquire(rateLimitKey)) {
            LOGGER.warn("Trop de tentatives de connexion pour {} sur {}", email, appCode);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Trop de tentatives. Reessayez dans quelques minutes.");
        }

        AppUser user = userService.authenticateLocal(appCode, email, password)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));

        rateLimiter.reset(rateLimitKey);
        String token = sessionService.createSession(
            user.getEmail(), user.getFirstName(), user.getLastName(), AuthMode.LOCAL.name());

        LOGGER.info("Connexion locale reussie pour {} sur {}", user.getEmail(), appCode);
        return new LoginResult(token, userService.toResponse(user, AuthMode.LOCAL.name()), null);
    }

    /**
     * Traite le retour du fournisseur d'identite.
     * Le parametre {@code state} doit correspondre a celui emis lors de la demande, sinon la
     * reponse ne provient pas d'un echange initie par ce service et elle est rejetee.
     */
    @Transactional
    public LoginResult loginOidc(String appCode, String code, String state, HttpSession httpSession) {
        AuthApplication application = applicationService.requireByCode(appCode);
        if (!application.supports(AuthMode.OIDC)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "La connexion par SSO n'est pas activee sur cette application");
        }

        Object expectedState = httpSession.getAttribute(SESSION_STATE_KEY);
        httpSession.removeAttribute(SESSION_STATE_KEY);
        if (expectedState == null || !expectedState.equals(state)) {
            LOGGER.warn("Parametre state invalide au retour SSO pour l'application {}", appCode);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Echange SSO invalide");
        }

        String accessToken = oidcClient.exchangeCodeForAccessToken(application, code);
        OidcClient.OidcUserInfo info = oidcClient.fetchUserInfo(application, accessToken);

        AppUser user = userService
            .resolveAfterSso(application, info.email(), info.firstName(), info.lastName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Compte non autorise sur cette application"));

        String token = sessionService.createSession(
            user.getEmail(), user.getFirstName(), user.getLastName(), AuthMode.OIDC.name());

        String redirect = redirectAfterLogin(httpSession).orElse(application.getFrontUrl());
        LOGGER.info("Connexion SSO reussie pour {} sur {}", user.getEmail(), appCode);
        return new LoginResult(token, userService.toResponse(user, AuthMode.OIDC.name()), redirect);
    }

    /**
     * Verifie qu'un jeton de session est valide et que son porteur a bien acces a l'application
     * demandee. Une session valide sur une application ne donne aucun droit sur une autre.
     */
    @Transactional
    public Optional<UserSessionResponse> validate(String sessionToken, String appCode) {
        Optional<AuthSession> session = sessionService.validate(sessionToken);
        if (session.isEmpty()) {
            return Optional.empty();
        }
        return userService.find(appCode, session.get().getUserEmail())
            .filter(AppUser::isActive)
            .map(user -> userService.toResponse(user, session.get().getIdentityProvider()));
    }

    @Transactional
    public void disconnect(String sessionToken) {
        sessionService.revoke(sessionToken);
    }

    /**
     * Memorise l'URL a rejoindre apres connexion.
     * Seules les URL du front declare pour l'application sont acceptees, afin qu'un lien forge
     * ne puisse pas rediriger l'utilisateur vers un site tiers apres authentification.
     */
    @Transactional
    public String storeRedirectAfterLogin(String appCode, String url, HttpSession httpSession) {
        AuthApplication application = applicationService.requireByCode(appCode);
        try {
            URI target = new URI(url);
            URI allowed = new URI(application.getFrontUrl());
            if (target.getScheme() == null || target.getHost() == null) {
                throw new IllegalArgumentException("URL non absolue");
            }
            if (!target.getHost().equalsIgnoreCase(allowed.getHost())
                || target.getPort() != allowed.getPort()) {
                throw new IllegalArgumentException("Destination non autorisee pour " + appCode);
            }
            httpSession.setAttribute(SESSION_REDIRECT_KEY, target.toString());
            return target.toString();
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "URL de redirection invalide", e);
        }
    }

    public String frontUrlFor(String appCode) {
        try {
            return applicationService.requireByCode(appCode).getFrontUrl();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private Optional<String> redirectAfterLogin(HttpSession httpSession) {
        Object stored = httpSession.getAttribute(SESSION_REDIRECT_KEY);
        httpSession.removeAttribute(SESSION_REDIRECT_KEY);
        return stored instanceof String url && !url.isBlank() ? Optional.of(url) : Optional.empty();
    }

    private String randomState() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
