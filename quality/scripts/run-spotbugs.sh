#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/spotbugs"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q com.github.spotbugs:spotbugs-maven-plugin:4.8.5.0:spotbugs \
  -Dspotbugs.excludeFilterFile="$ROOT/quality/config/spotbugs.xml" || true
find . -path "*/target/spotbugsXml.xml" -exec cp {} "$OUT/" \;
echo "SpotBugs reports in $OUT"
