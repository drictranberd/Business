# 06 — Démarrer un nouveau projet

Objectif : passer du socle à une application client livrable, sans repartir de zéro à chaque
fois.

## 1. Copier les templates

Seuls `backend`, `frontend` et `deploy` sont copiés. `auth-lib` et `@drictranberd/socle-ui`
restent des dépendances versionnées, `auth-service` une image Docker.

```bash
mkdir suivi-chantier && cd suivi-chantier
cp -r ../socle/backend ../socle/frontend ../socle/deploy .
git init && git add -A && git commit -m "Depart du socle v1.2.0"
```

Mentionner la version du socle dans le premier commit : c'est ce qui permet, six mois plus tard,
de savoir d'où part le projet.

## 2. Renommer

| À remplacer | Par | Où |
|---|---|---|
| `com.socle.api` | `com.<toi>.suivichantier` | `backend/src/main/java`, `pom.xml` |
| `socle-api` | `suivi-chantier-api` | `backend/pom.xml` |
| `demo` | `suivi-chantier` | `deploy/.env`, `frontend/src/environments/` |

`com.socle.auth.lib` **ne se renomme pas** : c'est la librairie partagée, commune à tous les
projets. La renommer par projet obligerait à maintenir autant de copies.

## 3. Définir le domaine

Dans l'ordre, sans le sauter :

**a. Le schéma d'abord.** Écrire `V1__schema_initial.sql` avec les vraies tables. Supprimer la
table `client` d'exemple si elle ne sert pas. Voir
[04 — Base de données](04-base-de-donnees.md).

**b. Les entités ensuite**, en correspondance exacte avec le schéma. Hibernate est en
`validate` : toute divergence fait échouer le démarrage, ce qui est le comportement voulu.

**c. Les services**, où vit la logique.

**d. Les contrôleurs**, qui ne font que traduire HTTP. `ClientController` sert de modèle :
identité via `@CurrentUser`, droits via `@PreAuthorize`, listes paginées.

## 4. Définir les droits

Choisir tôt les codes de droits, ils structurent le reste :

```
CHANTIERS_LIRE, CHANTIERS_ECRIRE, CHANTIERS_SUPPRIMER
RAPPORTS_LIRE
USERS_READ, ADMIN
```

Côté back, sur les opérations sensibles :

```java
@PreAuthorize("hasAuthority('RIGHT_CHANTIERS_SUPPRIMER')")
```

Côté front, sur les entrées de menu :

```typescript
{ label: 'Chantiers', route: '/chantiers', icon: '...', requiredRight: 'CHANTIERS_LIRE' }
```

Rappel : le droit front masque, le droit back protège. Les deux, jamais l'un sans l'autre sur
une opération qui compte.

## 5. Adapter le front

`frontend/src/app/app.config.ts` — nom, logo, couleur, entrées de menu :

```typescript
{
  provide: APP_CONFIG,
  useValue: {
    logoIcon: 'C',
    appName: 'Suivi de chantier',
    appSubtitle: 'Gestion des chantiers et des rapports',
    defaultRoute: '/chantiers',
    navItems: [ /* ... */ ]
  }
}
```

`frontend/src/styles.css` — couleur d'accent, pour que le client reconnaisse son application :

```css
[data-theme="light"] { --accent: #f97316; --accent-hover: #ea580c; --accent-light: #ffedd5; }
[data-theme="dark"]  { --accent: #fb923c; --accent-hover: #fdba74; --accent-light: #431407; }
```

`frontend/src/app/app.routes.ts` — les écrans, en chargement différé.

## 6. Déployer

Voir [07 — Déploiement](07-deploiement.md).

## Que faire des corrections apportées au socle

Les librairies ne sont pas copiées : elles sont consommées par version. Une correction dans
`auth-lib` ou `@drictranberd/socle-ui` se fait **une fois**, dans le dépôt du socle, puis se
propage aux projets par une montée de version.

```bash
# Dans le dépôt du socle
git tag -a v1.3.1 -m "Correction du cache de session" && git push origin v1.3.1

# Dans le projet client — back
# pom.xml : <socle-bom.version>1.3.1</socle-bom.version>

# Dans le projet client — front
npm install @drictranberd/socle-ui@1.3.1
```

Renovate ouvre automatiquement la demande de fusion sur chaque projet client. Voir
[11 — Gestion des versions](11-versions.md).

En revanche, une amélioration apportée aux **templates** `backend` ou `frontend` ne se propage
pas : c'est la nature d'un point de départ. Si un motif se répète dans trois projets, c'est
qu'il a sa place dans une librairie, pas dans le template.

## Liste de contrôle avant livraison

- [ ] Table d'exemple `client` supprimée si inutile
- [ ] `V1__schema_initial.sql` reflète le domaine réel
- [ ] Aucune dépendance en `-SNAPSHOT` ni en chemin local dans `pom.xml` et `package.json`
- [ ] `renovate.json` déposé à la racine du dépôt
- [ ] Codes de droits définis, `@PreAuthorize` posé sur les opérations sensibles
- [ ] Nom, logo et couleur adaptés au client
- [ ] `deploy/.env` généré par `nouveau-client.sh`, secrets tirés au hasard
- [ ] `REMOTE_SAUVEGARDE` renseigné
- [ ] Sauvegarde planifiée dans cron
- [ ] Restauration testée une fois
- [ ] Mot de passe administrateur transmis par un canal sûr
- [ ] Contrat de sous-traitance RGPD signé si des données personnelles sont traitées
- [ ] Périmètre écrit d'une page, indiquant ce qui est inclus et ce qui ne l'est pas
