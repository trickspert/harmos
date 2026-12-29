#!/bin/bash
# takeover.sh on a phone made of files: the real script and the real guard (with GUARD_TEST its devices and properties are files) in a container of their own, with Android's paths. Needs Docker and g++.
#   bash tests/takeover.sh [CASE ...]          all cases side by side, a bit over a minute
# What it cannot show: what Android's init, compositor and a real key do. That takes a phone (docs/root.md)
if [ -z "$CASE" ]; then cd "$(dirname "$0")/.." || exit 1; W=$(mktemp -d); g++ -std=c++20 -w -static -DGUARD_TEST -Inative native/guard.cc -o "$W/guard" || exit 1
  for c in ${*:-keys broken byhand host lock empty hot dark link evil sound framework often camera}; do ( docker run --rm --network none --tmpfs /sys:rw,exec --tmpfs /data:rw,exec -v "$PWD:/src:ro" -v "$W/guard:/guard:ro" -v "$(command -v mksh):/usr/bin/mksh:ro" -e CASE=$c ubuntu:24.04 bash /src/tests/takeover.sh > "$W/$c" 2>&1; echo $? > "$W/$c.end" ) & done; wait
  B=0; for f in "$W"/*.end; do c=${f%.end}; if [ "$(cat "$f")" = 0 ]; then echo "ok      ${c##*/}: $(tail -n 1 "$c")"; else echo "FAILED  ${c##*/}"; sed 's/^/          /' "$c" | tail -n 40; B=1; fi; done; exit $B; fi

# ---- inside: the phone ----
D=/data/local/onemony; U=10321; APK=/data/app/x/base.apk; A=/data/user/0/app.onemony; M=/mock; mkdir -p $M/prop /prop /system/bin /sys/fs/cgroup /sys/power /sys/class/power_supply/battery /sys/class/power_supply/usb /sys/class/backlight/panel0-backlight /dev/input /data/app/x/lib/arm64 $A/files /data/local /vendor
ln -s /usr/bin/mksh /system/bin/sh; ln -s /usr/bin/head /system/bin/head; cp /guard /data/app/x/lib/arm64/libguard.so; chmod 755 /data/app/x/lib/arm64/libguard.so; : > $APK; chown -R $U:$U $A
echo 77 > /sys/class/power_supply/battery/capacity; echo 305 > /sys/class/power_supply/battery/temp; echo Discharging > /sys/class/power_supply/battery/status; echo 900 > /sys/class/backlight/panel0-backlight/brightness; : > /dev/kgsl-3d0; : > /dev/watchdog; : > /dev/softdog; : > /orders
for s in zygote surfaceflinger audioserver netd vold; do echo running > /prop/init.svc.$s; done; echo 555 > /prop/init.svc_debug_pid.surfaceflinger; echo SM-S938U > /prop/ro.product.model
mkfifo /dev/input/event0 /dev/input/event1 /dev/input/event2; exec 20<>/dev/input/event0 21<>/dev/input/event1 22<>/dev/input/event2; echo "p power_key" > /dev/input/event0.caps; echo "v volume_keys" > /dev/input/event1.caps; echo "t sec_touchscreen 0 4095 0 4095" > /dev/input/event2.caps
fake() { cat > "$1"; chmod 755 "$1"; }; B=/usr/local/bin
fake $B/getprop <<'X'
#!/bin/bash
if [ -n "$1" ]; then cat "/prop/$1" 2>/dev/null; else for f in /prop/*; do echo "[${f##*/}]: [$(cat "$f")]"; done; fi; exit 0
X
fake $B/setprop <<'X'
#!/bin/bash
echo "$1=$2" >> /orders; sleep 0.15
X
fake $B/pidof <<'X'
#!/bin/bash
for n; do case $n in system_server) p=$(cat /mock/ss 2>/dev/null); [ -n "$p" ] && [ -d /proc/$p ] && echo $p;; vold) echo 501;; keystore2) echo 502;; servicemanager) echo 503;; esac; done; exit 0
X
fake $B/pm <<X
#!/bin/bash
echo package:$APK
X
fake $B/service <<'X'
#!/bin/bash
if [ "$1" = list ]; then echo "Found 1 services:"; echo "0	activity: [android.app.IActivityManager]"; exit; fi
[ "$(cat /mock/case)" != sound ] && echo "Service $2: found" || echo "Service $2: not found"
X
fake $B/vdc < /dev/null; fake $B/getenforce <<< $'#!/bin/bash\necho Enforcing'; fake $B/reboot <<< $'#!/bin/bash\necho reboot >> /orders'
fake $B/am <<'X'
#!/bin/bash
case $1 in start) /mock/app;; get-started-user-state) sleep 0.2; [ -f /mock/up ] && echo RUNNING_UNLOCKED || echo BOOTING;; esac
X
# the app: prepares a container and writes the plan
fake $M/app <<X
#!/bin/bash
c=\$(cat /mock/case); R=$A/files/msh-pc/root; mkdir -p \$R/system/bin \$R/dev/input $A/files/msh-pc/run $A/files/takeover; [ -p \$R/dev/input/event0 ] || mkfifo \$R/dev/input/event0 \$R/dev/input/event1
if [ \$c = link ]; then mv \$R/dev/input/event0 \$R/dev/input/old; ln -s /data/precious \$R/dev/input/event0; echo precious > /data/precious; fi
head -c 19652 /dev/zero > $A/files/camera.look; id=msh-pc; [ \$c != evil ] || id=../../../../data; printf 'at=%s\nid=%s\nwidth=1080\nheight=2340\nhz=120\ndpi=420\nturn=0\nsecure=%s\npc=0\ncamera=1\nmic=1\nlog=0\ntext.starting=HarmonyOS\n' \$(date +%s) \$id \$([ \$c = lock ] && echo 1 || echo 0) > $A/files/takeover/plan; mkdir -p \$R/dev/unix/socket \$R/sys/class/power_supply/battery \$R/sys/class/power_supply/usb; echo old > \$R/dev/unix/socket/appspawn; echo old > $A/files/msh-pc/run/arena; chown -R $U:$U $A
X
# HarmonyOS' side: what Host.kt does, without a screen; and the two that answer in Android's place (Standin.kt)
fake /system/bin/app_process64 <<'X'
#!/bin/bash
D=${!#}; W=${*: -2:1}; W=${W##*.}; if [ $W != Host ]; then [ $W != Wifi ] || echo 1 > $D/air; while [ ! -f $D/stopped ]; do sleep 0.1; done; [ -z "$(pidof system_server)" ] || sleep 0.5; if [ "$(cat /mock/case)" = camera ] && [ $W = Sensors ]; then echo "java.lang.Error: no such service"; exit 1; fi
  case $W in Standin) echo 1 > $D/standing;; Sensors) echo 1 > $D/sensing;; esac; sleep 9999; fi
