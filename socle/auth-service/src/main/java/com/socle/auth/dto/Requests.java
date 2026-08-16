package com.socle.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corps de requete acceptes par le service d'authentification.
 */
public final class Requests {

    private Requests() {
    }

    /** Connexion par identifiant et mot de passe. */
    public record Login(
        @NotBlank @Email String email,
        @NotBlank String password
    ) {}

    /** Changement de mot de passe par l'utilisateur lui-meme. */
    public record ChangePassword(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 12, max = 128) String newPassword
    ) {}

    /** Validation d'un jeton de session, appelee par un back metier. */
    public record ValidateSession(
        @NotBlank String sessionToken,
        @NotBlank String appCode
    ) {}

    /** Memorisation de l'URL a rejoindre une fois la connexion terminee. */
    public record RedirectAfterLogin(
        @NotBlank String url
    ) {}
}
