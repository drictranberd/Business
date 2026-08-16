package com.socle.api.metier.client;

import com.socle.api.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Exemple d'entite metier, a remplacer par le domaine reel de l'application.
 *
 * <p>Elle sert de modele : heritage de {@link BaseEntity}, colonnes explicites, table creee
 * par une migration Flyway et non par Hibernate.
 */
@Entity
@Table(name = "client")
public class Client extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String nom;

    @Column(length = 255)
    private String email;

    @Column(length = 30)
    private String telephone;

    @Column(length = 500)
    private String adresse;

    @Column(nullable = false)
    private boolean actif = true;

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
}
