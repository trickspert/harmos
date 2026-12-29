# HarmonyOS in the place of Android

State 2026-12-29. **Compiled and tried on a computer, not yet on a phone.** What is known of phones here was measured on a Galaxy S25 Ultra by [asoft-ios-android](https://github.com/alpersamur3/asoft-ios-android) (MIT), which does the same for another system; the order of the steps and the facts about Samsung's watchdog come from its notes, the code is our own.

With root, Android's framework can be ended while the phone runs: zygote, `system_server`, One UI, every app. Kernel, drivers, compositor (`surfaceflinger`), key store and volumes stay. HarmonyOS then has the screen, the touch panel and the keys to itself. Nothing is flashed, no partition is mounted or written to, SELinux and the lock screen's files are not touched. **A restart of the phone is always a way back.**

## Before
- Real root: `id` says `uid=0`. The shell of `adb` (`uid=2000`) cannot end Android's framework.
- A backup. No screen lock. 20 % battery (10 % on the cable), below 42 degrees.
- A container that has been started in a window once.
- **No calls, no emergency calls, no alarms of Android while HarmonyOS has the phone.** The camera does not work. Sound and Wi-Fi go through parts of Android that stay, but nobody has seen them work without its framework.

## Start
In Droidmony: Settings, *HarmonyOS in place of Android*, then start a container as usual. Or in a root shell:
```
umask 077; mkdir -p /data/local/droidmony && unzip -p "$(pm path moe.n4tsu.ash | grep base.apk | cut -d: -f2)" assets/takeover.sh > /data/local/droidmony/takeover.sh && sh /data/local/droidmony/takeover.sh start
```
`check` instead of `start` only says whether it could begin; `status` says how it stands, with the end of the log.

## Back
- **Volume up, volume down and power together, a second and a half.** Without the power key: both volume keys, five seconds.
- From a computer: `sh /data/local/droidmony/takeover.sh back`.
- If nothing answers: power and volume down, held until the phone restarts. That is the hardware's own and needs nothing of ours.

It also comes back by itself: when HarmonyOS switches itself off or has ended three times in a row, when it shows no picture for four minutes or, untouched, has no home screen after fifteen, at 48 degrees, at 3 % battery. If the way back does not succeed, or takes longer than four minutes, the phone is restarted.

## Who does what
| | runs as | does |
|---|---|---|
| `Main.java`, `Takeover.kt` | the app | prepare the container as for a window, write the plan (size, turn, texts), call root |
| `takeover.sh` | root | checks, arms the two below, ends the framework; brings it back |
| `guard` (`libguard.so`) | root | keys and touch panel to HarmonyOS, the three keys, Samsung's watchdog, the limits above |
| `Host.kt` (`app_process`) | root | two layers of the compositor: HarmonyOS' picture, and the ring of light while it starts; the panel's light when HarmonyOS switches its screen off |
| HarmonyOS | the app's user | as in a window, with no more rights than there |

**Android is ended only when guard and host both say that they are ready.** Before that every failure is called off and nothing has happened.

**What root runs lies where the app cannot write.** HarmonyOS' programs run as the app's user, so whatever that user can write, a program in HarmonyOS can write too. Script and guard are taken out of the installed package into `/data/local/droidmony` (root's, 0700); of the app's plan only numbers, a container's name and four texts are taken; pipes in the container are opened without following links and only if they are pipes; what has to be written into the app's folder is written with the app's rights.

**Samsung's watchdog.** `system_server` keeps it open. Once that has ended, the kernel restarts the phone after 100 seconds, so the guard speaks for it every two seconds. If the guard should die, that restart is the way back.

**Android's count of failed starts.** Several starts of `system_server` within minutes look like a phone that does not get up, and Android then resets settings. So there are at most three starts in a quarter of an hour, and where the root manager has `resetprop`, the counts are set back.

## Tests
`c++ -std=c++20 -Inative tests/guard.cc -o /tmp/guard && /tmp/guard`: keys, fingers, limits. `bash tests/takeover.sh`: script and guard on a phone made of files, in containers without a network (Docker). Neither shows what Android's init, compositor and a real key do.

After a first run on a phone, `/data/local/droidmony/log`, `host.log` and `guard.log` say what happened.
