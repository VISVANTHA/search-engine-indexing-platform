#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/pit"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q -pl shared,backend_java -am org.pitest:pitest-maven:1.15.3:mutationCoverage \
  -DwithHistory=false || true
find . -path "*/target/pit-reports/*" -type d -maxdepth 5 | head -n 1 | while read -r d; do
  cp -r "$d"/* "$OUT/" 2>/dev/null || true
done
echo "PIT reports in $OUT"
