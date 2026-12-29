# HarmonyOS in the place of Android

State 2026-12-29. **On a Galaxy S25 Ultra (SM-S938U, Android 17) the framework was ended, the screen, the stand-ins and the Wi-Fi took over, and Android came back without a restart (0.2.0). With 0.2.1 HarmonyOS ran there too, up to its boot picture, and went no further: see "What root does not refuse" below. With 0.2.3 its log says that lock screen and setup were up after a minute, while the person in front of it saw a "powered by android" screen: see "Films" and "What is seen" below. 0.2.4 deals with both, and with it the phone's owner reports that HarmonyOS runs; the camera did not work. With 0.2.6 the brightness slider reaches the panel there; the camera still did not work, but its log says why, see "Opening a camera" below. 0.2.7 takes that away, and with it the owner reports that the camera works.** On an emulated Android 16 the framework was ended and its places were filled, and screen, sound, microphone and camera were used by a program standing in for HarmonyOS. On an emulated ARM computer HarmonyOS' own programs were started with the rights they have here, up to the point where they need the GPU: with 0.2.2 a container that had got stuck like the phone's installs all its apps, finishes its main user and starts its home screen app. What is known of phones here was measured on a Galaxy S25 Ultra by [asoft-ios-android](https://github.com/alpersamur3/asoft-ios-android) (MIT), which does the same for another system; the order of the steps and the facts about Samsung's watchdog come from its notes, the code is our own.

With root, Android's framework can be ended while the phone runs: zygote, `system_server`, One UI, every app. Kernel, drivers, compositor (`surfaceflinger`), key store and volumes stay. HarmonyOS then has the screen, the touch panel and the keys to itself. Nothing is flashed, no partition is mounted or written to, SELinux and the lock screen's files are not touched. **A restart of the phone is always a way back.**

## Before
- Real root: `id` says `uid=0`. The shell of `adb` (`uid=2000`) cannot end Android's framework.
- A backup. No screen lock. 20 % battery (10 % on the cable), below 42 degrees.
- **No calls, no emergency calls, no alarms of Android while HarmonyOS has the phone.**

## Start
Pull the slide on Onemony's start page. If root is a shell and gives apps nothing, the start page shows this line for it:
```
umask 077; mkdir -p /data/local/onemony && unzip -p "$(pm path app.onemony | grep base.apk | cut -d: -f2)" assets/takeover.sh > /data/local/onemony/takeover.sh && sh /data/local/onemony/takeover.sh start
```
It asks the app to prepare the container that was used last; `start ID` names another one. `check` instead of `start` only says whether it could begin; `status` says how it stands, with the end of the log; `report` gives the app the logs of the last run.

While HarmonyOS starts, the ring shows how far it is, for how long, and the program started last.

## Back
- **Volume up, volume down and power together, a second and a half.** Without the power key: both volume keys, five seconds.
- From a computer: `sh /data/local/onemony/takeover.sh back`.
- If nothing answers: power and volume down, held until the phone restarts. That is the hardware's own and needs nothing of ours.

It also comes back by itself: when HarmonyOS switches itself off or has ended three times in a row, when its start breaks off before HarmonyOS begins, when it shows no picture for four minutes or, untouched, has no home screen after fifteen, at 48 degrees, at 3 % battery. If the way back does not succeed, or takes longer than four minutes, the phone is restarted.

## HUAWEI ID without a Chinese phone number

HUAWEI ID's login page (`AccountLoginUtil.getDefaultLoginMethod` in the firmware's `HuaweiID`) goes by the country HarmonyOS lies in. In China, which is what the firmware starts with, it wants a phone number and a code by SMS. In any other country it wants "Phone/Email/Login ID" and a password, unless Huawei's server says otherwise.

1. In Onemony: **Manage → HUAWEI ID → HarmonyOS in my country**. It applies from the next start, once the home screen stands: `msh_region` asks HarmonyOS' own language service for it, as its Settings do under Language & region, where it can be changed by hand as well.
2. The same page opens Huawei's website for a new HUAWEI ID with an email address. Onemony sees neither the address nor the password.
3. In HarmonyOS, log in at the top of Settings. This needs Wi-Fi, which must be connected before HarmonyOS starts.

