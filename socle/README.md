# Socle applicatif

Base technique réutilisable pour livrer rapidement des applications métier à des petites
structures. Cinq projets indépendants, aucune référence à un client ou à une entreprise
particulière : un nouveau projet se démarre en clonant ce dossier.

## Projets

| Dossier | Nature | Distribution |
|---|---|---|
| `auth-lib` | librairie Java | `com.socle:auth-lib` — filtre de session, `@CurrentUser`, chaîne de sécurité par défaut |
| `bom` | nomenclature Maven | `com.socle:socle-bom` — une ligne à changer pour aligner tout le socle |
| `ui-lib` | librairie Angular | `@drictranberd/socle-ui` — design system, ossature, connexion adaptative, thème |
| `auth-service` | service Spring Boot | `ghcr.io/drictranberd/socle-auth-service` — mot de passe local **et/ou** SSO OIDC |
| `backend` | template Spring Boot | copié dans chaque projet |
| `frontend` | template Angular | copié dans chaque projet |
| `deploy` | exploitation | copié — Caddy, Compose, scripts de déploiement et de sauvegarde |

Les librairies sont **publiées et versionnées**, les templates sont **copiés**. Un tag `v1.2.0`
publie les quatre artefacts sous cette même version — voir
[doc/11 — Gestion des versions](doc/11-versions.md).

Stack : Java 21, Spring Boot 4.1, PostgreSQL 17, Flyway, Angular 21, Caddy, Docker Compose.

## Documentation

Tout est dans [doc/](doc/README.md), une fiche par sujet :

[architecture](doc/01-architecture.md) · [authentification](doc/02-authentification.md) ·
[sécurité](doc/03-securite.md) · [base de données](doc/04-base-de-donnees.md) ·
[développement local](doc/05-developpement.md) · [nouveau projet](doc/06-nouveau-projet.md) ·
[déploiement](doc/07-deploiement.md) · [exploitation](doc/08-exploitation.md) ·
[dépannage](doc/09-depannage.md) · [décisions techniques](doc/10-decisions.md) ·
[gestion des versions](doc/11-versions.md)

## Le point central : le SSO est optionnel

Chaque application déclare ses modes de connexion en base, dans `auth_application.auth_modes` :

| Valeur | Page de connexion affichée |
|---|---|
| `LOCAL` | formulaire adresse e-mail + mot de passe |
| `OIDC` | bouton « Connexion avec le compte de l'entreprise » |
| `LOCAL,OIDC` | les deux, séparés par un trait |

Le front ne code rien en dur : il appelle `GET /api/oauth2/{app}/config`, reçoit la liste des
modes actifs et construit sa page en conséquence. La même image Docker sert donc un client
sous Microsoft 365 et un client sans annuaire.

Le SSO est **générique**, pas lié à Microsoft : seule l'URL de l'émetteur est configurée, les
points d'entrée sont découverts sur `<émetteur>/.well-known/openid-configuration`. Entra,
Keycloak, Authentik et Google fonctionnent sans modification de code.

## Comment ça s'articule

```
navigateur
    │  cookie de session, HttpOnly
    ▼
  Caddy  ──────────────────────────────────────────────┐
    │  /api/auth/*, /api/oauth2/*                      │  /api/*
    ▼                                                  ▼
auth-service                                    back métier (auth-lib)
    │  crée et valide les sessions                     │
    │◄─────── POST /api/sessions/validate ─────────────┘
    │         en-tête X-Service-Key                  (réseau interne uniquement)
    ▼
PostgreSQL
```

Les deux modes de connexion aboutissent à la même session. Un back métier valide un jeton sans
jamais savoir si l'utilisateur est passé par un mot de passe ou par le SSO.

## Démarrage rapide

```bash
# 1. Base de données
docker run -d --name socle-db -p 5432:5432 \
  -e POSTGRES_USER=socle -e POSTGRES_PASSWORD=socle -e POSTGRES_DB=socle_auth \
  postgres:17-alpine
docker exec socle-db psql -U socle -d socle_auth -c "CREATE DATABASE socle OWNER socle;"

# 2. Librairie d'authentification, à installer avant tout back métier
cd auth-lib && ./mvnw clean install -DskipTests && cd ..
```

Suite dans [doc/05 — Développement local](doc/05-developpement.md), et
[doc/06 — Nouveau projet](doc/06-nouveau-projet.md) pour créer une application client.

## Règles de sécurité à ne pas contourner

Détail et justification dans [doc/03 — Sécurité](doc/03-securite.md).

- **L'identité vient toujours de `@CurrentUser`**, jamais d'un en-tête HTTP. Un en-tête posé
  par le front est falsifiable par n'importe quel client et ne prouve rien. C'est le cookie,
  validé côté serveur, qui fait foi.
- **Un contrôle côté front ne protège rien.** La protection réelle est `@PreAuthorize`.
- **Le schéma appartient à Flyway**, Hibernate est en `validate`. Une divergence fait échouer
  le démarrage plutôt que d'altérer silencieusement une base client.
- **Seule l'empreinte des jetons de session est stockée.** Une copie de la base ne permet pas
  de rejouer les sessions en cours.
- **`/api/sessions/validate` n'est jamais exposé sur Internet.** Caddy le bloque ; c'est un
  échange entre services, protégé par la clé de service.
- **Les secrets vivent dans `deploy/.env`**, jamais dans un dépôt ni dans un front.
- **Une sauvegarde non testée n'est pas une sauvegarde.** Exécuter `restauration.sh` au moins
  une fois par client, sur une machine de test.

## État

Tout compile :

| Projet | Vérification |
|---|---|
| `auth-lib`, `bom`, `auth-service`, `backend` | `mvn package` |
| `ui-lib` | `npm run build` — paquet ng-packagr produit dans `dist/` |
| `frontend` | `ng build` contre la librairie construite |

Ce qui reste à faire avant une mise en production réelle :

- **tests automatisés** — aucun n'est écrit à ce stade ;
- **écran d'administration des utilisateurs** (création, droits, désactivation) : l'API existe
  côté `auth-service`, l'interface reste à faire ;
- **première publication** — les artefacts ne sont pas encore sur le registre. Le template
  `frontend` déclare `@drictranberd/socle-ui@^1.0.0`, qui n'existe qu'une fois le tag `v1.0.0`
  poussé. Voir [doc/11 — Gestion des versions](doc/11-versions.md).
