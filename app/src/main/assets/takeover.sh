#!/system/bin/sh
# takeover.sh start [CONTAINER] | back [WHY] | check | status | report: HarmonyOS in the place of Android's whole surface (docs/root.md). It takes root.
# start: ends Android's framework (zygote, system_server, every app, One UI) and starts HarmonyOS on the bare compositor. What is below stays: kernel, drivers, the compositor, the key store, the volumes.
# Nothing is flashed, no partition is mounted or written to, no setting that outlives a restart of the phone is changed. So a restart is always a way back, and what fails here ends in one.
# report: gives the app the logs of the last run, which only root can read. The app asks for it after the phone was restarted by hand.
# on: the second half of start. Only the guard calls it: a root shell that an app has opened dies together with Android's framework, the guard does not.
# back: ends HarmonyOS and starts the framework again. The guard (native/guard.cc) calls it when the three keys are held or something is wrong.
# The order of the steps and Samsung's watchdog were measured on a Galaxy S25 Ultra by asoft-ios-android (MIT, github.com/alpersamur3/asoft-ios-android); the code is our own.
# It runs as root: whatever it removes is named in full, never through a variable. tests/takeover.sh tries it on a computer
PKG=app.onemony; D=/data/local/onemony; G=$D/guard; CG=/sys/fs/cgroup/onemony; CELL=/sys/class/power_supply/battery; BOOT=/proc/sys/kernel/random/boot_id
say() { echo "$(date +%H:%M:%S) $*"; [ ! -d "$D" ] || echo "$(date '+%m-%d %H:%M:%S') $*" >> "$D/log"; }
refuse() { say "refused: $*"; tell "refused $*"; exit 3; }
prop() { getprop "$1"; }
order() { setprop "$1" "$2" > /dev/null 2>&1; }
num() { case $1 in ''|*[!0-9]*) return 1;; esac; }
CTL=$(printf '\001-\010\013-\037')   # all control characters but tab and newline, as they are: Android's tr takes "-" for a letter when the ends of a range are written as numbers
first() { head -n 1 "$1" 2> /dev/null; }
before() { sed -n "s/^\[$1\]: \[\(.*\)\]\$/\1/p" "$D/props" 2> /dev/null | head -n 1; }          # a property as it was when Android was whole
ran() { [ "$(before "init.svc.$1")" = running ]; }
alive() { num "$1" && [ -d "/proc/$1" ]; }
of() { stat -c '%u %n' /proc/[0-9]* 2> /dev/null | sed -n "s,^$1 /proc/,,p"; }
plan() { sed -n "s/^$1=//p" "$D/plan" 2> /dev/null | head -n 1; }
# the app reads there what came of it. Written with its own rights, because root does not write into a folder that belongs to an app
look() { rm -f /data/local/onemony/camera.look; [ "$(plan camera)" = 1 ] || return 0; timeout 5 "$G" as "$APPUID" "$GROUPS_" - /system/bin/head -c 19653 "$APP/files/camera.look" < /dev/null > "$D/camera.look" 2> /dev/null; [ "$(wc -c < "$D/camera.look")" = 19652 ] || { rm -f /data/local/onemony/camera.look; say "no colours for the camera: HarmonyOS has none"; }; }   # the colours of its pictures; without them HarmonyOS sees no camera (native/camera.cc)
give() { "$G" as "$APPUID" "$GROUPS_" - /system/bin/sh -c "mkdir -p '$APP/files/takeover' && cat > '$APP/files/takeover/$1'"; }
tell() { [ -n "$APPUID" ] && [ -x "$G" ] || return 0; printf '%s\n' "$*" | tr -d "$CTL\\000" | give said; report; }
# what everybody has written in the last run, for the app's page of logs and for whoever is to find a fault in it
report() { { for f in log guard.log host.log light.log standin.log sensors.log wifi.log panel.log camera.log android.log; do echo "== $f"; tail -n 400 "$D/$f" 2> /dev/null | tail -c 60000; done; echo "== android.live"; cat "$D/android.live.1" "$D/android.live" 2> /dev/null > "$D/live"; grep -E '/(msh|BootAnimation|CCodec|MediaCodec|SurfaceFlinger|Camera[A-Za-z0-9_-]*|[A-Za-z.]*ServiceManager[A-Za-z]*) *\(' "$D/live" | head -n 250 | head -c 40000; echo "-- the end"; tail -n 250 "$D/live" | tail -c 40000; } 2> /dev/null | tr -d "$CTL\\000" | give report
  # what the panel showed and what HarmonyOS drew, some seconds after the start (Panel.kt); an empty file: there is none
  for f in panel1 harmony1 panel2 harmony2; do cat "$D/$f.png" 2> /dev/null | give "$f.png"; done; }