It has not been tried on a phone yet. AppGallery's downloads do not come with it: before each one it sends Huawei's server a chain of certificates from the security chip (`KeyNegotiationBean.deviceCertChain`), which Huawei puts into its own devices only.

## Who does what
| | runs as | does |
|---|---|---|
| `Main.java`, `Takeover.kt` | the app | prepare the container as for a window, write the plan (size, turn, texts), call root |
| `takeover.sh` | root | checks, arms the two below, ends the framework; brings it back |
| `guard` (`libguard.so`) | root | keys and touch panel to HarmonyOS, the three keys, Samsung's watchdog, the limits above |
| `Host.kt` (`app_process`) | root | two layers of the compositor: HarmonyOS' picture, and the ring of light while it starts |
| `Light.kt` (`app_process`) | root | the panel's light: as bright as HarmonyOS says, dark while its screen is off |
| `Standin.kt` (`app_process`) | root | answers in the framework's place what the camera's and the sound's services ask it: yes to Android's own users, no to everybody else |
| `Sensors` in `Standin.kt` (`app_process`) | root | the framework's own service for the phone's sensors, without the rest of it: the camera's driver wants them |
| `Wifi.kt` (`app_process`) | root | joins the Wi-Fi again that the phone was on, and keeps its address |
| HarmonyOS | the app's user | runs with the rights of an app, no more |

**Opening a camera.** On the Galaxy S25 Ultra HarmonyOS had found both cameras, and neither gave a picture up to 0.2.6. Android's log of such a run (`android.live`) shows what they waited for. Samsung's camera driver switches the phone's motion sensors on and gives them five seconds. Our stand-in for the sensor service (`Sensors`) does that through Android's own code, which tells Android's battery statistics first (`BatteryService::enableSensor`); that service had ended with the framework, Android looks for a missing service for five seconds, and it did so twice for each sensor. The front camera came after 47 seconds, the back one not at all. `Standin` now answers for `batterystats`, and see "Services nobody thought of" below. Besides, `native/camera.cc` now names its first request when it sets the camera up (session parameters), so that the driver need not set itself up a second time; and if the camera's thread has not come back after 20 seconds, `Lens.anew()` in `Panel.kt` ends Android's camera programs, which Android's init starts afresh.

A phone's back camera is one camera to HarmonyOS. Which of its lenses gives the picture is the driver's choice, by the zoom; `host.log` names every camera Android lists, with its side, focal length and range of zoom.

**Services nobody thought of.** What asks for a service of the framework's that is not there waits: some for five seconds each time, some for ever. Before the framework ends, `Standin` writes down which services its programs have. While HarmonyOS runs it reads in Android's log who waits for what; if it is one of those, a helper that answers everything with nothing takes the place at once. On the S25 Ultra the screen's program waited in this way for a helper of Samsung's video decoders (`ISehCodecSolution`), which may be why films stood still there. An empty answer could also end a program that asks: names given to the screen's program are kept in `trial`, and if that program then ends by itself, they go to `refused` and are not given again.

`native/camera.cc` no longer takes the first no for an answer: it waits until the camera before has been closed, asks once more, then with smaller photos, then with all of it small, and at last without photos, and counts a camera as open only once a picture has come. What it is told goes into `host.log`, and `camera.log` keeps what Android's camera service was doing at that moment (`Lens` in `Panel.kt`). What HarmonyOS itself says about cameras is kept for the whole run in `run/hilog-camera.log`. `tests/camera.cc` plays seven such cases.

**Samsung's camera.** One UI's camera service asks three helpers more than Android's own does, and all three lived in the framework: `edmnativehelper` (Knox: is the camera forbidden), `media.camera.worker` and `CustomFrequencyManagerService`. OneOS found them on the S25 Ultra's firmware, and that each one that is missing costs five seconds of waiting at every opening; HarmonyOS' camera driver gives up after eight. On a Samsung `Standin.kt` therefore takes these places too. It also reads in Android's log what the camera's and sound's programs wait for in vain, writes it into its own, and after the first five seconds in vain puts something there that answers nothing, which is quicker than a wait. Whether that was the reason on the S25 Ultra has not been seen yet.

