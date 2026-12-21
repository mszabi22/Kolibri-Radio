#!/usr/bin/env bash
# Egységes verziószám beállítása: VERSION fájl + az asztali verzió package.json / package-lock.json fájlja.
# Használat: bash scripts/set-version.sh 1.2.3   (a vezető "v" elhagyható)
set -euo pipefail

v="${1:-}"
v="${v#v}"
if ! [[ "$v" =~ ^[0-9]+\.[0-9]+\.[0-9]+([-+][0-9A-Za-z.-]+)?$ ]]; then
  echo "Érvénytelen verzió: '${1:-}' (a formátum: 1.2.3, előtte opcionálisan v)" >&2
  exit 1
fi

cd "$(dirname "$0")/.."
echo "$v" > VERSION

node -e '
const fs = require("fs"), v = process.argv[1];
for (const f of ["desktop/package.json", "desktop/package-lock.json"]) {
  if (!fs.existsSync(f)) continue;
  const j = JSON.parse(fs.readFileSync(f, "utf8"));
  j.version = v;
  if (j.packages && j.packages[""]) j.packages[""].version = v;
  fs.writeFileSync(f, JSON.stringify(j, null, 2) + "\n");
}' "$v"

echo "Verzió beállítva: $v"
