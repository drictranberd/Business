package com.socle.auth.lib.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration du back metier vis-a-vis du service d'authentification.
 *
 * <pre>{@code
 * socle:
 *   auth:
 *     base-url: http://localhost:8080
 *     app-code: mon-app           # doit correspondre au code en base du service d'auth
 *     service-key: ${AUTH_SERVICE_KEY}
 *     cookie-name: socle-session
 *     cache-seconds: 30
 *     public-paths:
 *       - /actuator/health/**
 * }</pre>
 */
@ConfigurationProperties(prefix = "socle.auth")
public class AuthProperties {

    /** URL de base du service d'authentification, sans slash final. */
    private String baseUrl = "http://localhost:8080";

    /** Code de cette application, tel qu'enregistre dans le service d'authentification. */
    private String appCode;

    /** Cle partagee avec le service d'authentification (en-tete X-Service-Key). */
    private String serviceKey;

    /** Nom du cookie portant le jeton de session. */
    private String cookieName = "socle-session";

    /** Duree de mise en cache locale d'une session validee. 0 desactive le cache. */
    private int cacheSeconds = 30;

    /** Chemins accessibles sans authentification. */
    private List<String> publicPaths = List.of("/actuator/health/**");

    /** Origines autorisees par CORS. Les identifiants etant envoyes, les jokers sont interdits. */
    private List<String> allowedOrigins = List.of("http://localhost:4200");

    /** Laisser la librairie declarer la chaine de filtres Spring Security par defaut. */
    private boolean autoSecurity = true;

    /**
     * Modules portes par ce back metier, pousses au service d'authentification au demarrage.
     * Generalement un seul. Vide : aucune synchronisation n'a lieu.
     */
    private List<ModuleProperties> modules = new java.util.ArrayList<>();

    /**
     * Faire echouer le demarrage si la synchronisation des modules echoue.
     *
     * <p>Faux par defaut : un service d'authentification momentanement indisponible ne doit
     * pas empecher l'application de demarrer, d'autant que la synchronisation est rejouee au
     * demarrage suivant. Passer a vrai en integration, ou l'ecart doit etre visible.
     */
    private boolean modulesSyncRequired = false;

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getAppCode() { return appCode; }
    public void setAppCode(String appCode) { this.appCode = appCode; }
    public String getServiceKey() { return serviceKey; }
    public void setServiceKey(String serviceKey) { this.serviceKey = serviceKey; }
    public String getCookieName() { return cookieName; }
    public void setCookieName(String cookieName) { this.cookieName = cookieName; }
    public int getCacheSeconds() { return cacheSeconds; }
    public void setCacheSeconds(int cacheSeconds) { this.cacheSeconds = cacheSeconds; }
    public List<String> getPublicPaths() { return publicPaths; }
    public void setPublicPaths(List<String> publicPaths) { this.publicPaths = publicPaths; }
    public List<String> getAllowedOrigins() { return allowedOrigins; }
    public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
    public boolean isAutoSecurity() { return autoSecurity; }
    public void setAutoSecurity(boolean autoSecurity) { this.autoSecurity = autoSecurity; }
    public List<ModuleProperties> getModules() { return modules; }
    public void setModules(List<ModuleProperties> modules) { this.modules = modules; }
    public boolean isModulesSyncRequired() { return modulesSyncRequired; }
    public void setModulesSyncRequired(boolean modulesSyncRequired) { this.modulesSyncRequired = modulesSyncRequired; }
}
