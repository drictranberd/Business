# 11 — Gestion des versions

Les librairies du socle sont **publiées et versionnées**, pas copiées. Un projet client déclare
une version et n'en change que délibérément.

## Ce qui est publié

| Artefact | Registre | Consommé par |
|---|---|---|
| `com.socle:auth-lib` | GitHub Packages (Maven) | chaque back métier |
| `com.socle:socle-bom` | GitHub Packages (Maven) | chaque back métier |
| `@drictranberd/socle-ui` | GitHub Packages (npm) | chaque front |
| `ghcr.io/drictranberd/socle-auth-service` | GitHub Container Registry | chaque déploiement |

`backend` et `frontend` **restent des templates copiés** : un point de départ n'est pas une
dépendance. Les versionner en ferait un framework, avec la rigidité qui va avec.

## Un seul numéro pour tout le socle

Un tag `v1.2.0` publie les quatre artefacts sous cette même version.

C'est un choix assumé : quatre cycles de version indépendants demanderaient de tenir une matrice
de compatibilité entre eux, pour un développeur seul et quatre artefacts qui évoluent ensemble.
Conséquence à accepter : une correction qui ne touche que la librairie Angular republie aussi
`auth-lib`, à l'identique. Le coût est nul, la simplicité gagnée est réelle.

## Semver adossé au contrat, pas au code

Le vrai point de couplage n'est pas la signature d'une méthode Java, c'est le **contrat
d'échange** entre les composants :

- la forme JSON de `UserSession` / `UserSessionResponse` ;
- `POST /api/sessions/validate` ;
- `GET /api/oauth2/{app}/config` ;
- les propriétés `socle.auth.*` ;
- les jetons d'injection exportés par `@drictranberd/socle-ui`.

| Incrément | Déclencheur | Exemple |
|---|---|---|
| **MAJEUR** `2.0.0` | Rupture de contrat | Champ retiré ou renommé dans `UserSession`, propriété `socle.auth.*` supprimée, endpoint modifié, composant Angular retiré du `public-api` |
| **MINEUR** `1.3.0` | Ajout rétrocompatible | Nouveau champ, nouvelle propriété avec valeur par défaut, nouveau composant |
| **CORRECTIF** `1.2.1` | Correction sans changement de contrat | Bogue, formulation, style |

Règle qui découle du choix de version unique : **`auth-lib 1.x` doit fonctionner avec
`auth-service 1.y`, quels que soient `x` et `y`**. Retirer un champ du contrat impose donc un
passage en `2.0.0`.

Astuce pour éviter les majeures inutiles : pour renommer un champ, ajouter le nouveau, garder
l'ancien un temps en le marquant obsolète, puis le retirer à la prochaine majeure. Deux mineures
valent mieux qu'une majeure qui bloque tout le parc.

## Publier une version

```bash
# 1. Mettre à jour le journal des modifications
$EDITOR CHANGELOG.md

# 2. Taguer — le numéro vit dans le tag, pas dans un commit de version
git tag -a v1.2.0 -m "Ajout du mode de connexion local"
git push origin v1.2.0
```

Le workflow `release.yml` fait le reste : il positionne la version depuis le tag, construit et
publie les quatre artefacts. Une version publiée correspond donc toujours exactement à un point
de l'historique.

Aucun commit de version à faire à la main : les fichiers restent en `-SNAPSHOT` dans le dépôt.

## S'authentifier auprès du registre

GitHub Packages exige un jeton **même en lecture**. Créer un jeton classique
(Settings → Developer settings → Personal access tokens → Tokens classic) avec les droits
`read:packages`, et `write:packages` seulement s'il sert à publier depuis un poste.

### Maven — `~/.m2/settings.xml`

```xml
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>drictranberd</username>
      <password>${env.PERSONAL_GITHUB_TOKEN}</password>
    </server>
  </servers>
</settings>
```

Puis définir `PERSONAL_GITHUB_TOKEN` dans l'environnement. Ne jamais écrire le jeton dans le fichier :
`settings.xml` finit toujours par être copié quelque part.

### npm

