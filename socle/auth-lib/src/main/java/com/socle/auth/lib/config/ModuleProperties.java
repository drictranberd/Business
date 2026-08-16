package com.socle.auth.lib.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Declaration des modules portes par ce back metier.
 *
 * <p>Un module correspond a une application sur mesure deployee chez le client. Il est
 * declare ici, dans la configuration, et pousse au service d'authentification au demarrage.
 *
 * <p>C'est volontairement le code qui fait autorite : les codes de droits doivent
 * correspondre aux {@code @PreAuthorize} presents dans l'application. Un droit saisi depuis
 * un ecran d'administration ne protegerait rien, et rien ne le signalerait.
 *
 * <pre>{@code
 * socle:
 *   auth:
 *     modules:
 *       - code: chantiers
 *         libelle: Chantiers
 *         route: /chantiers
 *         position: 10
 *         icone: '<svg ...></svg>'
 *         droits:
 *           - { code: CHANTIERS_LIRE, libelle: Consulter les chantiers, portee: FRONT }
 *           - { code: CHANTIERS_ECRIRE, libelle: Modifier les chantiers, portee: BACK }
 * }</pre>
 */
public class ModuleProperties {

    /** Identifiant technique du module, ex. {@code chantiers}. */
    private String code;

    /** Libelle affiche dans la navigation et dans la matrice des droits. */
    private String libelle;

    /** SVG en ligne, viewBox 0 0 24 24, taille 20. */
    private String icone;

    /** Route Angular du module, ex. {@code /chantiers}. */
    private String route;

    /** Ordre d'affichage dans la navigation. */
    private int position = 100;

    private List<DroitProperties> droits = new ArrayList<>();

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public String getIcone() { return icone; }
    public void setIcone(String icone) { this.icone = icone; }
    public String getRoute() { return route; }
    public void setRoute(String route) { this.route = route; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public List<DroitProperties> getDroits() { return droits; }
    public void setDroits(List<DroitProperties> droits) { this.droits = droits; }

    /** Droit declare par un module. */
    public static class DroitProperties {

        /** Code utilise dans le code metier, ex. {@code CHANTIERS_SUPPRIMER}. */
        private String code;

        private String libelle;

        /**
         * {@code FRONT} pour afficher ou masquer un ecran, {@code BACK} pour proteger une
         * operation. Seul {@code BACK} devient une authority {@code RIGHT_*}.
         */
        private String portee = "BACK";

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getLibelle() { return libelle; }
        public void setLibelle(String libelle) { this.libelle = libelle; }
        public String getPortee() { return portee; }
        public void setPortee(String portee) { this.portee = portee; }
    }
}
