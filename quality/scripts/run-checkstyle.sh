#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/checkstyle"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q com.puppycrawl.tools:checkstyle-maven-plugin:3.3.1:checkstyle \
  -Dcheckstyle.config.location="$ROOT/quality/config/checkstyle.xml" \
  -Dcheckstyle.output.file="$OUT/checkstyle-result.xml" \
  -Dcheckstyle.consoleOutput=true || true
find . -path "*/target/checkstyle-result.xml" -exec cp {} "$OUT/" \;
echo "Checkstyle reports in $OUT"
