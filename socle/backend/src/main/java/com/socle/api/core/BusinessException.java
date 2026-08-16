package com.socle.api.core;

/**
 * Regle metier non respectee. Traduit en 422.
 *
 * <p>Le message est affiche tel quel a l'utilisateur : le rediger dans ce sens.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
