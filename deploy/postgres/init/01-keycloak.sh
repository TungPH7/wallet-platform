#!/usr/bin/env bash
# Creates the role `keycloak` and its database. The PostgreSQL image runs this file once, when the
# data directory is empty: as a program when it has the executable bit, otherwise by sourcing it into
# the entrypoint. It therefore changes no shell option.
#
# psql reads the password from the environment, so it is on no command line.
: "${KEYCLOAK_DB_PASSWORD:?KEYCLOAK_DB_PASSWORD is not set}"

psql --set=ON_ERROR_STOP=1 --username "${POSTGRES_USER:-postgres}" --dbname postgres <<'SQL' || exit 1
\getenv keycloak_db_password KEYCLOAK_DB_PASSWORD
CREATE ROLE keycloak LOGIN PASSWORD :'keycloak_db_password';
CREATE DATABASE keycloak OWNER keycloak;
REVOKE ALL ON DATABASE keycloak FROM PUBLIC;
SQL
