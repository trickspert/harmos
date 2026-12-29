<p align="center">
  <img src="docs/header.svg" alt="Onemony" width="880">
</p>

<p align="center">
  root化したAndroidスマホを、HarmonyOSのスマホとして使うためのアプリです。書き込みは行わず、3つのボタンでAndroidに戻れます。
</p>

<p align="center">
  <a href="#はじめかた">はじめかた</a> ·
  <a href="#仕組み">仕組み</a> ·
  <a href="docs/root.md">rootモード</a> ·
  <a href="docs/building.md">ビルド</a> ·
  <a href="README.md">English</a> ·
  <a href="README.zh.md">简体中文</a>
</p>

<p align="center">
  <img src="docs/app.webp" alt="Onemonyのスタート画面、初回セットアップ、HarmonyOSの管理画面" width="880">
</p>

---

Onemonyは、スマホをHUAWEI純正のHarmonyOS 7に明け渡します。Androidの画面とすべてのアプリを終了し、画面、タッチ、ボタン、音、カメラをHarmonyOSが使います。プログラムはスマホのCPUで直接動きます。音量を上げるボタン、音量を下げるボタン、電源ボタンを同時に1.5秒間押すと、Androidに戻ります。

Onemonyは、NarYukiの[Droidmony](https://github.com/NarYuki/Droidmony)をもとに作られています。DroidmonyはHarmonyOSをウィンドウの中のアプリとして動かします。root化していないスマホにはDroidmonyをお使いください。

> **開発中です。** Galaxy S25 Ultraで、スマホの切り替えとAndroidへの復帰は確認できました。0.2.4では、Androidに代わってHarmonyOSが動作したと、このスマホの持ち主から報告がありました。明るさの調整は0.2.6から使えます。カメラは0.2.7から使えます。先にバックアップを取ってください。Snapdragon搭載スマホのみ対応しています。

## できること

- **スマホ全体を使う。** ウィンドウの中ではなく、Androidの画面の代わりにHarmonyOSが動きます。
- **いつでも戻れる。** 3つのボタンか、スマホの再起動で戻れます。HarmonyOSが起動しないとき、熱くなりすぎたとき、電池が減ったときは、自動でAndroidに戻ります。
- **書き込みなし。** パーティションは変更しません。Androidのアプリとデータはそのまま残ります。
- **最大100倍ズームのカメラ。** レンズの倍率からさらに10倍まで、画像を切り出して拡大します。
- **GPU描画。** 画面とガラス表現をスマホのGPUで描きます。120Hzの画面にも対応しています。
- **複数のHarmonyOS。** Pura 70 Pro+のスマホ用と、MateBook Proのデスクトップ用を並べて、アプリもデータも別々に持てます。動かせるのは1つずつです。
- **`.hap` をインストール。** 未署名でも、Onemonyがスマホ上で署名し、次の起動時に入れます。2つのウェブブラウザー（HarmonyOSのエンジン（Chromiumがもと）を使い、Googleで検索する[BrowserCat](https://github.com/awaLiny2333/LinysBrowser_NEXT)、MITと、Firefoxのエンジンを使う初期の版の[Fenwing](https://github.com/qiorz/fenwing)、MPL-2.0）と英語キーボード（[Fcitx5](https://github.com/fcitx-contrib/fcitx5-harmony)、GPL-3.0）はワンタップで追加できます。いずれも開発元のページからダウンロードするもので、Onemonyには含まれていません。
- **システムの編集。** 型番やシリアル番号を変えたり、ファイルやログ、HUAWEI純正のリカバリーを開いたりできます。

## 始める前に

- **HarmonyOSの使用中は、電話をかけられません。緊急通報もできません。** Androidのアラームやメッセージも届きません。
- **本物のroot権限が必要です。** `id` の結果が `uid=0` になる必要があります。`adb` のシェル（`uid=2000`）では足りません。シェルでしかrootを使えない場合は、そこに貼り付ける1行をOnemonyが表示します。
- **画面ロックは解除しておきます。** HarmonyOSの使用中は、Androidのロック画面が動かないためです。

## 未対応

- **Adreno以外のGPU。** Mali、Immortalis、Xclipse、PowerVRを積んだスマホではまだ動きません。
- **AppGalleryからのダウンロード。** HUAWEIの実機だけが持つ証明書を求められます。HUAWEI IDでログインしても同じです。ログインに中国の電話番号は必要ありません（[方法](docs/root.md#huawei-id-without-a-chinese-phone-number)、英語）。アプリは `.hap` ファイルをOnemonyからインストールできます。
- **通話とSMS、Bluetooth、NFC、位置情報、指紋認証、振動。**
- **ネットワークの選択。** 切り替えたときにつながっていたWi-Fiを、そのまま使います。モバイルデータと、ユーザー名でログインするWi-Fi（802.1X）は引き継げません。先にWi-Fiへ接続しておいてください。
- **端末上のAI。** HUAWEIのアシスタントは入っていますが、端末上のモデルにはHUAWEI製のチップが必要です。
- **ほかの機種のファームウェア。** 試したのはPura 70 Pro+とMateBook Proだけです。

## はじめかた

1. APKを[ビルド](docs/building.md)してインストールします。[リリース](https://github.com/trickspert/harmos/releases)があれば、そこからダウンロードすることもできます。
2. Onemonyを開きます。初回セットアップでroot権限を確認し、Androidに戻る3つのボタンを説明します。
3. 「HarmonyOSをインストール」をタップします。ファームウェアはアプリがHUAWEIのサーバーからダウンロードします（7GB、デスクトップは12GB）。手持ちのアップデートファイルも使えます。
4. スタート画面のスライダーを動かします。最初の起動がいちばん長くかかります。

Android 12以降、カーネル4.19以上が必要です。インストールには13GB、デスクトップは22GBの空き容量が必要です。

起動に失敗したときは、スタート画面に理由が出ます。そこから「ログ」を開き、メニューの「すべてのログを保存」でまとめて1つのファイルにして、[issue](https://github.com/trickspert/harmos/issues/new/choose)に添えてください。

## 仕組み

rootで動くスクリプトがAndroidのフレームワークを終了し、カーネル、ドライバー、画面の合成はそのまま残します。その横で小さなプログラムがボタンとタッチパネルを受け持ち、電池と温度を見張り、Androidを再び起動します。

HarmonyOS自体にはrootを渡しません。プログラムは1つずつが、アプリの権限で動く普通のLinuxプロセスです。Androidのカーネルに無い機能は各プロセスの中のランタイムが引き受け、描画はMesaのTurnipドライバーでスマホのGPUに渡します。

詳しくは [docs/root.md](docs/root.md) と [docs/how-it-works.md](docs/how-it-works.md)（どちらも英語）へ。

## 参加する

不具合、要望、スマホでの動作報告は[issue](https://github.com/trickspert/harmos/issues/new/choose)へお願いします。プルリクエストの送り方は[CONTRIBUTING.ja.md](CONTRIBUTING.ja.md)にあります。アプリの翻訳も受け付けています（[翻訳のしかた](docs/translating.ja.md)）。セキュリティの問題は[非公開で](SECURITY.md)お知らせください。

## 謝辞

- **[Droidmony](https://github.com/NarYuki/Droidmony)**（NarYuki、AGPL-3.0）。Onemonyはこれを改変したものです。ランタイム、ドライバー、セキュリティチップ、ファームウェアの扱いはDroidmonyから来ています。
- **[asoft-ios-android](https://github.com/alpersamur3/asoft-ios-android)**（ASoftware、MIT）。Androidのフレームワークを終了して再び起動する方法と、Samsungのウォッチドッグの扱いを、Galaxy S25 Ultraで調べたプロジェクトです。
- **[OneOS](https://github.com/fahadalijaved/OneOS)**（The OneOS Authors、Apache-2.0）。書き込みをせずにスマホを別のシステムに切り替えられることを示しました。
- **[iDroid](https://github.com/tiann/iDroid)**。仮想マシンを使わずにシステムのプログラムを動かす方法で、Droidmonyに着想を与えました。

asoft-ios-androidとOneOSのコードは含まれていません。アプリに含まれるほかの成果物は[THIRD_PARTY.md](THIRD_PARTY.md)にあります。

## 権利表記

Onemonyは独立したプロジェクトで、Huawei、Google、Samsung、上記のプロジェクトとは関係ありません。HarmonyOS、HUAWEI、Pura、MateBook、AppGalleryはHuaweiの商標、AndroidはGoogle LLCの商標です。このリポジトリにHUAWEIのファームウェアは含まれていません。

[AGPL-3.0](LICENSE)。他の人の成果物はそれぞれのライセンスに従います。
