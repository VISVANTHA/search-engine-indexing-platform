#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/dependency-check"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q org.owasp:dependency-check-maven:9.2.0:check \
  -Dformat=HTML -Dformat=JSON \
  -DdependencyCheck.skip=false \
  -DdataDirectory="$ROOT/quality/.nvd" \
  -DretireJsEnable=false || true
find . -name "dependency-check-report.*" -exec cp {} "$OUT/" \;
echo "Dependency-Check reports in $OUT"
