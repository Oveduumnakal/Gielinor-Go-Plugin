#!/bin/bash
# Makes the pictures and clips of docs/features again, out of the plugin's own drawing code.
#
#   scripts/feature-page/render.sh [start of a name ...]     e.g. render.sh jar/ window/tour
#
# Needs a JDK 11 or newer, ffmpeg with libx264 and libwebp, and the game's cache, which RuneLite keeps in
# ~/.runelite/jagexcache/oldschool/LIVE (set OSRS_CACHE for another place). The cache is copied, never written to.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../.." && pwd)
cache=${OSRS_CACHE:-$HOME/.runelite/jagexcache/oldschool/LIVE}
work=${FEATURE_WORK:-$repo/build/feature-page}
out=${FEATURE_OUT:-$repo/docs/features/media}
java=${JAVA_HOME:+$JAVA_HOME/bin/}
mkdir -p "$work/lib" "$work/cache" "$work/classes" "$out"

fetch()
{
	[ -f "$work/lib/${1##*/}" ] || curl -sfL -o "$work/lib/${1##*/}" "$1"
}
fetch https://repo.runelite.net/net/runelite/cache/1.13.10/cache-1.13.10.jar
fetch https://repo1.maven.org/maven2/org/apache/commons/commons-compress/1.10/commons-compress-1.10.jar
cp -u "$cache"/main_file_cache.* "$work/cache/"

cat > "$work/path.gradle" <<'GRADLE'
allprojects { tasks.register('featurePath') { doLast { println 'PATH=' + (sourceSets.main.output + sourceSets.main.compileClasspath + sourceSets.test.compileClasspath).asPath } } }
GRADLE
plugin=$(cd "$repo" && ./gradlew -q -I "$work/path.gradle" classes featurePath | sed -n 's/^PATH=//p')
path="$work/classes:$work/lib/cache-1.13.10.jar:$work/lib/commons-compress-1.10.jar:$plugin"
"${java}javac" -nowarn -encoding UTF-8 -d "$work/classes" -cp "$path" "$here"/*.java
"${java}java" -Djava.awt.headless=true -cp "$path" com.oveduumnakal.gielinorgo.FeaturePictures "$work/cache" "$out" "$@"
