package com.socle.auth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Demarre l'application contre un PostgreSQL jetable.
 *
 * <p>Ce test parait modeste mais couvre la panne la plus couteuse du projet : il echoue si une
 * migration Flyway est invalide, ou si une entite ne correspond plus au schema. Sans lui,
 * l'ecart ne se decouvrirait qu'au demarrage chez un client, apres deploiement.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AuthServiceApplicationTests {

    @Test
    void leContexteDemarreEtLeSchemaCorrespondAuxEntites() {
        // L'assertion est le demarrage lui-meme : Flyway applique les migrations, puis
        // Hibernate valide les entites contre le schema obtenu.
    }
}
