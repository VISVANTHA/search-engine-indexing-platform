#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUT="$ROOT/quality/reports/git"
mkdir -p "$OUT"
cd "$ROOT"
{
  echo "branch=$(git branch --show-current 2>/dev/null || true)"
  echo "status<<"
  git status --short || true
  echo ">>"
  echo "changed<<"
  git diff --name-only || true
  echo ">>"
  echo "log<<"
  git log -5 --oneline || true
  echo ">>"
} | tee "$OUT/git-validation.txt"
