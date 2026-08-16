# Journal des modifications

Format inspiré de [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/).
Versionnement sémantique adossé au contrat d'échange — voir
[doc/11 — Gestion des versions](doc/11-versions.md).

Un même numéro couvre les quatre artefacts : `com.socle:auth-lib`, `com.socle:socle-bom`,
`@drictranberd/socle-ui`, `ghcr.io/drictranberd/socle-auth-service`.

## [Non publié]

## [1.1.1]

### Corrigé

- **Toute réponse d'erreur ressortait en `403`**, quel que soit son code réel. Quand un
  contrôleur lève une erreur, le conteneur redistribue la requête vers `/error` ; cette
  redistribution repasse par la chaîne de sécurité, où `anyRequest().denyAll()` la refusait.
  Un `401` devenait indiscernable d'un `500`, et le message d'erreur était perdu.

  Le défaut existait depuis la `1.0.0`, invisible tant que seuls les cas nominaux étaient
  vérifiés. Corrigé dans `auth-service` et dans la chaîne par défaut de `auth-lib`, en
  autorisant explicitement les redistributions `ERROR` et `FORWARD`.

## [1.1.0]

Modules, droits par module, et administration depuis l'application.

**Version mineure, aucune rupture.** Le contrat `UserSession` est inchangé : les droits
restent deux listes plates. Le regroupement par module ne sert qu'à l'administration, les
backs métier existants ne voient aucune différence.

### Ajouté

- **Modules** — un module correspond à une application sur mesure déployée chez le client. Il
  est déclaré par le back métier dans `socle.auth.modules[]` et poussé au service
  d'authentification au démarrage. Les codes de droits restent donc alignés sur les
  `@PreAuthorize` du code.
- **Droits par module**, de portée `FRONT` (affichage) ou `BACK` (protection réelle).
- **`SocleAdminComponent`** — écran d'administration en trois volets : utilisateurs et matrice
  des droits, modes de connexion avec configuration SSO, apparence.
- **Apparence servie par le serveur** — nom, sous-titre, logo et couleurs modifiables sans
  redéploiement. `GET /api/auth/{app}/branding` est public : la page de connexion s'affiche aux
  couleurs du client avant toute session.
- **`BrandingService`** côté front, avec repli sur `APP_CONFIG` compilé pour éviter un
  clignotement au chargement.
- Endpoints `/api/admin/{app}/…` : configuration, apparence, connexion, modules, utilisateurs,
  réinitialisation de mot de passe. Session valide et droit `ADMIN` exigés.
- Endpoint `POST /api/modules/sync`, réservé aux services et protégé par la clé de service.

### Modifié

- Les droits ne sont plus de simples chaînes rattachées à un utilisateur : ils appartiennent à
  un module. La migration `V2` reprend l'existant.
- Désactiver un utilisateur révoque désormais ses sessions immédiatement.

### Notes de migration

Rien à faire dans un projet client au-delà de la montée de version. Deux points à connaître :

- Un back métier qui ne déclare aucun module continue de fonctionner ; ses droits ne seront
  simplement pas attribuables depuis l'écran d'administration tant qu'ils ne sont pas déclarés.
- Un droit retiré du code est **désactivé**, pas supprimé : les attributions survivent et
  reprennent effet s'il revient.

> **1.0.2 est la première version complète.**
> `1.0.0` et `1.0.1` sont des publications partielles, produites pendant la mise au point de
> la chaîne : `1.0.1` a bien publié les artefacts Maven et npm, mais pas l'image Docker. Ne
> pas les utiliser. Les numéros publiés sur GitHub Packages étant immuables, ils ne peuvent
> pas être rejoués.

## [1.0.2]

### Corrigé

- Construction de l'image `auth-service` : le service importait `socle-bom`, introuvable
  depuis le contexte Docker qui ne contient que son propre dossier. Le BOM n'y servait qu'aux
  versions Testcontainers, désormais déclarées directement. Le service redevient constructible
  à partir de son seul dossier, ce dont dépend son image.

  Conséquence assumée : la version de Testcontainers est déclarée à deux endroits,
  `auth-service` et `socle-bom`. Les aligner à la main coûte moins cher que de rendre l'image
  dépendante d'un artefact publié — et donc l'ordre des tâches de publication significatif.

## [1.0.1]

### Ajouté

- Les tests de démarrage de `auth-service` et `backend` s'exécutent contre un PostgreSQL
  jetable fourni par Testcontainers, dans la même version qu'en production. Ils vérifient que
  les migrations Flyway s'appliquent et que le schéma correspond aux entités. **Docker est
  désormais requis pour lancer les tests.**

### Corrigé

- Chaîne de publication : `npm version` échouait avec `Version not changed` lorsque le numéro
  du tag correspondait déjà à celui inscrit dans `package.json`. Remplacé par `npm pkg set`,
  qui est idempotent.
- Les versions de Testcontainers ne sont plus gérées par Spring Boot 4 : leur BOM est importé
  par `socle-bom`, que `auth-service` importe désormais lui aussi.
- `spring-boot-starter-restclient` ajouté à `auth-lib` et `auth-service`. Spring Boot 4 a
  séparé les auto-configurations en modules : sans lui, le bean `RestClient.Builder` n'existe
  pas et le contexte refuse de démarrer.

Aucun changement fonctionnel. Les versions Maven publiées étant immuables sur GitHub Packages,
un nouveau numéro est nécessaire dès qu'une publication a été partiellement effectuée.

## [1.0.0]

Version initiale.

### Ajouté

- **auth-service** — authentification multi-applications. Mot de passe local, SSO OpenID
  Connect générique, ou les deux, au choix pour chaque application (`auth_application.auth_modes`).
- **auth-service** — découverte OIDC via `/.well-known/openid-configuration` : Entra, Keycloak,
  Authentik et Google fonctionnent sans modification de code.
- **auth-service** — création automatique de l'application et du compte administrateur au
  premier démarrage, à partir de `socle.bootstrap.*`.
- **auth-lib** — filtre de session, `@CurrentUser`, chaîne Spring Security auto-configurée,
  cache local des sessions validées.
- **socle-ui** — page de connexion adaptative, changement de mot de passe, ossature applicative,
  thème clair et sombre, design system, gardes de route, intercepteurs.
- **backend** — template d'API métier : entité auditée, gestion d'erreurs uniforme, verrou
  optimiste, CRUD d'exemple.
- **frontend** — template d'application Angular câblé sur la librairie.
- **deploy** — Caddy avec HTTPS automatique, Docker Compose, scripts de mise en service,
  déploiement, sauvegarde et restauration.

### Sécurité

- Jetons de session sur 256 bits, stockés uniquement sous forme d'empreinte SHA-256.
- Mots de passe et clés de service en BCrypt, coût 12.
- Comparaison à durée constante sur les comptes absents.
- Limitation des tentatives de connexion, par application et par identifiant.
- Paramètre `state` vérifié au retour OIDC.
- Destination post-connexion restreinte à l'hôte du front déclaré.
- Une clé de service par application, stockée hachée, au lieu d'une clé globale.
- Aucun en-tête d'identité côté front : l'identité vient exclusivement du cookie validé
  côté serveur.

### Notes de migration

Aucune : version initiale.

---

<!--
Modèle pour les versions suivantes.

## [1.1.0] — 2026-09-01

### Ajouté
### Modifié
### Corrigé
### Obsolète        (fonctionne encore, sera retiré à la prochaine majeure)
### Retiré          (implique une version MAJEURE)
### Sécurité
### Notes de migration
-->
