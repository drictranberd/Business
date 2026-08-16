package com.socle.auth.service;

import com.socle.auth.domain.AppModule;
import com.socle.auth.domain.AuthApplication;
import com.socle.auth.domain.ModuleRight;
import com.socle.auth.domain.RightScope;
import com.socle.auth.dto.ModuleSyncRequest;
import com.socle.auth.repository.AppModuleRepository;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cycle de vie des modules et de leurs droits.
 *
 * <p>Les modules sont declares par les backs metier au demarrage, jamais saisis a la main.
 * L'administration se limite a attribuer ce que le code a declare.
 */
@Service
public class ModuleService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ModuleService.class);

    /** Module fourni par le socle, present dans toute application. */
    public static final String MODULE_ADMINISTRATION = "administration";

    public static final String DROIT_ADMIN = "ADMIN";
    public static final String DROIT_USERS_READ = "USERS_READ";
    public static final String DROIT_USERS_WRITE = "USERS_WRITE";
    public static final String DROIT_SETTINGS_WRITE = "SETTINGS_WRITE";

    private static final List<String[]> DROITS_ADMINISTRATION = List.of(
        new String[] {DROIT_ADMIN, "Administrer l'application", RightScope.BACK.name()},
        new String[] {DROIT_USERS_READ, "Consulter les utilisateurs", RightScope.FRONT.name()},
        new String[] {DROIT_USERS_WRITE, "Gerer les utilisateurs", RightScope.BACK.name()},
        new String[] {DROIT_SETTINGS_WRITE, "Modifier les parametres", RightScope.BACK.name()}
    );

    private static final String ICONE_ADMINISTRATION =
        "<svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\""
            + " width=\"20\" height=\"20\"><circle cx=\"12\" cy=\"12\" r=\"3\"/>"
            + "<path d=\"M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06"
            + "a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09"
            + "A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06"
            + "a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09"
            + "A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06"
            + "A1.65 1.65 0 0 0 9 4.6a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51"
            + " 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9"
            + "a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z\"/></svg>";

    private final AppModuleRepository repository;

    public ModuleService(AppModuleRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<AppModule> listerPour(String applicationCode) {
        return repository.findByApplicationCodeOrderByPositionAscLibelleAsc(applicationCode);
    }

    /**
     * Cree le module d'administration s'il manque, avec ses droits.
     * Appele a la creation d'une application : la migration ne couvre que celles deja en base.
     */
    @Transactional
    public AppModule assurerModuleAdministration(AuthApplication application) {
        Optional<AppModule> existant =
            repository.findByApplicationCodeAndCode(application.getCode(), MODULE_ADMINISTRATION);
        if (existant.isPresent()) {
            return existant.get();
        }

        AppModule module = new AppModule();
        module.setApplication(application);
        module.setCode(MODULE_ADMINISTRATION);
        module.setLibelle("Administration");
        module.setRoute("/administration");
        module.setPosition(900);
        module.setSysteme(true);
        module.setIcone(ICONE_ADMINISTRATION);

        for (String[] definition : DROITS_ADMINISTRATION) {
            module.getDroits().add(construireDroit(module, definition[0], definition[1],
                RightScope.valueOf(definition[2])));
        }
        return repository.save(module);
    }

    /**
     * Applique la declaration d'un back metier.
     *
     * <p>Trois regles gouvernent cette operation :
     * <ul>
     *   <li>les modules declares sont crees ou mis a jour ;</li>
     *   <li>les modules <strong>non</strong> declares ne sont pas touches — un service arrete
     *       n'est pas un module supprime, et desactiver sur cette base ferait disparaitre des
     *       ecrans a la premiere panne ;</li>
     *   <li>un droit absent de la declaration est desactive et non supprime : les attributions
     *       survivent et reprennent effet si le droit revient.</li>
     * </ul>
     *
     * @return nombre de droits nouvellement crees
     */
    @Transactional
    public int synchroniser(AuthApplication application, ModuleSyncRequest demande) {
        int crees = 0;

        for (ModuleSyncRequest.Module declare : demande.modules()) {
            AppModule module = repository
                .findByApplicationCodeAndCode(application.getCode(), declare.code())
                .orElseGet(() -> {
                    AppModule nouveau = new AppModule();
                    nouveau.setApplication(application);
                    nouveau.setCode(declare.code());
                    return nouveau;
                });

            module.setLibelle(declare.libelle());
            module.setIcone(declare.icone());
            module.setRoute(declare.route());
            module.setPosition(declare.position());
            module.setActif(true);

            Map<String, ModuleRight> existants = new HashMap<>();
            module.getDroits().forEach(droit -> existants.put(droit.getCode(), droit));

            Set<String> declares = new LinkedHashSet<>();
            for (ModuleSyncRequest.Droit droitDeclare : declare.droits()) {
                declares.add(droitDeclare.code());
                ModuleRight droit = existants.get(droitDeclare.code());
                if (droit == null) {
                    droit = construireDroit(module, droitDeclare.code(), droitDeclare.libelle(),
                        RightScope.valueOf(droitDeclare.portee()));
                    module.getDroits().add(droit);
                    crees++;
                } else {
                    droit.setLibelle(droitDeclare.libelle());
                    droit.setPortee(RightScope.valueOf(droitDeclare.portee()));
                    droit.setActif(true);
                }
            }

            module.getDroits().stream()
                .filter(droit -> !declares.contains(droit.getCode()))
                .filter(ModuleRight::isActif)
                .forEach(droit -> {
                    LOGGER.info("Droit {} du module {} desactive : absent de la declaration",
                        droit.getCode(), module.getCode());
                    droit.setActif(false);
                });

            repository.save(module);
        }

        LOGGER.info("Synchronisation de {} module(s) pour l'application {} : {} droit(s) cree(s)",
            demande.modules().size(), application.getCode(), crees);
        return crees;
    }

    private ModuleRight construireDroit(AppModule module, String code, String libelle,
                                        RightScope portee) {
        ModuleRight droit = new ModuleRight();
        droit.setModule(module);
        droit.setCode(code);
        droit.setLibelle(libelle);
        droit.setPortee(portee);
        droit.setActif(true);
        return droit;
    }
}
