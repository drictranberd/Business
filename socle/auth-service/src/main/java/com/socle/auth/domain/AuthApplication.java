package com.socle.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Application declaree aupres du service d'authentification.
 *
 * <p>Les colonnes OIDC sont facultatives : une application qui n'utilise que le mode LOCAL
 * les laisse vides.
 */
@Entity
@Table(name = "auth_application")
public class AuthApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant technique utilise dans les URL, ex. {@code suivi-chantier}. */
    @Column(nullable = false, unique = true, length = 100)
    private String code;

    @Column(name = "display_name", nullable = false, length = 255)
    private String displayName;

    /** URL du front, utilisee comme cible de redirection apres connexion. */
    @Column(name = "front_url", nullable = false, length = 500)
    private String frontUrl;

    // --- Apparence, servie au front avant meme la connexion -------------------------

    @Column(length = 300)
    private String subtitle;

    /** URL ou image encodee en donnees. Vide : la premiere lettre du nom est utilisee. */
    @Column(columnDefinition = "text")
    private String logo;

    @Column(name = "accent_color", nullable = false, length = 20)
    private String accentColor = "#4f6ef7";

    @Column(name = "accent_hover_color", nullable = false, length = 20)
    private String accentHoverColor = "#3b5ae0";

    @Column(name = "accent_light_color", nullable = false, length = 20)
    private String accentLightColor = "#eef1fe";

    @Column(name = "default_route", nullable = false, length = 200)
    private String defaultRoute = "/";

    /** Modes actifs, stockes en liste separee par des virgules, ex. {@code LOCAL,OIDC}. */
    @Column(name = "auth_modes", nullable = false, length = 100)
    private String authModes = AuthMode.LOCAL.name();

    /** URL de l'emetteur OIDC. Les endpoints sont decouverts via /.well-known/openid-configuration. */
    @Column(name = "oidc_issuer_url", length = 500)
    private String oidcIssuerUrl;

    @Column(name = "oidc_client_id", length = 200)
    private String oidcClientId;

    @Column(name = "oidc_client_secret", length = 500)
    private String oidcClientSecret;

    @Column(name = "oidc_scopes", length = 300)
    private String oidcScopes = "openid profile email";

    /** URL de callback complete, declaree a l'identique chez le fournisseur d'identite. */
    @Column(name = "oidc_redirect_uri", length = 500)
    private String oidcRedirectUri;

    /**
     * Cree automatiquement un utilisateur a la premiere connexion OIDC reussie.
     * Si faux, seuls les utilisateurs deja enregistres pour cette application peuvent entrer.
     */
    @Column(name = "oidc_auto_provision", nullable = false)
    private boolean oidcAutoProvision = false;

    /** Empreinte BCrypt de la cle partagee avec le back metier (en-tete X-Service-Key). */
    @Column(name = "service_key_hash", nullable = false, length = 200)
    private String serviceKeyHash;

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

    public Set<AuthMode> modes() {
        Set<AuthMode> modes = new LinkedHashSet<>();
        if (authModes == null || authModes.isBlank()) {
            return modes;
        }
        Arrays.stream(authModes.split(","))
            .map(String::trim)
            .filter(value -> !value.isEmpty())
            .forEach(value -> modes.add(AuthMode.valueOf(value.toUpperCase())));
        return modes;
    }

    public boolean supports(AuthMode mode) {
        return modes().contains(mode);
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getFrontUrl() { return frontUrl; }
    public void setFrontUrl(String frontUrl) { this.frontUrl = frontUrl; }
    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
    public String getLogo() { return logo; }
    public void setLogo(String logo) { this.logo = logo; }
    public String getAccentColor() { return accentColor; }
    public void setAccentColor(String accentColor) { this.accentColor = accentColor; }
    public String getAccentHoverColor() { return accentHoverColor; }
    public void setAccentHoverColor(String accentHoverColor) { this.accentHoverColor = accentHoverColor; }
    public String getAccentLightColor() { return accentLightColor; }
    public void setAccentLightColor(String accentLightColor) { this.accentLightColor = accentLightColor; }
    public String getDefaultRoute() { return defaultRoute; }
    public void setDefaultRoute(String defaultRoute) { this.defaultRoute = defaultRoute; }
    public String getAuthModes() { return authModes; }
    public void setAuthModes(String authModes) { this.authModes = authModes; }
    public String getOidcIssuerUrl() { return oidcIssuerUrl; }
    public void setOidcIssuerUrl(String oidcIssuerUrl) { this.oidcIssuerUrl = oidcIssuerUrl; }
    public String getOidcClientId() { return oidcClientId; }
    public void setOidcClientId(String oidcClientId) { this.oidcClientId = oidcClientId; }
    public String getOidcClientSecret() { return oidcClientSecret; }
    public void setOidcClientSecret(String oidcClientSecret) { this.oidcClientSecret = oidcClientSecret; }
    public String getOidcScopes() { return oidcScopes; }
    public void setOidcScopes(String oidcScopes) { this.oidcScopes = oidcScopes; }
    public String getOidcRedirectUri() { return oidcRedirectUri; }
    public void setOidcRedirectUri(String oidcRedirectUri) { this.oidcRedirectUri = oidcRedirectUri; }
    public boolean isOidcAutoProvision() { return oidcAutoProvision; }
    public void setOidcAutoProvision(boolean oidcAutoProvision) { this.oidcAutoProvision = oidcAutoProvision; }
    public String getServiceKeyHash() { return serviceKeyHash; }
    public void setServiceKeyHash(String serviceKeyHash) { this.serviceKeyHash = serviceKeyHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
