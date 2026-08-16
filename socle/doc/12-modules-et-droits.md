# 12 — Modules, droits et administration

## Le principe

Un **module** correspond à une application sur mesure déployée chez un client. Il est déclaré
par le back métier qui l'implémente, et poussé au service d'authentification à son démarrage.

Un **droit** appartient à un module. Il est déclaré au même endroit, jamais saisi à la main.

L'écran d'administration **attribue** ces droits aux utilisateurs. Il n'en crée pas.

## Pourquoi le code fait autorité

Un droit n'a de sens que s'il correspond à un `@PreAuthorize` réel. Si un administrateur
pouvait inventer `CHANTIERS_VALIDER` depuis une interface, ce droit serait attribuable,
affichable dans la matrice, et ne protégerait absolument rien — sans que rien ne le signale.
La faute ne se découvrirait qu'à l'audit, ou jamais.

En déclarant les modules dans le code, on obtient l'inverse : ce qui est attribuable est
exactement ce qui existe.

## Déclarer un module

Dans l'`application.properties` du back métier :

```properties
socle.auth.modules[0].code=chantiers
socle.auth.modules[0].libelle=Chantiers
socle.auth.modules[0].route=/chantiers
socle.auth.modules[0].position=10
socle.auth.modules[0].icone=<svg viewBox="0 0 24 24" ...></svg>

socle.auth.modules[0].droits[0].code=CHANTIERS_LIRE
socle.auth.modules[0].droits[0].libelle=Consulter les chantiers
socle.auth.modules[0].droits[0].portee=FRONT

socle.auth.modules[0].droits[1].code=CHANTIERS_ECRIRE
socle.auth.modules[0].droits[1].libelle=Modifier les chantiers
socle.auth.modules[0].droits[1].portee=BACK
```

Puis dans le code :

```java
@PreAuthorize("hasAuthority('RIGHT_CHANTIERS_ECRIRE')")
public ChantierDto modifier(...) { ... }
```

Et côté front, pour masquer l'entrée de menu :

```typescript
{ label: 'Chantiers', route: '/chantiers', icon: '...', requiredRight: 'CHANTIERS_LIRE' }
```

## FRONT ou BACK : la distinction qui compte

| Portée | Effet | Protège ? |
|---|---|---|
| `FRONT` | Affiche ou masque un écran, une entrée de menu, un bouton | **Non** |
| `BACK` | Devient une authority `RIGHT_*`, utilisable dans `@PreAuthorize` | **Oui** |

Un droit `FRONT` seul est du confort : il se contourne en trois clics dans les outils du
navigateur. Toute opération qui compte doit avoir son droit `BACK` et son `@PreAuthorize`.

En pratique, un module déclare souvent les deux : `X_LIRE` en `FRONT` pour l'affichage,
`X_ECRIRE` et `X_SUPPRIMER` en `BACK` pour la protection.

## Ce que fait la synchronisation

Au démarrage du back métier, `auth-lib` envoie la déclaration à
`POST /api/modules/sync`, authentifié par la clé de service. Trois règles gouvernent le
traitement :

- **Les modules déclarés sont créés ou mis à jour.** Libellé, icône, route et position
  suivent le code.
- **Les modules non déclarés ne sont pas touchés.** Un service arrêté n'est pas un module
  supprimé : désactiver sur cette base ferait disparaître des écrans à la première panne.
- **Un droit absent de la déclaration est désactivé, pas supprimé.** Les attributions
  survivent et reprennent effet si le droit revient. Sinon, renommer un module ferait perdre
  silencieusement toutes les attributions des utilisateurs.

Les droits désactivés apparaissent barrés dans la matrice, marqués « retiré du code », et sont
ignorés au calcul d'une session.

L'échec de la synchronisation ne bloque pas le démarrage : elle sera rejouée. Pour exiger
l'inverse en intégration :

```properties
socle.auth.modules-sync-required=true
```

## Le module d'administration

Fourni par le socle, présent dans toute application, marqué « système ». Il porte quatre
droits :

| Code | Portée | Rôle |
|---|---|---|
| `USERS_READ` | FRONT | Voir l'entrée « Administration » dans le menu |
| `ADMIN` | BACK | Accéder aux endpoints d'administration |
| `USERS_WRITE` | BACK | Réservé aux évolutions |
| `SETTINGS_WRITE` | BACK | Réservé aux évolutions |

Le premier compte créé au démarrage les reçoit tous — sans quoi personne ne pourrait ouvrir
l'écran qui sert justement à attribuer les droits.

## L'écran d'administration

`SocleAdminComponent`, à brancher sur une route :

```typescript
{
  path: 'administration',
  component: SocleAdminComponent,
  canActivate: [rightGuard('USERS_READ')]
}
```

Trois volets.

**Utilisateurs** — liste, création, activation, réinitialisation de mot de passe, et la matrice
des droits regroupés par module. Désactiver un compte révoque immédiatement ses sessions ; sans
cela il continuerait d'entrer jusqu'à expiration.

**Connexion** — mot de passe local, SSO, ou les deux. Émetteur OIDC, identifiant et secret
client, URI de redirection, création automatique du compte à la première connexion. Le secret
n'est jamais réaffiché : laisser le champ vide conserve la valeur enregistrée. Au moins un mode
doit rester actif, le serveur refuse l'inverse.

**Apparence** — nom, sous-titre, logo, trois couleurs d'accent, écran d'accueil. Les couleurs
s'appliquent immédiatement à l'écran, avant l'enregistrement.

## L'apparence servie plutôt que compilée

`GET /api/auth/{app}/branding` est **public**, sans session : la page de connexion doit
s'afficher aux couleurs du client avant toute authentification. N'y placer aucune donnée
confidentielle.

`APP_CONFIG`, compilé dans l'application, reste le repli : il s'applique immédiatement le temps
que la réponse arrive. Sans lui, l'écran apparaîtrait brièvement aux couleurs par défaut avant
de basculer.

Conséquence pratique : un client qui veut changer sa couleur le fait lui-même, sans
redéploiement.

## Écrire une migration qui ajoute un module

Aucune. Les modules ne se créent pas en SQL : ils apparaissent au premier démarrage du back qui
les déclare. Pour vérifier :

```bash
docker compose logs api | grep "module(s) synchronise"
```

Puis dans l'écran d'administration, les droits du nouveau module sont prêts à être attribués.

## Limites connues

- **Pas de rôles.** Les droits s'attribuent un par un. Sur une application à trente droits et
  vingt utilisateurs, la matrice devient fastidieuse. Des modèles de droits réutilisables
  seraient la suite logique.
- **Pas de journal des modifications d'administration.** Qui a attribué quoi et quand n'est pas
  tracé.
- **Le secret OIDC est stocké en clair en base**, comme avant.
