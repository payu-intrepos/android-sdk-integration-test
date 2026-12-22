#!/bin/bash
# Replace com.yourcompany.yourapp in the copied payment files. Prints counts only.
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "usage: rename-payment-packages.sh <payment-dir> <app.package>" >&2
  exit 1
fi

PAYMENT=$(cd "$1" && pwd)
PACKAGE="$2"
PLACEHOLDER="com.yourcompany.yourapp"

if [[ "$PACKAGE" == "$PLACEHOLDER" ]]; then
  echo "refusing to rename to the placeholder package" >&2
  exit 1
fi

if [[ ! "$PACKAGE" =~ ^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)+$ ]]; then
  echo "package looks wrong: $PACKAGE" >&2
  exit 1
fi

if [[ ! -f "$PAYMENT/PayU3DSFlow.kt" ]]; then
  echo "PayU3DSFlow.kt not found in $PAYMENT" >&2
  exit 1
fi

python3 - "$PAYMENT" "$PACKAGE" "$PLACEHOLDER" << 'PY'
import sys
from pathlib import Path

root, new, old = sys.argv[1:]
files = sorted(Path(root).rglob("*.kt"))
changed = 0
hits = 0
for path in files:
    text = path.read_text()
    count = text.count(old)
    if count:
        path.write_text(text.replace(old, new))
        changed += 1
        hits += count
left = sum(path.read_text().count(old) for path in files)
print(f"rewrote {hits} package occurrences in {changed} of {len(files)} files")
print(f"placeholder remaining: {left}")
print(f"package is now {new}")
if left or changed == 0:
    sys.exit(1)
PY
