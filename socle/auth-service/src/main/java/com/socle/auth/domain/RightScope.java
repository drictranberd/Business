package com.socle.auth.domain;

/**
 * Portee d'un droit.
 */
public enum RightScope {

    /**
     * Interprete par le front pour afficher ou masquer un ecran.
     * Ne protege rien : c'est du confort de navigation.
     */
    FRONT,

    /**
     * Interprete par le back, expose en authority {@code RIGHT_*} et utilisable dans
     * {@code @PreAuthorize}. C'est le seul des deux qui protege reellement.
     */
    BACK
}
