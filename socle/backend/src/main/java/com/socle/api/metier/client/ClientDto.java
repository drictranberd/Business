package com.socle.api.metier.client;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Representation d'un client cote API.
 *
 * <p>Un DTO distinct de l'entite evite deux ecueils : exposer par accident des colonnes internes,
 * et laisser un appelant modifier des champs qu'il ne devrait pas atteindre (identifiant, auteur,
 * dates de tracabilite).
 */
public final class ClientDto {

    private ClientDto() {
    }

    /** Donnees acceptees en creation et en modification. */
    public record Ecriture(
        @NotBlank @Size(max = 200) String nom,
        @Email @Size(max = 255) String email,
        @Size(max = 30) String telephone,
        @Size(max = 500) String adresse,
        boolean actif
    ) {}

    /** Donnees renvoyees par l'API. */
    public record Lecture(
        Long id,
        String nom,
        String email,
        String telephone,
        String adresse,
        boolean actif,
        Instant creeLe,
        String creePar
    ) {
        static Lecture de(Client client) {
            return new Lecture(
                client.getId(),
                client.getNom(),
                client.getEmail(),
                client.getTelephone(),
                client.getAdresse(),
                client.isActif(),
                client.getCreatedAt(),
                client.getCreatedBy());
        }
    }
}
