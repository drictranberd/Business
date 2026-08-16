package com.socle.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

/**
 * Droit declare par un module.
 *
 * <p>Un droit retire du code est desactive plutot que supprime : les attributions
 * survivent a un retrait temporaire et reprennent effet si le droit revient. Les droits
 * inactifs sont ignores au calcul d'une session.
 */
@Entity
@Table(name = "module_right", uniqueConstraints = @UniqueConstraint(
    name = "uk_module_right_module_code", columnNames = {"module_id", "code"}))
public class ModuleRight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private AppModule module;

    /** Code utilise dans le code metier, ex. {@code CHANTIERS_SUPPRIMER}. */
    @Column(nullable = false, length = 100)
    private String code;

    @Column(nullable = false, length = 200)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RightScope portee;

    @Column(nullable = false)
    private boolean actif = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public AppModule getModule() { return module; }
    public void setModule(AppModule module) { this.module = module; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public RightScope getPortee() { return portee; }
    public void setPortee(RightScope portee) { this.portee = portee; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public Instant getCreatedAt() { return createdAt; }
}
