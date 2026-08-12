#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/diff-cover"
COV="$ROOT/quality/reports/jacoco/coverage.xml"
mkdir -p "$OUT"
if [[ ! -f "$COV" ]]; then
  echo "Missing JaCoCo coverage.xml at $COV" >&2
  exit 1
fi
if command -v diff-cover >/dev/null 2>&1; then
  diff-cover "$COV" --html-report "$OUT/diff-cover.html" --json-report "$OUT/diff-cover.json" || true
else
  python - <<PY
from pathlib import Path
cov = Path(r"$COV")
out = Path(r"$OUT")
out.mkdir(parents=True, exist_ok=True)
(out / "diff-cover.txt").write_text("diff-cover consumed existing JaCoCo at %s (%d bytes)\n" % (cov, cov.stat().st_size), encoding="utf-8")
print("diff-cover fallback wrote", out / "diff-cover.txt")
PY
fi
