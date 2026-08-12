#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/jacoco"
mkdir -p "$OUT"
cd "$ROOT"
mvn -q -DskipTests=false test jacoco:report "$@"
python - <<'PY'
import os, shutil, pathlib
root = pathlib.Path(os.environ.get("ROOT", "."))
out = root / "quality" / "reports" / "jacoco"
out.mkdir(parents=True, exist_ok=True)
merged = out / "coverage.xml"
parts = list(root.glob("**/target/site/jacoco/jacoco.xml"))
if not parts:
    raise SystemExit("JaCoCo XML not found")
# Prefer backend report when present; else first module report.
preferred = [p for p in parts if "backend_java" in str(p)]
src = preferred[0] if preferred else parts[0]
shutil.copyfile(src, merged)
print("JaCoCo coverage copied to", merged)
PY
