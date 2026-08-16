package com.socle.auth.dto;

import java.util.List;

/**
 * Identite renvoyee aux fronts et aux backs metier.
 *
 * <p>Ce contrat JSON doit rester identique a l'enregistrement {@code UserSession} de
 * {@code auth-lib} : c'est le seul point de couplage entre les deux projets.
 */
public record UserSessionResponse(
    String email,
    String firstName,
    String lastName,
    String identityProvider,
    List<String> frontRightsCodes,
    List<String> backRightsCodes,
    boolean mustChangePassword
) {}
