# @drictranberd/socle-ui

Librairie Angular partagée : design system, ossature applicative, connexion, thème clair et
sombre. Publiée sur GitHub Packages, consommée par version.

## Installation dans une application

`.npmrc` à la racine du projet :

```
@drictranberd:registry=https://npm.pkg.github.com
//npm.pkg.github.com/:_authToken=${NODE_AUTH_TOKEN}
```

Puis :

```bash
export PERSONAL_GITHUB_TOKEN=ghp_xxxxx        # jeton avec read:packages
npm install @drictranberd/socle-ui
```

`src/styles.css` :

```css
@import '@drictranberd/socle-ui/styles/socle.css';

/* Couleur d'accent propre à l'application, facultatif */
[data-theme="light"] { --accent: #0ea5e9; --accent-hover: #0284c7; --accent-light: #e0f2fe; }
[data-theme="dark"]  { --accent: #38bdf8; --accent-hover: #7dd3fc; --accent-light: #0c4a6e; }
```

Voir `frontend/src/app/app.config.ts` pour les quatre jetons à fournir, et
[doc/11 — Gestion des versions](../doc/11-versions.md) pour l'authentification au registre.

## Développer la librairie

```bash
npm ci
npm run build          # ng-packagr -> dist/
```

Pour l'essayer dans une application sans publier :

```bash
npm pack ./dist --pack-destination .
cd ../frontend && npm install ../ui-lib/drictranberd-socle-ui-1.0.0.tgz
```

Passer par l'archive et non par `file:../ui-lib/dist` : un chemin vers un dossier crée un lien
symbolique, la librairie résout alors son propre `@angular/core` et deux exemplaires d'Angular
cohabitent — la compilation échoue sur les jetons d'injection. Détail dans
[doc/11 — Gestion des versions](../doc/11-versions.md).

Rétablir la dépendance avant de livrer :

```bash
npm pkg set "dependencies.@drictranberd/socle-ui=^1.0.0"
```

## Contenu

| Élément | Rôle |
|---|---|
| `SocleLoginComponent` | Page de connexion **adaptative** : formulaire, bouton SSO, ou les deux selon la réponse du serveur. |
| `SocleChangePasswordComponent` | Changement de mot de passe, volontaire ou imposé. |
| `SocleLayoutComponent` | Barre latérale repliable, barre supérieure, menu utilisateur, bascule de thème. |
| `AuthService` | Session, connexion, droits. Signaux : `currentUser`, `isAuthenticated`, `fullName`, `initials`. |
| `ThemeService` | Clair / sombre, mémorisé. Suit la préférence système par défaut. |
| `authGuard`, `rightGuard(code)` | Protection des routes. |
| `credentialsInterceptor` | Joint le cookie de session aux appels vers nos serveurs. |
| `sessionExpiredInterceptor` | Renvoie vers la connexion sur 401. |

## Classes du design system

Boutons `.btn` + `.btn-primary` `.btn-secondary` `.btn-danger` `.btn-success` `.btn-icon`
`.btn-link` · Badges `.badge` + `.badge-success` `.badge-warning` `.badge-danger` `.badge-info`
`.badge-accent` `.badge-neutral` `.badge-muted` · Conteneurs `.card` `.page-header`
`.section-header` · Formulaires `.input` `.form-field` `.form-grid` · Modales `.modal-overlay`
`.modal-content` `.modal-header` `.modal-body` `.modal-footer` · Tableaux `.table-wrapper`
`.data-table` · Divers `.progress-bar-container` `.alert-banner` `.empty-state` `.view-toggle`
`.divider`

Toutes les couleurs passent par des variables CSS : redéfinir `--accent*` suffit à
personnaliser une application.

## La page de connexion s'adapte seule

`SocleLoginComponent` appelle `GET /api/oauth2/{app}/config` et affiche ce que le serveur
déclare. Aucun mode n'est codé en dur : la même application sert un client sous SSO et un
client en mot de passe simple, sans branche ni configuration côté front.

## Aucun en-tête d'identité

Contrairement à un schéma répandu, la librairie n'ajoute **pas** d'en-tête du type
`X-User-Email` sur les requêtes. Un en-tête posé par le front est falsifiable par n'importe
quel client : il ne prouve rien. L'identité tient entièrement dans le cookie de session, que le
back fait valider auprès du service d'authentification.
