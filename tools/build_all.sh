#!/usr/bin/env bash
# Builds and tests every edition for every Minecraft version (docs/EDITIONS.md):
#   SKYGLASS_CLOUD=https://... tools/build_all.sh [26.2 26.3 26.4]
# -> dist/<version>/github               skyglass-<version>+mc<mc>-cheat.jar and -legit.jar
# -> dist/<version>/modrinth-curseforge  the same legit jars as skyglass-<version>+mc<mc>.jar
set -euo pipefail
cd "$(dirname "$0")/.."
: "${SKYGLASS_CLOUD:?the address of the SkyGlass service (never written into a file)}"
version=$(sed -n 's/^version=//p' gradle.properties | tr -d '\r ')
out="dist/$version"
mkdir -p "$out/github" "$out/modrinth-curseforge"
[ $# -gt 0 ] || set -- 26.2 26.3 26.4
for mc in "$@"; do
	for edition in cheat legit; do
		bash ./gradlew build --offline -q -Pmc="$mc" -Pedition="$edition" -PcloudUrl="$SKYGLASS_CLOUD"
		cp "build/libs/skyglass-$version+mc$mc-$edition.jar" "$out/github/"
	done
	cp "$out/github/skyglass-$version+mc$mc-legit.jar" "$out/modrinth-curseforge/skyglass-$version+mc$mc.jar"
done
ls -l "$out"/*
