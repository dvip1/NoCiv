#!/bin/bash
# Prepares a rented Linux computer without a graphics card (Ubuntu or Debian, as root) for building the game and taking pictures of it:
#   renderer-3d/dev/cloud_setup.sh
# Afterwards renderer-3d/dev/software.sh works. Safe to run again.
set -eu
cd "$(dirname "$0")/../.."
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq
# Fonts: the game draws its texts with those of the system. Python: for the scripts of the prototype
apt-get install -y -qq --no-install-recommends xvfb xauth libgl1 libgl1-mesa-dri libglx-mesa0 libopenal1 libxcursor1 libxrandr2 libxinerama1 libxi6 libxxf86vm1 \
    fontconfig fonts-dejavu-core fonts-noto-core python3 python3-pil python3-numpy python3-websocket git unzip ca-certificates curl > /dev/null
java=$( (java -version 2>&1 || true) | sed -n 's/.*version "\([0-9]*\).*/\1/p')
# Not the headless one: it can't open a window
if [ "${java:-0}" -lt 21 ] || ! ls "$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"/lib/libawt_xawt.so > /dev/null 2>&1; then apt-get install -y -qq openjdk-21-jdk > /dev/null; fi
java -version 2>&1 | head -1
# Android is not part of this. With an SDK the build would include it
if [ -n "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ]; then echo "Run Gradle with: env -u ANDROID_HOME -u ANDROID_SDK_ROOT ./gradlew …"; fi
# To click through the prototype. Not needed, as there are pictures of all screens in prototype/pictures
if command -v npx > /dev/null && ! ls ~/.cache/ms-playwright/chromium-* /opt/pw-browsers/chromium-* > /dev/null 2>&1; then
    npx --yes playwright install --with-deps chromium > /dev/null 2>&1 || echo "No browser for the prototype, use prototype/pictures"
fi
echo "Ready. Next: ./gradlew :desktop:classes :renderer-3d:testClasses"
