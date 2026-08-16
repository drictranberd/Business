# auth-lib

Librairie Java à inclure dans chaque back métier. Elle met en place l'authentification
complète : rien à écrire côté application, seulement à configurer.

## Installation

```bash
./mvnw clean install -DskipTests
```

Puis dans le `pom.xml` du back métier :

```xml
<dependency>
    <groupId>com.socle</groupId>
    <artifactId>auth-lib</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

## Configuration

```properties
socle.auth.base-url=http://localhost:8080
socle.auth.app-code=mon-app
socle.auth.service-key=${AUTH_SERVICE_KEY}
socle.auth.cookie-name=socle-session
socle.auth.cache-seconds=30
socle.auth.allowed-origins=http://localhost:4200
socle.auth.public-paths=/actuator/health,/actuator/health/**
```

C'est tout. La chaîne Spring Security, le filtre de session, le CORS et l'injection de
`@CurrentUser` sont posés automatiquement.

## Usage

```java
@GetMapping("/mes-dossiers")
public List<DossierDto> mesDossiers(@CurrentUser UserSession utilisateur) {
    return service.findByOwner(utilisateur.email());
}

@DeleteMapping("/{id}")
@PreAuthorize("hasAuthority('RIGHT_DOSSIERS_SUPPRIMER')")
public void supprimer(@PathVariable Long id) { ... }
```

Les droits `backRightsCodes` de l'utilisateur deviennent des authorities préfixées `RIGHT_`.

## À savoir

- **`@CurrentUser` est la seule source d'identité autorisée.** Ne jamais lire un e-mail ou un
  identifiant dans un en-tête HTTP : un en-tête est posé par le client, donc falsifiable.
- **`cache-seconds` retarde la révocation.** Une déconnexion met jusqu'à ce délai à être prise
  en compte par ce back. Mettre `0` pour une révocation immédiate, au prix d'un appel réseau
  par requête.
- **Chaîne de sécurité sur mesure :** déclarer son propre bean `SecurityFilterChain`, celui de
  la librairie s'efface. Ou poser `socle.auth.auto-security=false`.
