# Déploiement

Une machine, un client, une pile complète : PostgreSQL, service d'authentification, API métier
et Caddy. Compter environ 1,5 Go de mémoire par déploiement.

## Prérequis sur la machine

Ubuntu 24.04 LTS, 4 vCPU / 8 Go / 60 Go pour héberger une dizaine de piles.

```bash
sudo apt update && sudo apt install -y docker.io docker-compose-v2 rclone curl
sudo usermod -aG docker "$USER"   # se reconnecter ensuite
```

Ports 80 et 443 ouverts, et le domaine du client pointant vers la machine **avant** le premier
démarrage : Caddy demande son certificat au lancement et échoue si le domaine ne résout pas.

### Accès au registre

L'image du service d'authentification et la librairie `auth-lib` viennent de GitHub Packages,
qui exige un jeton même en lecture. Un jeton `read:packages` suffit pour une machine de
déploiement.

```bash
# Image Docker
echo "$PERSONAL_GITHUB_TOKEN" | docker login ghcr.io -u drictranberd --password-stdin

# Librairie Maven, utilisée à la construction de l'API métier
mkdir -p ~/.m2 && cat > ~/.m2/settings.xml <<'XML'
<settings>
  <servers>
    <server>
      <id>github</id>
      <username>drictranberd</username>
      <password>${env.PERSONAL_GITHUB_TOKEN}</password>
    </server>
  </servers>
</settings>
XML
```

Détail dans [doc/11 — Gestion des versions](../doc/11-versions.md).

## Mettre en service un client

```bash
cd deploy
./scripts/nouveau-client.sh dupont-tp suivi.dupont-tp.fr admin@dupont-tp.fr
```

Le script écrit `.env` avec des secrets tirés au hasard et affiche le mot de passe
administrateur — une seule fois. Compléter ensuite `REMOTE_SAUVEGARDE`, puis :

```bash
# Construire le front avant, Caddy sert le dossier frontend/dist/browser
cd ../frontend && npm ci && npm run build && cd ../deploy

docker compose up -d --build
```

Planifier la sauvegarde :

```bash
crontab -e
# 15 2 * * * /opt/socle/deploy/scripts/sauvegarde.sh >> /var/log/socle-sauvegarde.log 2>&1
```

## Activer le SSO pour un client

Dans `.env` :

```bash
AUTH_MODES=LOCAL,OIDC      # ou OIDC seul
OIDC_ISSUER_URL=https://login.microsoftonline.com/<tenant-id>/v2.0
OIDC_CLIENT_ID=...
OIDC_CLIENT_SECRET=...
```

Chez le fournisseur d'identité, déclarer l'URL de retour exactement telle que construite par
Compose :

```
https://<domaine>/api/oauth2/<code-app>/redirect/OIDC
```

Ces variables ne sont lues qu'à la **création** de l'application. Sur un déploiement déjà en
service, modifier directement la ligne dans `auth_application`.

## Exploitation courante

| Action | Commande |
|---|---|
| Déployer une nouvelle version | `./scripts/deploiement.sh` |
| Sauvegarde manuelle | `./scripts/sauvegarde.sh` |
| Restaurer | `./scripts/restauration.sh <archive.sql.gz>` |
| Journaux | `docker compose logs -f api auth` |
| État | `docker compose ps` |

`deploiement.sh` sauvegarde avant de reconstruire — une migration Flyway peut être
irréversible — puis vérifie que l'API répond, et affiche les journaux si ce n'est pas le cas.

## Ce qui n'est pas couvert

À traiter avant de dépasser quelques clients :

- **Supervision.** Rien ne prévient si un service tombe. Installer Uptime Kuma sur une machine
  distincte et surveiller `https://<domaine>/api/actuator/health` pour chaque client.
- **Test de restauration.** À faire une fois par client, sur une machine de test.
- **Mises à jour système.** Activer `unattended-upgrades` sur la VM.
