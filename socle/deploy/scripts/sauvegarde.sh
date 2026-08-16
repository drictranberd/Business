#!/usr/bin/env bash
#
# Sauvegarde les deux bases du deploiement, puis envoie l'archive hors de la machine.
#
# A planifier dans cron, par exemple tous les jours a 2h15 :
#   15 2 * * * /opt/socle/deploy/scripts/sauvegarde.sh >> /var/log/socle-sauvegarde.log 2>&1
#
# Une sauvegarde qui reste sur la machine sauvegardee ne protege de rien : elle disparait
# avec elle. L'envoi distant n'est pas optionnel.

set -euo pipefail

DOSSIER="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$DOSSIER"

# shellcheck disable=SC1091
set -a && source .env && set +a

DESTINATION="${DESTINATION_SAUVEGARDE:-/var/backups/socle}"
# Nom de la remote rclone, ex. b2:mon-bucket. Vide desactive l'envoi distant.
REMOTE="${REMOTE_SAUVEGARDE:-}"
RETENTION_JOURS="${RETENTION_JOURS:-30}"

HORODATAGE="$(date +%Y%m%d-%H%M%S)"
ARCHIVE="$DESTINATION/${CLIENT}-${HORODATAGE}.sql.gz"

mkdir -p "$DESTINATION"

echo "[$(date '+%F %T')] Sauvegarde de $CLIENT"

# --clean --if-exists rend le fichier rejouable sur une base deja peuplee.
docker compose exec -T db pg_dumpall --clean --if-exists --username "$DB_USER" \
    | gzip -9 > "$ARCHIVE"

TAILLE=$(stat -c%s "$ARCHIVE")
if [ "$TAILLE" -lt 10000 ]; then
    echo "ERREUR : archive anormalement petite ($TAILLE octets). Sauvegarde consideree comme echouee." >&2
    exit 1
fi

echo "Archive locale : $ARCHIVE ($((TAILLE / 1024)) Ko)"

if [ -n "$REMOTE" ]; then
    rclone copy "$ARCHIVE" "$REMOTE/$CLIENT/"
    echo "Copie envoyee vers $REMOTE/$CLIENT/"
else
    echo "AVERTISSEMENT : REMOTE_SAUVEGARDE n'est pas defini, l'archive reste sur cette machine." >&2
fi

# Purge locale. Les archives distantes suivent la politique de retention du fournisseur.
find "$DESTINATION" -name "${CLIENT}-*.sql.gz" -mtime "+$RETENTION_JOURS" -delete

echo "[$(date '+%F %T')] Termine."
