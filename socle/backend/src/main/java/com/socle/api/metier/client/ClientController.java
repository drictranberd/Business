package com.socle.api.metier.client;

import com.socle.auth.lib.annotation.CurrentUser;
import com.socle.auth.lib.model.UserSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exemple de controleur REST, a dupliquer pour chaque ressource du domaine.
 *
 * <p>Points a reproduire :
 * <ul>
 *   <li>l'identite vient de {@link CurrentUser}, jamais d'un en-tete ou d'un champ du corps ;</li>
 *   <li>les droits sont verifies par {@link PreAuthorize} sur les operations sensibles ;</li>
 *   <li>les listes sont paginees des le depart, pour ne pas avoir a y revenir plus tard.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClientController.class);

    private final ClientService service;

    public ClientController(ClientService service) {
        this.service = service;
    }

    @GetMapping
    public Page<ClientDto.Lecture> lister(
        @RequestParam(name = "recherche", required = false) String recherche,
        @PageableDefault(size = 25, sort = "nom") Pageable pageable) {
        return service.rechercher(recherche, pageable);
    }

    @GetMapping("/{id}")
    public ClientDto.Lecture parId(@PathVariable("id") Long id) {
        return service.parId(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('RIGHT_CLIENTS_ECRIRE')")
    public ResponseEntity<ClientDto.Lecture> creer(@Valid @RequestBody ClientDto.Ecriture demande,
                                                   @CurrentUser UserSession utilisateur) {
        ClientDto.Lecture cree = service.creer(demande);
        LOGGER.info("Client {} cree par {}", cree.id(), utilisateur.email());
        return ResponseEntity.status(HttpStatus.CREATED).body(cree);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('RIGHT_CLIENTS_ECRIRE')")
    public ClientDto.Lecture modifier(@PathVariable("id") Long id,
                                      @Valid @RequestBody ClientDto.Ecriture demande) {
        return service.modifier(id, demande);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('RIGHT_CLIENTS_SUPPRIMER')")
    public ResponseEntity<Void> supprimer(@PathVariable("id") Long id,
                                          @CurrentUser UserSession utilisateur) {
        service.supprimer(id);
        LOGGER.info("Client {} supprime par {}", id, utilisateur.email());
        return ResponseEntity.noContent().build();
    }
}
