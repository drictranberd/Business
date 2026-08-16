package com.socle.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Declaration des modules par un back metier, poussee a son demarrage.
 *
 * <p>Le code est la source de verite : ce que l'administration peut faire, c'est attribuer
 * ces droits, jamais en inventer. Un droit saisi a la main qui ne correspondrait a aucun
 * {@code @PreAuthorize} ne protegerait rien, sans que rien ne le signale.
 *
 * @param appCode code de l'application, identique a {@code socle.auth.app-code}
 * @param modules modules declares par ce back, generalement un seul
 */
public record ModuleSyncRequest(
    @NotBlank String appCode,
    @NotEmpty @Valid List<Module> modules
) {

    /**
     * @param code     identifiant technique, ex. {@code chantiers}
     * @param libelle  libelle affiche dans la navigation
     * @param icone    SVG en ligne, facultatif
     * @param route    route Angular du module
     * @param position ordre d'affichage
     * @param droits   droits declares par ce module
     */
    public record Module(
        @NotBlank @Size(max = 100) String code,
        @NotBlank @Size(max = 200) String libelle,
        String icone,
        @Size(max = 200) String route,
        int position,
        @NotEmpty @Valid List<Droit> droits
    ) {}

    /**
     * @param code    code utilise dans le code metier, ex. {@code CHANTIERS_SUPPRIMER}
     * @param libelle libelle affiche dans la matrice des droits
     * @param portee  {@code FRONT} ou {@code BACK}
     */
    public record Droit(
        @NotBlank @Size(max = 100) String code,
        @NotBlank @Size(max = 200) String libelle,
        @NotBlank @Pattern(regexp = "FRONT|BACK") String portee
    ) {}
}
