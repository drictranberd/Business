# Documentation du socle

Point d'entrée unique. Chaque fiche traite un sujet et se lit indépendamment.

## Par sujet

| Fiche | À lire quand |
|---|---|
| [01 — Architecture](01-architecture.md) | Comprendre comment les cinq projets s'articulent, et qui parle à qui. |
| [02 — Authentification](02-authentification.md) | Brancher une application sur le login local, le SSO, ou les deux. |
| [03 — Sécurité](03-securite.md) | Avant d'exposer quoi que ce soit sur Internet. Règles à ne pas contourner. |
| [04 — Base de données](04-base-de-donnees.md) | Écrire une migration, faire évoluer un schéma déjà livré chez un client. |
| [05 — Développement local](05-developpement.md) | Monter la pile sur son poste et commencer à coder. |
| [06 — Démarrer un nouveau projet](06-nouveau-projet.md) | Créer une application client à partir du socle. |
| [07 — Déploiement](07-deploiement.md) | Mettre un client en production sur la VM. |
| [08 — Exploitation](08-exploitation.md) | Sauvegardes, restauration, supervision, mises à jour. |
| [09 — Dépannage](09-depannage.md) | Quelque chose ne marche pas. |
| [10 — Décisions techniques](10-decisions.md) | Comprendre *pourquoi* un choix a été fait avant de le remettre en cause. |
| [11 — Gestion des versions](11-versions.md) | Publier une version, monter de version dans un projet client, s'authentifier au registre. |
| [12 — Modules, droits et administration](12-modules-et-droits.md) | Déclarer un module, attribuer les droits, configurer le SSO et l'apparence depuis l'application. |

## Par rôle

**Je développe une application** → [05](05-developpement.md), puis [06](06-nouveau-projet.md),
puis [02](02-authentification.md) et [04](04-base-de-donnees.md) au fil des besoins.

**Je corrige une librairie du socle** → [11](11-versions.md).

**J'ajoute un écran et ses droits** → [12](12-modules-et-droits.md).

**Je mets un client en production** → [07](07-deploiement.md), puis [03](03-securite.md) en
relecture, puis [08](08-exploitation.md) pour la suite.

**Quelque chose est cassé** → [09](09-depannage.md).

**Je reprends ce socle après plusieurs mois** → [01](01-architecture.md) puis
[10](10-decisions.md).

## Documentation propre à chaque projet

Chaque projet garde un README court, centré sur son usage immédiat :

- [auth-lib](../auth-lib/README.md) — installation et usage dans un back métier
- [auth-service](../auth-service/README.md) — endpoints et modèle de données
- [ui-lib](../ui-lib/README.md) — jetons d'injection, composants, classes CSS
- [deploy](../deploy/README.md) — commandes d'exploitation
