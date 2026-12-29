#!/bin/sh
# deep.sh on|off|status: what an app may not do itself, for a phone with a shell of more rights (adb, Shizuku, any root). It runs on the phone:
#   adb push tools/deep.sh /data/local/tmp/ && adb shell sh /data/local/tmp/deep.sh on      with root: su -c "sh /data/local/tmp/deep.sh on"
# on: Android no longer ends HarmonyOS' processes, does not put Droidmony to sleep, and its panel of notifications cannot be pulled down over HarmonyOS (that until the phone restarts). What was set before is kept, and off puts it back.
# Android's home screen is not touched here: Droidmony's settings do that. Neither it nor the system's own interface is ever disabled; without them there is no lock screen and no list of recent apps
PKG=moe.n4tsu.ash; KEPT=${KEPT:-/data/local/tmp/droidmony.before}; WATCH=settings_enable_monitor_phantom_procs; MOST=2147483647; N=0
said() { if [ "$2" = "$3" ]; then echo "ok      $1"; else echo "FAILED  $1: is \"$2\", should be \"$3\""; N=1; fi; }
did() { T=$1; shift; if O=$("$@" 2>&1) && ! echo "$O" | grep -qiE 'exception|unknown|error'; then echo "ok      $T"; else echo "FAILED  $T: $(echo "$O" | head -1)"; N=1; fi; }
watch() { settings get global $WATCH; }
most() { device_config get activity_manager max_phantom_processes; }
hold() { device_config get_sync_disabled_for_tests 2>/dev/null || echo none; }
awake() { if dumpsys deviceidle whitelist | grep -q "^user,$PKG,"; then echo yes; else echo no; fi; }
kept() { sed -n "s/^$1=//p" "$KEPT"; }

U=$(id -u); [ "$U" = 0 ] || [ "$U" = 2000 ] || { echo "this shell has the rights of user $U: it takes 2000 (adb, Shizuku) or 0 (root)" >&2; exit 1; }
echo "user $U, $(tr -d '\0' < /proc/self/attr/current 2>/dev/null), SELinux $(getenforce 2>/dev/null)"
pm path $PKG > /dev/null 2>&1 || { echo "Droidmony ($PKG) is not installed" >&2; exit 1; }
case $1 in
  on)
    # a second "on" must not take the first one's values for the old ones; whole or not at all
    [ -f "$KEPT" ] || { printf 'watch=%s\nmost=%s\nhold=%s\nawake=%s\n' "$(watch)" "$(most)" "$(hold)" "$(awake)" > "$KEPT.new" && mv "$KEPT.new" "$KEPT"; } || { echo "cannot write $KEPT; nothing was changed" >&2; exit 1; }
    settings put global $WATCH false; said "processes are not counted" "$(watch)" false
    device_config set_sync_disabled_for_tests persistent; device_config put activity_manager max_phantom_processes $MOST > /dev/null; said "highest number of processes" "$(most)" $MOST
    dumpsys deviceidle whitelist +$PKG > /dev/null; said "stays awake" "$(awake)" yes
    did "Android's panel stays up" cmd statusbar send-disable-flag statusbar-expansion;;
  off)
    did "Android's panel can be pulled down" cmd statusbar send-disable-flag
    [ -f "$KEPT" ] || { echo "nothing else to put back"; exit $N; }
    W=$(kept watch); if [ "$W" = null ]; then settings delete global $WATCH > /dev/null; else settings put global $WATCH "$W"; fi; said "processes are counted as before" "$(watch)" "$W"
    M=$(kept most); if [ "$M" = null ]; then device_config delete activity_manager max_phantom_processes > /dev/null; else device_config put activity_manager max_phantom_processes "$M" > /dev/null; fi; said "number of processes as before" "$(most)" "$M"
    H=$(kept hold); device_config set_sync_disabled_for_tests "$H"; said "Android's own values may change again" "$(hold)" "$H"
    A=$(kept awake); [ "$A" = yes ] || dumpsys deviceidle whitelist -$PKG > /dev/null; said "sleeps as before" "$(awake)" "$A"
    [ $N != 0 ] || rm "$KEPT";;
  status) echo "$WATCH=$(watch)"; echo "max_phantom_processes=$(most)"; echo "sync disabled: $(hold)"; echo "stays awake: $(awake)"; [ ! -f "$KEPT" ] || { echo "before:"; cat "$KEPT"; };;
  *) echo "deep.sh on|off|status" >&2; exit 2;;
esac
exit $N
