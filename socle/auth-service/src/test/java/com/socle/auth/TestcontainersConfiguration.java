package com.socle.auth;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Fournit un PostgreSQL jetable aux tests.
 *
 * <p>{@code @ServiceConnection} renseigne automatiquement l'URL, l'utilisateur et le mot de
 * passe : aucune propriete a surcharger dans les tests.
 *
 * <p>La version de l'image est la meme qu'en production. Tester contre une version differente
 * de celle deployee reviendrait a valider autre chose que ce qui tourne chez le client.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>("postgres:17-alpine");
    }
}
