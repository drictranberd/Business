package com.socle.auth.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration du service d'authentification.
 * Tout est surchargeable par variable d'environnement, voir application.yml.
 */
@ConfigurationProperties(prefix = "socle.auth-server")
public class AuthServerProperties {

    /** Nom du cookie de session pose sur le navigateur. */
    private String cookieName = "socle-session";

    /**
     * Domaine du cookie. Le renseigner avec un domaine parent, ex. {@code .exemple.fr},
     * pour partager la session entre plusieurs applications (connexion unique).
     * Laisser vide pour limiter le cookie a l'hote courant.
     */
    private String cookieDomain = "";

    /** Impose l'envoi du cookie en HTTPS uniquement. Doit valoir vrai en production. */
    private boolean cookieSecure = true;

    /** Duree de vie d'une session. */
    private Duration sessionTtl = Duration.ofHours(8);

    /** Origines des fronts autorisees a appeler ce service. */
    private List<String> allowedOrigins = List.of("http://localhost:4200");

    /** Nombre de tentatives de connexion locale echouees tolerees par fenetre. */
    private int loginMaxAttempts = 10;

    /** Duree de la fenetre de comptage des tentatives. */
    private Duration loginWindow = Duration.ofMinutes(5);

    public String getCookieName() { return cookieName; }
    public void setCookieName(String cookieName) { this.cookieName = cookieName; }
    public String getCookieDomain() { return cookieDomain; }
    public void setCookieDomain(String cookieDomain) { this.cookieDomain = cookieDomain; }
    public boolean isCookieSecure() { return cookieSecure; }
    public void setCookieSecure(boolean cookieSecure) { this.cookieSecure = cookieSecure; }
    public Duration getSessionTtl() { return sessionTtl; }
    public void setSessionTtl(Duration sessionTtl) { this.sessionTtl = sessionTtl; }
    public List<String> getAllowedOrigins() { return allowedOrigins; }
    public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
    public int getLoginMaxAttempts() { return loginMaxAttempts; }
    public void setLoginMaxAttempts(int loginMaxAttempts) { this.loginMaxAttempts = loginMaxAttempts; }
    public Duration getLoginWindow() { return loginWindow; }
    public void setLoginWindow(Duration loginWindow) { this.loginWindow = loginWindow; }
}
