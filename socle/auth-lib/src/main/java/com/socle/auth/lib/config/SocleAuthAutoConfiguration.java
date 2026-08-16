package com.socle.auth.lib.config;

import com.socle.auth.lib.client.AuthClient;
import com.socle.auth.lib.client.ModuleSynchronizer;
import com.socle.auth.lib.filter.SessionAuthenticationFilter;
import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.client.RestClient;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Auto-configuration de l'authentification pour un back metier.
 *
 * <p>Une fois la librairie ajoutee au classpath, il suffit de renseigner {@code socle.auth.*}
 * dans la configuration de l'application : la chaine de securite, le filtre de session et
 * l'injection de {@code @CurrentUser} sont mis en place automatiquement.
 *
 * <p>Une application qui a besoin d'une chaine de securite specifique declare son propre
 * bean {@link SecurityFilterChain} : celui par defaut s'efface alors.
 */
@AutoConfiguration
@EnableConfigurationProperties(AuthProperties.class)
public class SocleAuthAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AuthClient socleAuthClient(RestClient.Builder builder, AuthProperties properties) {
        return new AuthClient(builder, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SessionAuthenticationFilter socleSessionAuthenticationFilter(AuthClient client,
                                                                       AuthProperties properties) {
        return new SessionAuthenticationFilter(client, properties);
    }

    /**
     * Declare les modules de cette application au demarrage.
     * Sans module declare dans {@code socle.auth.modules}, le traitement ne fait rien.
     */
    @Bean
    @ConditionalOnMissingBean
    public ModuleSynchronizer socleModuleSynchronizer(RestClient.Builder builder,
                                                      AuthProperties properties) {
        return new ModuleSynchronizer(builder, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public CorsConfigurationSource socleCorsConfigurationSource(AuthProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        // Les identifiants de session circulent en cookie : les origines doivent etre listees
        // explicitement, un joker "*" serait refuse par le navigateur.
        configuration.setAllowedOrigins(properties.getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = "socle.auth", name = "auto-security", matchIfMissing = true)
    @EnableMethodSecurity
    static class DefaultSecurityConfiguration {

        @Bean
        @ConditionalOnMissingBean
        SecurityFilterChain socleSecurityFilterChain(HttpSecurity http,
                                                    SessionAuthenticationFilter sessionFilter,
                                                    AuthProperties properties) throws Exception {
            String[] publicPaths = properties.getPublicPaths().toArray(String[]::new);

            http
                // API sans etat consommee par un front : pas de formulaire, donc pas de CSRF a poser.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                    // Quand un controleur leve une erreur, le conteneur redistribue la
                    // requete vers /error. Cette redistribution repasse par la chaine de
                    // securite : sans cette autorisation, une erreur survenue dans un
                    // traitement authentifie ressort en 403 au lieu de son vrai code.
                    .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD)
                        .permitAll()
                    .requestMatchers(publicPaths).permitAll()
                    .anyRequest().authenticated())
                // Renvoie 401 au lieu d'une redirection vers une page de login inexistante.
                .exceptionHandling(handling ->
                    handling.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(sessionFilter, UsernamePasswordAuthenticationFilter.class);

            return http.build();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CurrentUserWebMvcConfiguration implements WebMvcConfigurer {

        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
            resolvers.add(new CurrentUserArgumentResolver());
        }
    }
}
