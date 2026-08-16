package com.socle.auth.dto;

/**
 * Utilisateur d'une application, tel qu'affiche dans un ecran d'administration.
 *
 * @param email       identifiant
 * @param displayName libelle affichable
 * @param source      {@code LOCAL} si un mot de passe est defini, {@code SSO} sinon
 * @param active      faux si le compte est desactive
 */
public record AppUserResponse(
    String email,
    String displayName,
    String source,
    boolean active
) {}
