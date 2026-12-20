#!/bin/sh
set -eu

umask 077

TEMPLATE=/templates/prometheus.tpl.yaml
OUT=/run/prometheus/prometheus.yaml

# Replace ${PROM_*} with env values; $1, ${1}, regex $ etc. are left untouched.
# Values are inserted literally (no sed-style escaping issues with & / \).
awk '
{
  line = $0; out = ""
  while (match(line, /\$\{PROM_[A-Za-z0-9_]+\}/)) {
    name = substr(line, RSTART + 2, RLENGTH - 3)
    if (!(name in ENVIRON)) {
      printf "ERROR: %s:%d: %s is not set\n", FILENAME, FNR, name > "/dev/stderr"
      failed = 1
    }
    out = out substr(line, 1, RSTART - 1) ENVIRON[name]
    line = substr(line, RSTART + RLENGTH)
  }
  print out line
}
END { exit failed }
' "$TEMPLATE" > "$OUT.tmp" || { rm -f "$OUT.tmp"; exit 1; }

mv "$OUT.tmp" "$OUT"
