# 03 — Sécurité

À lire avant d'exposer une application sur Internet. Un socle interne et un socle vendu à des
clients extérieurs ne tolèrent pas les mêmes approximations : sur un réseau d'entreprise, une
faiblesse est amortie par le périmètre ; sur Internet, elle est exploitable directement.

## Règles à ne pas contourner

### 1. L'identité vient de `@CurrentUser`, jamais d'un en-tête

```java
// Correct
public Dto creer(@CurrentUser UserSession utilisateur) { ... }

// À proscrire
public Dto creer(@RequestHeader("X-User-Email") String email) { ... }
```

Un en-tête est écrit par le client. N'importe qui peut envoyer
`X-User-Email: patron@client.fr` avec `curl` et se faire passer pour qui il veut. Seul le
cookie, validé côté serveur par `auth-service`, prouve quelque chose.

Ce point est la raison pour laquelle `credentialsInterceptor` du socle n'ajoute aucun en-tête
d'identité, contrairement à un schéma répandu.

### 2. Un contrôle côté front ne protège rien

`authGuard`, `hasRight()` et `requiredRight` servent le confort de navigation. Ils sont
contournables en trois clics dans les outils du navigateur. La protection réelle est
`@PreAuthorize` côté back, sur chaque opération sensible.

Règle pratique : tout écran masqué par un droit front doit avoir son équivalent `@PreAuthorize`
sur les endpoints correspondants.

### 3. `/api/sessions/validate` reste interne

C'est un échange entre services, protégé par la clé de service. Caddy le bloque explicitement.
L'exposer offrirait une surface d'attaque sur cette clé, sans aucun usage légitime depuis un
navigateur.

### 4. Les secrets ne quittent pas `deploy/.env`

Ni dans un dépôt, ni dans un front, ni dans un `application.properties` versionné. Le fichier
est en `chmod 600` et listé dans `.gitignore`.

Secrets concernés : mot de passe de la base, clé de service, secret client OIDC, mot de passe
administrateur initial.

### 5. Une sauvegarde non testée n'est pas une sauvegarde

Exécuter `restauration.sh` au moins une fois par client, sur une machine de test. Une archive
corrompue ne se découvre pas le jour de l'incident.

## Ce qui est déjà en place

| Mesure | Où |
|---|---|
| Jetons de session sur 256 bits, stockés en SHA-256 uniquement | `SessionService` |
| Mots de passe et clés de service en BCrypt coût 12 | `SecurityConfig`, `AppUserService` |
| Comparaison à durée constante sur compte absent | `AppUserService.authenticateLocal` |
| Limitation des tentatives de connexion | `LoginRateLimiter` |
| Paramètre `state` vérifié au retour OIDC | `AuthService.loginOidc` |
| Destination post-connexion restreinte à l'hôte du front déclaré | `AuthService.storeRedirectAfterLogin` |
| Cookie `HttpOnly`, `SameSite=Lax`, `Secure` en production | `SessionCookie` |
| CORS avec origines énumérées, jamais de joker | `SecurityConfig`, `SocleAuthAutoConfiguration` |
| HSTS, `X-Content-Type-Options`, `X-Frame-Options` | `Caddyfile` |
| Conteneurs exécutés sans privilèges root | `Dockerfile` |
| Base non exposée sur le réseau de l'hôte | `compose.yml` |
| Verrou optimiste sur les entités métier | `BaseEntity.version` |

## Pourquoi le jeton est haché

`auth_session` ne contient que l'empreinte SHA-256 du jeton. Une copie de la base — sauvegarde
égarée, accès en lecture d'un prestataire, injection SQL — ne permet donc pas de rejouer les
sessions en cours. Le jeton en clair n'existe que dans le cookie du navigateur.

Le hachage est volontairement SHA-256 et non BCrypt : le jeton est déjà aléatoire sur 256 bits,
il n'y a rien à deviner par force brute, et la validation a lieu à chaque requête.

## Points à traiter avant de monter en charge

| Sujet | État | Quand s'en occuper |
|---|---|---|
| Secret client OIDC en clair en base | à faire | Si un client l'exige, ou dès qu'un tiers accède à la base |
| Compteur de tentatives en mémoire | accepté | Si un déploiement passe en plusieurs instances |
| Aucun test automatisé | à faire | Avant la deuxième application en production |
| Journal d'audit des connexions | à faire | Si un client demande une traçabilité formelle |
| Réinitialisation de mot de passe en autonomie | à faire | Dès que le support téléphonique devient pénible |
| Renouvellement du jeton OIDC | accepté | Si un client exige qu'une désactivation coupe la session en cours |

## Obligations légales à ne pas oublier

Si l'application traite des données personnelles — un nom de client suffit — tu es
sous-traitant au sens du RGPD :

- **Contrat de sous-traitance** avec chaque client. Une page suffit, mais elle doit exister.
- **Registre des traitements**, même minimal.
- **Notification sous 72 h** en cas de violation de données.
- **Suppression sur demande**, dans un délai raisonnable et de façon prouvable.

Et sur le plan assurantiel : une responsabilité civile professionnelle couvrant la perte de
données d'un client. Une pile applicative qui gère la facturation d'une entreprise engage bien
au-delà du montant de la prestation.
