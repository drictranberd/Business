# 01 — Architecture

## Les cinq projets

| Projet | Nature | Livrable |
|---|---|---|
| `auth-lib` | librairie Java | jar installé dans le dépôt Maven local, inclus par chaque back métier |
| `auth-service` | service Spring Boot | conteneur, un par déploiement client |
| `backend` | template Spring Boot | à dupliquer, devient l'API métier de chaque application |
| `ui-lib` | librairie Angular | consommée sous forme de sources, via alias TypeScript |
| `frontend` | template Angular | à dupliquer, devient le front de chaque application |

`deploy` n'est pas un projet mais l'outillage d'exploitation.

## Vue d'ensemble

```
                          navigateur
                              │
                   cookie de session, HttpOnly
                              │
                              ▼
                          ┌───────┐
                          │ Caddy │   HTTPS automatique, origine unique
                          └───┬───┘
              ┌───────────────┼────────────────┐
              │               │                │
  /api/auth/*                 │            tout le reste
  /api/oauth2/*          /api/* (autre)         │
              │               │                │
              ▼               ▼                ▼
      ┌──────────────┐  ┌──────────┐   ┌──────────────┐
      │ auth-service │  │ API      │   │ fichiers     │
      │              │  │ métier   │   │ Angular      │
      │              │  │(auth-lib)│   └──────────────┘
      └──────┬───────┘  └────┬─────┘
             │               │
             │◄──────────────┘
             │  POST /api/sessions/validate
             │  en-tête X-Service-Key
             │  (réseau interne du compose uniquement)
             ▼
        ┌──────────┐
        │PostgreSQL│   base socle_auth + base socle
        └──────────┘
```

## Qui fait quoi

**Caddy** termine le TLS et aiguille selon le chemin. Tout passe par un seul domaine : le front,
l'API et l'authentification partagent la même origine. Conséquence directe : aucune
configuration CORS n'est nécessaire en production, et le cookie de session circule sans avoir à
partager un domaine parent.

**auth-service** est le seul à savoir comment un utilisateur prouve son identité. Il crée les
sessions, les valide, et connaît la configuration OIDC. Aucun autre projet ne détient de secret
de fournisseur d'identité.

**auth-lib** est incluse dans chaque back métier. Elle extrait le cookie, fait valider le jeton
auprès de `auth-service`, remplit le `SecurityContext`, et pose une chaîne Spring Security par
défaut. Un back métier n'écrit aucun code de sécurité.

**Le back métier** ne contient que du domaine. Il reçoit l'identité par `@CurrentUser` et les
droits sous forme d'authorities `RIGHT_*`.

**ui-lib** fournit tout ce qui se répète d'une application à l'autre : ossature, connexion,
thème, design system. Le front applicatif ne contient que ses écrans métier.

## Le flux d'une requête authentifiée

1. Le navigateur appelle `GET /api/clients`, le cookie part automatiquement.
2. Caddy transmet à l'API métier.
3. `SessionAuthenticationFilter` lit le cookie. Si le jeton est en cache local et encore frais,
   il s'arrête là.
4. Sinon il appelle `POST /api/sessions/validate` sur `auth-service`, avec la clé de service.
5. `auth-service` vérifie la clé, vérifie que la session existe et n'est pas expirée, puis que
   l'utilisateur a bien accès à **cette** application. Il renvoie l'identité et les droits.
6. Le filtre remplit le `SecurityContext`. Le contrôleur s'exécute, `@CurrentUser` est injecté.

Le cache local (`socle.auth.cache-seconds`, 30 s par défaut) évite un aller-retour réseau par
requête. Contrepartie à connaître : une déconnexion met jusqu'à ce délai à être prise en compte
par le back métier. Mettre `0` pour une révocation immédiate.

## Isolation entre clients

Un déploiement = un client = une pile complète, avec ses propres conteneurs, ses propres bases
et ses propres secrets. Aucune donnée n'est partagée entre deux clients, et un incident sur
l'un n'atteint pas les autres.

Le coût de ce choix est réel : mettre à jour vingt clients demande vingt déploiements. C'est
assumé tant que le nombre de clients reste modeste — voir [10 — Décisions](10-decisions.md).

## Connexion unique entre plusieurs applications

Une session n'est pas rattachée à une application. Si plusieurs applications partagent un
domaine parent et que `COOKIE_DOMAIN` vaut ce domaine (ex. `.exemple.fr`), l'utilisateur se
connecte une fois et accède à toutes celles où son compte existe.

L'autorisation reste vérifiée application par application : avoir une session valide ne donne
aucun droit sur une application où l'on n'est pas enregistré.
