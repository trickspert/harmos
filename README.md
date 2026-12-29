<p align="center">
  <img src="docs/header.svg" alt="Onemony" width="880">
</p>

<p align="center">
  HarmonyOS as the system of a rooted Android phone. Nothing is flashed, and three keys bring Android back.
</p>

<p align="center">
  <a href="#getting-started">Getting started</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="docs/root.md">Root mode</a> ·
  <a href="docs/building.md">Build</a> ·
  <a href="README.ja.md">日本語</a> ·
  <a href="README.zh.md">简体中文</a>
</p>

<p align="center">
  <img src="docs/app.webp" alt="Onemony's start page, its setup and a HarmonyOS' own page" width="880">
</p>

---

Onemony hands your phone over to HUAWEI's own HarmonyOS 7. It ends Android's interface and every app, and HarmonyOS gets the screen, the touch panel, the keys, sound and the cameras. Its programs run directly on the phone's CPU. Hold volume up, volume down and power for a second and a half, and Android is back.

Onemony is built on [Droidmony](https://github.com/NarYuki/Droidmony) by NarYuki, which runs HarmonyOS as an app in a window. If your phone is not rooted, Droidmony is the one for you.

> **Work in progress.** On a Galaxy S25 Ultra, handing the phone over and coming back to Android work, and with 0.2.4 its owner reports that HarmonyOS runs in Android's place. Brightness works there since 0.2.6. The camera works there since 0.2.7. Make a backup first. Only Snapdragon phones are supported.

## What it can do

- **The whole phone.** HarmonyOS takes the place of Android's interface instead of running inside a window.
- **Always a way back.** Three keys, or a restart of the phone. If HarmonyOS does not start, gets too hot or runs the battery down, Android comes back by itself.
- **Nothing is flashed.** No partition is changed. Android's apps and data stay as they are.
- **Cameras with up to 100x zoom.** Ten times beyond what the lenses offer, cut out of the picture.
- **GPU graphics.** The interface and its glass effects are drawn by the phone's GPU, on 120 Hz screens too.
- **Several HarmonyOS side by side.** The phone's from the Pura 70 Pro+ and the desktop one from the MateBook Pro, each with its own apps and data. One runs at a time.
- **Install `.hap` apps.** Unsigned ones too: Onemony signs them on the phone and installs them at the next start. Two web browsers ([BrowserCat](https://github.com/awaLiny2333/LinysBrowser_NEXT), MIT, which uses HarmonyOS' own engine, made from Chromium, and is set to search with Google, and [Fenwing](https://github.com/qiorz/fenwing), MPL-2.0, an early version with the engine of Firefox) and an English keyboard ([Fcitx5](https://github.com/fcitx-contrib/fcitx5-harmony), GPL-3.0) can be added with one tap; they are downloaded from their makers' pages and are not part of Onemony.
- **Change what is inside.** Edit the model and serial number, look at the files, read the logs, or start HUAWEI's own recovery.

## Before you start

- **No calls while HarmonyOS has the phone, not even emergency calls.** Android's alarms and messages do not come through either.
- **Real root is needed:** `id` has to say `uid=0`. The shell of `adb` (`uid=2000`) is not enough. If your root is a shell and gives apps nothing, Onemony shows one line to paste there.
- **The screen lock has to be off,** because Android's lock does not run while HarmonyOS has the phone.

## Not supported yet

- **GPUs other than Adreno.** Phones with Mali, Immortalis, Xclipse or PowerVR cannot run HarmonyOS yet.
- **Downloads from AppGallery.** It asks for a certificate that only HUAWEI's own devices carry. That is so after signing in with a HUAWEI ID too, for which no Chinese phone number is needed ([how](docs/root.md#huawei-id-without-a-chinese-phone-number)). `.hap` files can be installed from Onemony.
- **Calls and SMS, Bluetooth, NFC, location, fingerprint and vibration.**
- **A choice of network.** HarmonyOS stays on the Wi-Fi the phone was on when it was handed over. Mobile data and networks with a user name (802.1X) are not kept, so connect to your Wi-Fi first.
- **AI on the device.** HUAWEI's assistant is there, but its models on the device need HUAWEI's own chip.
- **Other models.** Only the firmware of the Pura 70 Pro+ and the MateBook Pro has been tried.

## Getting started

1. [Build the APK](docs/building.md) and install it, or take it from the [releases](https://github.com/trickspert/harmos/releases) if there is one.
2. Open Onemony. Its setup asks for root and shows you the three keys that lead back.
3. Tap *Install HarmonyOS*. The app downloads the firmware from HUAWEI's server (7 GB, or 12 GB for the desktop), or takes an update package you already have.
4. Pull the slide on the start page. The first start takes the longest.

Android 12 and Linux 4.19 or newer are needed. Installing a HarmonyOS takes 13 GB of free storage, or 22 GB for the desktop.

If a start fails, the start page says why. *Logs* there leads to what was written meanwhile, and *Save all logs* in its menu puts everything into one file for an [issue](https://github.com/trickspert/harmos/issues/new/choose).

## How it works

A script run by root ends Android's framework but leaves the kernel, the drivers and the compositor running. A small program beside it owns the keys and the touch panel, watches over battery and heat, and starts Android again.

HarmonyOS itself gets no root. Each of its programs is an ordinary Linux process with the rights of the app. What Android's kernel lacks is played by a runtime inside each process, and graphics go to the phone's GPU through Mesa's Turnip driver.

More in [docs/root.md](docs/root.md) and [docs/how-it-works.md](docs/how-it-works.md).

## Taking part

Faults, requests and reports on phones are welcome as [issues](https://github.com/trickspert/harmos/issues/new/choose). [CONTRIBUTING.md](CONTRIBUTING.md) says how, also for pull requests. Translations into your language are welcome: [how to translate](docs/translating.md). Please report security problems [in private](SECURITY.md).

## Credits

- **[Droidmony](https://github.com/NarYuki/Droidmony)** by NarYuki, AGPL-3.0. Onemony is a changed version of it. The runtime, the drivers, the security chip and the handling of the firmware come from there.
- **[asoft-ios-android](https://github.com/alpersamur3/asoft-ios-android)** by ASoftware, MIT. It measured on a Galaxy S25 Ultra how Android's framework can be ended and started again, and what Samsung's watchdog wants.
- **[OneOS](https://github.com/fahadalijaved/OneOS)** by The OneOS Authors, Apache-2.0. It showed that a phone can be handed to another system without flashing it. Its findings on Samsung's firmware are used here: which helpers the camera asks for, and how bright a Galaxy's panel is at which value.
- **[iDroid](https://github.com/tiann/iDroid)**, whose way of running a system's programs without a virtual machine inspired Droidmony.

The code of asoft-ios-android and OneOS is not included. Everything else that is part of the app: [THIRD_PARTY.md](THIRD_PARTY.md).

## Legal

Onemony is an independent project, not affiliated with or endorsed by Huawei, Google, Samsung or the projects above. HarmonyOS, HUAWEI, Pura, MateBook and AppGallery are trademarks of Huawei; Android is a trademark of Google LLC. This repository contains no HUAWEI firmware.

[AGPL-3.0](LICENSE). Other people's work stays under its own licence.
