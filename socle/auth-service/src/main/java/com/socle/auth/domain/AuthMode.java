package com.socle.auth.domain;

/**
 * Mode de connexion propose par une application.
 * Une application peut en activer un seul ou les deux.
 */
public enum AuthMode {

    /** Identifiant et mot de passe stockes dans la base du service d'authentification. */
    LOCAL,

    /** Fournisseur d'identite externe compatible OpenID Connect (Entra, Keycloak, Google, ...). */
    OIDC
}
