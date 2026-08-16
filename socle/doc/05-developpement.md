# 05 — Développement local

## Prérequis

| Outil | Version | Vérifier |
|---|---|---|
| JDK | 21 ou plus | `java -version` |
| Node | 20 ou plus | `node -v` |
| Docker | récent | `docker -v` — requis aussi pour lancer les tests |

Maven n'a pas besoin d'être installé : chaque projet Java embarque son wrapper (`./mvnw`).

## Monter la pile

### 1. Base de données

```bash
docker run -d --name socle-db -p 5432:5432 \
  -e POSTGRES_USER=socle -e POSTGRES_PASSWORD=socle -e POSTGRES_DB=socle_auth \
  postgres:17-alpine

docker exec socle-db psql -U socle -d socle_auth -c "CREATE DATABASE socle OWNER socle;"
```

### 2. Librairie d'authentification

À installer avant tout back métier : elle n'est publiée sur aucun dépôt distant.

```bash
cd auth-lib && ./mvnw clean install -DskipTests
```

À refaire après chaque modification de `auth-lib`.

### 3. Service d'authentification — port 8080

```bash
cd auth-service
SPRING_PROFILES_ACTIVE=dev \
SOCLE_BOOTSTRAP_APP_CODE=demo \
SOCLE_BOOTSTRAP_APP_NAME="Application de démonstration" \
SOCLE_BOOTSTRAP_FRONT_URL=http://localhost:4200 \
SOCLE_BOOTSTRAP_AUTH_MODES=LOCAL \
SOCLE_BOOTSTRAP_SERVICE_KEY=cle-de-dev \
SOCLE_BOOTSTRAP_ADMIN_EMAIL=admin@local \
SOCLE_BOOTSTRAP_ADMIN_PASSWORD=motdepasse-de-dev-12 \
./mvnw spring-boot:run
```

Le profil `dev` désactive `cookie-secure`, indispensable en HTTP local — sinon le navigateur
refuse de conserver le cookie et la connexion échoue sans message clair.

L'application et le compte administrateur sont créés au premier démarrage seulement. Pour
repartir de zéro : `docker rm -f socle-db` et tout recommencer.

### 4. API métier — port 8081

```bash
cd backend
APP_CODE=demo AUTH_SERVICE_KEY=cle-de-dev ./mvnw spring-boot:run
```

`AUTH_SERVICE_KEY` doit être identique à `SOCLE_BOOTSTRAP_SERVICE_KEY`, sinon toute validation
de session renvoie 401.

### 5. Front — port 4200

```bash
cd frontend && npm install && npm start
```

Se connecter sur `http://localhost:4200` avec `admin@local`. Le changement de mot de passe est
imposé à la première connexion.

## Conventions de code

### Java

- **Pas de Lombok.** Les enregistrements Java couvrent les DTO, et les entités portent leurs
  accesseurs explicitement. Une dépendance de moins qui casse à chaque montée de JDK.
- **Constructeurs plutôt qu'`@Autowired`** sur les champs : les dépendances sont visibles et la
  classe reste testable sans conteneur.
- **DTO distincts des entités.** Exposer une entité, c'est publier ses colonnes internes et
  laisser un appelant écrire dans des champs qu'il ne devrait pas atteindre.
- **La logique vit dans le service**, le contrôleur ne fait que traduire HTTP.
- **Listes paginées dès le départ.** Une liste non paginée fonctionne jusqu'au jour où un client
  a 4 000 lignes.
- **Commentaires en français, sans accent** dans les sources Java, pour éviter toute question
  d'encodage selon les plateformes. Ils expliquent le *pourquoi*, pas le *quoi*.

### Angular

- Composants autonomes, `signal()` pour l'état, aucune dépendance à Zone.js.
- Chargement différé (`loadComponent`) pour tout écran métier.
- Les classes du design system avant du CSS sur mesure : `.card`, `.btn`, `.data-table`,
  `.form-field`. Voir [ui-lib](../ui-lib/README.md).
- Aucune couleur en dur : passer par les variables CSS, sans quoi le thème sombre casse.

### Organisation

```
backend/src/main/java/com/socle/api/
├── core/                 socle technique — erreurs, audit, entité de base
└── metier/
    ├── client/           une ressource = un dossier
    │   ├── Client.java
    │   ├── ClientDto.java
    │   ├── ClientRepository.java
    │   ├── ClientService.java
    │   └── ClientController.java
    └── chantier/
```

Un dossier par ressource métier, pas un dossier `controllers` et un dossier `services`. À vingt
ressources, la seconde organisation oblige à naviguer dans cinq dossiers pour suivre un seul
sujet.

## Recompiler après modification de `auth-lib`

```bash
cd auth-lib && ./mvnw clean install -DskipTests && cd ../backend && ./mvnw spring-boot:run
```

## Tests

**Docker est nécessaire pour lancer les tests.** `auth-service` et `backend` démarrent contre un
PostgreSQL jetable fourni par Testcontainers, dans la même version que la production.

```bash
cd auth-service && ./mvnw test
```

Le seul test existant se contente de démarrer l'application. C'est peu, mais il couvre la panne
la plus coûteuse : il échoue si une migration Flyway est invalide, ou si une entité ne
correspond plus au schéma. Sans lui, l'écart ne se découvrirait qu'au démarrage chez un client,
après déploiement.

Le service d'authentification n'a pas besoin d'être joignable pour tester un back métier :
`auth-lib` ne l'appelle qu'à la première requête portant un cookie, jamais au démarrage.

### Ce qui reste à écrire, par ordre de valeur

1. `AppUserService.authenticateLocal` — compte inexistant, inactif, sans mot de passe, mot de
   passe erroné.
2. `AuthService.loginOidc` — `state` absent, `state` incorrect, compte non autorisé.
3. `AuthService.storeRedirectAfterLogin` — refus d'une destination sur un autre hôte.
4. `AuthClient` — comportement quand le service d'authentification est injoignable.

Ce sont les chemins où une erreur passe inaperçue et coûte cher.
