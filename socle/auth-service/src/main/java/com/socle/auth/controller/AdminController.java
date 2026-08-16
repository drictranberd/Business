package com.socle.auth.controller;

import com.socle.auth.dto.AdminDto;
import com.socle.auth.dto.UserSessionResponse;
import com.socle.auth.service.AdminService;
import com.socle.auth.service.AuthService;
import com.socle.auth.service.ModuleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ecran d'administration d'une application.
 *
 * <p>Chaque appel exige une session valide sur cette application et le droit
 * {@code ADMIN}. Ce controle est fait ici et non par la chaine de filtres, parce que
 * l'identite provient du cookie valide par ce service, pas d'un jeton porte par la requete.
 */
@RestController
@RequestMapping("/api/admin/{app}")
public class AdminController {

    private final AdminService adminService;
    private final AuthService authService;
    private final CookieReader cookieReader;

    public AdminController(AdminService adminService, AuthService authService,
                           CookieReader cookieReader) {
        this.adminService = adminService;
        this.authService = authService;
        this.cookieReader = cookieReader;
    }

    /** Tout ce dont l'ecran a besoin en une requete : apparence, connexion, modules, utilisateurs. */
    @GetMapping("/configuration")
    public AdminDto.Configuration configuration(@PathVariable("app") String appCode,
                                                HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.configuration(appCode);
    }

    // --- Apparence -------------------------------------------------------------------

    @PutMapping("/apparence")
    public AdminDto.Branding majApparence(@PathVariable("app") String appCode,
                                          @Valid @RequestBody AdminDto.MajApparence demande,
                                          HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.majApparence(appCode, demande);
    }

    // --- Modes de connexion ------------------------------------------------------------

    @GetMapping("/connexion")
    public AdminDto.Sso connexion(@PathVariable("app") String appCode, HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.connexion(appCode);
    }

    @PutMapping("/connexion")
    public AdminDto.Sso majConnexion(@PathVariable("app") String appCode,
                                     @Valid @RequestBody AdminDto.MajSso demande,
                                     HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.majConnexion(appCode, demande);
    }

    // --- Modules -------------------------------------------------------------------------

    /** Lecture seule : les modules et leurs droits sont declares par le code, pas administres. */
    @GetMapping("/modules")
    public List<AdminDto.Module> modules(@PathVariable("app") String appCode,
                                         HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.modules(appCode);
    }

    // --- Utilisateurs ----------------------------------------------------------------------

    @GetMapping("/utilisateurs")
    public List<AdminDto.Utilisateur> utilisateurs(@PathVariable("app") String appCode,
                                                   HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.utilisateurs(appCode);
    }

    @PostMapping("/utilisateurs")
    public ResponseEntity<AdminDto.Utilisateur> creer(
        @PathVariable("app") String appCode,
        @Valid @RequestBody AdminDto.CreationUtilisateur demande,
        HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.creer(appCode, demande));
    }

    @PutMapping("/utilisateurs/{id}")
    public AdminDto.Utilisateur modifier(@PathVariable("app") String appCode,
                                         @PathVariable("id") Long id,
                                         @Valid @RequestBody AdminDto.MajUtilisateur demande,
                                         HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        return adminService.modifier(appCode, id, demande);
    }

    @PostMapping("/utilisateurs/{id}/mot-de-passe")
    public ResponseEntity<Void> reinitialiserMotDePasse(
        @PathVariable("app") String appCode,
        @PathVariable("id") Long id,
        @Valid @RequestBody AdminDto.ReinitialisationMotDePasse demande,
        HttpServletRequest request) {
        exigerAdministrateur(appCode, request);
        adminService.reinitialiserMotDePasse(appCode, id, demande);
        return ResponseEntity.noContent().build();
    }

    // --- Controle d'acces --------------------------------------------------------------------

    private void exigerAdministrateur(String appCode, HttpServletRequest request) {
        UserSessionResponse session = authService.validate(cookieReader.token(request), appCode)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Session absente ou expiree"));

        boolean administrateur = session.backRightsCodes().contains(ModuleService.DROIT_ADMIN);
        if (!administrateur) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Droit ADMIN requis");
        }
    }
}
