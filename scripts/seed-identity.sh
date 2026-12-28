#!/usr/bin/env bash
# Seeds a running Keycloak: the sample users with their passwords, and the secret and return address of
# the wallet web client. The realms must be there already (deploy/keycloak/realms/).
#
# Usage: bash scripts/seed-identity.sh local
#
# Every tenant that is in both the tenants file and the sample data file is seeded. Running it again
# changes nothing. It reads the secrets file and never writes it, and prints names of secrets, never values.
#
# Inputs, each with a default for the target:
#   SEED_KEYCLOAK_URL          address of the Admin API          http://127.0.0.1:<KEYCLOAK_PORT>
#   SEED_SECRETS_FILE          NAME=value lines                  deploy/compose/.env.local
#   SEED_SAMPLE_DATA_FILE      users                             deploy/tenants/sample-data.yaml
#   SEED_TENANTS_FILE          tenants                           deploy/tenants/tenants.local.yaml
#   SEED_PUBLIC_SCHEME         origin of the wallet application  http
#   SEED_PUBLIC_PORT           the same; empty: default port     <WALLET_WEB_PORT>
#   SEED_HTTP_TIMEOUT_SECONDS  limit of one request              30
# Ports in <> come from deploy/versions.env. How to use it: docs/how-to/run-the-slice.md
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

# shellcheck source=lib/secrets.sh
. scripts/lib/secrets.sh

ADMIN_USER='admin'

fail() {
  printf 'seed-identity: %s\n' "$1" >&2
  exit 1
}

say() { printf 'seed-identity: %s\n' "$1"; }

version_of() { sed -n "s/^$1=//p" deploy/versions.env; }

# The file decides, not a variable of the same name that the caller happens to have.
secret() { sed -n "s/^$1=//p" "$SEED_SECRETS_FILE"; }

# json <expression>: evaluates it on the JSON document on standard input; a string comes without quotes.
json() { mise exec -- yq --input-format json --output-format json --indent 0 --unwrapScalar "$1"; }

# request <method> <address> <curl settings>: prints the answer; anything but 2xx ends the script.
# The settings carry credentials, so they go through standard input: arguments are visible to other users.
# No proxy: every target is on the loopback address, and a proxy would receive the credentials.
request() {
  local method="$1" address="$2" settings="$3" answer status
  answer="$(curl --disable --noproxy '*' --silent --show-error --max-time "$SEED_HTTP_TIMEOUT_SECONDS" \
    --request "$method" --write-out '\n%{http_code}' --config - "$address" <<<"$settings")" ||
    fail "no answer from Keycloak at $SEED_KEYCLOAK_URL"
  status="${answer##*$'\n'}"
  [[ "$status" == 2?? ]] || fail "$method $address: HTTP $status ${answer%$'\n'*}"
  printf '%s' "${answer%$'\n'*}"
}

# Puts a value into double quotes for a curl settings file.
quoted() {
  local text="${1//\\/\\\\}"
  printf '"%s"' "${text//\"/\\\"}"
}

# An admin token lives for one minute only, so each step below asks for its own.
login() {
  local answer
  answer="$(request POST "$SEED_KEYCLOAK_URL/realms/master/protocol/openid-connect/token" \
    "data = \"grant_type=password&client_id=admin-cli&username=$ADMIN_USER\"
data-urlencode = $(quoted "password=$(secret KEYCLOAK_ADMIN_PASSWORD)")")" ||
    fail "could not log in as $ADMIN_USER with KEYCLOAK_ADMIN_PASSWORD of $SEED_SECRETS_FILE"
  token="$(json .access_token <<<"$answer")"
}

# realm_url <realm> [<resource> [<id> [<sub-resource>]]]: the address of a realm resource in the Admin API.
# Built from segments because the public-safety check reads a user resource path that follows a non-word
# character as a home path, and has no allow list (decision record 0026).
realm_url() {
  local segment url="$SEED_KEYCLOAK_URL/admin/realms"
  for segment in "$@"; do
    [[ "$segment" =~ ^[A-Za-z0-9_-][A-Za-z0-9._-]*$ ]] || fail "not usable in an address: \"$segment\""
    url+="/$segment"
  done
  printf '%s' "$url"
}

# admin_api <method> <address> [<body, or @file>]
admin_api() {
  local settings="header = \"Authorization: Bearer $token\""
  if [ "$#" -gt 2 ]; then
    settings+=$'\nheader = "Content-Type: application/json"\ndata-binary = '"$(quoted "$3")"
  fi
  request "$1" "$2" "$settings"
}