Le `.npmrc` du projet est déjà en place et lit la **même** variable que Maven — un `.npmrc`
développe n'importe quelle variable d'environnement :

```bash
export PERSONAL_GITHUB_TOKEN=ghp_xxxxx
npm install
```

### Sur la VM de déploiement

Même jeton, en lecture seule, dans le fichier d'environnement du service de déploiement.

## Monter de version dans un projet client

**Back** — une seule ligne :

```xml
<socle-bom.version>1.3.0</socle-bom.version>
```

**Front** :

```bash
npm install @drictranberd/socle-ui@1.3.0
```

**Service d'authentification** — dans `deploy/.env` :

```bash
SOCLE_VERSION=1.3.0
```

Lire le `CHANGELOG.md` avant toute montée de majeure.

## Politique de support

**N-1.** Seules la version courante et la précédente sont corrigées. Une anomalie sur une
version antérieure se règle en montant de version.

Cette règle n'est tenable que si le parc reste groupé. Deux pratiques l'assurent :

- **`deploiement.sh` aligne les versions au passage.** Puisqu'un déploiement a lieu chez le
  client, autant en profiter.
- **Renovate ouvre une demande de fusion** dès qu'une version sort, sur chaque dépôt client.

Sans ces deux garde-fous, il y aura huit versions vivantes en deux ans, et ce sera pire que la
copie qu'on cherchait à éviter.

### `renovate.json` à déposer dans chaque projet client

```json
{
  "$schema": "https://docs.renovatebot.com/renovate-schema.json",
  "extends": ["config:recommended"],
  "packageRules": [
    {
      "matchPackageNames": ["com.socle:socle-bom", "@drictranberd/socle-ui"],
      "groupName": "socle",
      "labels": ["socle"],
      "automerge": false
    }
  ]
}
```

Les montées du socle sont groupées en une seule demande, et jamais fusionnées
automatiquement : une montée de socle touche l'authentification, elle se relit.

## Développer une lib et une application en parallèle

Le cas courant : corriger `auth-lib` tout en travaillant sur un projet client.

**Java** — installer la version locale, qui prend le pas sur celle du registre :

```bash
cd auth-lib && ./mvnw clean install
# Le projet client résout alors 1.x.y-SNAPSHOT depuis le dépôt local
```

**Angular** — construire, empaqueter, puis installer l'archive :

```bash
cd ui-lib
npm run build
npm pack ./dist --pack-destination .        # produit drictranberd-socle-ui-1.0.0.tgz

cd ../mon-projet-front
npm install ../socle/ui-lib/drictranberd-socle-ui-1.0.0.tgz
npm run build
```

Puis rétablir la dépendance avant de livrer :

```bash
npm pkg set "dependencies.@drictranberd/socle-ui=^1.0.0"
```

### Pourquoi passer par `npm pack` et non par `file:../ui-lib/dist`

Une dépendance en `file:` sur un dossier crée un **lien symbolique**. La librairie résout alors
`@angular/core` depuis `ui-lib/node_modules`, pendant que l'application le résout depuis le
sien : deux exemplaires distincts d'Angular cohabitent, et le compilateur rejette les jetons
d'injection de la librairie avec un message trompeur —
`Argument of type 'InjectionToken<string>' is not assignable to parameter of type 'ProviderToken<unknown>'`.

L'installation d'une archive **copie** les fichiers dans `node_modules`, et la résolution se
fait alors depuis l'application seule. C'est aussi ce que fait le workflow d'intégration.

**Ne jamais livrer un projet client dont le `package.json` pointe sur un chemin local.** La
construction échouerait sur un autre poste, et la version livrée ne serait pas reproductible.

**Ne jamais livrer un projet client qui dépend d'un SNAPSHOT ou d'un chemin local.** La version
livrée ne serait pas reproductible : impossible de reconstruire à l'identique six mois plus tard
pour reproduire une anomalie.

## Matrice de compatibilité

À tenir à jour à chaque majeure.

| Socle | Spring Boot | Java | Angular | Notes |
|---|---|---|---|---|
| 1.x | 4.1 | 21 | 21 | Version initiale |
