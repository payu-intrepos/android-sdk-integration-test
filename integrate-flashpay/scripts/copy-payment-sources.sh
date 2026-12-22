#!/bin/bash
# Copy payment Kotlin into the app. Does not read or rewrite file contents.
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "usage: copy-payment-sources.sh <source-root> <app.package>" >&2
  echo "source-root contains the package folders, for example app/src/main/java" >&2
  exit 1
fi

SOURCE_ROOT=$(cd "$1" && pwd)
PACKAGE="$2"

if [[ ! "$PACKAGE" =~ ^[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)+$ ]]; then
  echo "package looks wrong: $PACKAGE" >&2
  exit 1
fi

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
TEMPLATES=$(cd "$SCRIPT_DIR/../templates/payment" && pwd)
REL=${PACKAGE//.//}
DEST="$SOURCE_ROOT/$REL/payment"

if [[ -e "$DEST/PayU3DSFlow.kt" ]]; then
  echo "PayU3DSFlow.kt already exists at $DEST. Stop. Ask the user before replacing it." >&2
  exit 2
fi

mkdir -p "$DEST"
cp -R "$TEMPLATES/." "$DEST/"
COUNT=$(find "$DEST" -name '*.kt' | wc -l | tr -d ' ')
echo "copied $COUNT kotlin files to $DEST"
echo "package declarations still say com.yourcompany.yourapp"