**Camera and sound.** `cameraserver` and `audioserver` are programs of their own and live on without the framework, but before they open anything they ask it whether they may. Without an answer they wait for ever. So `Standin.kt` takes the empty places at Android's service manager and is ended before the framework comes back. The camera is opened by `Host.kt`, which is one of Android's own users to them; HarmonyOS gets its pictures from there and cannot ask Android itself. The zoom beyond the lenses is cut out of the picture in `drivers/camera/camera.cc`: ten times what the camera offers, 100x where that is 10x.

**Brightness.** HarmonyOS' display driver passes on every change of the slider (`D_LIGHT` in `protocol/disp.h`), and `Light.kt` sets it: through the compositor, as Android does itself, then through the light's own driver, at last through the kernel's file, which the S25 Ultra refuses. HarmonyOS' value becomes the light it stands for on HUAWEI's own panel (`Glow.kt`), and that the place on this panel's scale. For Samsung's flagships the scale is the one OneOS measured; other panels get a plain share. What was tried and what it answered is in `light.log`.

**Wi-Fi.** The program that speaks with the router, `wpa_supplicant`, ends together with the framework (seen on Android 16), and its address and routes go too. `Wifi.kt` asks Android beforehand for the network the phone is on and its password, starts the supplicant again and asks it for the same network through the framework's own interface (`android.hardware.wifi.supplicant`), then sets the same address and routes; so nothing changes for HarmonyOS. At half of the address's time it tells the router that it is still in use. Name and password are never written down. A second thing stands in the way: the framework closes the network to every app that is not in front, by lists in the kernel that go on counting without it. `guard net` ends that; the framework writes them anew when it starts. Seen on the emulated Android 16, with an open network and with WPA2. WPA3 and a hidden name are written but not tried; 802.1X and mobile data are not done.

**Android is ended only when guard and host both say that they are ready.** Before that every failure is called off and nothing has happened.

