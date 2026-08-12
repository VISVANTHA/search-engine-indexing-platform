#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/cpd"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q org.apache.maven.plugins:maven-pmd-plugin:3.21.2:cpd || true
find . -path "*/target/cpd.xml" -exec cp {} "$OUT/" \;
echo "CPD reports in $OUT"
