package com.socle.auth.lib.client;

import com.socle.auth.lib.config.AuthProperties;
import com.socle.auth.lib.config.ModuleProperties;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.web.client.RestClient;

/**
 * Pousse les modules declares par cette application vers le service d'authentification,
 * au demarrage.
 *
 * <p>L'operation est idempotente : rejouee a chaque demarrage, elle met a jour les libelles
 * et reactive les droits revenus dans le code. Les attributions faites par un administrateur
 * ne sont jamais touchees.
 *
 * <p>Un echec ne bloque pas le demarrage par defaut : un service d'authentification
 * momentanement indisponible ne doit pas empecher l'application de servir ses ecrans, et la
 * synchronisation sera rejouee. Passer {@code socle.auth.modules-sync-required} a vrai pour
 * exiger l'inverse, par exemple en integration.
 */
public class ModuleSynchronizer implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModuleSynchronizer.class);

    private final RestClient restClient;
    private final AuthProperties properties;

    public ModuleSynchronizer(RestClient.Builder builder, AuthProperties properties) {
        this.properties = properties;
        this.restClient = builder.baseUrl(properties.getBaseUrl()).build();
    }

    @Override
    public void run(ApplicationArguments args) {
        List<ModuleProperties> modules = properties.getModules();
        if (modules == null || modules.isEmpty()) {
            LOGGER.debug("Aucun module declare, synchronisation ignoree");
            return;
        }

        Map<String, Object> corps = Map.of(
            "appCode", properties.getAppCode(),
            "modules", modules.stream().map(ModuleSynchronizer::versCorps).toList());

        try {
            restClient.post()
                .uri("/api/modules/sync")
                .header("X-Service-Key", properties.getServiceKey())
                .body(corps)
                .retrieve()
                .toBodilessEntity();

            LOGGER.info("{} module(s) synchronise(s) avec le service d'authentification",
                modules.size());
        } catch (RuntimeException e) {
            if (properties.isModulesSyncRequired()) {
                throw new IllegalStateException(
                    "Synchronisation des modules impossible : " + e.getMessage(), e);
            }
            LOGGER.warn("Synchronisation des modules impossible, elle sera rejouee au prochain"
                + " demarrage : {}", e.getMessage());
        }
    }

    private static Map<String, Object> versCorps(ModuleProperties module) {
        return Map.of(
            "code", exiger(module.getCode(), "socle.auth.modules[].code"),
            "libelle", exiger(module.getLibelle(), "socle.auth.modules[].libelle"),
            "icone", module.getIcone() == null ? "" : module.getIcone(),
            "route", module.getRoute() == null ? "" : module.getRoute(),
            "position", module.getPosition(),
            "droits", module.getDroits().stream()
                .map(droit -> Map.of(
                    "code", exiger(droit.getCode(), "socle.auth.modules[].droits[].code"),
                    "libelle", droit.getLibelle() == null ? droit.getCode() : droit.getLibelle(),
                    "portee", droit.getPortee()))
                .toList());
    }

    private static String exiger(String valeur, String propriete) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException("Propriete obligatoire non renseignee : " + propriete);
        }
        return valeur;
    }
}
