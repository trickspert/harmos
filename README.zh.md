<p align="center">
  <img src="docs/header.svg" alt="Onemony" width="880">
</p>

<p align="center">
  让已获取root权限的Android手机以HarmonyOS作为系统。无需刷机，按住三个按键即可返回Android。
</p>

<p align="center">
  <a href="#开始使用">开始使用</a> ·
  <a href="#工作原理">工作原理</a> ·
  <a href="docs/root.md">root模式</a> ·
  <a href="docs/building.zh.md">构建</a> ·
  <a href="README.md">English</a> ·
  <a href="README.ja.md">日本語</a>
</p>

<p align="center">
  <img src="docs/app.webp" alt="Onemony的开始页、初次设置和HarmonyOS的管理页" width="880">
</p>

---

Onemony把您的手机交给HUAWEI原版的HarmonyOS 7。它会结束Android的界面和所有应用，由HarmonyOS使用屏幕、触控、按键、声音和相机。程序直接在手机的CPU上运行。同时按住音量加键、音量减键和电源键一秒半，即可返回Android。

Onemony以NarYuki的[Droidmony](https://github.com/NarYuki/Droidmony)为基础。Droidmony把HarmonyOS作为应用运行在窗口中。如果您的手机没有root权限，请使用Droidmony。

> **仍在开发中。** 在Galaxy S25 Ultra上，切换手机和返回Android已经确认可用；机主反馈，使用0.2.4时HarmonyOS已能取代Android运行。从0.2.6起可以调节亮度。从0.2.7起可以使用相机。请先备份。目前仅支持搭载Snapdragon芯片的手机。

## 功能

- **使用整部手机。** HarmonyOS取代Android的界面，而不是在窗口中运行。
- **随时可以返回。** 按住三个按键，或者重启手机。如果HarmonyOS无法启动、手机过热或电量过低，会自动返回Android。
- **无需刷机。** 不更改任何分区，Android的应用和数据保持不变。
- **最高100倍变焦的相机。** 在镜头变焦的基础上，通过裁剪画面再放大最多十倍。
- **GPU渲染。** 界面和玻璃效果由手机的GPU绘制，并支持120 Hz屏幕。
- **多个HarmonyOS并存。** Pura 70 Pro+的手机版和MateBook Pro的桌面版可以并存，应用和数据各自独立。同一时间只能运行一个。
- **安装`.hap`。** 未签名的包也可以，Onemony会在手机上签名，并在下次启动时安装。两款网页浏览器（使用HarmonyOS自带引擎（源自Chromium）并以Google搜索的[BrowserCat](https://github.com/awaLiny2333/LinysBrowser_NEXT)，MIT；以及使用Firefox引擎的早期版本[Fenwing](https://github.com/qiorz/fenwing)，MPL-2.0）和英文键盘（[Fcitx5](https://github.com/fcitx-contrib/fcitx5-harmony)，GPL-3.0）可以一键添加。它们从开发者的页面下载，不属于Onemony。
- **编辑系统。** 可以更改型号和序列号，查看文件和日志，或启动HUAWEI原装的恢复模式。

## 使用之前

- **HarmonyOS运行期间无法打电话，包括紧急呼叫。** 也不会收到Android的闹钟和消息。
- **需要真正的root权限。** `id`必须显示`uid=0`，`adb`的shell（`uid=2000`）不够。如果您的root只是一个shell，Onemony会显示一行命令，粘贴到那里即可。
- **需要先取消锁屏密码，** 因为HarmonyOS运行期间Android的锁屏不会工作。

## 尚未支持

- **Adreno以外的GPU。** 搭载Mali、Immortalis、Xclipse或PowerVR的手机还无法运行HarmonyOS。
- **从AppGallery下载应用。** 它要求提供只有HUAWEI真机才有的证书。登录HUAWEI ID后也是如此；登录无需中国手机号（[方法](docs/root.md#huawei-id-without-a-chinese-phone-number)，英文）。应用可以通过Onemony安装 `.hap` 文件。
- **通话和短信、蓝牙、NFC、定位、指纹识别和振动。**
- **选择网络。** HarmonyOS继续使用切换时手机所连接的Wi-Fi。移动数据和需要用户名的Wi-Fi（802.1X）无法保留，因此请先连接Wi-Fi。
- **设备端AI。** 系统中有HUAWEI的助手，但设备端模型需要HUAWEI自己的芯片。
- **其他机型的固件。** 目前只测试过Pura 70 Pro+和MateBook Pro。

## 开始使用

1. [构建APK](docs/building.zh.md)并安装；如果[发布页面](https://github.com/trickspert/harmos/releases)已有版本，也可以直接下载。
2. 打开Onemony。初次设置会请求root权限，并介绍用来返回的三个按键。
3. 点按“安装HarmonyOS”。应用会从HUAWEI的服务器下载固件（7 GB，桌面版为12 GB），也可以使用已有的更新包。
4. 滑动开始页上的滑块。第一次启动所需的时间最长。

需要Android 12或更高版本，以及4.19或更高版本的内核。安装需要13 GB可用空间，桌面版需要22 GB。

如果启动失败，开始页会显示原因。点按那里的“日志”，再在菜单中选择“保存所有日志”，即可得到一个文件，请附在[issue](https://github.com/trickspert/harmos/issues/new/choose)中。

## 工作原理

以root运行的脚本会结束Android的框架，但保留内核、驱动和画面合成器。旁边的一个小程序负责按键和触控面板，监视电量和温度，并重新启动Android。

HarmonyOS本身得不到root权限。它的每个程序都是普通的Linux进程，只有应用的权限。Android内核没有的功能由每个进程中的运行时承担，图形通过Mesa的Turnip驱动交给手机的GPU绘制。

详情请参阅[docs/root.md](docs/root.md)和[docs/how-it-works.md](docs/how-it-works.md)（均为英文）。

## 参与项目

问题、建议和机型测试结果请提交到[issue](https://github.com/trickspert/harmos/issues/new/choose)。提交Pull Request的方法见[CONTRIBUTING.zh.md](CONTRIBUTING.zh.md)。也欢迎翻译应用（[翻译方法](docs/translating.zh.md)）。安全问题请[私下报告](SECURITY.md)。

## 致谢

- **[Droidmony](https://github.com/NarYuki/Droidmony)**（NarYuki，AGPL-3.0）。Onemony是它的修改版，运行时、驱动、安全芯片和固件处理都来自Droidmony。
- **[asoft-ios-android](https://github.com/alpersamur3/asoft-ios-android)**（ASoftware，MIT）。它在Galaxy S25 Ultra上测出了如何结束并重新启动Android的框架，以及三星看门狗的要求。
- **[OneOS](https://github.com/fahadalijaved/OneOS)**（The OneOS Authors，Apache-2.0）。它证明了无需刷机就能把手机交给另一个系统。
- **[iDroid](https://github.com/tiann/iDroid)**。它不用虚拟机运行系统程序的方法启发了Droidmony。

本项目不包含asoft-ios-android和OneOS的代码。应用中的其他成果见[THIRD_PARTY.md](THIRD_PARTY.md)。

## 权利声明

Onemony是独立项目，与Huawei、Google、Samsung以及上述项目没有关联。HarmonyOS、HUAWEI、Pura、MateBook和AppGallery是Huawei的商标，Android是Google LLC的商标。本仓库不包含HUAWEI的固件。

[AGPL-3.0](LICENSE)。他人的成果适用各自的许可证。
