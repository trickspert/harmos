#!/bin/sh
# build.sh [all]: the app, build/onemony.apk. VARIANT=debug: one that adb's run-as may look into, never to be given to others. all: the runtime, the drivers and Android's side first; without it only the app is made from what is there. Mesa and the security chip are built by hand once: docs/building.md
set -e; cd "$(dirname "$0")"; . tools/env.sh
if [ "$1" = all ]; then sh runtime/build.sh; sh drivers/build.sh; sh native/build.sh; fi
need "Turnip, drivers/mesa/mesa.sh" build/vulkan.tu.so; need "the security chip, chip/build.sh" build/chip/libhuks_ca_hdi.z.so; need "the runtime, build.sh all" build/msh
# Android takes a new build only with the key of the one before; with another it wants the app removed first, and every container's data with it. Keep the key.
# ONEMONY_KEY, ONEMONY_KEY_ALIAS and the passphrase in the file ONEMONY_KEY_PASS_FILE (or in ONEMONY_KEY_PASS) name the real one; without them, and for VARIANT=debug, it is build/debug.jks, made here
V=${VARIANT:-release}; [ "$V" != debug ] || unset ONEMONY_KEY ONEMONY_KEY_ALIAS ONEMONY_KEY_PASS ONEMONY_KEY_PASS_FILE
if [ -n "$ONEMONY_KEY" ]; then need "the key" "$ONEMONY_KEY"; [ -z "$ONEMONY_KEY_PASS_FILE" ] || { need "the key's passphrase" "$ONEMONY_KEY_PASS_FILE"; ONEMONY_KEY_PASS=$(cat "$ONEMONY_KEY_PASS_FILE"); }; export ONEMONY_KEY ONEMONY_KEY_ALIAS=${ONEMONY_KEY_ALIAS:-onemony} ONEMONY_KEY_PASS; fi
[ -n "$ONEMONY_KEY" ] || export ONEMONY_KEY=$PWD/build/debug.jks; [ -f "$ONEMONY_KEY" ] || "${JAVA_HOME:+$JAVA_HOME/bin/}keytool" -genkeypair -keystore "$ONEMONY_KEY" -storepass android -keypass android -alias msh -keyalg RSA -keysize 2048 -validity 9000 -dname CN=Onemony > /dev/null 2>&1
case $V in release) T=Release;; debug) T=Debug;; *) echo "VARIANT is release or debug"; exit 1;; esac
J=build/jni/arm64-v8a; mkdir -p $J build/assets; sh tools/pack.sh build/assets/msh.bin; cp build/msh $J/libmsh.so; cp build/lib/lib*.so $J/
rm -rf build/gradle/app/outputs/apk build/gradle/app/intermediates/incremental/package$T # Gradle otherwise puts changed parts into the old file and leaves holes of many megabytes
./gradlew --console=plain -q :shared:jvmTest :app:assemble$T; cp build/gradle/app/outputs/apk/$V/app-$V.apk build/onemony.apk; ls -la build/onemony.apk
