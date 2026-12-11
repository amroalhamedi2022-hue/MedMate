#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac -d "$OUT" app/src/main/java/com/studyvault/offline/Overlap.java app/src/main/java/com/studyvault/offline/ExactRows.java tests/OverlapTest.java app/src/main/java/com/studyvault/offline/StreamingPdf.java tests/PdfTest.java
java -cp "$OUT" OverlapTest

java -Xmx24m -cp "$OUT" PdfTest "$OUT/test.pdf"
if command -v pdfinfo >/dev/null; then pdfinfo "$OUT/test.pdf" | grep -E '^Pages:[[:space:]]+100$'; fi
