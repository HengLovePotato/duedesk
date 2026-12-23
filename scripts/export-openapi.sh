#!/usr/bin/env sh
# Regenerates docs/openapi.yaml from a running API (default http://localhost:8080).
set -eu
API_URL="${API_URL:-http://localhost:8080}"
cd "$(dirname "$0")/.."
curl -fsS "$API_URL/api/openapi.json.yaml" -o docs/openapi.yaml
echo "Wrote docs/openapi.yaml"
