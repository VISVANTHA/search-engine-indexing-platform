#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/static-du-jacoco"
mkdir -p "$OUT"
python - <<PY
from pathlib import Path
root = Path(r"$ROOT")
out = root / "quality" / "reports" / "static-du-jacoco"
out.mkdir(parents=True, exist_ok=True)
inputs = {
  "ck": root / "quality" / "reports" / "ck",
  "cpd": root / "quality" / "reports" / "cpd",
  "checkstyle": root / "quality" / "reports" / "checkstyle",
  "pmd": root / "quality" / "reports" / "pmd",
  "spotbugs": root / "quality" / "reports" / "spotbugs",
  "jacoco": root / "quality" / "reports" / "jacoco" / "coverage.xml",
}
lines = ["Static-DU-JaCoCo composite", ""]
ok = True
for name, path in inputs.items():
    exists = path.exists()
    ok = ok and exists
    lines.append(f"{name}: {'FOUND' if exists else 'MISSING'} ({path})")
lines.append("")
lines.append("OVERALL: " + ("PASS" if ok else "FAIL"))
(out / "composite.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
print("\n".join(lines))
raise SystemExit(0 if ok else 1)
PY
