package com.socle.auth.controller;

import com.socle.auth.domain.AuthApplication;
import com.socle.auth.dto.ModuleSyncRequest;
import com.socle.auth.service.AuthApplicationService;
import com.socle.auth.service.ModuleService;
import jakarta.validation.Valid;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Declaration des modules par un back metier, au demarrage de celui-ci.
 *
 * <p>Endpoint reserve aux services, protege par la cle de service comme
 * {@code /api/sessions/validate} : il n'a aucun usage depuis un navigateur et ne doit pas
 * etre expose sur Internet.
 */
@RestController
@RequestMapping("/api/modules")
public class ModuleSyncController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModuleSyncController.class);

    private final ModuleService moduleService;
    private final AuthApplicationService applicationService;

    public ModuleSyncController(ModuleService moduleService,
                                AuthApplicationService applicationService) {
        this.moduleService = moduleService;
        this.applicationService = applicationService;
    }

    @PostMapping("/sync")
    public Map<String, Object> synchroniser(
        @RequestHeader(value = "X-Service-Key", required = false) String serviceKey,
        @Valid @RequestBody ModuleSyncRequest demande) {

        AuthApplication application = applicationService.requireByCode(demande.appCode());

        if (!applicationService.matchesServiceKey(application, serviceKey)) {
            LOGGER.warn("Cle de service refusee pour la synchronisation des modules de {}",
                demande.appCode());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Cle de service invalide");
        }

        int crees = moduleService.synchroniser(application, demande);
        return Map.of(
            "modules", demande.modules().size(),
            "droitsCrees", crees);
    }
}
