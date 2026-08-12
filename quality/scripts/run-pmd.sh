#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/pmd"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q org.apache.maven.plugins:maven-pmd-plugin:3.21.2:pmd \
  -Dpmd.rulesets="$ROOT/quality/config/pmd.xml" || true
find . -path "*/target/pmd.xml" -exec cp {} "$OUT/" \;
echo "PMD reports in $OUT"
