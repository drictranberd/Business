package com.socle.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Template de back metier.
 *
 * <p>L'authentification est entierement fournie par la librairie auth-lib : il n'y a aucune
 * configuration de securite a ecrire ici, seulement les proprietes {@code socle.auth.*}.
 */
@SpringBootApplication
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class SocleApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(SocleApiApplication.class, args);
    }
}
