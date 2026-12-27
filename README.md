<div align="center">

<img src="docs/icon.svg" width="112" alt="">

<h1>car-log</h1>

<p><b>車 1 台の走行・給油・整備を、手間なく残す Android アプリです。</b><br>
乗れば走行が残り、レシートを撮れば給油が残ります。<br>
次の整備の時期は、走った距離と日数から数えます。</p>

<p>
<a href="https://github.com/kotaooka/car-log/releases/latest"><b>ダウンロード（APK）</b></a> ·
<a href="https://kotaooka.github.io/car-log/"><b>紹介ページ</b></a> ·
<a href="#できること"><b>できること</b></a> ·
<a href="#使い始める"><b>使い始める</b></a> ·
<a href="#外部への送信"><b>外部への送信</b></a>
</p>

<p>
<a href="https://github.com/kotaooka/car-log/releases/latest"><img src="https://img.shields.io/github/v/release/kotaooka/car-log?style=flat&color=1443C6" alt="Release"></a>
<img src="https://img.shields.io/badge/Android-APK-1443C6?style=flat" alt="Android APK">
<a href="LICENSE"><img src="https://img.shields.io/github/license/kotaooka/car-log?style=flat&color=1443C6" alt="License"></a>
</p>

<p>
<img src="docs/screens/home.png" width="160" alt="ホーム">
<img src="docs/screens/drive.png" width="160" alt="走行と通った道">
<img src="docs/screens/fuel.png" width="160" alt="レシートから読み取った給油の確認">
<img src="docs/screens/care.png" width="160" alt="上から見た車と整備の時期">
</p>

<p><sub>画面はエミュレーターに架空の記録とレシートを入れて撮ったものです。</sub></p>

</div>

