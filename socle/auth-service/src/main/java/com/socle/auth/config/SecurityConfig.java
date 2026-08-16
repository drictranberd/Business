package com.socle.auth.config;

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Securite du service d'authentification.
 *
 * <p>Les endpoints sont ouverts au niveau de la chaine de filtres parce qu'ils portent eux-memes
 * leur controle : le cookie de session pour ceux qui s'adressent aux fronts, la cle de service
 * pour la validation appelee par les backs metier.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // Aucun formulaire n'est servi par ce service et les appels sont faits en JSON
            // depuis des origines declarees, avec un cookie SameSite=Lax.
            .csrf(AbstractHttpConfigurer::disable)
            .cors(Customizer.withDefaults())
            .authorizeHttpRequests(requests -> requests
                // Quand un controleur leve une erreur, le conteneur redistribue la requete
                // vers /error. Cette redistribution repasse par la chaine de securite : sans
                // cette autorisation, anyRequest().denyAll() la refuse et toute erreur, quelle
                // qu'elle soit, ressort en 403. Un 401 devient alors indiscernable d'un 500.
                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                // Ces endpoints portent eux-memes leur controle : cookie de session pour
                // ceux destines aux fronts, cle de service pour ceux destines aux backs.
                .requestMatchers("/api/auth/**", "/api/oauth2/**", "/api/sessions/**",
                    "/api/admin/**", "/api/modules/**").permitAll()
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .anyRequest().denyAll())
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Cout 12 : environ 250 ms par verification sur un serveur courant. Assez lent pour
        // decourager une attaque hors ligne, assez rapide pour une connexion interactive.
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(AuthServerProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        // Le cookie de session accompagne les requetes : les origines doivent etre enumerees,
        // le navigateur refuse un joker des lors que les identifiants sont transmis.
        configuration.setAllowedOrigins(properties.getAllowedOrigins());
        // PUT et DELETE sont utilises par l'ecran d'administration.
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
