package com.socle.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Contrats de l'ecran d'administration.
 */
public final class AdminDto {

    private AdminDto() {
    }

    /** Couleur au format hexadecimal, seule forme acceptee pour l'apparence. */
    private static final String COULEUR = "^#[0-9a-fA-F]{6}$";

    // --- Apparence ------------------------------------------------------------------

    /**
     * Apparence de l'application, servie <strong>sans authentification</strong> : la page de
     * connexion doit pouvoir s'afficher aux couleurs du client avant toute session.
     *
     * <p>Ne rien y mettre de confidentiel. Le mode de connexion est deja public par ailleurs.
     */
    public record Branding(
        String code,
        String nom,
        String sousTitre,
        String logo,
        String couleurAccent,
        String couleurAccentSurvol,
        String couleurAccentClair,
        String routeParDefaut
    ) {}

    public record MajApparence(
        @NotBlank @Size(max = 255) String nom,
        @Size(max = 300) String sousTitre,
        String logo,
        @NotBlank @Pattern(regexp = COULEUR) String couleurAccent,
        @NotBlank @Pattern(regexp = COULEUR) String couleurAccentSurvol,
        @NotBlank @Pattern(regexp = COULEUR) String couleurAccentClair,
        @NotBlank @Size(max = 200) String routeParDefaut
    ) {}

    // --- Connexion ------------------------------------------------------------------

    /**
     * Configuration du SSO. Le secret client n'est jamais renvoye : seule sa presence est
     * indiquee, pour qu'un ecran puisse afficher "defini" sans exposer la valeur.
     */
    public record Sso(
        boolean localActif,
        boolean ssoActif,
        String urlEmetteur,
        String clientId,
        boolean secretDefini,
        String uriRedirection,
        boolean creationAutomatique
    ) {}

    public record MajSso(
        boolean localActif,
        boolean ssoActif,
        @Size(max = 500) String urlEmetteur,
        @Size(max = 200) String clientId,
        /** Laisser vide pour conserver le secret enregistre. */
        @Size(max = 500) String clientSecret,
        @Size(max = 500) String uriRedirection,
        boolean creationAutomatique
    ) {}

    // --- Modules et droits ------------------------------------------------------------

    public record Droit(
        Long id,
        String code,
        String libelle,
        String portee,
        boolean actif
    ) {}

    public record Module(
        Long id,
        String code,
        String libelle,
        String icone,
        String route,
        int position,
        boolean systeme,
        boolean actif,
        List<Droit> droits
    ) {}

    // --- Utilisateurs -------------------------------------------------------------------

    public record Utilisateur(
        Long id,
        String email,
        String prenom,
        String nom,
        boolean motDePasseDefini,
        boolean doitChangerMotDePasse,
        boolean actif,
        Instant derniereConnexion,
        /** Identifiants des droits attribues, tous modules confondus. */
        List<Long> droits
    ) {}

    public record CreationUtilisateur(
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 255) String prenom,
        @Size(max = 255) String nom,
        /**
         * Mot de passe initial. Vide pour un compte en SSO seul.
         * Quand il est fourni, son remplacement est impose a la premiere connexion.
         */
        @Size(min = 12, max = 128) String motDePasse,
        @NotNull List<Long> droits
    ) {}

    public record MajUtilisateur(
        @Size(max = 255) String prenom,
        @Size(max = 255) String nom,
        boolean actif,
        @NotNull List<Long> droits
    ) {}

    public record ReinitialisationMotDePasse(
        @NotBlank @Size(min = 12, max = 128) String motDePasse
    ) {}

    /** Reponse de l'ecran d'administration : tout ce qu'il faut pour batir la matrice. */
    public record Configuration(
        Branding apparence,
        Sso connexion,
        List<Module> modules,
        @Valid List<Utilisateur> utilisateurs
    ) {}
}