記録は端末の中に保存します。会員登録や広告はありません。地図・地名・写真の読み取りでは通信します（[外部への送信](#外部への送信)）。

## できること

- **走行の自動記録**：車の Bluetooth とつながると、アプリを開いていなくても距離・時間・通った道・停めた場所を記録し、切れると終わります。3 分以内につなぎ直せば同じ走行として続け、300 m 未満は残しません。Bluetooth の無い車では、走行の一覧の「今すぐ記録を始める」で手動でも記録できます
- **記録できないときの知らせ**：許可や端末の位置情報が切れている、車の登録が切れている、Android に開始を止められたなど、走行を記録できない理由をホームに出します。車とつながって 30 秒たっても記録できていなければ、通知でも知らせます。押すと、直し方の画面が開きます
- **撮るだけの給油**：レシートを撮ると、日付・給油量・単価・金額を端末の中で読み取って入力欄に入れます。自信の無い欄や、給油量 × 単価と金額が合わない欄には印を付けます。端末にある写真からも、手入力でも記録できます
- **総走行距離の推定**：最後に入れたメーターの値に、その後の走行を足して進めます。メーターは数字で入れるか、撮って読み取ります。撮影画面は 2 本の指か倍率のボタンで拡大できるので、離れた所からでも数字を大きく写せます
- **燃費（満タン法）**：満タンから満タンまでの距離 ÷ その間の給油量の合計。途中までの給油も合計に含めます。平均燃費は総距離 ÷ 総給油量です。タンクの容量を入れると、走れる距離も推定します
- **整備**：真上から見た車の部位を押すと、その部品の絵と、次の時期までの残りが出ます。項目ごとに「何 km ごと」「何か月ごと」を決めると、早く来る方で数えます。車検の満了日や、車の画面に出た次回を直接入れることもできます
- **時期の見込みとお知らせ**：最近の走り方から、距離で決まる整備の時期も「1月中旬ごろ」のように見込みます。日付で決まる整備は 7 日前と当日、距離で決まる整備は残り 500 km と次回の距離に着いたときに、朝 9 時ごろかアプリを開いたときに通知します
- **洗車の記録**：洗車・ワックス・コーティング・ガラスの撥水・室内の掃除から、その日にやったものをまとめて残します。種類は自分で足せ、種類ごとに前回から何日たったかが出ます。費用・場所・使った商品のメモは任意で、走行距離は聞きません。「コーティングは 12 か月ごと」のように間隔を決めた種類だけ、7 日前と当日に知らせます
- **気づき**：燃費の落ち込み、燃料の残り、もうすぐ来る整備、先月のまとめなどを、あるときだけホームに 1 件出します。全部はグラフの画面で見られます
- **ウィジェットと近道**：総走行距離と次の整備を端末のホーム画面に出せます（「設定」→「ウィジェットを置く」）。アイコンの長押しから「給油を撮る」「整備を記録」「洗車を記録」「駐車位置」をすぐ開け、ほかのアプリの共有からレシートの写真を受け取れます
- **走った道**：これまでに通った道を 1 枚の地図に重ね、年ごとの距離や一番長い走行を出します
- **地図と地名**：通った道を地図に出し、出発地と到着地を市区町村と町名で示します。「家」などの名前も付けられます
- **自分の車の写真**：端末にある写真を選び、位置と大きさを指で合わせると、ホームとウィジェットに出ます
- **アプリの色**：ブルー・ネイビー・グリーン・ブラウン・レッド・イエローの 6 色から選べます。ボタンや地図の道の線の色が変わります
- **グラフ**：燃費・月ごとの走行距離・月ごとの費用（洗車の費用は整備と合わせます）。直近 12 か月。表でも見られます
- **自動の控え**：選んだ 1 つのファイルに、1 日 1 回、記録が変わっていたら書き直します（「設定」→「自動の控え」）。Google ドライブなど端末の外の保存先を選んでおくと、端末が故障しても記録を戻せます。書けなくなったら、通知とホームで知らせます
- **書き出し・読み込み**：全データを JSON ファイルに書き出し、機種変更先などで読み込めます（読み込むと今のデータは置き換わります）。通った道・場所の名前・車の写真を含めるかは、書き出すときに選びます。v1 のファイルも読み込めます

<p align="center">
<img src="docs/screens/wash.png" width="160" alt="洗車やワックスから何日たったかの一覧">
<img src="docs/screens/charts.png" width="160" alt="燃費と走行距離のグラフ">
<img src="docs/screens/roads.png" width="160" alt="これまでに走った道を重ねた地図">
</p>

### 制限

- 60 分動かないと、車とつながっていても走行を終えます。その後に走り出しても、いったん切れてつながり直すまで記録しません（フェリーや、エンジンをかけたままの長い休憩など）
- 端末の位置情報を切ったまま車とつながると、Android が記録の開始を断ります。後から位置情報を入れても、車とつなぎ直すまで記録しません
- 距離は GPS で測るので、トンネルや立体駐車場では短めに出ることがあります

最初に入っている 12 の整備項目の間隔は、トヨタのガソリン車（ターボなし）の標準的な使い方の目安です（トヨタ公式のアフターサービスの案内による。数値の出ていないワイパーとタイヤは一般的な目安）。悪路や山道が多い使い方では短くなります。お乗りの車の取扱説明書や整備手帳に合わせて「整備項目」で直してください。既定の項目は初回起動のときだけ入るので、使っている途中で版を上げても、入れた間隔は変わりません。

## 外部への送信

| 相手 | 送るもの | いつ・なぜ |
|---|---|---|
| [OpenFreeMap](https://openfreemap.org/privacy/) | 表示している範囲の地図の番号と、IP アドレスなど通信に必要な情報 | 地図を出すとき。設定で切れます |
| 端末の地名検索の提供元（多くは Google） | 出発地と到着地の緯度・経度 | 走行の後、地名を出すため。設定で切れます。名前を付けた場所の近くでは送りません |
| Google（[ML Kit](https://developers.google.com/ml-kit/android-data-disclosure)） | 機種・アプリの版・インストールごとの識別子・処理時間など。写真と読み取った内容は送りません | 写真の文字を読み取るとき。手入力なら使いません |

駐車位置の「地図アプリで開く」を押すと、その場所を端末の地図アプリに渡します。「自動の控え」や「書き出す」の保存先に Google ドライブなど端末の外のサービスを選ぶと、そのファイルは選んだサービスに送られます（ファイルは暗号化していません。通った道・場所の名前・車の写真を含めると、家の位置や車のナンバーも分かります）。それ以外に、給油・整備・洗車・通った道の内容は送りません。解析・広告・クラッシュの送信はありません。端末の Google バックアップが有効なら記録もそこに入りますが、通った道・場所・地図の一時保存・車の写真は入れません（Android 12 以降の端末間の移行には、通った道と場所と車の写真を含めます）。車の写真は、「通った道・場所の名前・車の写真も含める」を選んだファイルにだけ入ります。

## 動く環境

Android 9（API 28）以降の、ARM の CPU のスマホ（ほぼすべてのスマホ）。地図と地名のほかは、通信が無くても使えます。

## 使い始める

1. [Releases](https://github.com/kotaooka/car-log/releases/latest) から `car-log-v<版>.apk` をスマホでダウンロードして開きます。「提供元不明のアプリ」の許可を求められたら、ダウンロードに使ったブラウザに許可します
2. 最初の案内で、今の総走行距離とタンクの容量を入れ、地図と地名を出すかを選びます。どれも後から変えられます
3. 走行を自動で記録するなら、案内の最後の「車を選ぶ」で、位置情報などの許可と車の Bluetooth の登録をします。位置情報は「常に許可」が要ります。後から「設定」→「走行の自動記録」でも登録でき、いつでも外せます
4. 「整備項目」の間隔を、お乗りの車の取扱説明書に合わせて直します。車検の満了日もここで入れます

ホームの画面を上になぞると、走行・給油・整備の一覧が開きます。

新しい版は、同じ手順で上書きできます。データは残り、v1 の記録もそのまま引き継ぎます。

PC から adb で入れるときは、次の 2 つを順に実行します。

```powershell
gh release download --repo kotaooka/car-log --pattern "*.apk" --dir .\release --clobber
```

```powershell
adb install -r (Get-ChildItem .\release\*.apk | Select-Object -First 1).FullName
```

## 開発

- Kotlin・Jetpack Compose・Room・WorkManager・CameraX・ML Kit・MapLibre Native。仕様は [SPEC.md](SPEC.md)、実装計画は [docs/plans/](docs/plans/)、デザインは [design/](design/)
- テスト：`./gradlew test`
- debug 版はアプリ名が「car-log 試作」で、Release の版とは別のアプリとして並べて入ります（データも別）
- 紹介ページは `site/`。main に入ると GitHub Actions が GitHub Pages に出します。部品の絵・見本の車の写真・書体は `python site/build.py` がアプリの素材と `design/my-car/sample.webp` から作ります（スマホの画面は `site/img/l`・`d` に置きます）（Pillow・fonttools・brotli が要ります。文言を変えたら書体を作り直します）
- `version.properties` の版番号を上げた PR を main にマージすると、GitHub Actions が署名済み APK を Release に付けます

## ライセンス

- アプリ：MIT（[LICENSE](LICENSE)）
- README と紹介ページの画面の見本に写っている車の写真：TTTNIS「[2023 Toyota Prius Z HEV](https://commons.wikimedia.org/wiki/File:2023_Toyota_Prius_Z_HEV.jpg)」（[CC0](https://creativecommons.org/publicdomain/zero/1.0/deed.ja)）。アプリには入っていません。車のメーカーとこのアプリに関係はありません
- アプリのアイコンの車の輪郭と、`design/` にある以前の車の絵：MMC Works の「[Generic Sport Coupé Car](https://sketchfab.com/3d-models/820a13c4831c41959ce75e6c2014e882)」（[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)）をもとに、輪郭を平らな絵に描き直した（`design/` の絵は塗装や照明を変えて描き出した）ものです。実在の車種ではありません
- 整備の画面の部品の絵：`design/care-parts/parts.py` で形から作り、Blender で描き出したものです
- 地図：[© OpenStreetMap contributors](https://www.openstreetmap.org/copyright)（ODbL）、[OpenMapTiles](https://openmaptiles.org/)、[OpenFreeMap](https://openfreemap.org/)。描画は [MapLibre Native](https://maplibre.org/)（BSD 2-Clause）
- 書体：[M PLUS 1p](https://mplusfonts.github.io/) と [Overpass](https://overpassfont.org/)。どちらも SIL Open Font License 1.1。ライセンス文は `app/src/main/assets/licenses/` とアプリの「設定 → ライセンス」にあります
