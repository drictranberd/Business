package com.socle.auth.controller;

import com.socle.auth.config.SessionCookie;
import com.socle.auth.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Modes de connexion disponibles et retour du fournisseur d'identite.
 */
@RestController
@RequestMapping("/api/oauth2/{app}")
public class OAuthController {

    private static final Logger LOGGER = LoggerFactory.getLogger(OAuthController.class);

    private final AuthService authService;
    private final SessionCookie sessionCookie;

    public OAuthController(AuthService authService, SessionCookie sessionCookie) {
        this.authService = authService;
        this.sessionCookie = sessionCookie;
    }

    /**
     * Modes de connexion actifs pour cette application.
     *
     * <p>Exemples de reponse :
     * <pre>
     * { "LOCAL": "enabled" }                              formulaire seul
     * { "OIDC": "https://..." }                           SSO seul
     * { "LOCAL": "enabled", "OIDC": "https://..." }       les deux
     * </pre>
     * Le front construit sa page de connexion a partir de ce contenu, sans rien coder en dur.
     */
    @GetMapping("/config")
    public Map<String, String> config(@PathVariable("app") String appCode, HttpSession httpSession) {
        return authService.availableProviders(appCode, httpSession);
    }

    /** Retour du fournisseur d'identite apres saisie des identifiants par l'utilisateur. */
    @GetMapping("/redirect/OIDC")
    public ResponseEntity<Void> oidcCallback(@PathVariable("app") String appCode,
                                             @RequestParam(name = "code", required = false) String code,
                                             @RequestParam(name = "state", required = false) String state,
                                             HttpSession httpSession,
                                             HttpServletResponse response) {
        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code d'autorisation absent");
        }
        try {
            AuthService.LoginResult result = authService.loginOidc(appCode, code, state, httpSession);
            sessionCookie.write(response, result.sessionToken());
            return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(result.redirectUrl()))
                .build();
        } catch (Exception e) {
            // L'utilisateur est dans son navigateur : le renvoyer sur la page de connexion du front
            // avec un indicateur d'erreur, plutot que de lui afficher une trace technique.
            LOGGER.error("Echec de la connexion SSO pour l'application {}", appCode, e);
            String frontUrl = authService.frontUrlFor(appCode);
            String target = frontUrl == null || frontUrl.isBlank()
                ? "/erreur"
                : frontUrl + "/login?error=sso";
            return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target)).build();
        }
    }
}
