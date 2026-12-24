#!/usr/bin/env bash
# Builds and tests every edition for every Minecraft version (docs/EDITIONS.md):
#   SKYGLASS_CLOUD=https://... tools/build_all.sh [26.2 26.3 26.4]
# -> dist/<version>/github               skyglass-<version>+mc<mc>-cheat.jar and -legit.jar
# -> dist/<version>/modrinth-curseforge  the same legit jars as skyglass-<version>+mc<mc>.jar
# The owner's jars carry SkyAttribute and SkyForge (libs/nested, in every jar) and the AutoTools (src/private, 26.2 cheat only). Both stay
# outside git (.gitignore), so this script stops rather than build a release without them, and checks every jar it builds.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${SKYGLASS_CLOUD:?the address of the SkyGlass service (never written into a file)}"
fail() { echo "build_all: $*" >&2; exit 1; }
version=$(sed -n 's/^version=//p' gradle.properties | tr -d '\r ')
out="dist/$version"
[ $# -gt 0 ] || set -- 26.2 26.3 26.4
for mc in "$@"; do
	nested=libs/nested; [ "$mc" = 26.2 ] || nested="libs/nested/mc$mc"
	for n in skyattribute skyforge; do [ -f "$nested/$n.jar" ] || fail "$nested/$n.jar is missing - SkyGlass for $mc would come without it"; done
	[ "$mc" != 26.2 ] || [ -d src/private ] || fail "src/private is missing - the 26.2 cheat jar would come without the AutoTools"
done
mkdir -p "$out/github" "$out/modrinth-curseforge"
for mc in "$@"; do
	for edition in cheat legit; do
		bash ./gradlew build --offline -q -Pmc="$mc" -Pedition="$edition" -PcloudUrl="$SKYGLASS_CLOUD"
		jar="build/libs/skyglass-$version+mc$mc-$edition.jar"
		names=$(unzip -Z1 "$jar")
		! unzip -p "$jar" assets/skyglass/edition.properties | grep -q '^preview=' || fail "$jar is a test build (-Ppreview)"
		for n in skyattribute skyforge; do grep -qxF "META-INF/jars/$n.jar" <<<"$names" || fail "$jar has no $n inside"; done
		if [ "$mc-$edition" = 26.2-cheat ]; then
			addons=$( (unzip -p "$jar" 'META-INF/services/dev.skyglass.Addons$Addon' 2>/dev/null || true) | sed 's/#.*//')
			[ -n "${addons//[[:space:]]/}" ] || fail "$jar has no AutoTools inside"
			for cls in $addons; do grep -qxF "${cls//.//}.class" <<<"$names" || fail "$jar names the addon $cls, which is not inside"; done
		fi
		cp "$jar" "$out/github/"
	done
	cp "$out/github/skyglass-$version+mc$mc-legit.jar" "$out/modrinth-curseforge/skyglass-$version+mc$mc.jar"
done
ls -l "$out"/*
