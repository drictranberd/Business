# 09 — Dépannage

Symptômes classés par ce que l'on observe.

## Connexion

### La connexion réussit mais l'utilisateur revient sur la page de login

Le cookie n'est pas conservé par le navigateur. Cause la plus fréquente : `COOKIE_SECURE=true`
alors que l'accès se fait en HTTP.

```bash
# En développement local
SPRING_PROFILES_ACTIVE=dev      # le profil dev désactive cookie-secure
```

Vérifier dans l'onglet réseau du navigateur que la réponse du login contient bien un
`Set-Cookie`, et dans l'onglet application que le cookie est présent.

### « Adresse e-mail ou mot de passe incorrect » alors que les identifiants sont bons

Par ordre de fréquence :

1. Le compte n'existe pas **pour cette application**. Un utilisateur est rattaché à une
   application précise :
   ```sql
   SELECT u.email, u.active, u.password_hash IS NOT NULL AS a_mot_de_passe, a.code
   FROM app_user u JOIN auth_application a ON a.id = u.application_id
   WHERE u.email = 'jean@client.fr';
   ```
2. `active = false`.
3. `password_hash` est vide : le compte est en SSO uniquement.
4. `APP_CODE` du front ne correspond pas au code en base.

### 429 — « Trop de tentatives »

Limitation atteinte : 10 essais par 5 minutes, par application et par identifiant. Attendre,
ou redémarrer `auth-service` — le compteur vit en mémoire.

### Le mode local ne s'affiche pas sur la page de connexion

```sql
SELECT code, auth_modes FROM auth_application;
```

`auth_modes` doit contenir `LOCAL`. Vérifier aussi la réponse de
`GET /api/oauth2/{app}/config` dans l'onglet réseau : c'est elle qui pilote l'affichage.

## SSO

### Retour sur `/login?error=sso`

Le détail est dans les journaux du service :

```bash
docker compose logs auth | grep -A 20 "Echec de la connexion SSO"
```

| Message | Cause |
|---|---|
| `Echange SSO invalide` | `state` absent ou différent. La session serveur a été perdue entre l'appel à `/config` et le retour — souvent plusieurs instances sans session partagée, ou un onglet resté ouvert trop longtemps. |
| `redirect_uri mismatch` | L'URL de retour déclarée chez le fournisseur ne correspond pas à `oidc_redirect_uri`, au caractère près. |
| `Compte non autorise` | L'authentification a réussi, mais l'utilisateur n'existe pas dans `app_user` pour cette application. Le créer, ou activer `oidc_auto_provision`. |
| `Decouverte OIDC vide` | `oidc_issuer_url` incorrecte, ou l'émetteur n'est pas joignable depuis le conteneur. |

### Vérifier que l'émetteur répond

```bash
docker compose exec auth wget -qO- https://login.microsoftonline.com/<tenant>/v2.0/.well-known/openid-configuration
```

## API métier

### Toutes les requêtes renvoient 401

1. `AUTH_SERVICE_KEY` de l'API différente de celle enregistrée pour l'application. C'est le cas
   le plus fréquent.
   ```bash
   docker compose logs auth | grep "Cle de service refusee"
   ```
2. `APP_CODE` différent entre l'API et la base.
3. `auth-service` injoignable depuis l'API :
   ```bash
   docker compose exec api wget -qO- http://auth:8080/actuator/health
   ```

### `@CurrentUser` est null

Le paramètre doit être de type `UserSession` et annoté `@CurrentUser`. Si la chaîne de sécurité
a été redéfinie dans l'application, vérifier que `SessionAuthenticationFilter` est bien placé
avant `UsernamePasswordAuthenticationFilter`.

### Une déconnexion n'a pas d'effet immédiat

Comportement attendu : le cache local de `auth-lib` conserve la session validée pendant
`socle.auth.cache-seconds` (30 s par défaut). Mettre `0` pour une révocation immédiate, au prix
d'un appel réseau par requête.

### 409 Conflict à l'enregistrement

Verrou optimiste : la fiche a été modifiée entre-temps par quelqu'un d'autre. Le front doit
recharger. Ce n'est pas un défaut, c'est ce qui empêche une perte de saisie silencieuse.

## Démarrage

### L'application refuse de démarrer, erreur de validation du schéma

```
Schema-validation: missing column [xxx] in table [yyy]
```

Hibernate est en `validate` : les entités ne correspondent pas au schéma. Une migration a été
oubliée, ou une entité modifiée sans migration. Écrire la migration manquante — ne jamais
passer en `ddl-auto: update` pour contourner.

### Flyway : « Migration checksum mismatch »

Un fichier de migration déjà appliqué a été modifié. Restaurer le fichier dans son état
d'origine et créer une nouvelle migration pour le changement souhaité.

En dernier recours, si le fichier a bien été corrigé et que la base est saine :

```sql
UPDATE flyway_schema_history SET checksum = <nouveau> WHERE version = 'X';
```

À n'utiliser qu'en connaissance de cause.

### Caddy n'obtient pas de certificat

```bash
docker compose logs web | grep -i "certificate\|acme"
```

Causes habituelles : le domaine ne pointe pas vers la machine, le port 80 est fermé (il est
nécessaire à la validation, même pour du HTTPS), ou le quota Let's Encrypt est atteint après
des essais répétés — attendre une heure.

## Versions et registre

### `401 Unauthorized` en récupérant `auth-lib` ou `@drictranberd/socle-ui`

GitHub Packages exige un jeton **même en lecture**. Vérifier que `PERSONAL_GITHUB_TOKEN` est
défini dans l'environnement — Maven et npm lisent la même variable — et que le jeton porte le
droit `read:packages`. Voir [11 — Gestion des versions](11-versions.md).

Sous Windows, une variable créée après le démarrage d'un terminal n'y est pas visible : les
processus héritent de l'environnement figé à leur lancement. Rouvrir le terminal, ou recharger
la variable :

```powershell
$env:PERSONAL_GITHUB_TOKEN = [Environment]::GetEnvironmentVariable('PERSONAL_GITHUB_TOKEN','User')
```

### Maven ne trouve pas un SNAPSHOT

C'est voulu : les SNAPSHOT sont désactivés sur le registre. Pendant le développement d'une
librairie, l'installer localement :

```bash
cd auth-lib && ./mvnw clean install
```

### Une montée de version casse la compilation

Lire la section « Notes de migration » du `CHANGELOG.md` pour la version concernée. Une montée
de majeure implique par définition une rupture de contrat.

## Front

### Écran blanc après connexion

Regarder la console du navigateur. Le plus souvent, `APP_CONFIG` ou l'un des jetons
d'injection n'est pas fourni dans `app.config.ts`.

### Les styles ne s'appliquent pas

`src/styles.css` doit importer le design system :

```css
@import '../../ui-lib/src/lib/styles/socle.css';
```

Et `tsconfig.app.json` doit inclure les sources de la librairie avec `rootDir: ".."`.

### Erreur CORS en développement

En production le problème ne se pose pas : Caddy sert tout sous la même origine. En local,
vérifier que `ALLOWED_ORIGINS` d'`auth-service` et `socle.auth.allowed-origins` de l'API
contiennent bien `http://localhost:4200`.

## Collecte d'informations pour un diagnostic

```bash
cd deploy
docker compose ps
docker compose logs --tail 200 auth api web > /tmp/diagnostic.log
docker compose exec db psql -U socle -d socle -c "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 5;"
df -h
```