# seed_user <tenant> <username> <id>
seed_user() {
  local tenant="$1" username="$2" id="$3" url found password_name body created
  login
  url="$(realm_url "$tenant" users)"
  found="$(admin_api GET "$url?username=$username&exact=true")"
  found="$(json '.[0].id // ""' <<<"$found")"
  if [ -z "$found" ]; then
    # Creating a user ignores a given id; a partial import keeps it. FAIL, because the other policies hide a
    # conflict: SKIP keeps a user with another id, OVERWRITE deletes the user and creates a new one.
    TENANT="$tenant" USERNAME="$username" mise exec -- yq --output-format json --indent 0 '
      {"ifResourceExists": "FAIL", "users": [
        .tenants[] | select(.tenantId == strenv(TENANT)) | .users[] | select(.username == strenv(USERNAME)) |
        {"id": .id, "username": .username, "enabled": true, "email": .email, "emailVerified": true,
         "firstName": .displayName}
      ]}' "$SEED_SAMPLE_DATA_FILE" >"$work/partial-import"
    url="$(realm_url "$tenant" partialImport)"
    found="$(admin_api POST "$url" "@$work/partial-import")"
    created="$(json '[.results[] | select(.action == "ADDED" and .resourceType == "USER") | .resourceName + " " + .id] | join(", ")' \
      <<<"$found")"
    [ "$created" = "$username $id" ] ||
      fail "$tenant: asked Keycloak to create $username $id, it reports: ${created:-no user created}"
    say "$tenant: created user ${created% *}"
  elif [ "$found" != "$id" ]; then
    fail "$tenant: user $username exists with the id $found, but $SEED_SAMPLE_DATA_FILE says $id"
  fi

  # Asked for an existing user too: an earlier run may have stopped between the two steps.
  url="$(realm_url "$tenant" users "$id" credentials)"
  found="$(admin_api GET "$url")"
  found="$(json '[.[] | select(.type == "password")] | length' <<<"$found")"
  if [ "$found" -eq 0 ]; then
    password_name="$(sample_password_name "$tenant" "$username")"
    body="$(PASSWORD="$(secret "$password_name")" mise exec -- yq --null-input --output-format json --indent 0 \
      '{"type": "password", "value": strenv(PASSWORD), "temporary": false}')"
    url="$(realm_url "$tenant" users "$id" reset-password)"
    admin_api PUT "$url" "$body" >/dev/null
    say "$tenant: set the password of $username"
  fi
}

# seed_client <tenant> <client id> <public origin of the wallet application>
seed_client() {
  local tenant="$1" client_id="$2" origin="$3" url found current wanted id
  login
  url="$(realm_url "$tenant" clients)"
  found="$(admin_api GET "$url?clientId=$client_id")"
  id="$(json '.[0].id // ""' <<<"$found")"
  [ -n "$id" ] || fail "$tenant: the realm has no client $client_id"
  current="$(json '.[0]' <<<"$found")"
  # After login one address, CALLBACK_PATH of apps/wallet-web/src/auth/paths.ts. After logout none, which Keycloak
  # writes as "-": without a value it would accept the address after login (docs/topics/identity-security/keycloak.md).
  wanted="$(SECRET="$(secret WALLET_WEB_CLIENT_SECRET)" ORIGIN="$origin" json '.[0] |
    .secret = strenv(SECRET) |
    .redirectUris = [strenv(ORIGIN) + "/auth/callback"] |
    .attributes["post.logout.redirect.uris"] = "-"' <<<"$found")"
  if [ "$current" != "$wanted" ]; then
    url="$(realm_url "$tenant" clients "$id")"
    admin_api PUT "$url" "$wanted" >/dev/null
    say "$tenant: set the secret and the return address of $client_id under $origin/, and no address after logout"
  fi
}

# check_fields <file> <schema file> <definition> <items> <field>...: every field of every item matches the
# pattern that the schema gives it. The items are a yq expression.
check_fields() {
  local file="$1" schema="$2" definition="$3" items="$4" answer line problems=()
  shift 4
  # One line per value, "<path> true" or "<path> false"; any other line counts as a problem too.
  # shellcheck disable=SC2016 # $rules, $item and $field are variables of yq.
  answer="$(SCHEMA="$schema" DEFINITION="$definition" FIELDS="$*" mise exec -- yq '
    load(strenv(SCHEMA))["$defs"][strenv(DEFINITION)].properties as $rules |
    '"$items"' | . as $item | (strenv(FIELDS) | split(" ") | .[]) as $field |
    ($item | path | join(".")) + "." + $field + " " +
    ($item | .[$field] // "" | tostring | test($rules | .[$field] | .pattern))' "$file")" ||
    fail "cannot check $file"
  while IFS= read -r line; do
    [ -z "$line" ] || [ "${line##* }" = true ] || problems+=("${line% *}")
  done <<<"$answer"
  [ "${#problems[@]}" -eq 0 ] || fail "$file: not allowed by $schema: ${problems[*]}"
}

case "$#:${1:-}" in
  1:local)
    : "${SEED_KEYCLOAK_URL:=http://127.0.0.1:$(version_of KEYCLOAK_PORT)}"
    : "${SEED_SECRETS_FILE:=deploy/compose/.env.local}"
    : "${SEED_TENANTS_FILE:=deploy/tenants/tenants.local.yaml}"
    : "${SEED_PUBLIC_SCHEME:=http}"
    # Without a colon: an empty value is a choice, the default port of the scheme.
    : "${SEED_PUBLIC_PORT=$(version_of WALLET_WEB_PORT)}"
    ;;
  *)
    printf 'usage: bash scripts/seed-identity.sh local\n' >&2
    exit 2
    ;;
