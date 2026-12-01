#!/bin/sh
# Build the HMG-API mods for Stinger Cockpit and wrap them as NEMESIS packages.
#
#   HMGAPI=/path/to/HMG-API KEY=/path/to/author.key APK=/path/to/StingerCockpit.apk sh hmgapi/build.sh
#
# Needs: a JDK (javac), ImageMagick, zip/unzip, python3, a checkout of Open-HMG/HMG-API (1.1.0 or newer).
# KEY is YOUR HMG-API author key. Make one once with
#   java -cp $HMGAPI/out/engine-host hmgapi.engine.Signing keygen <file>
# (after `tools/mkmodpkg.sh` has compiled the engine once). Keep it OUTSIDE this repo and keep
# using the same key: a mod can only be updated by packages signed with the key it was installed with.
# APK is only needed for the bundled mod (stinger-cockpit); it is copied into the package, never into git.
# Output: hmgapi/out/packages/*.zip (HMG-API mods), hmgapi/out/nemesis/*-nemesis(-package).zip
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
HMGAPI=${HMGAPI:?set HMGAPI to a HMG-API checkout}
KEY=${KEY:?set KEY to your HMG-API author key file}
case $KEY in /*) ;; *) KEY=$PWD/$KEY ;; esac
OUT=${OUT:-$HERE/out}
rm -rf "$OUT"; mkdir -p "$OUT/stage" "$OUT/packages" "$OUT/nemesis"
GLYPH=${GLYPH:-$HERE/../res/drawable/ic_home.png}   # white house line icon from this repo
rm -rf "$HMGAPI/out/packages"
for m in stinger-cockpit-shortcut stinger-cockpit; do
    S=$OUT/stage/$m
    mkdir -p "$S"; cp "$HERE/$m/mod.json" "$S/"
    sh "$HMGAPI/tools/mkicon.sh" "$GLYPH" "$S/icons" >/dev/null
    if [ "$m" = stinger-cockpit ]; then
        [ -f "${APK:-}" ] || { echo "set APK=<StingerCockpit.apk> for the bundled mod"; exit 1; }
        mkdir -p "$S/app"; cp "$APK" "$S/app/StingerCockpit.apk"
    fi
    sh "$HMGAPI/tools/mkmodpkg.sh" "$S" "$KEY" >/dev/null
done
cp "$HMGAPI"/out/packages/*.zip "$OUT/packages/"
for m in stinger-cockpit-shortcut stinger-cockpit; do
    sh "$HMGAPI/tools/mknemesismod.sh" "$OUT/packages/$m-1.0.0.zip" "$OUT/nemesis" >/dev/null
done
# the tile-only package also depends on the NEMESIS app package it points at
python3 "$HERE/tools/add_app_dependency.py" "$OUT/nemesis/stinger-cockpit-shortcut-1.0.0-nemesis-package.zip" zubie.stinger-cockpit-launcher
ls -l "$OUT/packages" "$OUT/nemesis"
