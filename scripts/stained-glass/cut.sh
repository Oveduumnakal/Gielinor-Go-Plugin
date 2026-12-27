#!/bin/bash
# Cuts the biome backgrounds into the pieces of stained glass that Glass silver's Summary shows, and writes them
# beside the pictures as glass.png. Run it again after scripts/pack-backgrounds.py. Needs a JDK 11 or newer.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../.." && pwd)
java=${JAVA_HOME:+$JAVA_HOME/bin/}
classes="$repo/build/stained-glass"
mkdir -p "$classes"
(cd "$repo" && ./gradlew -q classes)
path="$classes:$repo/build/classes/java/main"
"${java}javac" -nowarn -encoding UTF-8 -d "$classes" -cp "$path" "$here"/*.java
"${java}java" -Djava.awt.headless=true -cp "$path" com.oveduumnakal.gielinorgo.GlassCutter \
	"$repo/src/main/resources/com/oveduumnakal/gielinorgo/biomes"
