#!/bin/bash
# Host tests that do not need the head unit or the Android SDK.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="${TMPDIR:-/tmp}/stinger-cockpit-tests"
rm -rf "$OUT" && mkdir -p "$OUT"
javac -source 8 -target 8 -d "$OUT" \
  src/com/zubie/stingerhome/VehicleMath.java \
  tools/VehicleMathTest.java
java -cp "$OUT" com.zubie.stingerhome.VehicleMathTest
