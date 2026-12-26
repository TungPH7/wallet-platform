#!/usr/bin/env bash
# Creates the database `ledger` and its two roles. `ledger_migration` owns the database and is used by
# Flyway only. `ledger_app` is the account of the running application: it may connect, and the
# migrations grant it what it needs on each table. Run by the PostgreSQL image like 01-keycloak.sh.
#
# psql reads the passwords from the environment, so they are on no command line.
: "${LEDGER_DB_MIGRATION_PASSWORD:?LEDGER_DB_MIGRATION_PASSWORD is not set}"
: "${LEDGER_DB_APP_PASSWORD:?LEDGER_DB_APP_PASSWORD is not set}"

psql --set=ON_ERROR_STOP=1 --username "${POSTGRES_USER:-postgres}" --dbname postgres <<'SQL' || exit 1
\getenv ledger_db_migration_password LEDGER_DB_MIGRATION_PASSWORD
\getenv ledger_db_app_password LEDGER_DB_APP_PASSWORD
CREATE ROLE ledger_migration LOGIN PASSWORD :'ledger_db_migration_password';
CREATE ROLE ledger_app LOGIN PASSWORD :'ledger_db_app_password';
CREATE DATABASE ledger OWNER ledger_migration;
REVOKE ALL ON DATABASE ledger FROM PUBLIC;
GRANT CONNECT ON DATABASE ledger TO ledger_app;
SQL
