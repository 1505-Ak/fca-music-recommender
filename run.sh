#!/bin/sh
set -eu
cd "$(dirname "$0")"
(cd web && npm ci --no-audit --no-fund && npm run build)
./mvnw -B clean package
exec java -jar target/search-1.0.jar "$@"