**What root runs lies where the app cannot write.** HarmonyOS' programs run as the app's user, so whatever that user can write, a program in HarmonyOS can write too. Script and guard are taken out of the installed package into `/data/local/onemony` (root's, 0700); of the app's plan only numbers, a container's name and four texts are taken; pipes in the container are opened without following links and only if they are pipes; what has to be written into the app's folder is written with the app's rights.

**A start that cannot succeed.** The host reads HarmonyOS' kernel log and the GPU driver's own while the ring turns. A program without which there is no picture that crashes twice, or that says three times that all is well and ends (what the one that draws does without a GPU), ends the start, and Android comes back with its name and what the driver said last. So does a main user that is made for the fourth time. Without such a sign the limits above count.

**The second half of the start belongs to the guard.** Android's `init` ends a service with its whole process group. Every app is in zygote's group, and so is a root shell that an app has opened (measured on the emulated Android 16; the code is `Service::KillProcessGroup` in Android's `init`). In 0.2.0 that shell ended Android and was to start HarmonyOS then: on a Galaxy S25 Ultra it died together with Android, nothing began, and after four minutes the limit brought Android back. Now the shell only arms everything. As soon as it has made the mark, the guard, which has a session of its own, calls `takeover.sh on`: that ends Android, waits for those who take its places and lets HarmonyOS begin. If this breaks off, or takes longer than a minute, Android comes back at once.

**What root does not refuse.** The runtime was made for a window, and there Android itself refuses an app many things that HarmonyOS asks for. HarmonyOS copes with a refusal; what it then does when nothing refuses it had never been seen. On the S25 Ultra it was this: its `init` opens `/proc/self/ns/mnt` to build sandboxes for its services. Android's rules (SELinux) keep that file from apps, and `init` leaves the sandboxes alone. Started by root it got the file, went into the sandbox's folder, and expected the kernel to bring it back on changing the namespace, which does nothing here. So all services were started in `/mnt/sandbox/chipset`. The installer looks for one of its libraries as `system/lib64/...`, without a leading slash, did not find it there, and turned down every app that brings packed libraries. The home screen is one of them; without it HarmonyOS takes its main user back and makes it anew, for ever, behind its boot picture. The same happened on an emulated ARM computer, where HarmonyOS' log named the reason. Now the runtime refuses that file itself (`runtime/dev.cc`), and also the calls that Android's filter refuses to apps and HarmonyOS uses, `io_uring` above all, which would open files past the runtime (`runtime/filter.cc`).

**Films.** HarmonyOS' films are decoded by Android's MediaCodec. On the S25 Ultra, with the framework ended, the chip's decoder took the first pieces and then neither took nor gave anything: the boot video needed a minute instead of eight seconds, and the film on the first page of the setup never moved. Why is not known; on the emulated Android 17, whose decoder is another one, films play without the framework, and so do Android's own decoders, H.264 and HEVC. So `native/video.h` watches every decoder. One that stands still for two and a half seconds before its first picture is replaced by Android's own (`c2.android.avc.decoder`, `c2.android.hevc.decoder`), which gets again what the first one was given; HarmonyOS notices nothing. One that is never made is replaced as well. A call that does not return cannot be replaced: that film ends with an error, and the next one gets Android's own decoder from the start.

**What is seen.** Android's compositor says of every picture that it was shown, even if it was see-through. HarmonyOS leaves holes for films, and in root mode nothing lay behind them but what Android draws there: on the emulated Android 17 a program standing in for HarmonyOS left half of its picture open, and Android's boot animation, the word "android", was seen in it. So there is a black layer behind HarmonyOS now, and the guard stops Android's boot animation whenever `init` starts it again; asoft-ios-android saw that happen on the S25 Ultra. Some seconds after the start `Panel.kt` asks the compositor for the panel's picture, compares it with what HarmonyOS draws, says the difference in `host.log`, and has the layers made anew if it is large.

**HarmonyOS' own log.** `Host.kt` writes it to `run/hilog.log` from the first second until a minute after the home screen stands, so it is there also after a restart by force. The firmware writes much of it in numbers; `persist.sys.hilog.binary.on=false` makes it words.

**Samsung's watchdog.** `system_server` keeps it open. Once that has ended, the kernel restarts the phone after 100 seconds, so the guard speaks for it every two seconds. If the guard should die, that restart is the way back.

**The sound on the way back.** From Android 16 on `audioserver` registers its policy only when the framework answers it, so nobody may wait for it before zygote is started; the script looks for it afterwards.

**Two copies of the guard.** The one that runs as root lies in root's folder, where no app can look. What it does for HarmonyOS with the app's rights (cleaning up after the run before, telling the battery) is therefore started from the installed package. In the first version it was not, and so never ran: on an emulated ARM computer a HarmonyOS that finds the sockets and parameters of the run before starts none of its services, and with them gone it does.

**Android's count of failed starts.** Several starts of `system_server` within minutes look like a phone that does not get up, and Android then resets settings. So there are at most three starts in a quarter of an hour, and where the root manager has `resetprop`, the counts are set back.

## Tests
`c++ -std=c++20 -Inative tests/guard.cc -o /tmp/guard && /tmp/guard`: keys, fingers, limits. `tests/video.cc` (its first lines say how): the watch over decoders, against ones that stand still in five ways. `tests/camera.cc`: opening a camera that refuses, or that cannot be set up twice. `bash tests/takeover.sh`: script and guard on a phone made of files, in containers without a network (Docker). Neither shows what Android's init, compositor and a real key do.

## When it does not work
The app's start page says why the last run ended, and *Logs* there, under *Root*, shows what the script, the guard and the rest wrote. *Save all logs* in its menu puts these and HarmonyOS' own into one file. For a root shell: `sh /data/local/onemony/takeover.sh status`, and the files `log`, `guard.log`, `host.log`, `standin.log`, `sensors.log`, `wifi.log`, `panel.log` (the compositor's layers), `camera.log` (what Android's camera service was doing when a camera failed), `android.live` (Android's log while HarmonyOS ran) and `android.log` (what Android's own services and the kernel complained of meanwhile) in `/data/local/onemony`.
