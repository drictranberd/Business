# 04 — Base de données

## Technologie

**PostgreSQL 17**, image `postgres:17-alpine`. Une seule instance par déploiement, deux bases :

| Base | Contenu | Projet |
|---|---|---|
| `socle_auth` | applications, utilisateurs, droits, sessions | `auth-service` |
| `socle` | domaine métier | `backend` |

Elles sont séparées pour qu'une restauration métier n'écrase pas les comptes et les sessions,
et pour qu'une injection dans l'API métier ne donne pas accès aux empreintes de mots de passe.
La seconde base est créée au tout premier démarrage par `deploy/postgres-init/01-bases.sh`.

### Pourquoi PostgreSQL

- `TIMESTAMPTZ` gère le fuseau horaire nativement. MySQL oblige à discipliner l'application
  pour tout stocker en UTC, et la première erreur passe inaperçue jusqu'au changement d'heure.
- Contraintes `CHECK`, index sur expression (`lower(email)`), `JSONB` indexable si un besoin
  semi-structuré apparaît.
- **DDL transactionnel.** Une migration Flyway qui échoue à mi-chemin est annulée entièrement.
  Sous MySQL, un `ALTER TABLE` n'est pas transactionnel : l'échec laisse le schéma dans un état
  intermédiaire. Sur une base client qu'on ne surveille pas au quotidien, la différence est
  décisive.

## Flyway est le propriétaire du schéma

Hibernate tourne en `ddl-auto: validate`. Il ne crée rien, ne modifie rien : il compare les
entités au schéma réel et **fait échouer le démarrage** en cas de divergence.

C'est volontaire. Avec `update`, Hibernate modifie la base silencieusement selon ce qu'il
déduit des entités : colonnes ajoutées sans index, types approximatifs, et surtout aucune trace
de ce qui a été fait. Sur vingt bases clients, ça devient impossible à rattraper. Un démarrage
qui échoue avec un message clair vaut mieux qu'une base qui dérive sans bruit.

## Écrire une migration

```
src/main/resources/db/migration/
├── V1__schema_initial.sql
├── V2__ajout_table_chantier.sql
└── V3__index_recherche_client.sql
```

Règles :

- **Ne jamais modifier un fichier déjà livré.** Flyway enregistre une empreinte de chaque
  migration appliquée. Modifier `V2` après déploiement fait échouer le démarrage chez tous les
  clients qui l'ont déjà jouée. Une correction se fait par un `V3`.
- **Un fichier par changement**, nommé de façon explicite.
- **Toujours écrire la migration avant l'entité**, puis faire correspondre l'entité. L'inverse
  amène à des schémas dictés par l'ORM.

### Squelette d'une table métier

Les colonnes de traçabilité viennent de `BaseEntity` et doivent être présentes :

```sql
CREATE TABLE chantier (
    id         BIGSERIAL PRIMARY KEY,
    version    BIGINT       NOT NULL DEFAULT 0,
    -- colonnes métier
    libelle    VARCHAR(200) NOT NULL,
    client_id  BIGINT       NOT NULL REFERENCES client (id),
    -- traçabilité, alimentée automatiquement
    created_at TIMESTAMPTZ  NOT NULL,
    created_by VARCHAR(255),
    updated_at TIMESTAMPTZ  NOT NULL,
    updated_by VARCHAR(255)
);

CREATE INDEX idx_chantier_client ON chantier (client_id);
```

`created_by` et `updated_by` sont remplis par `JpaAuditingConfig`, à partir du
`SecurityContext`. Jamais à partir d'une valeur envoyée par le client : une piste d'audit
alimentée par l'appelant ne vaut rien.

## Modifier une table déjà en production

Le déploiement joue les migrations automatiquement au démarrage. Trois catégories :

**Sans risque** — ajout de colonne nullable, ajout d'index, ajout de table.

```sql
ALTER TABLE client ADD COLUMN siret VARCHAR(14);
```

**À faire en deux temps** — ajout de colonne obligatoire. Une seule instruction échouerait sur
les lignes existantes.

```sql
ALTER TABLE client ADD COLUMN code_postal VARCHAR(5);
UPDATE client SET code_postal = '00000' WHERE code_postal IS NULL;
ALTER TABLE client ALTER COLUMN code_postal SET NOT NULL;
```

**Irréversible** — suppression ou renommage de colonne, changement de type. La sauvegarde
préalable de `deploiement.sh` est la seule issue en cas d'erreur. Relire deux fois.

Pour un renommage, préférer la voie longue si l'application tourne : ajouter la nouvelle
colonne, la remplir, déployer le code qui l'utilise, puis supprimer l'ancienne dans une
migration ultérieure. Cela évite la fenêtre pendant laquelle l'ancien code tourne encore contre
le nouveau schéma.

## Verrou optimiste

`BaseEntity` porte un champ `@Version`. Si deux utilisateurs modifient la même fiche
simultanément, la seconde écriture échoue au lieu d'écraser la première en silence.
`GlobalExceptionHandler` traduit l'échec en `409 Conflict` avec un message lisible.

Ne pas retirer cette colonne des migrations : sans elle, Hibernate refuse de démarrer, et sans
verrou la perte de saisie est silencieuse.

## Accès à la base en exploitation

```bash
cd deploy

# Console psql
docker compose exec db psql -U socle -d socle
docker compose exec db psql -U socle -d socle_auth

# État des migrations
docker compose exec db psql -U socle -d socle -c "SELECT version, description, success, installed_on FROM flyway_schema_history ORDER BY installed_rank;"

# Taille des tables
docker compose exec db psql -U socle -d socle -c "SELECT relname, pg_size_pretty(pg_total_relation_size(relid)) FROM pg_catalog.pg_statio_user_tables ORDER BY pg_total_relation_size(relid) DESC;"
```

La base n'est pas publiée sur le réseau de l'hôte : elle n'est joignable que depuis les
conteneurs de la pile. Pour s'y connecter depuis un poste, passer par un tunnel SSH plutôt que
d'ouvrir le port.

## Sauvegarde

`pg_dumpall` des deux bases, compressé, envoyé hors de la machine. Voir
[08 — Exploitation](08-exploitation.md).