# what Android's own services and its kernel complained of while HarmonyOS had the phone: the graphics memory, the GPU, refused rights. Nothing of the Wi-Fi's, which names networks
heard() { { timeout 8 logcat -d -v time ${SINCE:+-T "$SINCE"} wpa_supplicant:S wificond:S hostapd:S '*:W' 2>&1 | tail -n 300; echo "-- kernel"; dmesg 2> /dev/null | grep -iE 'kgsl|adreno|gmu|avc: *denied|out of memory|lowmem|libmsh|guard' | tail -n 90; } > "$D/android.log"; }

who() { # the app as Android knows it, not as it describes itself. Without the framework nobody can be asked: then it is the one from the start
  APK=; [ "$1" = told ] || [ -z "$(pidof system_server)" ] || APK=$(timeout 10 pm path $PKG 2> /dev/null | sed -n 's/^package:\(.*\/base\.apk\)$/\1/p' | head -n 1); [ -n "$APK" ] || APK=$(first "$D/apk")
  [ -f "$APK" ] || APK=$(ls -t /data/app/*/"$PKG"-*/base.apk 2> /dev/null | head -n 1)   # Android has not answered in time, and since the last start the app has been updated: its folder has another name now
  case $APK in */../*|*[!A-Za-z0-9._/=~+-]*|'') echo "Onemony ($PKG) is not installed" >&2; return 1;; esac
  LIB=${APK%/base.apk}/lib/arm64; APP=/data/user/0/$PKG; APPUID=$(stat -L -c %u "$APP" 2> /dev/null); num "$APPUID" && [ "$APPUID" -ge 10000 ] || { APPUID=; echo "Onemony's folder is not there" >&2; return 1; }
  GROUPS_=3003,9997,$((APPUID % 100000 + 40000)); }

lay() { # our own tools, out of the installed package, into a folder that is root's alone: HarmonyOS' programs run as the app's user and must not be able to change what root runs
  umask 077; mkdir -p "$D" && chmod 700 "$D" && [ ! -L "$D" ] && [ "$(stat -c %u "$D")" = 0 ] || { echo "$D cannot be made" >&2; return 1; }
  cp "$LIB/libguard.so" "$G.new" && chmod 700 "$G.new" && mv -f "$G.new" "$G" || { echo "the guard is not in $LIB" >&2; return 1; }
  [ "$0" -ef "$D/takeover.sh" ] || { cat "$0" > "$D/takeover.sh.new" && mv -f "$D/takeover.sh.new" "$D/takeover.sh"; } || return 1; echo "$APK" > "$D/apk"; }

fit() { # may it begin now? Says why not
  [ "$(id -u)" = 0 ] || { echo "this shell has the rights of user $(id -u): it takes root (user 0)"; return 1; }
  [ -e /dev/kgsl-3d0 ] || { echo "there is no Adreno GPU (Snapdragon), and HarmonyOS' driver knows no other"; return 1; }
  [ ! -f "$D/stopped" ] || [ -f "$D/done" ] || [ "$(first "$D/boot")" != "$(first $BOOT)" ] || { echo "HarmonyOS has the phone already, or is on its way out"; return 1; }
  [ "$(prop init.svc.zygote)" = running ] && [ -n "$(pidof system_server)" ] || { echo "Android's framework does not run"; return 1; }
  C=$(first $CELL/capacity); H=$(first $CELL/temp); S=$(first $CELL/status); num "$C" || C=0; num "$H" || H=0; L=20; [ "$S" != Charging ] && [ "$S" != Full ] || L=10
  [ "$C" -ge $L ] || { echo "the battery is at $C %: at least $L % are needed"; return 1; }
  [ "$H" -lt 420 ] || { echo "the phone is too warm: $((H / 10)) degrees"; return 1; }
  # Android takes many starts of its framework within minutes for a phone that does not get up, and then resets settings: so no more than three in a quarter of an hour
  N=$(date +%s); K=0; for s in $(cat "$D/starts" 2> /dev/null); do num "$s" && [ $((N - s)) -lt 900 ] && K=$((K + 1)); done; [ $K -lt 3 ] || { echo "three starts within a quarter of an hour: wait some minutes"; return 1; }; }

take() { # the app's plan, line by line and only what it may say. 1: there is none that is new
  P=$APP/files/takeover/plan; [ -f "$P" ] && [ ! -L "$P" ] || return 1; N=$(date +%s); A=$(sed -n 's/^at=\([0-9]\{1,12\}\)$/\1/p' "$P" | head -n 1); num "$A" && [ $((N - A)) -lt 300 ] && [ $((A - N)) -lt 60 ] && [ "$A" != "$(first "$D/taken")" ] || return 1
  : > "$D/plan"; for k in width height hz dpi turn secure pc camera mic log; do v=$(sed -n "s/^$k=\([0-9]\{1,5\}\)\$/\1/p" "$P" | head -n 1); num "$v" || { echo "the plan has no $k" >&2; return 2; }; echo "$k=$v" >> "$D/plan"; done
  ID=$(sed -n 's/^id=\([a-z0-9][a-z0-9-]\{0,30\}\)$/\1/p' "$P" | head -n 1); [ -n "$ID" ] || { echo "the plan names no container" >&2; return 2; }; ROOT=$APP/files/$ID/root; [ -d "$ROOT/system/bin" ] || { echo "container $ID is not there" >&2; return 2; }
  for k in starting keys leaving again; do v=$(sed -n "s/^text\.$k=//p" "$P" | head -n 1 | tr -d "$CTL\\000" | cut -c1-240); echo "text.$k=$v" >> "$D/plan"; done
  { echo "id=$ID"; echo "root=$ROOT"; echo "run=$APP/files/$ID/run"; echo "touch=$ROOT/dev/input/event0"; echo "keys=$ROOT/dev/input/event1"; echo "runtime=$LIB/libmsh.so"; echo "guard=$G"; echo "tool=$LIB/libguard.so"; echo "uid=$APPUID"; echo "groups=$GROUPS_"; } >> "$D/plan"; echo "$A" > "$D/taken"; }

clean() { # the marks of the run before
  rm -f /data/local/onemony/guard.armed /data/local/onemony/host.armed /data/local/onemony/stopped /data/local/onemony/go /data/local/onemony/android /data/local/onemony/end /data/local/onemony/ended /data/local/onemony/ask /data/local/onemony/stop /data/local/onemony/done
  rm -f /data/local/onemony/home /data/local/onemony/picture /data/local/onemony/ready /data/local/onemony/asleep /data/local/onemony/host.pid /data/local/onemony/guard.pid /data/local/onemony/last /data/local/onemony/why /data/local/onemony/standing /data/local/onemony/sensing /data/local/onemony/nosense /data/local/onemony/standin.pid /data/local/onemony/sensors.pid /data/local/onemony/wifi.pid /data/local/onemony/air /data/local/onemony/since /data/local/onemony/android.log /data/local/onemony/light.log /data/local/onemony/android.live /data/local/onemony/android.live.1 /data/local/onemony/live /data/local/onemony/listen.pid; rm -f /data/local/onemony/camera.log /data/local/onemony/camera.big /data/local/onemony/trial /data/local/onemony/panel.log /data/local/onemony/panel.big /data/local/onemony/panel1.png /data/local/onemony/panel2.png /data/local/onemony/harmony1.png /data/local/onemony/harmony2.png; [ ! -d /data/local/onemony/back.lock ] || rmdir /data/local/onemony/back.lock; }
drop() { for f in ${*:-host guard standin sensors wifi listen}; do p=$(first "$D/$f.pid"); if alive "$p" && tr '\0' ' ' < "/proc/$p/cmdline" 2> /dev/null | grep -q -e "$PKG.Host" -e "$PKG.Standin" -e "$PKG.Sensors" -e "$PKG.Wifi" -e "$D/android.live" -e "$G"; then [ "$f" != standin ] || pkill -9 -P "$p" 2> /dev/null; kill -9 "$p" 2> /dev/null; fi; done; }
call_off() { say "called off, Android was not touched: $*"; drop; clean; echo onemony > /sys/power/wake_unlock 2> /dev/null; tell "refused $*"; exit 4; }

start() {
  who || exit 3; lay || exit 3
  # the mounts of the first process: a root manager's shell can have those of the app that asked, in which half of /data is not there
  [ -n "$INSIDE" ] || { export INSIDE=1; exec "$G" enter /system/bin/sh "$D/takeover.sh" start "$1"; }
  trap '' HUP PIPE; echo $$ > /sys/fs/cgroup/cgroup.procs 2> /dev/null; echo -1000 > /proc/self/oom_score_adj 2> /dev/null   # Android ends an app with all that it has started; this one has to go on
  [ ! -f "$D/log" ] || [ "$(wc -c < "$D/log")" -lt 400000 ] || mv -f "$D/log" "$D/log.old"
  W=$(fit) || refuse "$W"; take; R=$?; [ $R != 2 ] || refuse "Onemony's plan is not complete"
  if [ $R = 1 ]; then # from a root shell: the app is asked to prepare everything
    say "Onemony prepares HarmonyOS"; case $1 in -*|*[!a-z0-9-]*) refuse "\"$1\" is no container";; esac; am start -n $PKG/.Main --ez takeover true --ez shell true ${1:+--es device "$1"} > /dev/null 2>&1; i=0; while [ $i -lt 240 ]; do take; R=$?; [ $R = 1 ] || break; sleep 0.5; i=$((i + 1)); done; [ $R = 0 ] || refuse "Onemony has not prepared HarmonyOS"; fi
  [ "$(plan secure)" = 0 ] || refuse "there is a screen lock: take it off first, in Android's settings"
  clean; first $BOOT > "$D/boot"; getprop > "$D/props"; for s in vold keystore2 servicemanager; do echo "$s $(pidof $s)"; done > "$D/daemons"; grep -q '\[init.svc.zygote\]: \[running\]' "$D/props" || refuse "Android's properties cannot be read"
  look; service list 2> /dev/null > "$D/services"
  prop ro.product.manufacturer | tr 'A-Z' 'a-z' > "$D/maker"   # whose own services the camera asks (Standin.kt)
  timeout 8 dumpsys display 2> /dev/null | sed -n 's/.*DisplayDeviceInfo{.* brightnessMaximum \([0-9.]\{1,12\}\).*/\1/p' | head -n 1 > "$D/reach"   # how far beyond its ordinary brightness the panel goes (Light.kt)
  : > "$D/backlight"; for f in /sys/class/backlight/*/brightness; do v=$(first "$f"); num "$v" && echo "$f $v" >> "$D/backlight"; done
  # what system_server keeps awake: Samsung's kernel restarts the phone 100 seconds after nobody has said that all is well
  { echo /dev/watchdog; echo /dev/softdog; for p in $(pidof system_server); do ls -l "/proc/$p/fd" | sed -n 's/^.* -> //p'; done 2> /dev/null | grep -E '^/dev/(watchdog|softdog)[0-9]*$'; } | sort -u > "$D/dogs"
  mkdir -p "$CG" 2> /dev/null; echo onemony > /sys/power/wake_lock 2> /dev/null
  say "container $ID, $(plan width)x$(plan height), $(plan hz) Hz, turned $(plan turn); user $APPUID; battery $(first $CELL/capacity) %, $(first $CELL/temp) tenths of a degree; $(prop ro.product.model), Android $(prop ro.build.version.release), $(prop ro.build.display.id), SELinux $(getenforce 2> /dev/null), $(id -Z 2> /dev/null), filter $(sed -n 's/^Seccomp:[^0-9]*//p' /proc/self/status), group $(cut -d" " -f5 /proc/$$/stat) of $(pidof zygote64)"
  CLASSPATH=$APK setsid /system/bin/app_process64 "-Djava.library.path=$LIB" /system/bin $PKG.Host "$D" < /dev/null > "$D/host.log" 2>&1 & echo $! > "$D/host.pid"
  # camera and sound ask Android's framework before they open, and the camera's driver wants the phone's sensors: these two take over from it as soon as it has ended (Standin.kt)
  CLASSPATH=$APK setsid /system/bin/app_process64 /system/bin $PKG.Standin "$D" < /dev/null > "$D/standin.log" 2>&1 & echo $! > "$D/standin.pid"
  CLASSPATH=$APK setsid /system/bin/app_process64 /system/bin $PKG.Sensors "$D" < /dev/null > "$D/sensors.log" 2>&1 & echo $! > "$D/sensors.pid"
  CLASSPATH=$APK setsid /system/bin/app_process64 /system/bin $PKG.Wifi "$D" < /dev/null > "$D/wifi.log" 2>&1 & echo $! > "$D/wifi.pid"   # it asks Android which network it is on, and joins it again without Android (Wifi.kt)
  setsid "$G" guard "$D" < /dev/null > "$D/guard.log" 2>&1 & echo $! > "$D/guard.pid"
  # Android is only ended with the way back open
  i=0; while [ ! -f "$D/host.armed" ] || [ ! -f "$D/guard.armed" ]; do for f in guard host; do alive "$(first "$D/$f.pid")" || call_off "$(tail -n 2 "$D/$f.log" | tr '\n' ' ')"; done; [ $i -lt 100 ] || call_off "the screen or the keys could not be taken"; sleep 0.2; i=$((i + 1)); done
  i=0; while [ ! -f "$D/air" ] && alive "$(first "$D/wifi.pid")" && [ $i -lt 50 ]; do sleep 0.2; i=$((i + 1)); done
  sleep 1.2; [ ! -f "$D/stop" ] || call_off "$(first "$D/stop")"
  date +%s >> "$D/starts"; tail -n 8 "$D/starts" > "$D/starts.new" && mv -f "$D/starts.new" "$D/starts"
  # from here on it is the guard's: it calls "on", and brings Android back whatever happens. This script has no part in it any more, for it is ended with the framework when an app has started it. Android's init ends a service with its whole process group (seen on a Galaxy S25 Ultra: the start broke off here)
  say "the guard takes over"; echo 1 > "$D/stopped" && [ "$(first "$D/stopped")" = 1 ] || call_off "$D cannot be written to"
  i=0; while [ ! -f "$D/go" ] && [ ! -f "$D/end" ] && [ $i -lt 500 ]; do sleep 0.2; i=$((i + 1)); done; [ -f "$D/go" ] || { echo "HarmonyOS did not begin: $(first "$D/why")"; exit 5; }
  echo "HarmonyOS begins"; }

