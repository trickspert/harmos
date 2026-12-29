# Security

[日本語](#セキュリティ) · [简体中文](#安全)

**Reporting.** Please use [Report a vulnerability](https://github.com/trickspert/harmos/security/advisories/new) on GitHub, which only the maintainer can read, and not a public issue. Useful are the version, the steps, and what an attacker gains. You will be told whether it is accepted, and when the fix is out you are named in the advisory unless you do not want that. Please keep it to yourself until then, or for 90 days at most.

**Versions.** Only the newest release gets fixes.

**What counts**
- An app of HarmonyOS, a HAP or an update package reaches something of Android that Onemony itself may not reach, or changes Onemony's own files.
- Another Android app reads or changes a container or Onemony's settings.
- Someone in the network gets Onemony to take a changed firmware or package.
- A program of HarmonyOS, or any app on the phone, gets root through Onemony: through the script, the guard or what else runs as root ([docs/root.md](docs/root.md)).
- The build or the release can be tampered with.

**What does not**
- Root inside a container. It is offered on purpose and has only the rights of an ordinary Android app.
- Faults of HarmonyOS itself: they belong to Huawei.

**What to know before using it**
- All containers and all their processes run with the rights of the one app Onemony. HarmonyOS' own permissions and SELinux do not protect them from each other. Install nothing in a container that you would not trust with everything in it.
- The security chip is software. Its keys lie in the app's files, protected by Android's sandbox, not by hardware.

**Is an APK genuine?** There is no signed release of Onemony yet; the SHA-256 of its certificate will stand here with the first one. It is another one than Droidmony's. Until then, build it yourself.

---

# セキュリティ

**報告のしかた。** 公開のissueではなく、GitHubの[Report a vulnerability](https://github.com/trickspert/harmos/security/advisories/new)から送ってください。読めるのは管理者だけです。バージョン、再現手順、悪用されると何が起きるかを書いてもらえると助かります。受け付けるかどうかを返信し、修正を公開するときは、希望がなければお名前を載せます。修正の公開まで、長くても90日間は、内容を公開しないでください。

**対象のバージョン。** 修正するのは最新のリリースだけです。

**脆弱性として扱うもの**
- HarmonyOSのアプリ、HAP、アップデートパッケージが、Onemonyに許されていないAndroidの機能やデータに届く。または、Onemony自身のファイルを書き換えられる。
- ほかのAndroidアプリが、コンテナやOnemonyの設定を読んだり変えたりできる。
- 通信経路にいる人が、改ざんしたファームウェアやパッケージをOnemonyに渡せる。
- HarmonyOSのプログラムやスマホのアプリが、Onemonyのスクリプトや、rootで動くそのほかのプログラムを通じてroot権限を得られる（[docs/root.md](docs/root.md)）。
- ビルドやリリースを改ざんできる。

**扱わないもの**
- コンテナの中のroot権限。意図して用意した機能で、普通のAndroidアプリと同じ権限しかありません。
- HarmonyOS自体の脆弱性。Huaweiに報告してください。

**使う前に知っておいてほしいこと**
- すべてのコンテナとそのプロセスは、Onemonyという1つのアプリの権限で動きます。HarmonyOSの権限管理やSELinuxでは、コンテナやアプリをお互いから守れません。信用できないアプリをコンテナに入れないでください。
- セキュリティチップはソフトウェアで再現しています。鍵はアプリのファイルとして保存され、ハードウェアではなくAndroidのサンドボックスで守られます。

**APKが本物か確かめるには。** 署名済みのOnemonyのリリースはまだありません。最初のリリースのときに、証明書のSHA-256をここに載せます。Droidmonyの証明書とは別のものです。それまでは自分でビルドしてください。

---

# 安全

**报告方式。** 请不要提交公开的issue，而是使用GitHub的[Report a vulnerability](https://github.com/trickspert/harmos/security/advisories/new)，只有维护者可以看到。请写明版本、重现步骤，以及被利用后会造成什么影响。我们会告知是否受理；发布修复时，除非您不希望，否则会在公告中署上您的名字。在修复发布之前，请不要公开内容，最长90天。

**支持的版本。** 只有最新版本会得到修复。

**属于安全漏洞的情况**
- HarmonyOS的应用、HAP或更新包能够访问Onemony本身无权访问的Android功能或数据，或者能够修改Onemony自身的文件。
- 其他Android应用能够读取或修改容器或Onemony的设置。
- 处于网络通信路径上的人能够让Onemony接受被篡改的固件或软件包。
- HarmonyOS的程序或手机上的任何应用能够通过Onemony的脚本或其他以root运行的程序获得root权限（[docs/root.md](docs/root.md)）。
- 构建或发布过程可以被篡改。

**不属于安全漏洞的情况**
- 容器内的root权限。这是有意提供的功能，只拥有普通Android应用的权限。
- HarmonyOS本身的漏洞。请报告给Huawei。

**使用前须知**
- 所有容器及其进程都以Onemony这一个应用的权限运行。HarmonyOS的权限管理和SELinux无法使容器或应用彼此隔离。请不要在容器中安装不信任的应用。
- 安全芯片由软件实现。密钥保存在应用的文件中，由Android的沙盒而不是硬件保护。

**如何确认APK是真的。** 目前还没有签名的Onemony正式版本。首个版本发布时，证书的SHA-256会列在这里，它与Droidmony的证书不同。在此之前请自行构建。
