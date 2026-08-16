package com.socle.api.core;

import com.socle.auth.lib.model.UserSession;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Renseigne automatiquement les colonnes {@code created_by} et {@code updated_by}.
 *
 * <p>L'auteur provient du SecurityContext, donc d'une session validee par le service
 * d'authentification. Il n'est jamais lu dans un en-tete ou un champ envoye par le client :
 * une piste d'audit alimentee par l'appelant ne vaudrait rien.
 */
@Configuration
public class JpaAuditingConfig {

    @Bean
    public AuditorAware<String> auditorAware() {
        return () -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof UserSession session) {
                return Optional.of(session.email());
            }
            // Traitements planifies et migrations n'ont pas d'utilisateur.
            return Optional.of("systeme");
        };
    }
}
