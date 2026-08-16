#!/bin/sh
# Cree la base de l'application metier a cote de celle du service d'authentification.
# Ce script n'est execute qu'au tout premier demarrage, quand le volume de donnees est vide.
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-SQL
	CREATE DATABASE socle OWNER $POSTGRES_USER;
SQL

echo "Base socle creee."
