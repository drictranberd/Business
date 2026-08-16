# 10 — Décisions techniques

Pourquoi le socle est fait ainsi. À lire avant de remettre un choix en cause : chacun a un
coût assumé, et il est utile de savoir lequel.

---

## PostgreSQL plutôt que MySQL

**Retenu :** PostgreSQL 17.

`TIMESTAMPTZ` gère le fuseau nativement. Contraintes `CHECK`, index sur expression, `JSONB`
indexable. Surtout : le DDL est transactionnel, donc une migration qui échoue à mi-chemin est
annulée entièrement. Sous MySQL, un `ALTER TABLE` interrompu laisse le schéma dans un état
intermédiaire — inacceptable sur des bases clients qu'on ne surveille pas au quotidien.

**Coût :** divergence avec les projets internes existants, qui sont sous MySQL. Assumé, le
socle étant un départ de zéro et non une migration.

---

## Une instance et deux bases par client, plutôt qu'une application multi-locataire

**Retenu :** isolation complète par client.

Aucune donnée partagée entre clients. Un incident, une restauration ou une corruption ne
touchent qu'un seul client. Le raisonnement reste simple : pas de `tenant_id` à ne jamais
oublier dans une requête, donc pas de fuite inter-clients par oubli.

**Coût :** mettre à jour vingt clients demande vingt déploiements, et vingt piles consomment
vingt fois la mémoire de base.

**Quand rebasculer :** au-delà d'une quinzaine de clients sur le **même** produit. À ce
moment-là, une application multi-locataire devient plus économique — mais elle demande une
discipline rigoureuse sur l'isolation.

---

## Librairies versionnées, templates copiés

**Retenu :** `auth-lib` et `@drictranberd/socle-ui` sont publiées sur GitHub Packages et
consommées par version. `backend` et `frontend` restent des copies.

La distinction est nette : une librairie contient du code partagé, qu'il faut pouvoir corriger
une fois pour tous. Un template est un point de départ, que chaque projet fait ensuite diverger
volontairement — le versionner en ferait un framework, avec la rigidité correspondante.

Une correction de sécurité dans `auth-lib` se propage par une montée de version, pas par un
report manuel dans N projets. Le report manuel est justement ce qui finit par ne plus être fait.

**Coût :** il faut supporter plusieurs versions en parallèle, un client livré en 1.2 n'étant pas
mis à jour le jour où sort la 2.0. Deux garde-fous rendent la chose tenable : politique de
support N-1, et alignement des versions à chaque déploiement.

**Alternative écartée :** copier le socle dans chaque projet. Plus simple au départ, mais chaque
correction devient un travail manuel multiplié par le nombre de projets, et l'écart se creuse
jusqu'à ce que les projets n'aient plus rien en commun.

Détail complet dans [11 — Gestion des versions](11-versions.md).

---

## Un seul numéro de version pour tout le socle

**Retenu :** un tag `v1.2.0` publie les quatre artefacts sous cette même version.

Quatre cycles indépendants demanderaient une matrice de compatibilité entre eux, à tenir à jour,
pour des composants qui évoluent de toute façon ensemble.

**Coût :** une correction qui ne touche que la librairie Angular republie `auth-lib` à
l'identique. Sans conséquence.

---

## GitHub Packages plutôt qu'un registre auto-hébergé

**Retenu :** dépôts privés et registres Maven, npm et Docker sur GitHub.

Aucune infrastructure à maintenir, ce qui est cohérent avec un modèle où la charge
d'exploitation est le facteur limitant. Les trois registres nécessaires sont couverts par un
seul compte et un seul jeton.

**Coût :** dépendance à un tiers, et quotas sur le palier gratuit — 500 Mo de stockage, très
au-dessus des quelques dizaines de kilo-octets des artefacts concernés.

**Quand rebasculer :** si l'indépendance vis-à-vis de GitHub devient un critère, Gitea
auto-hébergé offre les mêmes registres.

---

## Sessions opaques en base plutôt que JWT

**Retenu :** un jeton aléatoire, la session vit en base.

Une déconnexion prend effet immédiatement — un JWT reste valide jusqu'à son expiration, sauf à
construire une liste de révocation, ce qui revient à faire une session en base avec plus
d'étapes. La session reste visible et administrable : on peut lister les connexions en cours,
révoquer celles d'un utilisateur, tracer les accès.

**Coût :** un appel réseau du back métier vers le service d'authentification, amorti par un
cache local de 30 secondes.

---

