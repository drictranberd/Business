package com.socle.auth.lib.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injecte la {@link com.socle.auth.lib.model.UserSession} de l'appelant dans un parametre de controleur.
 *
 * <p>C'est la <strong>seule</strong> source d'identite autorisee cote back : elle provient du
 * SecurityContext, rempli apres validation du jeton de session par le service d'authentification.
 * Ne jamais deduire l'identite d'un en-tete HTTP fourni par le client, il est falsifiable.
 *
 * <pre>{@code
 * @GetMapping("/mes-dossiers")
 * public List<DossierDto> mesDossiers(@CurrentUser UserSession user) {
 *     return service.findByOwner(user.email());
 * }
 * }</pre>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUser {
}
