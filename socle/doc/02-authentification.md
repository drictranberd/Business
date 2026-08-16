# 02 — Authentification

## Le principe

Chaque application déclare en base les modes de connexion qu'elle accepte. Le front interroge
le serveur et affiche ce qui correspond. Aucun mode n'est codé en dur nulle part.

| `auth_modes` | Page de connexion |
|---|---|
| `LOCAL` | formulaire adresse e-mail + mot de passe |
| `OIDC` | bouton « Connexion avec le compte de l'entreprise » |
| `LOCAL,OIDC` | les deux, séparés par un trait |

C'est ce qui permet à la même image Docker de servir un client sous Microsoft 365 et un client
artisan sans annuaire.

## Le mécanisme

`GET /api/oauth2/{app}/config` renvoie une map :

```json
{ "LOCAL": "enabled" }                                    formulaire seul
{ "OIDC": "https://login.microsoft.../authorize?..." }    SSO seul
{ "LOCAL": "enabled", "OIDC": "https://..." }             les deux
```

`SocleLoginComponent` construit sa page à partir de cette réponse. Pour la clé `OIDC`, la valeur
est directement l'URL vers laquelle envoyer le navigateur.

## Mode local

### Créer un utilisateur

Il n'y a pas encore d'écran d'administration. En attendant, par SQL :

```sql
-- Empreinte BCrypt à générer d'abord, par exemple :
--   htpasswd -bnBC 12 "" 'MotDePasseChoisi' | tr -d ':\n'

INSERT INTO app_user (application_id, email, first_name, last_name,
                      password_hash, must_change_password, active,
                      created_at, updated_at)
SELECT id, 'jean.dupont@client.fr', 'Jean', 'Dupont',
       '$2a$12$...', TRUE, TRUE, NOW(), NOW()
FROM auth_application WHERE code = 'mon-app';

-- Droits
INSERT INTO app_user_front_right (user_id, code)
SELECT id, 'USERS_READ' FROM app_user WHERE email = 'jean.dupont@client.fr';
```

`must_change_password = TRUE` force le remplacement du mot de passe à la première connexion :
le garde `authGuard` redirige vers `/changer-mot-de-passe` tant que ce n'est pas fait.

### Ce qui protège le formulaire

- BCrypt coût 12, soit environ 250 ms par vérification. Assez lent pour décourager une attaque
  hors ligne sur une base volée, assez rapide pour une connexion interactive.
- Limitation à 10 tentatives par tranche de 5 minutes, par application et par identifiant.
- Sur un compte inexistant, une empreinte factice est quand même vérifiée : le temps de réponse
  ne révèle donc pas quels comptes existent.
- Le message d'erreur est identique dans tous les cas d'échec.

## Mode SSO

### Configuration

Trois valeurs suffisent, dans `deploy/.env` :

```bash
AUTH_MODES=OIDC                  # ou LOCAL,OIDC
OIDC_ISSUER_URL=https://login.microsoftonline.com/<tenant-id>/v2.0
OIDC_CLIENT_ID=...
OIDC_CLIENT_SECRET=...
```

Les points d'entrée ne sont pas codés en dur : ils sont découverts sur
`<émetteur>/.well-known/openid-configuration`. Fournisseurs testables sans modification de
code :

| Fournisseur | URL de l'émetteur |
|---|---|
| Microsoft Entra | `https://login.microsoftonline.com/<tenant-id>/v2.0` |
| Keycloak | `https://auth.exemple.fr/realms/<realm>` |
| Authentik | `https://auth.exemple.fr/application/o/<slug>/` |
| Google | `https://accounts.google.com` |

### Chez le fournisseur d'identité

Déclarer une URL de retour **exactement** identique à celle construite par Compose :

```
https://<domaine>/api/oauth2/<code-app>/redirect/OIDC
```

Un caractère de différence et l'échange échoue avec une erreur du fournisseur, pas du socle.

### Déroulé

```
1. Front  : GET /api/oauth2/mon-app/config
            → { "OIDC": "https://.../authorize?...&state=xyz" }
            Le state est mémorisé dans la session serveur.
2. Front  : window.location = URL reçue
3. User   : saisit ses identifiants chez le fournisseur
4. Retour : GET /api/oauth2/mon-app/redirect/OIDC?code=...&state=xyz
5. Serveur: compare le state reçu à celui mémorisé — sinon rejet
            échange le code contre un jeton d'accès
            appelle userinfo pour récupérer l'identité
            cherche l'utilisateur dans app_user pour CETTE application
            crée la session, pose le cookie, redirige vers le front
```

Le paramètre `state` n'est pas décoratif : sans lui, un tiers pourrait faire aboutir chez la
victime un échange qu'il a initié lui-même.

### Auto-enregistrement

Par défaut, un utilisateur qui s'authentifie correctement chez le fournisseur mais qui n'existe
pas dans `app_user` est **refusé**. C'est le comportement voulu : le fournisseur atteste de
l'identité, pas de l'autorisation d'accès à cette application.

Pour ouvrir l'application à tout l'annuaire du client :

```sql
UPDATE auth_application SET oidc_auto_provision = TRUE WHERE code = 'mon-app';
```

Le compte est alors créé au premier passage, sans aucun droit particulier.

## Droits

Deux ensembles, portés par l'utilisateur pour une application donnée :

| Table | Usage |
|---|---|
| `app_user_front_right` | Le front masque ou affiche des écrans. `authService.hasRight('X')`, `requiredRight` sur une entrée de menu. |
| `app_user_back_right` | Le back autorise ou refuse. Exposés en authorities `RIGHT_X`, utilisables dans `@PreAuthorize`. |

Les deux existent séparément parce qu'ils ne servent pas à la même chose. Masquer un bouton
côté front est du confort ; c'est `@PreAuthorize` côté back qui protège réellement. Un droit
front sans droit back correspondant ne protège rien.

## Changement de mot de passe

`POST /api/auth/{app}/change-password` vérifie l'ancien mot de passe, puis **révoque toutes les
sessions de l'utilisateur**, y compris celle qui a servi à faire la demande. C'est volontaire :
un mot de passe changé doit chasser les sessions ouvertes ailleurs, sinon le changement ne sert
à rien après une compromission.

## Limites connues

- Le secret client OIDC est stocké en clair en base.
- Pas de renouvellement du jeton du fournisseur : la session vit sa propre durée (8 h par
  défaut). Une désactivation de compte côté annuaire ne coupe pas la session en cours.
- Pas de réinitialisation de mot de passe en autonomie. Il faut passer par SQL.
- Le compteur de tentatives vit en mémoire : remis à zéro au redémarrage, non partagé entre
  plusieurs instances.
