#!/usr/bin/env bash
#
# Prepare le fichier .env d'un nouveau deploiement, avec des secrets tires au hasard.
#
#   ./nouveau-client.sh dupont-tp suivi.dupont-tp.fr admin@dupont-tp.fr
#
# Le script n'ecrit qu'un fichier de configuration : rien n'est demarre. Relire le
# fichier produit, puis lancer  docker compose up -d --build

set -euo pipefail

CLIENT="${1:-}"
DOMAINE="${2:-}"
ADMIN_EMAIL="${3:-}"

if [ -z "$CLIENT" ] || [ -z "$DOMAINE" ] || [ -z "$ADMIN_EMAIL" ]; then
    echo "Usage : $0 <client> <domaine> <email-admin>" >&2
    echo "Exemple : $0 dupont-tp suivi.dupont-tp.fr admin@dupont-tp.fr" >&2
    exit 1
fi

DOSSIER="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CIBLE="$DOSSIER/.env"

if [ -f "$CIBLE" ]; then
    echo "ERREUR : $CIBLE existe deja. L'ecraser ferait perdre les secrets du deploiement" >&2
    echo "en cours, et donc l'acces aux donnees chiffrees par ces secrets." >&2
    exit 1
fi

secret() { openssl rand -base64 32 | tr -d '/+=' | cut -c1-32; }

DB_PASSWORD="$(secret)"
AUTH_SERVICE_KEY="$(secret)"
ADMIN_PASSWORD="$(secret)"

# Version du socle a epingler. Adapter a la derniere version publiee.
SOCLE_VERSION="${SOCLE_VERSION:-1.0.0}"

cat > "$CIBLE" <<CONFIG
SOCLE_VERSION=$SOCLE_VERSION

CLIENT=$CLIENT
APP_CODE=$CLIENT
APP_NAME=$CLIENT

DOMAINE=$DOMAINE
PUBLIC_URL=https://$DOMAINE
COOKIE_DOMAIN=
COOKIE_SECURE=true

DB_USER=socle
DB_PASSWORD=$DB_PASSWORD

AUTH_SERVICE_KEY=$AUTH_SERVICE_KEY

AUTH_MODES=LOCAL
OIDC_ISSUER_URL=
OIDC_CLIENT_ID=
OIDC_CLIENT_SECRET=

ADMIN_EMAIL=$ADMIN_EMAIL
ADMIN_PASSWORD=$ADMIN_PASSWORD

REMOTE_SAUVEGARDE=
CONFIG

# Le fichier contient tous les secrets du deploiement : seul son proprietaire doit le lire.
chmod 600 "$CIBLE"

cat <<RESUME

Fichier cree : $CIBLE

  Domaine        : $DOMAINE
  Administrateur : $ADMIN_EMAIL
  Mot de passe   : $ADMIN_PASSWORD

Ce mot de passe ne sera plus affiche. Le transmettre au client par un canal sur,
il devra le changer a sa premiere connexion.

Avant de demarrer :
  1. Faire pointer $DOMAINE vers cette machine, et ouvrir les ports 80 et 443.
     Caddy demande le certificat des le lancement et echoue si le domaine ne resout pas.
  2. Renseigner REMOTE_SAUVEGARDE dans $CIBLE, sinon les sauvegardes resteront
     sur cette machine et ne protegeront de rien.
  3. docker compose up -d --build

RESUME