p() { sed -n "s/^$1=//p" $D/plan; }; c=$(cat /mock/case); if [ $c = dark ]; then echo "no layer"; exit 1; fi; echo 1 > $D/host.armed; [ $c != host ] && [ $c != keys ] || echo a.helper/default > $D/trial; while [ ! -f $D/go ] && [ ! -f $D/end ]; do sleep 0.1; done; if [ -f $D/end ]; then echo 1 > $D/ended; while [ ! -f $D/home ]; do sleep 0.2; done; exit; fi
# what the run before has left goes, and the battery is told: both with the app's rights, which cannot look into root's folder
g() { env -i $D/guard as $(p uid) $(p groups) - $(p tool) $1 $(p root) $(p run); }; g fresh > $D/fresh.log 2>&1 || { echo "nothing is cleaned: $(cat $D/fresh.log)"; exit 1; }; g cell || { echo "no battery"; exit 1; }
env -i $D/guard as $(p uid) $(p groups) $(p run)/init.log /bin/sleep 600 & sleep 0.5; echo 1 > $D/picture; [ $c != host ] || { sleep 1; exit 7; }; echo 1 > $D/ready
while [ ! -f $D/end ]; do sleep 0.1; done; echo 1 > $D/ended; while [ ! -f $D/home ]; do sleep 0.2; done
X
# Android's init: does what is ordered, one after the other. In the middle of it all something starts zygote again, as netd's restart does
echo "$CASE" > $M/case; sleep 9999 & echo $! > $M/ss; : > $M/up
( n=0; while :; do while IFS== read -r k v; do n=$((n + 1)); case $k=$v in ctl.stop=bootanim) echo stopped > /prop/init.svc.bootanim;; ctl.stop=zygote) echo stopped > /prop/init.svc.zygote; rm -f /mock/up; kill -9 "$(cat /mock/ss)" 2>/dev/null; : > /mock/ss; [ ! -f /mock/app.pid ] || kill -9 -"$(cat /mock/app.pid)" 2>/dev/null; [ $CASE != broken ] || pkill -9 -f "takeover.sh on";; ctl.start=zygote) echo running > /prop/init.svc.zygote; if [ $CASE != framework ]; then sleep 9999 & echo $! > /mock/ss; ( sleep 2; : > /mock/up ) & fi;; sys.powerctl=*) echo gone > /mock/off;; esac; done < <(tail -n +$((n + 1)) /orders); [ ! -f /mock/again ] || { rm /mock/again; echo running > /prop/init.svc.zygote; echo running > /prop/init.svc.bootanim; }; sleep 0.05; done ) 2>/dev/null &

