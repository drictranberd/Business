package com.socle.auth.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Module d'une application : une application sur mesure deployee chez le client.
 *
 * <p>Un module est declare par le back metier qui l'implemente, jamais saisi a la main.
 * C'est ce qui garantit que ses codes de droits correspondent aux {@code @PreAuthorize}
 * presents dans le code : un droit invente depuis un ecran d'administration ne protegerait
 * rien, et rien ne le signalerait.
 *
 * <p>Seul le module {@code administration}, marque {@link #systeme}, echappe a cette regle :
 * il est fourni par le socle et gouverne l'ecran d'administration lui-meme.
 */
@Entity
@Table(name = "app_module", uniqueConstraints = @UniqueConstraint(
    name = "uk_app_module_application_code", columnNames = {"application_id", "code"}))
public class AppModule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private AuthApplication application;

    /** Identifiant technique, ex. {@code chantiers}. */
    @Column(nullable = false, length = 100)
    private String code;

    @Column(nullable = false, length = 200)
    private String libelle;

    /** SVG en ligne, affiche dans la navigation. */
    @Column(columnDefinition = "text")
    private String icone;

    /** Route Angular du module, ex. {@code /chantiers}. */
    @Column(length = 200)
    private String route;

    /** Ordre d'affichage dans la navigation. */
    @Column(nullable = false)
    private int position = 100;

    /** Fourni par le socle : jamais retire par une synchronisation. */
    @Column(nullable = false)
    private boolean systeme = false;

    @Column(nullable = false)
    private boolean actif = true;

    @OneToMany(mappedBy = "module", cascade = CascadeType.ALL, orphanRemoval = true,
        fetch = FetchType.EAGER)
    @OrderBy("code ASC")
    private Set<ModuleRight> droits = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public AuthApplication getApplication() { return application; }
    public void setApplication(AuthApplication application) { this.application = application; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public String getIcone() { return icone; }
    public void setIcone(String icone) { this.icone = icone; }
    public String getRoute() { return route; }
    public void setRoute(String route) { this.route = route; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public boolean isSysteme() { return systeme; }
    public void setSysteme(boolean systeme) { this.systeme = systeme; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public Set<ModuleRight> getDroits() { return droits; }
    public void setDroits(Set<ModuleRight> droits) { this.droits = droits; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
