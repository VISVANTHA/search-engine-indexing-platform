#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/ck"
mkdir -p "$OUT"
cd "$ROOT"
if command -v java >/dev/null 2>&1; then
  JAR="$ROOT/quality/.tools/ck.jar"
  if [[ -f "$JAR" ]]; then
    java -jar "$JAR" "$ROOT" 2>"$OUT/ck.err" | tee "$OUT/ck.txt" || true
  else
    echo "CK jar not present; writing source inventory placeholder from existing project" | tee "$OUT/ck.txt"
    find shared frontend_java backend_java analysis indexing search documents -name "*.java" | tee -a "$OUT/ck.txt"
  fi
else
  echo "Java unavailable for CK" >&2
  exit 1
fi
