#!/usr/bin/env bash
#
# Restaure une sauvegarde.
#
#   ./restauration.sh /var/backups/socle/demo-20260815-021500.sql.gz
#
# A tester au moins une fois par client, sur une machine de test. Une sauvegarde dont la
# restauration n'a jamais ete verifiee n'est pas une sauvegarde.

set -euo pipefail

ARCHIVE="${1:-}"

if [ -z "$ARCHIVE" ]; then
    echo "Usage : $0 <archive.sql.gz>" >&2
    exit 1
fi

if [ ! -f "$ARCHIVE" ]; then
    echo "Archive introuvable : $ARCHIVE" >&2
    exit 1
fi

DOSSIER="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$DOSSIER"

# shellcheck disable=SC1091
set -a && source .env && set +a

cat <<AVERTISSEMENT

  ATTENTION : operation destructive.

  Les bases du deploiement "$CLIENT" vont etre ECRASEES par le contenu de :
      $ARCHIVE

  Toutes les donnees saisies depuis cette sauvegarde seront definitivement perdues.

AVERTISSEMENT

read -r -p "Taper le nom du deploiement pour confirmer ($CLIENT) : " CONFIRMATION
if [ "$CONFIRMATION" != "$CLIENT" ]; then
    echo "Annule."
    exit 1
fi

echo "Sauvegarde de securite de l'etat actuel avant ecrasement..."
SECURITE="/tmp/${CLIENT}-avant-restauration-$(date +%Y%m%d-%H%M%S).sql.gz"
docker compose exec -T db pg_dumpall --clean --if-exists --username "$DB_USER" | gzip -9 > "$SECURITE"
echo "Etat precedent conserve dans $SECURITE"

# Les applications sont arretees pendant la restauration : ecrire dans une base en cours
# de remplacement produirait des incoherences.
echo "Arret des applications..."
docker compose stop api auth

echo "Restauration en cours..."
gunzip -c "$ARCHIVE" | docker compose exec -T db psql --username "$DB_USER" --dbname postgres

echo "Redemarrage des applications..."
docker compose start auth api

echo "Termine. Verifier que l'application repond avant de considerer l'incident clos."