esac
: "${SEED_SAMPLE_DATA_FILE:=deploy/tenants/sample-data.yaml}"
: "${SEED_HTTP_TIMEOUT_SECONDS:=30}"
for file in "$SEED_SECRETS_FILE" "$SEED_TENANTS_FILE" "$SEED_SAMPLE_DATA_FILE"; do
  [ -f "$file" ] || fail "$file is missing"
done

# Everything is checked before the first request. The patterns are those of the two schema files.
[[ "$SEED_KEYCLOAK_URL" =~ ^https?://[^/?#@[:space:]]+$ ]] || fail 'SEED_KEYCLOAK_URL must be http(s)://<host>[:<port>]'
[[ "$SEED_PUBLIC_SCHEME" =~ ^https?$ ]] || fail 'SEED_PUBLIC_SCHEME must be http or https'
[[ "$SEED_PUBLIC_PORT" =~ ^[0-9]{0,5}$ ]] || fail 'SEED_PUBLIC_PORT must be a port number or empty'
[[ "$SEED_HTTP_TIMEOUT_SECONDS" =~ ^[1-9][0-9]*$ ]] || fail 'SEED_HTTP_TIMEOUT_SECONDS must be a whole number of seconds'
check_fields "$SEED_TENANTS_FILE" deploy/tenants/tenants.schema.json tenant '.walletplatform.tenants[]' id host webClientId
check_fields "$SEED_SAMPLE_DATA_FILE" deploy/tenants/sample-data.schema.json tenant '.tenants[]' tenantId
check_fields "$SEED_SAMPLE_DATA_FILE" deploy/tenants/sample-data.schema.json user '.tenants[].users[]' \
  id username email displayName
for field in id username email; do
  # shellcheck disable=SC2016 # $tenant is a variable of yq.
  text="$(FIELD="$field" mise exec -- yq '.tenants[] | .tenantId as $tenant | [.users[] | .[strenv(FIELD)]] |
    group_by(.) | .[] | select(length > 1) | $tenant + " " + .[0]' "$SEED_SAMPLE_DATA_FILE")"
  [ -z "$text" ] || fail "$SEED_SAMPLE_DATA_FILE: two users with the same $field in one tenant: ${text//$'\n'/, }"
done

text="$(mise exec -- yq '.walletplatform.tenants[] | [.id, .host, .webClientId] | join(" ")' "$SEED_TENANTS_FILE")"
mapfile -t tenants <<<"$text"
text="$(sample_users "$SEED_SAMPLE_DATA_FILE")"
mapfile -t users <<<"$text"

secret_names=(KEYCLOAK_ADMIN_PASSWORD WALLET_WEB_CLIENT_SECRET)
seeded=()
for entry in "${tenants[@]}"; do
  read -r tenant _ <<<"$entry"
  for user in "${users[@]}"; do
    IFS=$'\t' read -r owner username _ <<<"$user"
    [ "$owner" = "$tenant" ] || continue
    [[ " ${seeded[*]} " == *" $tenant "* ]] || seeded+=("$tenant")
    secret_names+=("$(sample_password_name "$tenant" "$username")")
  done
done
[ "${#seeded[@]}" -gt 0 ] || fail "no tenant with users is in both $SEED_TENANTS_FILE and $SEED_SAMPLE_DATA_FILE"
missing=()
for name in "${secret_names[@]}"; do
  [ -n "$(secret "$name")" ] || missing+=("$name")
done
[ "${#missing[@]}" -eq 0 ] || fail "$SEED_SECRETS_FILE has no value for: ${missing[*]}"

mkdir -p deploy/.secrets
work="$(mktemp -d deploy/.secrets/seed-identity.XXXXXX)"
trap 'rm -rf "$work"' EXIT

for entry in "${tenants[@]}"; do
  read -r tenant host client_id <<<"$entry"
  [[ " ${seeded[*]} " == *" $tenant "* ]] || continue
  for user in "${users[@]}"; do
    IFS=$'\t' read -r owner username id <<<"$user"
    [ "$owner" = "$tenant" ] || continue
    seed_user "$tenant" "$username" "$id"
  done
  origin="$SEED_PUBLIC_SCHEME://$host"
  case "$SEED_PUBLIC_SCHEME:$SEED_PUBLIC_PORT" in
    *: | http:80 | https:443) ;;
    *) origin+=":$SEED_PUBLIC_PORT" ;;
  esac
  seed_client "$tenant" "$client_id" "$origin"
done

say "ready: ${seeded[*]}. The values are in $SEED_SECRETS_FILE under these names:"
printf '  %s\n' "${secret_names[@]}"
