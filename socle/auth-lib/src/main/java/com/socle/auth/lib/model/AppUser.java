package com.socle.auth.lib.model;

/**
 * Utilisateur autorise a acceder a une application.
 *
 * @param email       identifiant de l'utilisateur
 * @param displayName libelle affichable
 * @param source      {@code LOCAL}, {@code DIRECT} (assigne nominativement dans l'annuaire)
 *                    ou {@code GROUP} (herite d'un groupe)
 * @param groupName   nom du groupe si {@code source == GROUP}, sinon {@code null}
 */
public record AppUser(
    String email,
    String displayName,
    String source,
    String groupName
) {}
