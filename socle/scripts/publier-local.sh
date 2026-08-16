#!/usr/bin/env bash
#
# Publie le socle sur le poste, sans rien envoyer sur GitHub :
#
#   com.socle:auth-lib      -> depot Maven local (~/.m2)
#   com.socle:socle-bom     -> depot Maven local (~/.m2)
#   @drictranberd/socle-ui  -> registre Verdaccio local (http://localhost:4873)
#   socle-auth-service      -> image Docker locale, sous le nom ghcr.io attendu
#
#   ./publier-local.sh 1.1.0
#   ./publier-local.sh 1.1.0 --sans-image      (l'image est l'etape la plus longue)
#
# Aucun jeton GitHub n'est necessaire. Les sources restent en -SNAPSHOT : la version
# n'est posee que le temps de la construction, puis les fichiers sont rendus a leur
# etat d'origine, y compris si le script echoue en cours de route.

set -euo pipefail

# Git Bash reecrit les chemins absolus passes a docker : /verdaccio/conf deviendrait
# C:/Program Files/Git/verdaccio/conf. Cette variable desactive la reecriture.
export MSYS_NO_PATHCONV=1

REGISTRE="http://localhost:4873"
CONTENEUR="socle-verdaccio"
VOLUME="socle-verdaccio"
IMAGE_VERDACCIO="verdaccio/verdaccio:6"
IMAGE_AUTH="ghcr.io/drictranberd/socle-auth-service"
UTILISATEUR="socle"
MOTDEPASSE="socle-en-local"

SOCLE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# --- Arguments ---------------------------------------------------------------

VERSION=""
SANS_JAVA=0
SANS_NPM=0
SANS_IMAGE=0

for argument in "$@"; do
    case "$argument" in
        --sans-java)  SANS_JAVA=1 ;;
        --sans-npm)   SANS_NPM=1 ;;
        --sans-image) SANS_IMAGE=1 ;;
        -*)           echo "Option inconnue : $argument" >&2; exit 1 ;;
        *)            VERSION="$argument" ;;
    esac
done

if ! printf '%s' "$VERSION" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$'; then
    cat >&2 <<USAGE
Usage : $0 <version> [--sans-java] [--sans-npm] [--sans-image]

La version doit etre de la forme 1.1.0. Utiliser le meme numero que celui attendu par
le projet client (socle-bom.version, @drictranberd/socle-ui, SOCLE_VERSION).
USAGE
    exit 1
fi

titre() { printf '\n\033[1m== %s\033[0m\n' "$1"; }

# --- Restauration des fichiers de version ------------------------------------
#
# Les numeros de version vivent dans le tag git, pas dans le depot. Les fichiers
# modifies sont copies avant, restaures apres. Une copie plutot qu'un "git checkout" :
# ce dernier effacerait aussi les modifications en cours sur ces memes fichiers.

ABRI="$(mktemp -d)"
A_RESTAURER=()
NPMRC=""

sauver() {
    local fichier="$1"
    local copie="$ABRI/$(printf '%s' "$fichier" | tr '/\\:' '___')"
    cp "$fichier" "$copie"
    A_RESTAURER+=("$fichier|$copie")
}

nettoyer() {
    local paire
    for paire in "${A_RESTAURER[@]:-}"; do
        [ -n "$paire" ] || continue
        cp "${paire#*|}" "${paire%%|*}"
    done
    rm -rf "$ABRI"
    [ -n "$NPMRC" ] && rm -f "$NPMRC"
    return 0
}
trap nettoyer EXIT

# --- 1. Artefacts Java -------------------------------------------------------

if [ "$SANS_JAVA" -eq 0 ]; then
    titre "Java — auth-lib et socle-bom $VERSION vers ~/.m2"

    sauver "$SOCLE/auth-lib/pom.xml"
    sauver "$SOCLE/bom/pom.xml"

    cd "$SOCLE/auth-lib"
    ./mvnw -B -q versions:set -DnewVersion="$VERSION" -DgenerateBackupPoms=false
    ./mvnw -B -q -f ../bom/pom.xml versions:set -DnewVersion="$VERSION" -DgenerateBackupPoms=false
    ./mvnw -B -q -f ../bom/pom.xml versions:set-property -Dproperty=auth-lib.version \
        -DnewVersion="$VERSION" -DgenerateBackupPoms=false

    ./mvnw -B clean install -DskipTests
    ./mvnw -B -f ../bom/pom.xml clean install
fi

# --- 2. Librairie Angular ----------------------------------------------------