le() { local v=$1 n=$2 i; for ((i = 0; i < n; i++)); do printf "\\x$(printf %02x $((v >> (8 * i) & 255)))"; done; }
ev() { { le 0 16; le "$2" 2; le "$3" 2; le $(($4 & 0xffffffff)) 4; } > /tmp/ev; cat /tmp/ev > /dev/input/event$1; }; key() { ev $1 1 $2 $3; ev $1 0 0 0; }
until_() { local i; for ((i = 0; i < $1 * 10; i++)); do eval "$2" && return 0; sleep 0.1; done; bad "waited $1 s for: $2"; }
bad() { echo "BAD: $*"; echo "--- log"; cat $D/log $D/guard.log $D/host.log 2>/dev/null | tail -n 25; echo "--- orders"; cat /orders; exit 1; }
is() { eval "$1" || bad "$1"; }; said() { cat $A/files/takeover/said 2>/dev/null; }
go() { cp /src/app/src/main/assets/takeover.sh /tmp/t.sh; /system/bin/sh /tmp/t.sh start msh-pc; R=$?; }
# from the app: its root shell is in zygote's process group, and Android's init ends that group with zygote
app() { cp /src/app/src/main/assets/takeover.sh /tmp/t.sh; setsid bash -c 'echo $$ > /mock/app.pid; exec /system/bin/sh /tmp/t.sh start msh-pc' > /tmp/app.out 2>&1; R=$?; is '[ $R = 137 ]'; is '[ ! -f $D/go ]'; }; onward() { app; until_ 25 '[ -f $D/go ]'; R=0; }
untouched() { is '[ -z "$(cat /orders)" ]'; is '[ -d /proc/$(cat /mock/ss) ]'; is '[ ! -f $D/stopped ]'; }
begun() { is '[ $R = 0 ]'; is '[ -f $D/standing ]'; is '[ -f $D/air ]'; is 'pgrep -f onemony.Wifi'; is '[ "$(wc -c < $D/camera.look)" = 19652 ]'; is 'grep -q "battery 77 %, 305 tenths" $D/log'; is 'grep -q ctl.stop=zygote /orders'; is '[ -f $D/since ]'; until_ 5 '[ -f $D/picture ]'; is '[ -z "$(pidof system_server)" ]'; }
whole() { is 'grep -q "^== guard.log" $A/files/takeover/report && grep -q "Android.s framework is ended" $A/files/takeover/report'; until_ 40 '[ -f $D/done ]'; is '[ -d /proc/$(cat /mock/ss) ]'; is '[ "$(cat /prop/init.svc.zygote)" = running ]'; is '[ -z "$(for p in /proc/[0-9]*; do [ "$(stat -c %u $p 2>/dev/null)" = '$U' ] && echo $p; done)" ]'; is '[ "$(cat /sys/class/backlight/panel0-backlight/brightness)" = 900 ]'; is '[ "$(cat /sys/power/wake_unlock)" = onemony ]'; is '! grep -q powerctl /orders'; is '! pgrep -f "Standin|Sensors|Wifi"'; }
case $CASE in
  keys) onward; begun; R=$A/files/msh-pc; is '[ ! -e $R/run/arena ] && [ ! -e $R/root/dev/unix/socket/appspawn ]'; is '[ "$(cat $R/root/sys/class/power_supply/battery/capacity)" = 77 ]'; exec 23<>$A/files/msh-pc/root/dev/input/event0 24<>$A/files/msh-pc/root/dev/input/event1; is '[ "$(stat -c %u /proc/$(pgrep -x sleep -u '$U' | head -n 1))" = '$U' ]'; is '[ "$(cat /sys/power/wake_lock)" = onemony ]'
    ev 2 3 47 0; ev 2 3 57 5; ev 2 3 53 2048; ev 2 3 54 1024; ev 2 0 0 0; N=$(timeout 1 cat <&23 | od -An -v -tu2 -w24 | awk '{ print $9 "/" $10 "=" $11 }' | tr '\n' ' '); is '[ "$N" = "3/47=0 3/57=1 3/53=540 3/54=585 3/0=540 3/1=585 1/330=1 0/0=0 " ]'
    key 1 115 1; key 1 115 0; N=$(timeout 1 cat <&24 | od -An -v -tu2 -w24 | awk '{ print $9 "/" $10 "=" $11 }' | tr '\n' ' '); is '[ "$N" = "1/115=1 0/0=0 1/115=0 0/0=0 " ]'
    : > $M/again; until_ 4 '[ "$(cat /prop/init.svc.zygote)" = stopped ] && [ "$(grep -c ctl.stop=zygote /orders)" -ge 2 ]'; until_ 4 '[ "$(cat /prop/init.svc.bootanim)" = stopped ] && [ "$(grep -c ctl.stop=bootanim /orders)" -ge 2 ]'; is 'grep -q "bootanim has been started again" $D/guard.log'; is '[ "$(cat /dev/softdog)" = V ]'; is '[ ! -f $D/end ]'
    key 1 115 1; key 0 116 1; sleep 2; is '[ ! -f $D/end ]'; key 1 114 1; sleep 0.8; is '[ ! -f $D/end ]'; sleep 1; is '[ -f $D/end ]'; whole; is '[ "$(said)" = "back the keys were held" ]'; is '[ ! -e $D/refused ]'; echo "taps and keys reach HarmonyOS, Android and its boot animation stay down and its watchdog is fed, the three keys bring it back";;
  broken) app; until_ 40 '[ -f $D/done ]'; whole; is 'said | grep -q "never started: its start broke off"'; is '[ ! -f $D/go ]'; echo "a start that breaks off half way is noticed at once and Android comes back";;
  byhand) go; begun; is '/system/bin/sh $D/takeover.sh status | grep -q "has the phone"'; go; is '[ $R = 3 ]'; is '[ "$(/system/bin/sh $D/takeover.sh back "by hand")" = "asked for" ]'; whole; is '[ "$(said)" = "back by hand" ]'; is '/system/bin/sh $D/takeover.sh back | grep -q already'; echo "asked for from a shell; a second start is refused";;
  host) go; begun; whole; is 'said | grep -q "has ended"'; is '[ "$(cat $D/refused)" = a.helper/default ]'; rm $D/starts; echo old > $D/trial; go; is '[ "$(cat $D/trial 2>/dev/null)" != old ]'; echo "HarmonyOS' side ends by itself: Android comes back, and what was given it on trial is not given again";;
  lock) go; is '[ $R = 3 ]'; untouched; is 'said | grep -q "screen lock"'; echo "with a screen lock it does not begin";;
  empty) echo 9 > /sys/class/power_supply/battery/capacity; go; is '[ $R = 3 ]'; untouched; echo "with an empty battery it does not begin";;
  hot) echo 431 > /sys/class/power_supply/battery/temp; go; is '[ $R = 3 ]'; untouched; echo "with a hot phone it does not begin";;
  dark) go; is '[ $R = 4 ]'; untouched; is 'said | grep -q "no layer"'; is '! pgrep -f "guard guard"'; echo "without a screen of its own it is called off, Android is not touched";;
  link) go; is '[ $R = 4 ]'; untouched; is '[ "$(cat /data/precious)" = precious ]'; echo "a link in the place of HarmonyOS' touch screen is not followed";;
  evil) go; is '[ $R = 3 ]'; untouched; echo "a plan that names a way out of the app's folder is refused";;
  sound) go; begun; echo x > $D/ask; until_ 40 '[ -f /mock/off ]'; is 'said | grep -q "^restarted"'; echo "when Android's sound does not come up the phone is restarted";;
  framework) go; begun; echo x > $D/ask; until_ 80 '[ -f /mock/off ]'; is 'said | grep -q "does not start"'; echo "when Android does not start the phone is restarted";;
  camera) onward; begun; is '[ -f $D/nosense ]'; is '[ ! -f $D/sensing ]'; is 'grep -q "no sensors: java.lang.Error" $D/log'; is 'pgrep -f Standin'; echo x > $D/ask; whole; echo "without the phone's sensors it goes on, and nobody who stood in for Android is left afterwards";;
  often) mkdir -p $D; chmod 700 $D; for i in 1 2 3; do date +%s; done > $D/starts; go; is '[ $R = 3 ]'; untouched; echo "a fourth start within minutes is refused";;
esac
