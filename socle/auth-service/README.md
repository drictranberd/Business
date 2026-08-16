# auth-service

Service d'authentification multi-applications. Mot de passe local, SSO OpenID Connect, ou les
deux — au choix pour chaque application, sans recompilation.

## Modèle de données

| Table | Contenu |
|---|---|
| `auth_application` | Une ligne par application : code, URL du front, modes actifs, configuration OIDC, empreinte de la clé de service. |
| `app_user` | Utilisateurs, rattachés à une application. `password_hash` vide = connexion SSO uniquement. |
| `app_user_front_right` / `app_user_back_right` | Droits, exploités respectivement par le front et le back. |
| `auth_session` | Sessions actives. Seule l'empreinte SHA-256 du jeton est stockée. |

La session n'est pas rattachée à une application : c'est ce qui permet la connexion unique
entre plusieurs applications partageant un domaine de cookie. L'autorisation, elle, reste
vérifiée application par application au moment de la validation.

## Endpoints

### Appelés par les fronts

| Méthode | Chemin | Rôle |
|---|---|---|
| `GET` | `/api/oauth2/{app}/config` | Modes de connexion actifs. La page de connexion se construit à partir de cette réponse. |
| `GET` | `/api/oauth2/{app}/redirect/OIDC` | Retour du fournisseur d'identité. |
| `POST` | `/api/auth/{app}/login` | Connexion par e-mail et mot de passe. |
| `GET` | `/api/auth/{app}/is-connected` | Session courante, ou 401. |
| `POST` | `/api/auth/{app}/disconnect` | Déconnexion. |
| `POST` | `/api/auth/{app}/change-password` | Changement de mot de passe. Révoque toutes les sessions. |
| `POST` | `/api/auth/{app}/redirect-to-after-login` | Mémorise la destination post-connexion. |
| `GET` | `/api/auth/{app}/users` | Liste des utilisateurs. Droit `USERS_READ` requis. |

### Appelé par les backs métier

| Méthode | Chemin | Rôle |
|---|---|---|
| `POST` | `/api/sessions/validate` | Valide un jeton. En-tête `X-Service-Key` obligatoire. **Ne jamais exposer sur Internet.** |

## Première mise en service

Aucun `INSERT` manuel : l'application et son administrateur sont créés au premier démarrage à
partir de `socle.bootstrap.*` (voir `deploy/.env.exemple`). Le traitement ne fait rien si
l'application existe déjà.

## Mesures de sécurité en place

- Jetons de session tirés sur 256 bits, stockés uniquement sous forme d'empreinte SHA-256.
- Mots de passe et clés de service en BCrypt, coût 12.
- Comparaison à durée constante sur les comptes absents : le temps de réponse ne révèle pas
  quels comptes existent.
- Limitation des tentatives de connexion, par application et par identifiant.
- Paramètre `state` vérifié au retour OIDC : une réponse non sollicitée est rejetée.
- Destination post-connexion restreinte à l'hôte du front déclaré, pour qu'un lien forgé ne
  puisse pas rediriger vers un site tiers après authentification.
- Cookie `HttpOnly`, `SameSite=Lax`, `Secure` en production.

## Limites connues

- **Le secret client OIDC est en clair en base.** Acceptable si l'accès à la base est
  restreint ; à chiffrer si le contexte l'exige.
- **Le compteur de tentatives vit en mémoire.** Il est remis à zéro au redémarrage et n'est pas
  partagé entre instances. Suffisant pour un déploiement à instance unique, qui est le mode
  prévu ; un déploiement en plusieurs exemplaires demanderait un compteur partagé.
- **Pas de renouvellement du jeton OIDC.** La session vit sa propre durée, indépendamment du
  fournisseur d'identité. Une révocation côté annuaire ne coupe donc pas la session en cours.
- **Aucun test automatisé** à ce stade.
