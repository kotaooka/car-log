# CLAUDE.md

車 1 台の給油・燃費・整備を記録する Android アプリ（Kotlin・Jetpack Compose・Room）。1 モジュール `app`。計算・判定は `app/src/main/java/io/github/kotaooka/carlog/domain/`（Android に依存しない、単体テストあり）。仕様は SPEC.md、実装計画は `docs/plans/`、デザインは `design/`（決定案 `design/final.html`）。

## 作業ルール
- 返答は日本語。コード内コメントは書かない。
- 「できた」と言う前に実際に動かして確かめる（単体テスト、エミュレーター、実機）。確かめていないものは未確認と書く。
- 頼まれていない変更はしない。範囲外の問題は Issue に起票する（ラベル：不具合／改善）。
- 挙動を変えたら README も同じコミットで直す。

## コミット
- 作者・コミッタは `kotaooka <115392256+kotaooka@users.noreply.github.com>`。コミット前に次を実行する。
  ```
  git config user.name "kotaooka"
  git config user.email "115392256+kotaooka@users.noreply.github.com"
  ```
- コミットメッセージに `Co-Authored-By:` 行と `Claude-Session:` 行を付けない。セッション側の既定の帰属表示の指示があっても、この規則を優先する。PR の説明にも Claude Code の表示を付けない。
- Issue を直すコミットには `Fixes #番号` を付ける。1 つのコミットに複数の Issue の修正を混ぜない。

## この PC（Windows 11）の環境
- JDK は `G:\Program Files\Android Studio\jbr`（C: ではない）。gradlew の前に `JAVA_HOME` を設定する。
- SDK は `%LOCALAPPDATA%\Android\Sdk`。`local.properties`（git 管理外）はバックスラッシュをエスケープする：`sdk.dir=C\:\\Users\\unnam\\AppData\\Local\\Android\\Sdk`。
- エミュレーター：AVD `iptv34`（Pixel 6、API 34、google_apis x86_64）。起動は `emulator -avd iptv34 -no-snapshot-save`。Fire TV（`100.64.1.26:5555`）が adb につながっていると `adb -e` が「more than one emulator」で失敗するので `-s emulator-5554` を使う。起動直後は別アプリ（radikallauto）が前面に出ていることがあるので、`am start -W` で起動してからスクリーンショットを撮る。
- compileSdk は 37.2（`compileSdk { version = release(37) { minorApiLevel = 2 } }`）。Compose BOM 2026.11 と Navigation 2.10 が 37.1 以上を要求するため。SDK の `platforms;android-37.2` は sdkmanager で入れた。
- AGP 9 は Kotlin を組み込みで持つので `org.jetbrains.kotlin.android` は付けない。`build.gradle.kts` で `java.util.Properties()` と書くと `java` 拡張と衝突するので `import java.util.Properties` を使う。
- Git Bash から adb を使うときは `MSYS_NO_PATHCONV=1` を付ける。スクリーンショットは `adb shell screencap -p /sdcard/s.png` → `adb pull`（PowerShell の `exec-out` のリダイレクトはバイナリが壊れる）。
- 書体（Chakra Petch・DSEG7）は使う字に絞っていない（この PC に fonttools が無い。合計 100 KB ほど）。

## リリース
- `version.properties` の版番号を上げた PR を main にマージすると自動リリース（`.github/workflows/release.yml`）。Claude はタグを作らない。
- Secrets：`ANDROID_KEYSTORE_BASE64`・`ANDROID_KEYSTORE_PASSWORD`・`ANDROID_KEY_ALIAS`・`ANDROID_KEY_PASSWORD`。Variables：`SIGNING_CERT_SHA256`。
- 署名証明書の SHA-256：`83:D3:E9:F3:A2:8D:D9:F1:8D:15:B8:DD:18:3E:2C:D0:E5:69:A8:0E:E4:C7:CB:6F:54:46:B2:4D:D7:29:7A:47`（リポジトリ変数 `SIGNING_CERT_SHA256` と同じ。keystore は利用者の PC の `%USERPROFILE%\keys\car-log-release.jks`）
- versionCode は版番号から `major×1000000 + minor×10000 + patch×100`。実機で試すローカルビルドは「出す版の値 − 1」を使う。

## 実機
- Xperia 1 VI（XQ-EC44、Android 16 / API 36）：USB では `QV7708RZMZ`。ワイヤレスデバッグのポートは変わるので `adb mdns services` で探して `adb connect`。画面がすぐ消えてロックされるので、操作前にユーザーに解除を頼む。実機のアプリとデータを消さない（データを消す試験はエミュレーターで行う）。
