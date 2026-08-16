package com.socle.auth.service;

import com.socle.auth.domain.AppModule;
import com.socle.auth.domain.AppUser;
import com.socle.auth.domain.AuthApplication;
import com.socle.auth.domain.AuthMode;
import com.socle.auth.domain.ModuleRight;
import com.socle.auth.dto.AdminDto;
import com.socle.auth.repository.AppUserRepository;
import com.socle.auth.repository.AuthApplicationRepository;
import com.socle.auth.repository.ModuleRightRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Operations de l'ecran d'administration : apparence, modes de connexion, utilisateurs,
 * attribution des droits.
 *
 * <p>Les modules et leurs droits ne sont pas administrables : ils viennent du code. Ce
 * service ne fait qu'attribuer ce que les backs metier ont declare.
 */
@Service
public class AdminService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminService.class);

    private final AuthApplicationRepository applicationRepository;
    private final AppUserRepository userRepository;
    private final ModuleRightRepository rightRepository;
    private final ModuleService moduleService;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder;

    public AdminService(AuthApplicationRepository applicationRepository,
                        AppUserRepository userRepository,
                        ModuleRightRepository rightRepository,
                        ModuleService moduleService,
                        SessionService sessionService,
                        PasswordEncoder passwordEncoder) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.rightRepository = rightRepository;
        this.moduleService = moduleService;
        this.sessionService = sessionService;
        this.passwordEncoder = passwordEncoder;
    }

    // --- Apparence -------------------------------------------------------------------

    @Transactional(readOnly = true)
    public AdminDto.Branding apparence(String appCode) {
        return versBranding(requireApplication(appCode));
    }

    @Transactional
    public AdminDto.Branding majApparence(String appCode, AdminDto.MajApparence demande) {
        AuthApplication application = requireApplication(appCode);
        application.setDisplayName(demande.nom());
        application.setSubtitle(demande.sousTitre());
        application.setLogo(demande.logo());
        application.setAccentColor(demande.couleurAccent());
        application.setAccentHoverColor(demande.couleurAccentSurvol());
        application.setAccentLightColor(demande.couleurAccentClair());
        application.setDefaultRoute(demande.routeParDefaut());
        LOGGER.info("Apparence de l'application {} mise a jour", appCode);
        return versBranding(application);
    }

    // --- Modes de connexion ------------------------------------------------------------

    @Transactional(readOnly = true)
    public AdminDto.Sso connexion(String appCode) {
        return versSso(requireApplication(appCode));
    }

    @Transactional
    public AdminDto.Sso majConnexion(String appCode, AdminDto.MajSso demande) {
        AuthApplication application = requireApplication(appCode);

        if (!demande.localActif() && !demande.ssoActif()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Au moins un mode de connexion doit rester actif, sinon plus personne ne peut entrer");
        }
        if (demande.ssoActif()
            && (estVide(demande.urlEmetteur()) || estVide(demande.clientId())
                || estVide(demande.uriRedirection()))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Le SSO exige une URL d'emetteur, un identifiant client et une URI de redirection");
        }
        if (demande.ssoActif() && estVide(demande.clientSecret())
            && estVide(application.getOidcClientSecret())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Aucun secret client n'est enregistre : il doit etre fourni");
        }

        List<String> modes = new ArrayList<>();
        if (demande.localActif()) {
            modes.add(AuthMode.LOCAL.name());
        }
        if (demande.ssoActif()) {
            modes.add(AuthMode.OIDC.name());
        }
        application.setAuthModes(String.join(",", modes));
        application.setOidcIssuerUrl(videEnNull(demande.urlEmetteur()));
        application.setOidcClientId(videEnNull(demande.clientId()));
        application.setOidcRedirectUri(videEnNull(demande.uriRedirection()));
        application.setOidcAutoProvision(demande.creationAutomatique());

        // Un champ secret laisse vide signifie "ne pas changer" : l'ecran ne peut pas
        // reafficher la valeur enregistree, il ne doit donc pas l'effacer par omission.
        if (!estVide(demande.clientSecret())) {
            application.setOidcClientSecret(demande.clientSecret());
        }

        LOGGER.info("Modes de connexion de l'application {} : {}", appCode, application.getAuthModes());
        return versSso(application);
    }

    // --- Modules -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<AdminDto.Module> modules(String appCode) {
        return moduleService.listerPour(appCode).stream().map(this::versModule).toList();
    }

    // --- Utilisateurs ----------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<AdminDto.Utilisateur> utilisateurs(String appCode) {
        return userRepository.findByApplicationCodeOrderByEmailAsc(appCode).stream()
            .map(this::versUtilisateur)
            .toList();
    }

    @Transactional
    public AdminDto.Utilisateur creer(String appCode, AdminDto.CreationUtilisateur demande) {
        AuthApplication application = requireApplication(appCode);

        userRepository.findByApplicationCodeAndEmailIgnoreCase(appCode, demande.email())
            .ifPresent(existant -> {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un utilisateur porte deja cette adresse dans cette application");
            });

        AppUser user = new AppUser();
        user.setApplication(application);
        user.setEmail(demande.email());
        user.setFirstName(demande.prenom());
        user.setLastName(demande.nom());
        user.setActive(true);

        if (!estVide(demande.motDePasse())) {
            user.setPasswordHash(passwordEncoder.encode(demande.motDePasse()));
            // Le mot de passe initial transite par un tiers : il doit etre remplace.
            user.setMustChangePassword(true);
        }
        user.setDroits(chargerDroits(appCode, demande.droits()));

        userRepository.save(user);
        LOGGER.info("Utilisateur {} cree sur l'application {}", user.getEmail(), appCode);
        return versUtilisateur(user);
    }

    @Transactional
    public AdminDto.Utilisateur modifier(String appCode, Long id, AdminDto.MajUtilisateur demande) {
        AppUser user = requireUser(appCode, id);
        user.setFirstName(demande.prenom());
        user.setLastName(demande.nom());
        user.setDroits(chargerDroits(appCode, demande.droits()));

        boolean desactivation = user.isActive() && !demande.actif();
        user.setActive(demande.actif());

        // Desactiver un compte sans couper ses sessions le laisserait entrer jusqu'a
        // expiration : la revocation fait partie de la desactivation.
        if (desactivation) {
            int revoquees = sessionService.revokeAllForUser(user.getEmail());
            LOGGER.info("Utilisateur {} desactive, {} session(s) revoquee(s)",
                user.getEmail(), revoquees);
        }
        return versUtilisateur(user);
    }

    @Transactional
    public void reinitialiserMotDePasse(String appCode, Long id,
                                        AdminDto.ReinitialisationMotDePasse demande) {
        AppUser user = requireUser(appCode, id);
        user.setPasswordHash(passwordEncoder.encode(demande.motDePasse()));
        user.setMustChangePassword(true);
        // Le mot de passe change : les sessions ouvertes avec l'ancien n'ont plus lieu d'etre.
        sessionService.revokeAllForUser(user.getEmail());
        LOGGER.info("Mot de passe de {} reinitialise par un administrateur", user.getEmail());
    }

    @Transactional(readOnly = true)
    public AdminDto.Configuration configuration(String appCode) {
        return new AdminDto.Configuration(
            apparence(appCode), connexion(appCode), modules(appCode), utilisateurs(appCode));
    }

    // --- Conversions -------------------------------------------------------------------------

    private AdminDto.Branding versBranding(AuthApplication application) {
        return new AdminDto.Branding(
            application.getCode(),
            application.getDisplayName(),
            application.getSubtitle(),
            application.getLogo(),
            application.getAccentColor(),
            application.getAccentHoverColor(),
            application.getAccentLightColor(),
            application.getDefaultRoute());
    }

    private AdminDto.Sso versSso(AuthApplication application) {
        return new AdminDto.Sso(
            application.supports(AuthMode.LOCAL),
            application.supports(AuthMode.OIDC),
            application.getOidcIssuerUrl(),
            application.getOidcClientId(),
            !estVide(application.getOidcClientSecret()),
            application.getOidcRedirectUri(),
            application.isOidcAutoProvision());
    }

    private AdminDto.Module versModule(AppModule module) {
        return new AdminDto.Module(
            module.getId(),
            module.getCode(),
            module.getLibelle(),
            module.getIcone(),
            module.getRoute(),
            module.getPosition(),
            module.isSysteme(),
            module.isActif(),
            module.getDroits().stream()
                .map(droit -> new AdminDto.Droit(droit.getId(), droit.getCode(),
                    droit.getLibelle(), droit.getPortee().name(), droit.isActif()))
                .toList());
    }

    private AdminDto.Utilisateur versUtilisateur(AppUser user) {
        return new AdminDto.Utilisateur(
            user.getId(),
            user.getEmail(),
            user.getFirstName(),
            user.getLastName(),
            user.getPasswordHash() != null,
            user.isMustChangePassword(),
            user.isActive(),
            user.getLastLoginAt(),
            user.getDroits().stream().map(ModuleRight::getId).sorted().toList());
    }

    // --- Utilitaires --------------------------------------------------------------------------

    /**
     * Charge les droits demandes en verifiant qu'ils appartiennent bien a cette application.
     * Sans ce controle, un administrateur pourrait attribuer un droit d'une autre application
     * en devinant un identifiant.
     */
    private java.util.Set<ModuleRight> chargerDroits(String appCode, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<ModuleRight> droits = rightRepository.findForApplication(appCode, ids);
        if (droits.size() != ids.stream().distinct().count()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Un droit demande n'appartient pas a cette application");
        }
        return new LinkedHashSet<>(droits);
    }

    private AuthApplication requireApplication(String appCode) {
        return applicationRepository.findByCode(appCode)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Application inconnue : " + appCode));
    }

    private AppUser requireUser(String appCode, Long id) {
        AppUser user = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Utilisateur inconnu"));
        if (!user.getApplication().getCode().equals(appCode)) {
            // Repondre 404 et non 403 : confirmer l'existence d'un utilisateur d'une autre
            // application renseignerait un administrateur sur ce qu'il n'a pas a connaitre.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur inconnu");
        }
        return user;
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static String videEnNull(String valeur) {
        return estVide(valeur) ? null : valeur;
    }
}
