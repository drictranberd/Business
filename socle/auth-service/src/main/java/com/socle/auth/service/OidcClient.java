package com.socle.auth.service;

import com.socle.auth.domain.AuthApplication;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Client OpenID Connect generique.
 *
 * <p>Les endpoints ne sont pas codes en dur : ils sont decouverts sur
 * {@code <issuer>/.well-known/openid-configuration}. Le service fonctionne donc avec n'importe
 * quel fournisseur conforme (Microsoft Entra, Keycloak, Authentik, Google, ...) sans modification
 * de code, uniquement par configuration en base.
 */
@Service
public class OidcClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(OidcClient.class);

    private final RestClient restClient;
    private final ConcurrentHashMap<String, OidcMetadata> metadataCache = new ConcurrentHashMap<>();

    public OidcClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    /** Endpoints publies par le fournisseur d'identite. */
    public record OidcMetadata(String authorizationEndpoint, String tokenEndpoint, String userInfoEndpoint) {}

    /** Informations d'identite renvoyees par le fournisseur. */
    public record OidcUserInfo(String email, String firstName, String lastName) {}

    public OidcMetadata discover(String issuerUrl) {
        return metadataCache.computeIfAbsent(issuerUrl, issuer -> {
            String url = issuer.endsWith("/")
                ? issuer + ".well-known/openid-configuration"
                : issuer + "/.well-known/openid-configuration";

            @SuppressWarnings("unchecked")
            Map<String, Object> body = restClient.get().uri(url).retrieve().body(Map.class);
            if (body == null) {
                throw new IllegalStateException("Decouverte OIDC vide pour " + issuer);
            }
            return new OidcMetadata(
                (String) body.get("authorization_endpoint"),
                (String) body.get("token_endpoint"),
                (String) body.get("userinfo_endpoint"));
        });
    }

    /**
     * Construit l'URL vers laquelle envoyer le navigateur pour lancer la connexion.
     * Le parametre {@code state} sera compare au retour pour verifier que la reponse
     * correspond bien a une demande emise par ce service.
     */
    public String buildAuthorizeUrl(AuthApplication application, String state) {
        OidcMetadata metadata = discover(application.getOidcIssuerUrl());
        String scopes = application.getOidcScopes() == null || application.getOidcScopes().isBlank()
            ? "openid profile email"
            : application.getOidcScopes();

        return metadata.authorizationEndpoint()
            + (metadata.authorizationEndpoint().contains("?") ? "&" : "?")
            + "client_id=" + encode(application.getOidcClientId())
            + "&response_type=code"
            + "&redirect_uri=" + encode(application.getOidcRedirectUri())
            + "&scope=" + encode(scopes)
            + "&state=" + encode(state)
            + "&response_mode=query";
    }

    /** Echange le code d'autorisation contre un jeton d'acces. */
    public String exchangeCodeForAccessToken(AuthApplication application, String code) {
        OidcMetadata metadata = discover(application.getOidcIssuerUrl());

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", application.getOidcRedirectUri());
        form.add("client_id", application.getOidcClientId());
        form.add("client_secret", application.getOidcClientSecret());

        @SuppressWarnings("unchecked")
        Map<String, Object> body = restClient.post()
            .uri(metadata.tokenEndpoint())
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(Map.class);

        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("Le fournisseur d'identite n'a pas renvoye de jeton d'acces");
        }
        return (String) body.get("access_token");
    }

    /** Recupere l'identite de l'utilisateur aupres du fournisseur. */
    public OidcUserInfo fetchUserInfo(AuthApplication application, String accessToken) {
        OidcMetadata metadata = discover(application.getOidcIssuerUrl());

        @SuppressWarnings("unchecked")
        Map<String, Object> body = restClient.get()
            .uri(metadata.userInfoEndpoint())
            .header("Authorization", "Bearer " + accessToken)
            .retrieve()
            .body(Map.class);

        if (body == null) {
            throw new IllegalStateException("Le fournisseur d'identite n'a renvoye aucune information");
        }

        // Tous les fournisseurs ne publient pas les memes attributs : on prend le premier disponible.
        String email = firstNonBlank(
            (String) body.get("email"),
            (String) body.get("preferred_username"),
            (String) body.get("upn"),
            (String) body.get("sub"));

        if (email == null) {
            throw new IllegalStateException("Aucun identifiant utilisateur exploitable dans la reponse OIDC");
        }

        String firstName = (String) body.get("given_name");
        String lastName = (String) body.get("family_name");
        if (firstName == null && lastName == null) {
            String[] parts = splitDisplayName((String) body.get("name"));
            firstName = parts[0];
            lastName = parts[1];
        }

        LOGGER.debug("Identite OIDC recuperee pour {}", email);
        return new OidcUserInfo(email, firstName, lastName);
    }

    private static String[] splitDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return new String[] {null, null};
        }
        String[] tokens = displayName.trim().split("\\s+", 2);
        return new String[] {tokens[0], tokens.length > 1 ? tokens[1] : null};
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
