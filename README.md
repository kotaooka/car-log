<div align="center">

<h1>car-log</h1>

<p><b>車 1 台の給油・燃費・整備を記録する Android アプリです。</b></p>

<p>
<a href="https://github.com/kotaooka/car-log/releases/latest"><b>ダウンロード（APK）</b></a> ·
<a href="#できること"><b>できること</b></a> ·
<a href="#インストール"><b>インストール</b></a>
</p>

<p>
<a href="https://github.com/kotaooka/car-log/releases/latest"><img src="https://img.shields.io/github/v/release/kotaooka/car-log?style=flat&color=3B7A57" alt="Release"></a>
<img src="https://img.shields.io/badge/Android-APK-3B7A57?style=flat" alt="Android APK">
<a href="LICENSE"><img src="https://img.shields.io/github/license/kotaooka/car-log?style=flat&color=3B7A57" alt="License"></a>
</p>

<p>
<img src="docs/screens/home.png" width="160" alt="ホーム">
<img src="docs/screens/fuel.png" width="160" alt="給油の記録">
<img src="docs/screens/history.png" width="160" alt="履歴">
<img src="docs/screens/charts.png" width="160" alt="グラフ">
<img src="docs/screens/items.png" width="160" alt="整備項目">
</p>

<p><sub>画面はエミュレーターにサンプルの記録を入れて撮ったものです。</sub></p>

</div>

満タン法で燃費を計算し、次の整備（オイル交換・車検など）までの残りの距離と日数を表示します。記録は端末の中に保存し、アプリから外部に送信しません（端末の Google バックアップが有効なら、記録もそのバックアップに含まれます）。

## できること

- **給油の記録**：日付・総走行距離・給油量・金額・満タンかどうか・メモ。保存する前に、その給油の燃費と単価を表示します
- **燃費（満タン法）**：満タンから満タンまでの距離 ÷ その間の給油量の合計。途中までの給油も合計に含めます。平均燃費は総距離 ÷ 総給油量です
- **整備の記録**：日付・総走行距離・行った整備（複数選べる）・費用・メモ
- **次の整備**：項目ごとに「何 km ごと」「何か月ごと」を決めると、早く来る方までの残りを表示します。車検の満了日や、車のメンテナンスインジケーターに出た次回を直接入れることもできます
- **お知らせ**：日付で決まる整備の 7 日前と当日の朝 9 時ごろに通知します
- **グラフ**：燃費の推移と、月ごとの費用（燃料費・整備費）。直近 12 か月
- **書き出し・読み込み**：全データを JSON ファイルに書き出し、機種変更先などで読み込めます（読み込むと今のデータは置き換わります）
- **走行の自動記録（試作）**：車の Bluetooth とつながると、アプリを開いていなくても走行の距離と道を記録します。「設定」→「走行の自動記録（試作）」で許可と車の登録をします。位置情報は「常に許可」が要ります。走った道は端末の中だけに保存し、Google のクラウドバックアップには含めません（機種変更の端末間の移行には含まれます）

最初に入っている 12 の整備項目の間隔は、トヨタのガソリン車（ターボなし）の標準的な使い方の目安です（トヨタ公式のアフターサービスの案内による。数値の出ていないワイパーとタイヤは一般的な目安）。悪路や山道が多い使い方では短くなります。お乗りの車の取扱説明書や整備手帳に合わせて「整備項目」で直してください。既定の項目は初回起動のときだけ入るので、使っている途中で版を上げても、入れた間隔は変わりません。

## 動く環境

Android 9（API 28）以降のスマホ。

## インストール

[Releases](https://github.com/kotaooka/car-log/releases) から `car-log-v<版>.apk` をダウンロードして開くか、PC から adb で入れます。

```powershell
gh release download --repo kotaooka/car-log --pattern "*.apk" --dir .\release --clobber
```

```powershell
adb install -r (Get-ChildItem .\release\*.apk | Select-Object -First 1).FullName
```

新しい版も同じ手順で上書きでき、データは残ります。

## 開発

- Kotlin・Jetpack Compose・Room・WorkManager。仕様は [SPEC.md](SPEC.md)、実装計画は [docs/plans/](docs/plans/)、デザインは [design/](design/)
- テスト：`./gradlew test`
- debug 版はアプリ名が「car-log 試作」で、Release の版とは別のアプリとして並べて入ります（データも別）
- `version.properties` の版番号を上げた PR を main にマージすると、GitHub Actions が署名済み APK を Release に付けます

## ライセンス

- アプリ：MIT（[LICENSE](LICENSE)）
- 書体：[Chakra Petch](https://github.com/m4rc1e/Chakra-Petch)（数字）と [DSEG](https://github.com/keshikan/DSEG)（表示窓の数字）。どちらも SIL Open Font License 1.1。ライセンス文は `app/src/main/assets/licenses/` とアプリの「設定 → ライセンス」にあります