on() {
  [ -f "$D/stopped" ] && [ "$PPID" = "$(first "$D/guard.pid")" ] && [ ! -f "$D/go" ] && [ ! -f "$D/end" ] || { echo "only the guard calls this" >&2; exit 2; }
  trap '' HUP PIPE; date '+%m-%d %H:%M:%S.000' > "$D/since"; who told || { say "Onemony's own user is not known"; exit 1; }
  say "Android's framework is ended"; order ctl.stop zygote; ! ran zygote_secondary || order ctl.stop zygote_secondary; i=0; while [ -n "$(pidof system_server)" ] && [ $i -lt 50 ]; do sleep 0.2; i=$((i + 1)); done
  for p in $(pidof system_server zygote64 zygote); do kill -9 "$p" 2> /dev/null; done; order ctl.stop bootanim; for p in $(of "$APPUID"); do kill -9 "$p" 2> /dev/null; done
  for f in standin:standing sensors:sensing; do i=0; while [ ! -f "$D/${f#*:}" ] && alive "$(first "$D/${f%:*}.pid")" && [ $i -lt 40 ]; do sleep 0.2; i=$((i + 1)); done; done
  [ -f "$D/standing" ] || say "nobody answers for Android's framework, camera and sound may be missing: $(tail -n 1 "$D/standin.log")"; [ -f "$D/sensing" ] || { drop sensors; echo 1 > "$D/nosense"; say "no sensors: $(grep -m 1 -E 'Exception|Error' "$D/sensors.log")"; }
  W=$("$G" net 2>&1); say "$W"
  # Android's own log while HarmonyOS has the phone, as it comes: after a restart by force nothing else tells what its compositor and its video said. Two files of 3 MB at most, and nothing of the Wi-Fi's, which names networks
  setsid logcat -v time -T 1 -f "$D/android.live" -r 3000 -n 1 msh:V BootAnimation:V CCodec:I MediaCodec:I SurfaceFlinger:W CameraService:I wpa_supplicant:S wificond:S hostapd:S WifiHAL:S '*:W' < /dev/null > /dev/null 2>&1 & echo $! > "$D/listen.pid"
  echo 1 > "$D/go"; say "HarmonyOS begins. Back: volume up, volume down and power together, a second and a half. If nothing answers: power and volume down, held until the phone restarts"; tell running; }

