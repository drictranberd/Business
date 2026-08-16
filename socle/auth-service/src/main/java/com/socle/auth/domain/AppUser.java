package com.socle.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Utilisateur autorise sur une application.
 *
 * <p>Une meme personne presente dans deux applications a deux lignes distinctes : les droits
 * et l'activation sont propres a chaque application.
 *
 * <p>{@code passwordHash} n'est renseigne que pour le mode LOCAL. Un utilisateur qui se connecte
 * uniquement par SSO n'a pas de mot de passe.
 */
@Entity
@Table(name = "app_user", uniqueConstraints = @UniqueConstraint(
    name = "uk_app_user_application_email", columnNames = {"application_id", "email"}))
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private AuthApplication application;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "first_name", length = 255)
    private String firstName;

    @Column(name = "last_name", length = 255)
    private String lastName;

    /** Empreinte BCrypt. Null quand l'utilisateur ne se connecte que par SSO. */
    @Column(name = "password_hash", length = 200)
    private String passwordHash;

    /**
     * Force le changement de mot de passe a la prochaine connexion.
     * Positionne a vrai quand un mot de passe est attribue par un administrateur.
     */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Column(nullable = false)
    private boolean active = true;

    /**
     * Droits attribues, tous modules confondus.
     *
     * <p>Le regroupement par module ne sert qu'a l'administration : au moment de batir une
     * session, les droits redeviennent deux listes plates selon leur portee. C'est ce qui
     * permet d'introduire les modules sans toucher au contrat que consomment les backs metier.
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "app_user_module_right",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "module_right_id"))
    private Set<ModuleRight> droits = new LinkedHashSet<>();

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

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

    /** Libelle affichable, avec repli sur l'identifiant quand l'etat civil est inconnu. */
    public String fullNameOrEmail() {
        String full = ((firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName)).trim();
        return full.isEmpty() ? email : full;
    }

    public Long getId() { return id; }
    public AuthApplication getApplication() { return application; }
    public void setApplication(AuthApplication application) { this.application = application; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Set<ModuleRight> getDroits() { return droits; }
    public void setDroits(Set<ModuleRight> droits) { this.droits = droits; }

    /**
     * Codes des droits actifs de la portee demandee.
     * Les droits desactives, issus d'un module dont le code a evolue, sont ignores.
     */
    public List<String> codesDroits(RightScope portee) {
        return droits.stream()
            .filter(ModuleRight::isActif)
            .filter(droit -> droit.getPortee() == portee)
            .map(ModuleRight::getCode)
            .distinct()
            .sorted()
            .toList();
    }

    public boolean aLeDroit(String code) {
        return droits.stream().anyMatch(droit -> droit.isActif() && droit.getCode().equals(code));
    }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Instant lastLoginAt) { this.lastLoginAt = lastLoginAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
