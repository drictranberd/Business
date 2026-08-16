# 07 — Déploiement

Un déploiement = un client = une pile complète. Compter environ 1,5 Go de mémoire par pile.

## Préparer la machine

Ubuntu 24.04 LTS. Pour une dizaine de piles : 4 vCPU, 8 Go, 60 Go.

```bash
sudo apt update && sudo apt install -y docker.io docker-compose-v2 rclone curl
sudo usermod -aG docker "$USER"      # se reconnecter ensuite
sudo apt install -y unattended-upgrades
```

Ports 80 et 443 ouverts. Fermer tout le reste sauf SSH.

## Avant le premier démarrage

**Le domaine du client doit déjà pointer vers la machine.** Caddy demande son certificat dès le
lancement et échoue si le domaine ne résout pas. Vérifier :

```bash
dig +short suivi.dupont-tp.fr
```

## Mettre un client en service

```bash
cd deploy
./scripts/nouveau-client.sh dupont-tp suivi.dupont-tp.fr admin@dupont-tp.fr
```

Le script écrit `.env` avec des secrets tirés au hasard, en `chmod 600`, et affiche le mot de
passe administrateur **une seule fois**. Le noter tout de suite.

Compléter ensuite `REMOTE_SAUVEGARDE` dans `.env`, puis :

```bash
# Le front doit être construit : Caddy sert frontend/dist/browser
cd ../frontend
npm ci
sed -i "s/__APP_CODE__/dupont-tp/" src/environments/environment.production.ts
npm run build

cd ../deploy
docker compose up -d --build
```

Première construction : compter 5 à 10 minutes, les dépendances Maven sont téléchargées.

## Vérifier

```bash
docker compose ps                                   # tous les services en "running"
curl -I https://suivi.dupont-tp.fr                  # 200, certificat valide
docker compose logs auth | grep "Compte administrateur"
```

Puis se connecter dans un navigateur et changer le mot de passe administrateur.

## Planifier la sauvegarde

Sans cette étape, le déploiement n'est pas terminé.

```bash
crontab -e
# 15 2 * * * /opt/socle/deploy/scripts/sauvegarde.sh >> /var/log/socle-sauvegarde.log 2>&1
```

Puis tester une restauration au moins une fois, sur une machine de test.

## Activer le SSO

Dans `.env`, avant le premier démarrage :

```bash
AUTH_MODES=LOCAL,OIDC
OIDC_ISSUER_URL=https://login.microsoftonline.com/<tenant-id>/v2.0
OIDC_CLIENT_ID=...
OIDC_CLIENT_SECRET=...
```

Chez le fournisseur d'identité, déclarer l'URL de retour exactement telle que construite :

```
https://suivi.dupont-tp.fr/api/oauth2/dupont-tp/redirect/OIDC
```

Ces variables ne sont lues qu'à la **création** de l'application. Sur un déploiement déjà en
service, modifier directement la ligne :

```sql
UPDATE auth_application
SET auth_modes = 'LOCAL,OIDC',
    oidc_issuer_url = 'https://login.microsoftonline.com/<tenant>/v2.0',
    oidc_client_id = '...',
    oidc_client_secret = '...',
    oidc_redirect_uri = 'https://suivi.dupont-tp.fr/api/oauth2/dupont-tp/redirect/OIDC'
WHERE code = 'dupont-tp';
```

Détail complet dans [02 — Authentification](02-authentification.md).

## Déployer une nouvelle version

```bash
cd deploy && ./scripts/deploiement.sh
```

Le script sauvegarde d'abord — une migration Flyway peut être irréversible —, reconstruit,
redémarre, puis vérifie que l'API répond pendant 150 secondes. En cas d'échec il affiche les
journaux et rappelle la marche à suivre.

## Revenir en arrière

Docker ne suffit pas : si une migration a modifié le schéma, redéployer l'ancien code ne
défait pas le changement de base.

```bash
# 1. Ancien code
git checkout <commit-precedent>

# 2. Base, si et seulement si une migration est passée
./scripts/restauration.sh /var/backups/socle/dupont-tp-<horodatage>.sql.gz

# 3. Reconstruire
docker compose up -d --build
```

C'est la raison pour laquelle `deploiement.sh` sauvegarde avant d'agir.

## Plusieurs clients sur la même machine

Chaque client a son propre dossier :

```
/opt/clients/
├── dupont-tp/       copie complète du socle + .env
├── martin-tp/
└── durand-vrd/
```

`compose.yml` préfixe les conteneurs par `CLIENT`, il n'y a donc pas de collision de noms. En
revanche, **un seul client peut occuper les ports 80 et 443**. Pour en héberger plusieurs sur
une machine, deux options :

- un Caddy unique, mutualisé, en frontal de toutes les piles — chaque pile n'expose alors que
  ses ports internes ;
- une machine par client, plus simple à raisonner et à facturer.

Le socle livré suppose le second cas. Le premier demande d'extraire le service `web` du
`compose.yml` de chaque client vers une pile Caddy dédiée.
