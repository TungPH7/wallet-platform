#!/usr/bin/env bash
# Registers the event schemas of contracts/events in the schema registry, each under the subject of its topic,
# and sets the compatibility mode of that subject first, so that no version gets in unchecked. The services
# never register a schema: this script is the only way in.
#
# Running it again changes nothing. When a schema has changed in a compatible way, it adds a version. The
# registry refuses an incompatible one, and the script fails with the reason.
#
# Runs inside SCHEMA_REGISTRY_IMAGE, which has python3 and neither curl nor jq: as a one-shot container of the
# local slice (deploy/compose/infra.yaml), and in the containers of the tests. It reads the schemas from
# ../events, seen from its own directory.
#
# SCHEMA_REGISTRY_URL: address of the registry, <scheme>://<host>:<port>.
# SCHEMA_REGISTRY_TIMEOUT_SECONDS (default 10): limit for connecting to the registry, and for each wait for
#   data from it.
set -euo pipefail

: "${SCHEMA_REGISTRY_URL:?SCHEMA_REGISTRY_URL is not set}"
export SCHEMA_REGISTRY_URL
export SCHEMA_REGISTRY_TIMEOUT_SECONDS="${SCHEMA_REGISTRY_TIMEOUT_SECONDS:-10}"

EVENTS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../events" && pwd)"

register() { # register <topic> <schema file below contracts/events>
  # The serializers look for the value of a topic under this name (their TopicNameStrategy).
  python3 - "$1-value" "$EVENTS_DIR/$2" <<'PYTHON'
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request

subject, schema_file = sys.argv[1:]
registry = os.environ["SCHEMA_REGISTRY_URL"].rstrip("/")
timeout = float(os.environ["SCHEMA_REGISTRY_TIMEOUT_SECONDS"])


def call(method, path, body):
    request = urllib.request.Request(
        registry + path,
        data=json.dumps(body).encode("utf-8"),
        method=method,
        headers={"Content-Type": "application/vnd.schemaregistry.v1+json"},
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        answer = error.read().decode("utf-8", "replace")
        sys.exit(f"register-schemas: {method} {path}: status {error.code}: {answer}")
    except OSError as error:
        sys.exit(f"register-schemas: {method} {path}: {error}")


with open(schema_file, encoding="utf-8") as file:
    schema = file.read()
name = urllib.parse.quote(subject, safe="")
mode = call("PUT", f"/config/{name}", {"compatibility": "BACKWARD_TRANSITIVE"})["compatibility"]
# Normalized: a serializer builds its schema from generated code, and that text differs from the file.
version = call(
    "POST", f"/subjects/{name}/versions?normalize=true", {"schemaType": "PROTOBUF", "schema": schema}
)
print(f"{subject}: {mode}, schema id {version['id']}")
PYTHON
}

register wallet.transfer-completed.v1 walletplatform/wallet/v1/transfer_completed.proto
