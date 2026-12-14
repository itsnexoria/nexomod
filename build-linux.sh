#!/usr/bin/env bash
# Builds Nexo Mod on Linux Mint. Run: ./build-linux.sh
set -e
cd "$(dirname "$0")"
if ! command -v java >/dev/null || ! java -version 2>&1 | grep -q '"21'; then
  echo "Installing JDK 21..."
  sudo apt update && sudo apt install -y openjdk-21-jdk
fi
chmod +x gradlew
./gradlew build --no-daemon
echo
echo "Done -> $(ls "$(pwd)"/build/libs/nexomod-*.jar | grep -v sources | head -1)"
