package com.socle.api.core;

/** Ressource demandee inexistante. Traduit en 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException of(String type, Object identifier) {
        return new NotFoundException(type + " introuvable : " + identifier);
    }
}
