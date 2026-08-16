#!/usr/bin/env bash
#
# Deploie la version courante des sources : sauvegarde, reconstruction, redemarrage,
# puis verification que le service repond.
#
#   ./deploiement.sh

set -euo pipefail

DOSSIER="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$DOSSIER"

# shellcheck disable=SC1091
set -a && source .env && set +a

echo "=== Deploiement de $CLIENT ==="

# Une migration Flyway peut modifier le schema de facon irreversible : la sauvegarde
# passe avant, pas apres.
echo "[1/4] Sauvegarde prealable"
./scripts/sauvegarde.sh

echo "[2/4] Construction des images"
docker compose build

echo "[3/4] Redemarrage"
docker compose up -d

echo "[4/4] Verification"
for tentative in $(seq 1 30); do
    if curl -fsS "https://${DOMAINE}/api/actuator/health" > /dev/null 2>&1; then
        echo "L'API repond. Deploiement termine."
        docker image prune -f > /dev/null
        exit 0
    fi
    sleep 5
done

echo "ERREUR : l'API ne repond pas apres 150 secondes." >&2
echo "Journaux des dernieres lignes :" >&2
docker compose logs --tail 50 api auth >&2
echo >&2
echo "Pour revenir en arriere : redeployer le commit precedent, puis restaurer la" >&2
echo "sauvegarde prise a l'etape 1 si une migration a modifie le schema." >&2
exit 1
