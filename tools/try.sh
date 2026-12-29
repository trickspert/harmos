#!/bin/sh
# try.sh UPDATE.zip DIR: makes a HarmonyOS out of an update package on the computer, with the very code Onemony runs on the phone (shared/.../Firmware.kt, native/image.cc). To check that code without a phone.
set -e; Z=$(cd "$(dirname "$1")" && pwd)/$(basename "$1"); mkdir -p "$2"; D=$(cd "$2" && pwd); cd "$(dirname "$0")/.."; . tools/env.sh
mkdir -p build/assets; [ build/image -nt native/image.cc ] || clang++ -std=c++20 -O2 -DMAIN -o build/image native/image.cc; [ -f build/assets/msh.bin ] || sh tools/pack.sh build/assets/msh.bin
exec ./gradlew --console=plain -q :shared:tryFirmware --args="'$Z' '$PWD/build/image' '$PWD/build/assets/msh.bin' '$D'"
