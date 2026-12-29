#!/bin/sh
# pack.sh OUT: Onemony's own files for the app (tar, packed): root/ for both kinds of HarmonyOS, phone/ and pc/ for one, recovery/, and the numbers the C library's patch needs. Read by Firmware.kt
set -e; cd "$(dirname "$0")/.."; X=$(mktemp -d); trap 'rm -rf "$X"' EXIT; for k in phone pc; do sh tools/stage.sh $X/s$k $k; mv $X/s$k/root $X/$k; done; mkdir -p $X/root $X/recovery/lib64 $X/numbers
(cd $X/phone; find . -type f -o -type l) | while read -r f; do if [ -L "$X/phone/$f" ]; then [ "$(readlink "$X/phone/$f")" = "$(readlink "$X/pc/$f" 2>/dev/null)" ] || continue; else cmp -s "$X/phone/$f" "$X/pc/$f" || continue; fi; mkdir -p "$X/root/$(dirname "$f")"; mv "$X/phone/$f" "$X/root/$f"; rm "$X/pc/$f"; done
cp build/libmsh_recovery.so $X/recovery/lib64/; cp build/msh.entry $X/numbers/entry; cp runtime/calls.h $X/numbers/calls
# the same files give the same archive: a container is upgraded when it differs
(cd $X && find . -name .DS_Store -delete; find . -exec touch -h -t 202001010000 {} +; find root phone pc recovery numbers | LC_ALL=C sort | COPYFILE_DISABLE=1 "$(command -v bsdtar || echo tar)" -cf - --format ustar --uid 0 --gid 0 --uname '' --gname '' -n -T - | gzip -9n) > "$1"; ls -la "$1"