restart() { say "the phone is restarted: $*"; tell "restarted $*"; sync; order sys.powerctl reboot,onemony; sleep 20; reboot -f; exit 1; }
found() { i=0; while [ $i -lt "$2" ]; do timeout 3 service check "$1" 2> /dev/null | grep -q ': found' && return 0; sleep 0.5; i=$((i + 1)); done; return 1; }
again() { for s; do ! ran "$s" || order ctl.restart "$s"; done; }
everything() { { cat "$CG/cgroup.procs" 2> /dev/null; of "$APPUID"; } | sort -un; }

back() {
  WHY=${1:-it was asked for}; [ -d "$D" ] || { echo "nothing to go back from" >&2; exit 0; }
  [ -f "$D/stopped" ] || { say "back: Android was not ended"; drop; clean; exit 0; }
  [ ! -f "$D/done" ] || { echo "Android is back already"; exit 0; }
  who || restart "Onemony's own user is not known"
  # by hand: the guard does it, it also watches over the way back
  if [ "$PPID" != "$(first "$D/guard.pid")" ] && alive "$(first "$D/guard.pid")"; then echo "$WHY" > "$D/ask"; echo "asked for"; exit 0; fi
  mkdir "$D/back.lock" 2> /dev/null || { say "back: is on its way already"; exit 0; }
  trap '' HUP PIPE INT TERM; echo $$ > /sys/fs/cgroup/cgroup.procs 2> /dev/null; echo "$WHY" > "$D/why"; say "back to Android: $WHY"
  # what Standin.kt gave the screen's decoders for a missing service of Android's, if the screen's program ended with it: not again
  case $WHY in "HarmonyOS' side has ended"*) [ ! -s "$D/trial" ] || { cat "$D/trial" >> "$D/refused"; say "not given again: $(tr '\n' ' ' < "$D/trial" | cut -c1-200)"; };; esac
  # HarmonyOS switches itself off, so that nothing in it is lost; it has twelve seconds
  echo 1 > "$D/end"; i=0; while [ ! -f "$D/ended" ] && alive "$(first "$D/host.pid")" && [ $i -lt 60 ]; do sleep 0.2; i=$((i + 1)); done
  i=0; while E=$(everything); [ -n "$E" ]; do [ $i -lt 60 ] || restart "programs of HarmonyOS do not end: $(echo $E | cut -c1-80)"; echo 1 > "$CG/cgroup.kill" 2> /dev/null; kill -9 $E 2> /dev/null; sleep 0.5; i=$((i + 1)); done; [ ! -d /sys/fs/cgroup/onemony ] || rmdir /sys/fs/cgroup/onemony 2> /dev/null
  SINCE=$(first "$D/since"); heard
  drop standin sensors wifi listen   # before anything of Android's starts anew: whoever has asked it would hold on to it
  /system/bin/ip rule del pref 17950 2> /dev/null; for s in $(getprop | sed -n 's/^\[init\.svc\.\([A-Za-z0-9._-]*supplicant[A-Za-z0-9._-]*\)\]: \[running\]$/\1/p'); do order ctl.stop "$s"; done   # Android asks for its Wi-Fi anew
  while read -r s p; do [ "$(pidof "$s")" = "$p" ] || restart "$s is not the one it was"; done < "$D/daemons"
  while read -r f v; do echo "$v" > "$f"; done < "$D/backlight" 2> /dev/null
  echo 1 > "$D/android"; sleep 1   # the guard no longer holds Android down
  # Android's count of failed starts: what was here a wish was none
  for r in /data/adb/ksu/bin/resetprop /data/adb/ap/bin/resetprop /debug_ramdisk/resetprop /sbin/resetprop "$(command -v resetprop)" ''; do [ -n "$r" ] && [ -x "$r" ] && break; done
  if [ -n "$r" ]; then for k in crashrecovery.rescue_boot_start crashrecovery.boot_mitigation_count crashrecovery.boot_mitigation_start crashrecovery.attempting_reboot crashrecovery.attempting_factory_reset; do v=$(before $k); if [ -n "$v" ]; then "$r" -n $k "$v"; else "$r" --delete $k; fi; done > /dev/null 2>&1; "$r" -n sys.rescue_boot_count 0; "$r" -n crashrecovery.rescue_boot_count 0; else say "no resetprop: Android's count of its starts stays as it is"; fi
  # what Android's init does when zygote is started anew by itself, and does not when somebody stops and starts it. Nobody waits for the sound here: from Android 16 on (seen there) it comes up only when the framework answers
  order ctl.stop audioserver; order ctl.start audioserver
  order ctl.restart cameraserver; order ctl.start media; order ctl.start mediaextractor; order ctl.start mediametrics; order ctl.restart wificond; again perfmond media.tuner vendor.samsung.hardware.hyper-default
  timeout 10 vdc volume abort_fuse > /dev/null 2>&1; order ctl.restart netd; i=0; while [ "$(prop init.svc.zygote)" != running ] && [ $i -lt 6 ]; do sleep 0.5; i=$((i + 1)); done; [ "$(prop init.svc.zygote)" = running ] || order ctl.start zygote; ! ran zygote_secondary || [ "$(prop init.svc.zygote_secondary)" = running ] || order ctl.start zygote_secondary
  i=0; S=; while [ $i -lt 120 ]; do S=$(pidof system_server); case $S in ''|*' '*) ;; *) break;; esac; sleep 0.5; i=$((i + 1)); done; alive "$S" || restart "Android's framework does not start"; say "Android's framework starts: process $S"
  found media.audio_policy 60 || restart "Android's sound does not come up"
  # it is back when the user's home stands and the same process still runs ten seconds later
  i=0; U=; while [ $i -lt 90 ]; do sleep 2; i=$((i + 1)); [ "$(pidof system_server)" = "$S" ] || restart "Android's framework has ended again"; if [ -z "$U" ]; then case $(timeout 5 am get-started-user-state 0 2> /dev/null) in *RUNNING_UNLOCKED*) U=$i; echo 1 > "$D/home"; say "Android's user is there";; esac; elif [ $((i - U)) -ge 5 ]; then break; fi; done; [ -n "$U" ] || restart "Android does not come to its home screen"
  echo onemony > /sys/power/wake_unlock 2> /dev/null; tell "back $WHY"; say "Android is back"; echo 1 > "$D/done"; sleep 1; [ ! -d /data/local/onemony/back.lock ] || rmdir /data/local/onemony/back.lock; }

case $1 in
  start) start "$2";;
  on) on;;
  back) back "$2";;
  check) who || exit 3; if W=$(fit); then echo "it can begin"; else echo "$W"; exit 3; fi;;
  report) who || exit 3; [ -d "$D" ] || exit 0; if [ -f "$D/stopped" ] && [ ! -f "$D/done" ] && [ "$(first "$D/boot")" != "$(first $BOOT)" ]; then echo 1 > "$D/done"; say "the phone has been restarted by hand or by its watchdog"; [ -f "$D/why" ] || tell "restarted the phone was restarted while HarmonyOS had it"; fi; report;;
  status) if [ ! -d "$D" ]; then echo "never started"; elif [ -f "$D/stopped" ] && [ ! -f "$D/done" ]; then echo "HarmonyOS has the phone$([ ! -f "$D/ready" ] || echo ", its home screen has come")"; else echo "Android has the phone$([ ! -f "$D/why" ] || echo "; it came back because: $(first "$D/why")")"; fi; tail -n 15 "$D/log" 2> /dev/null;;
  *) echo "takeover.sh start [CONTAINER] | back [WHY] | check | status | report" >&2; exit 2;;
esac