if [ "$SANS_NPM" -eq 0 ]; then
    titre "npm — registre local"

    if [ -z "$(docker ps -q -f "name=^${CONTENEUR}$")" ]; then
        if [ -n "$(docker ps -aq -f "name=^${CONTENEUR}$")" ]; then
            docker start "$CONTENEUR" >/dev/null
            echo "Conteneur $CONTENEUR redemarre."
        else
            # pwd -W donne le chemin vu par Windows (C:/...), seul format que Docker
            # Desktop accepte comme source de montage.
            CONFIG_HOTE="$(cd "$SOCLE/scripts" && { pwd -W 2>/dev/null || pwd; })"
            docker run -d \
                --name "$CONTENEUR" \
                --restart unless-stopped \
                -p 4873:4873 \
                -v "$VOLUME:/verdaccio/storage" \
                -v "$CONFIG_HOTE/verdaccio.yaml:/verdaccio/conf/config.yaml:ro" \
                "$IMAGE_VERDACCIO" >/dev/null
            echo "Conteneur $CONTENEUR cree."
        fi
    fi

    printf 'Attente du registre'
    for _ in $(seq 1 60); do
        if curl -sf "$REGISTRE/-/ping" >/dev/null 2>&1; then break; fi
        printf '.'
        sleep 1
    done
    printf '\n'
    curl -sf "$REGISTRE/-/ping" >/dev/null 2>&1 || {
        echo "ERREUR : $REGISTRE ne repond pas. Journaux : docker logs $CONTENEUR" >&2
        exit 1
    }

    # Cree le compte au premier appel, renvoie un jeton aux suivants : c'est le meme
    # point d'entree que "npm login".
    REPONSE="$(curl -s -X PUT -H 'Content-Type: application/json' \
        -d "{\"name\":\"$UTILISATEUR\",\"password\":\"$MOTDEPASSE\"}" \
        "$REGISTRE/-/user/org.couchdb.user:$UTILISATEUR")"
    JETON="$(printf '%s' "$REPONSE" | sed -n 's/.*"token"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p')"

    if [ -z "$JETON" ]; then
        echo "ERREUR : pas de jeton obtenu de $REGISTRE." >&2
        echo "Reponse : $REPONSE" >&2
        echo "Repartir de zero : docker rm -f $CONTENEUR && docker volume rm $VOLUME" >&2
        exit 1
    fi

    # Configuration npm jetable : le jeton ne touche ni ~/.npmrc ni le depot.
    NPMRC="$(mktemp)"
    chmod 600 "$NPMRC"
    printf '@drictranberd:registry=%s\n//localhost:4873/:_authToken=%s\n' "$REGISTRE" "$JETON" > "$NPMRC"

    # Le .npmrc de ui-lib lit NODE_AUTH_TOKEN. npm refuse de demarrer si la variable
    # n'existe pas, meme quand le registre GitHub n'est pas sollicite.
    export NODE_AUTH_TOKEN="${NODE_AUTH_TOKEN:-inutilise-en-local}"

    titre "npm — @drictranberd/socle-ui $VERSION vers $REGISTRE"

    sauver "$SOCLE/ui-lib/package.json"

    cd "$SOCLE/ui-lib"
    npm install --no-audit --no-fund
    npm version "$VERSION" --no-git-tag-version --allow-same-version >/dev/null
    npm run build

    cd dist
    # ng-packagr recopie publishConfig depuis la source : sans cette ligne, npm
    # publierait vers GitHub Packages malgre l'option --registry.
    npm pkg set publishConfig.registry="$REGISTRE"

    if ! NPM_CONFIG_USERCONFIG="$NPMRC" npm publish --registry "$REGISTRE" 2>/dev/null; then
        # Republier la meme version est le cas courant en local : on remplace.
        echo "Version deja presente, remplacement."
        NPM_CONFIG_USERCONFIG="$NPMRC" npm unpublish \
            "@drictranberd/socle-ui@$VERSION" --force --registry "$REGISTRE" >/dev/null
        NPM_CONFIG_USERCONFIG="$NPMRC" npm publish --registry "$REGISTRE"
    fi
fi

# --- 3. Image du service d'authentification ----------------------------------

if [ "$SANS_IMAGE" -eq 0 ]; then
    titre "Docker — $IMAGE_AUTH:$VERSION"
    # Meme nom que l'image publiee : compose.local.yml n'a rien de particulier a faire,
    # a condition de ne pas aller la chercher a distance (pull_policy: never).
    docker build -t "$IMAGE_AUTH:$VERSION" "$SOCLE/auth-service"
fi

# --- Suite -------------------------------------------------------------------

cat <<FIN

Socle $VERSION disponible en local.

Cote projet client :

  backend/pom.xml                      <socle-bom.version>$VERSION</socle-bom.version>
  frontend/package.json                "@drictranberd/socle-ui": "^$VERSION"
  deploy/compose.local.yml             image ... :$VERSION

  cd frontend
  export NODE_AUTH_TOKEN=inutilise-en-local
  npm install --@drictranberd:registry=$REGISTRE

Le registre reste demarre entre deux sessions. Pour l'arreter :

  docker stop $CONTENEUR

Avant de livrer, republier depuis un tag git : ce qui est ici n'existe que sur ce poste.
FIN
