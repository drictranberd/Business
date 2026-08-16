package com.socle.auth.lib.model;

import java.util.List;

/**
 * Identite de l'utilisateur connecte, telle que renvoyee par le service d'authentification.
 * Structure identique quel que soit le mode de connexion (SSO ou local).
 *
 * @param email             identifiant unique de l'utilisateur
 * @param firstName         prenom
 * @param lastName          nom
 * @param identityProvider  {@code LOCAL} ou le code du fournisseur SSO (ex. {@code OIDC})
 * @param frontRightsCodes  droits utilises par le front pour afficher ou masquer des ecrans
 * @param backRightsCodes   droits utilises par le back, exposes en tant qu'authorities {@code RIGHT_*}
 */
public record UserSession(
    String email,
    String firstName,
    String lastName,
    String identityProvider,
    List<String> frontRightsCodes,
    List<String> backRightsCodes
) {

    public UserSession {
        frontRightsCodes = frontRightsCodes == null ? List.of() : List.copyOf(frontRightsCodes);
        backRightsCodes = backRightsCodes == null ? List.of() : List.copyOf(backRightsCodes);
    }

    public String fullName() {
        if (firstName == null && lastName == null) {
            return email;
        }
        return ((firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName)).trim();
    }

    public boolean hasRight(String code) {
        return frontRightsCodes.contains(code) || backRightsCodes.contains(code);
    }
}
