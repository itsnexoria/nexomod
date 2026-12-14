#!/usr/bin/env bash
# Writes api-dump.txt with the real method/field names of Minecraft classes, taken from the game jar Gradle already downloaded.
# Run it once after a successful build, then send api-dump.txt back.
#
#   ./dump-api.sh                      dumps the default set (chat, environment attributes, containers, damage, window, sky/weather)
#   ./dump-api.sh ChatComponent Window dumps any classes you name (simple names are enough)
cd "$(dirname "$0")"
JAR=""
for j in $(find ~/.gradle .gradle -path '*loom*' -name '*.jar' -size +5M 2>/dev/null); do
  if unzip -l "$j" 2>/dev/null | grep -q 'net/minecraft/client/multiplayer/ClientLevel.class'; then JAR="$j"; break; fi
done
if [ -z "$JAR" ]; then
  echo "Could not find the Minecraft jar in the Gradle cache. Run ./build-linux.sh first."
  exit 1
fi
echo "Using $JAR"
OUT=api-dump.txt
: > "$OUT"
echo "jar: $JAR" >> "$OUT"
ALL=$(unzip -l "$JAR" | awk '{print $4}' | grep -E '^net/minecraft/.*\.class$' | sed 's/\.class$//; s#/#.#g')
if [ "$#" -gt 0 ]; then
  CLASSES=""
  for name in "$@"; do
    CLASSES="$CLASSES $(echo "$ALL" | grep -E "(^|\\.)${name}(\\$.*)?$" | head -8)"
  done
else
  CLASSES=$(echo "$ALL" | grep -E '^net\.minecraft\.(client\.(multiplayer\.ClientLevel|gui\.components\.ChatComponent|gui\.screens\.inventory\.AbstractContainerScreen|renderer\.(LevelRenderer|SkyRenderer|WeatherEffectRenderer)|renderer\.state\.(Sky|Weather)[A-Za-z]*)|client\.Camera|client\.MouseHandler|world\.level\.Level|world\.damagesource\.DamageSource|world\.attribute\.[A-Za-z]*|world\.level\.[A-Za-z]*(Clock|Timeline)[A-Za-z]*)$' | head -60)
  CLASSES="$CLASSES com.mojang.blaze3d.platform.Window"
fi
for c in $CLASSES; do
  echo "" >> "$OUT"
  echo "=== $c" >> "$OUT"
  javap -p -cp "$JAR" "$c" >> "$OUT" 2>&1
done
echo "Done: $(pwd)/$OUT  ($(wc -l < "$OUT") lines). Send this file back."
