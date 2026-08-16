package com.socle.auth.controller;

import com.socle.auth.domain.AuthApplication;
import com.socle.auth.dto.Requests;
import com.socle.auth.dto.UserSessionResponse;
import com.socle.auth.service.AuthApplicationService;
import com.socle.auth.service.AuthService;
import jakarta.validation.Valid;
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
 * Endpoint reserve aux backs metier, appele par auth-lib.
 *
 * <p>Il n'est pas destine aux navigateurs : l'appelant doit presenter la cle de service de
 * l'application concernee. Cette cle ne doit donc jamais se retrouver dans un front.
 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(SessionController.class);

    private final AuthService authService;
    private final AuthApplicationService applicationService;

    public SessionController(AuthService authService, AuthApplicationService applicationService) {
        this.authService = authService;
        this.applicationService = applicationService;
    }

    @PostMapping("/validate")
    public UserSessionResponse validate(@RequestHeader(value = "X-Service-Key", required = false) String serviceKey,
                                        @Valid @RequestBody Requests.ValidateSession request) {
        AuthApplication application = applicationService.requireByCode(request.appCode());

        if (!applicationService.matchesServiceKey(application, serviceKey)) {
            LOGGER.warn("Cle de service refusee pour l'application {}", request.appCode());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Cle de service invalide");
        }

        return authService.validate(request.sessionToken(), request.appCode())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session invalide"));
    }
}
