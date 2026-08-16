package com.socle.auth.config;

import com.socle.auth.domain.AppModule;
import com.socle.auth.domain.AppUser;
import com.socle.auth.domain.AuthApplication;
import com.socle.auth.repository.AppUserRepository;
import com.socle.auth.repository.AuthApplicationRepository;
import com.socle.auth.service.ModuleService;
import java.util.LinkedHashSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cree au premier demarrage l'application et son compte administrateur, a partir de la
 * configuration {@code socle.bootstrap.*}.
 *
 * <p>C'est ce qui permet a un nouveau deploiement de fonctionner sans aucune insertion SQL
 * manuelle. Le traitement ne fait rien si l'application existe deja, il est donc sans effet
 * aux demarrages suivants.
 */
@Configuration
@EnableConfigurationProperties(BootstrapRunner.BootstrapProperties.class)
public class BootstrapRunner implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(BootstrapRunner.class);

    private final BootstrapProperties properties;
    private final AuthApplicationRepository applicationRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ModuleService moduleService;

    public BootstrapRunner(BootstrapProperties properties,
                           AuthApplicationRepository applicationRepository,
                           AppUserRepository userRepository,
                           PasswordEncoder passwordEncoder,
                           ModuleService moduleService) {
        this.properties = properties;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.moduleService = moduleService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (properties.getAppCode() == null || properties.getAppCode().isBlank()) {
            return;
        }
        if (applicationRepository.existsByCode(properties.getAppCode())) {
            LOGGER.debug("Application {} deja presente, initialisation ignoree", properties.getAppCode());
            return;
        }

        AuthApplication application = new AuthApplication();
        application.setCode(properties.getAppCode());
        application.setDisplayName(properties.getAppName() == null
            ? properties.getAppCode() : properties.getAppName());
        application.setFrontUrl(properties.getFrontUrl());
        application.setAuthModes(properties.getAuthModes());
        application.setOidcIssuerUrl(blankToNull(properties.getOidcIssuerUrl()));
        application.setOidcClientId(blankToNull(properties.getOidcClientId()));
        application.setOidcClientSecret(blankToNull(properties.getOidcClientSecret()));
        application.setOidcRedirectUri(blankToNull(properties.getOidcRedirectUri()));
        application.setOidcAutoProvision(properties.isOidcAutoProvision());
        application.setServiceKeyHash(passwordEncoder.encode(properties.getServiceKey()));
        applicationRepository.save(application);

        LOGGER.info("Application {} creee", application.getCode());

        if (properties.getAdminEmail() == null || properties.getAdminEmail().isBlank()) {
            return;
        }

        // Le module d'administration est fourni par le socle : la migration ne l'a cree que
        // pour les applications deja en base, il faut donc le poser ici pour une nouvelle.
        AppModule administration = moduleService.assurerModuleAdministration(application);

        AppUser admin = new AppUser();
        admin.setApplication(application);
        admin.setEmail(properties.getAdminEmail());
        admin.setFirstName("Administrateur");
        admin.setLastName("");
        admin.setActive(true);
        // Le premier compte recoit tous les droits d'administration : sans cela, personne
        // ne pourrait ouvrir l'ecran qui sert justement a attribuer les droits.
        admin.setDroits(new LinkedHashSet<>(administration.getDroits()));

        if (properties.getAdminPassword() != null && !properties.getAdminPassword().isBlank()) {
            admin.setPasswordHash(passwordEncoder.encode(properties.getAdminPassword()));
            // Le mot de passe initial transite par la configuration de deploiement :
            // il doit etre remplace par l'utilisateur des sa premiere connexion.
            admin.setMustChangePassword(true);
        }
        userRepository.save(admin);
        LOGGER.info("Compte administrateur {} cree sur l'application {}",
            admin.getEmail(), application.getCode());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** Valeurs d'initialisation, fournies par variables d'environnement au deploiement. */
    @ConfigurationProperties(prefix = "socle.bootstrap")
    public static class BootstrapProperties {

        private String appCode;
        private String appName;
        private String frontUrl = "http://localhost:4200";
        private String authModes = "LOCAL";
        private String serviceKey = "";
        private String adminEmail;
        private String adminPassword;
        private String oidcIssuerUrl;
        private String oidcClientId;
        private String oidcClientSecret;
        private String oidcRedirectUri;
        private boolean oidcAutoProvision = false;

        public String getAppCode() { return appCode; }
        public void setAppCode(String appCode) { this.appCode = appCode; }
        public String getAppName() { return appName; }
        public void setAppName(String appName) { this.appName = appName; }
        public String getFrontUrl() { return frontUrl; }
        public void setFrontUrl(String frontUrl) { this.frontUrl = frontUrl; }
        public String getAuthModes() { return authModes; }
        public void setAuthModes(String authModes) { this.authModes = authModes; }
        public String getServiceKey() { return serviceKey; }
        public void setServiceKey(String serviceKey) { this.serviceKey = serviceKey; }
        public String getAdminEmail() { return adminEmail; }
        public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }
        public String getAdminPassword() { return adminPassword; }
        public void setAdminPassword(String adminPassword) { this.adminPassword = adminPassword; }
        public String getOidcIssuerUrl() { return oidcIssuerUrl; }
        public void setOidcIssuerUrl(String oidcIssuerUrl) { this.oidcIssuerUrl = oidcIssuerUrl; }
        public String getOidcClientId() { return oidcClientId; }
        public void setOidcClientId(String oidcClientId) { this.oidcClientId = oidcClientId; }
        public String getOidcClientSecret() { return oidcClientSecret; }
        public void setOidcClientSecret(String oidcClientSecret) { this.oidcClientSecret = oidcClientSecret; }
        public String getOidcRedirectUri() { return oidcRedirectUri; }
        public void setOidcRedirectUri(String oidcRedirectUri) { this.oidcRedirectUri = oidcRedirectUri; }
        public boolean isOidcAutoProvision() { return oidcAutoProvision; }
        public void setOidcAutoProvision(boolean oidcAutoProvision) { this.oidcAutoProvision = oidcAutoProvision; }
    }
}
