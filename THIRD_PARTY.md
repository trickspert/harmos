# Work of others

Onemony itself is under the [AGPL-3.0](LICENSE). It is a changed version of [Droidmony](https://github.com/NarYuki/Droidmony), Copyright (C) 2026 NarYuki, AGPL-3.0: changed since 28 December 2026, with the changes in this repository's history. Whatever is not listed below comes from there or was written for Onemony. What is listed here keeps its own licence, and so do the changes to it: `chip/msh.patch` is Apache 2.0, `drivers/mesa/mesa.patch` MIT.

The app shows the full list with all texts under Settings › Licenses, from `app/src/main/assets/licenses/`.

| What | Where | Licence |
|---|---|---|
| OpenHarmony: interface headers of the audio driver | `drivers/audio/audio_vdi/` | Apache 2.0, Copyright (c) Huawei Device Co., Ltd. |
| OpenHarmony: HUKS, PIN and user authentication drivers. Fetched when building, changed by `chip/msh.patch`; the results are in the app | `chip/` | Apache 2.0 |
| OpenHarmony: HDF's `hdi-gen` and the bounds checking functions, fetched when building; a tool and headers for the row above | `chip/gen.sh` | BSD 3-Clause; Mulan PSL v2 |
| LLVM's libc++ 15.0.7, headers, fetched when building | `chip/fetch.sh` | Apache 2.0 with LLVM exceptions |
| Mesa 27.0.0-devel (Turnip, zink, EGL). Built from a checkout, changed by `drivers/mesa/mesa.patch`; the results are in the app | `drivers/mesa/` | MIT; some files BSD, Boost or CC0: `app/src/main/assets/licenses/mesa.txt` |
| Material Symbols, the icons | `app/src/main/res/drawable/` | Apache 2.0, Google |
| Outfit, the lettering in the header and the preview (outlines; the font itself is not included) | `docs/header.svg`, `docs/social.svg` and `.png` | SIL Open Font License 1.1, Copyright 2021 The Outfit Project Authors (https://github.com/Outfitio/Outfit-Fonts) |
| Headers of musl, Linux (Adreno's driver among them), Vulkan, GCC's libstdc++, zlib and zstd | `tools/sysroot.sh` | MIT; GPL 2.0 with the syscall note; Apache 2.0; GPL 3.0 with the runtime library exception; Zlib; BSD 3-Clause |
| Jetpack Compose, AndroidX, Kotlin and what they bring | Gradle | Apache 2.0 |
| Gradle Wrapper | `gradle/wrapper/` | Apache 2.0 |

Nothing in this repository comes from a HUAWEI firmware.

## Learned from others, without their code
| What | Whose |
|---|---|
| The order in which Android's framework is ended and started again, and what Samsung's watchdog wants, both measured on a Galaxy S25 Ultra | [asoft-ios-android](https://github.com/alpersamur3/asoft-ios-android), MIT, Copyright (c) 2026 ASoftware |
| That a phone can be handed to another system without flashing it; what the camera of a Galaxy S25 Ultra asks the framework for, and how bright its panel is at which value | [OneOS](https://github.com/fahadalijaved/OneOS), Apache 2.0, Copyright 2026 The OneOS Authors |
| Running a system's programs as ordinary processes, without a virtual machine | [iDroid](https://github.com/tiann/iDroid) |
