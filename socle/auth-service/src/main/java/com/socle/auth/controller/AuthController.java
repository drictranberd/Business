package com.socle.auth.controller;

import com.socle.auth.config.SessionCookie;
import com.socle.auth.dto.AppUserResponse;
import com.socle.auth.dto.Requests;
import com.socle.auth.dto.UserSessionResponse;
import com.socle.auth.service.AppUserService;
import com.socle.auth.service.AuthService;
import com.socle.auth.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Endpoints appeles par les fronts.
 *
 * <p>Le segment {@code {app}} identifie l'application et correspond au code enregistre en base.
 */
@RestController
@RequestMapping("/api/auth/{app}")
public class AuthController {

    private final AuthService authService;
    private final AppUserService userService;
    private final SessionService sessionService;
    private final SessionCookie sessionCookie;
    private final CookieReader cookieReader;
    private final com.socle.auth.service.AdminService adminService;

    public AuthController(AuthService authService,
                          AppUserService userService,
                          SessionService sessionService,
                          SessionCookie sessionCookie,
                          CookieReader cookieReader,
                          com.socle.auth.service.AdminService adminService) {
        this.authService = authService;
        this.userService = userService;
        this.sessionService = sessionService;
        this.sessionCookie = sessionCookie;
        this.cookieReader = cookieReader;
        this.adminService = adminService;
    }

    /** Connexion par identifiant et mot de passe. Disponible si l'application active le mode LOCAL. */
    @PostMapping("/login")
    public UserSessionResponse login(@PathVariable("app") String appCode,
                                     @Valid @RequestBody Requests.Login request,
                                     HttpServletResponse response) {
        AuthService.LoginResult result = authService.loginLocal(appCode, request.email(), request.password());
        sessionCookie.write(response, result.sessionToken());
        return result.user();
    }

    /**
     * Apparence de l'application : nom, logo, couleurs.
     *
     * <p>Volontairement accessible sans session : la page de connexion doit s'afficher aux
     * couleurs du client avant toute authentification. Ne rien y exposer de confidentiel.
     */
    @GetMapping("/branding")
    public com.socle.auth.dto.AdminDto.Branding branding(@PathVariable("app") String appCode) {
        return adminService.apparence(appCode);
    }

    /** Etat de la session courante. Renvoie 401 si aucune session valide n'accompagne la requete. */
    @GetMapping("/is-connected")
    public UserSessionResponse isConnected(@PathVariable("app") String appCode,
                                           HttpServletRequest request) {
        return authService.validate(cookieReader.token(request), appCode)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session absente ou expiree"));
    }

    /** Deconnexion : la session est detruite cote serveur et le cookie efface. */
    @PostMapping("/disconnect")
    public ResponseEntity<Void> disconnect(@PathVariable("app") String appCode,
                                           HttpServletRequest request,
                                           HttpServletResponse response) {
        authService.disconnect(cookieReader.token(request));
        sessionCookie.clear(response);
        return ResponseEntity.noContent().build();
    }

    /** Memorise l'URL a rejoindre une fois la connexion SSO terminee. */
    @PostMapping("/redirect-to-after-login")
    public ResponseEntity<Map<String, String>> redirectAfterLogin(@PathVariable("app") String appCode,
                                                                  @Valid @RequestBody Requests.RedirectAfterLogin request,
                                                                  HttpSession httpSession) {
        String stored = authService.storeRedirectAfterLogin(appCode, request.url(), httpSession);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("url", stored));
    }

    /**
     * Changement de mot de passe par l'utilisateur connecte.
     * Toutes ses sessions sont ensuite revoquees : un mot de passe change doit chasser les
     * sessions ouvertes ailleurs, y compris celle qui vient de servir a faire la demande.
     */
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@PathVariable("app") String appCode,
                                               @Valid @RequestBody Requests.ChangePassword request,
                                               HttpServletRequest servletRequest,
                                               HttpServletResponse response) {
        UserSessionResponse current = authService.validate(cookieReader.token(servletRequest), appCode)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session absente ou expiree"));

        userService.changePassword(appCode, current.email(),
            request.currentPassword(), request.newPassword());
        sessionService.revokeAllForUser(current.email());
        sessionCookie.clear(response);
        return ResponseEntity.noContent().build();
    }

    /** Liste les utilisateurs de l'application. Reserve aux porteurs du droit {@code USERS_READ}. */
    @GetMapping("/users")
    public List<AppUserResponse> users(@PathVariable("app") String appCode,
                                       HttpServletRequest request) {
        UserSessionResponse current = authService.validate(cookieReader.token(request), appCode)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session absente ou expiree"));

        boolean allowed = current.frontRightsCodes().contains("USERS_READ")
            || current.backRightsCodes().contains("USERS_READ");
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Droit USERS_READ requis");
        }

        return userService.listForApplication(appCode).stream()
            .map(user -> new AppUserResponse(
                user.getEmail(),
                user.fullNameOrEmail(),
                user.getPasswordHash() != null ? "LOCAL" : "SSO",
                user.isActive()))
            .toList();
    }
}