## L'identité passe par le cookie, jamais par un en-tête

**Retenu :** cookie `HttpOnly` validé côté serveur.

Un en-tête du type `X-User-Email` est écrit par le client : n'importe qui peut le forger avec
`curl`. Il ne prouve rien. C'est une pratique répandue mais qui ne tient que tant que rien
n'est exposé à Internet — et elle repose alors sur une configuration de sécurité parfaite dans
chaque application.

**Coût :** aucun. C'est le même travail, fait correctement.

---

## Seule l'empreinte du jeton de session est stockée

**Retenu :** SHA-256 en base, jeton en clair uniquement dans le cookie.

Une copie de la base — sauvegarde égarée, accès en lecture d'un prestataire, injection SQL — ne
permet pas de rejouer les sessions en cours.

SHA-256 et non BCrypt : le jeton fait déjà 256 bits aléatoires, il n'y a rien à deviner par
force brute, et la vérification a lieu à chaque requête.

---

## Flyway propriétaire du schéma, Hibernate en `validate`

**Retenu :** aucune modification automatique de schéma.

Avec `ddl-auto: update`, Hibernate modifie la base selon ce qu'il déduit des entités, sans
trace ni contrôle. Sur des bases clients, la dérive est silencieuse et irrattrapable. Un
démarrage qui échoue avec un message clair vaut mieux qu'une base qui s'écarte sans bruit.

**Coût :** il faut écrire chaque migration à la main.

---

## SSO générique OIDC plutôt qu'intégration Microsoft

**Retenu :** découverte via `/.well-known/openid-configuration`.

Seule l'URL de l'émetteur est configurée. Entra, Keycloak, Authentik et Google fonctionnent
sans modification de code, et un client qui change de fournisseur ne demande qu'une mise à
jour de configuration.

**Coût :** on perd les fonctions propres à un fournisseur, notamment le listage des
utilisateurs assignés via Microsoft Graph. Remplacé par l'auto-enregistrement à la première
connexion, ou par une gestion explicite des comptes.

---

## Caddy plutôt que nginx

**Retenu :** Caddy 2.

Certificats obtenus et renouvelés automatiquement, sans certbot ni cron. Sur vingt domaines
clients, c'est une charge d'exploitation en moins et une panne de moins. Configuration d'une
dizaine de lignes contre une quarantaine.

**Coût :** communauté plus restreinte, moins de réponses toutes faites en ligne.

---

## Docker Compose plutôt que Kubernetes

**Retenu :** Compose.

À l'échelle visée — quelques dizaines de conteneurs sur une ou deux machines — Kubernetes
apporte une complexité sans contrepartie. Compose se lit d'un coup d'œil et se dépanne à la
main.

**Quand rebasculer :** quand il faudra plusieurs instances par service, du basculement
automatique ou une montée en charge élastique. Ce n'est pas le modèle actuel.

---

## Pas de Lombok

**Retenu :** enregistrements Java pour les DTO, accesseurs explicites pour les entités.

Lombok casse régulièrement à chaque montée de JDK, le temps que le projet rattrape les
nouveautés du compilateur. Sur un socle censé durer des années et compiler sans surprise, la
dépendance ne vaut pas les lignes économisées.

**Coût :** des entités plus verbeuses.

---

## Angular sans Zone.js

**Retenu :** `provideZonelessChangeDetection()` et signaux.

C'est la direction prise par Angular, et le modèle est plus simple à raisonner : l'état est
explicite, la détection de changement ne repose plus sur l'interception globale des
événements.

**Coût :** les bibliothèques tierces anciennes qui supposent Zone.js peuvent nécessiter des
adaptations.

---

## Ce qui a été volontairement laissé de côté

| Sujet | Pourquoi | Quand y revenir |
|---|---|---|
| Tests automatisés | Priorité donnée à une chaîne fonctionnelle de bout en bout | Avant la deuxième application en production |
| Écran d'administration des utilisateurs | L'API existe, l'interface est du temps d'écran | Dès le premier client en mode local |
| Réinitialisation de mot de passe en autonomie | Contournable par SQL au début | Dès que le support devient pénible |
| Chiffrement du secret OIDC en base | L'accès à la base est déjà restreint | Si un client l'exige |
| Journal d'audit des connexions | Aucune obligation à ce stade | Si un client demande une traçabilité formelle |
| Intégration continue sur les projets clients | Le socle en a une, les projets clients se contentent du script de déploiement | À partir de cinq projets actifs |
