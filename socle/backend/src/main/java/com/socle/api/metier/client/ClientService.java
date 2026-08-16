package com.socle.api.metier.client;

import com.socle.api.core.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exemple de service metier : la logique vit ici, le controleur ne fait que traduire HTTP.
 */
@Service
public class ClientService {

    private final ClientRepository repository;

    public ClientService(ClientRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<ClientDto.Lecture> rechercher(String recherche, Pageable pageable) {
        Page<Client> page = recherche == null || recherche.isBlank()
            ? repository.findAll(pageable)
            : repository.findByNomContainingIgnoreCase(recherche.trim(), pageable);
        return page.map(ClientDto.Lecture::de);
    }

    @Transactional(readOnly = true)
    public ClientDto.Lecture parId(Long id) {
        return ClientDto.Lecture.de(charger(id));
    }

    @Transactional
    public ClientDto.Lecture creer(ClientDto.Ecriture demande) {
        Client client = new Client();
        appliquer(client, demande);
        return ClientDto.Lecture.de(repository.save(client));
    }

    @Transactional
    public ClientDto.Lecture modifier(Long id, ClientDto.Ecriture demande) {
        Client client = charger(id);
        appliquer(client, demande);
        return ClientDto.Lecture.de(client);
    }

    @Transactional
    public void supprimer(Long id) {
        repository.delete(charger(id));
    }

    private Client charger(Long id) {
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("Client", id));
    }

    private void appliquer(Client client, ClientDto.Ecriture demande) {
        client.setNom(demande.nom());
        client.setEmail(demande.email());
        client.setTelephone(demande.telephone());
        client.setAdresse(demande.adresse());
        client.setActif(demande.actif());
    }
}
