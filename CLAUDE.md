# CLAUDE.md

車 1 台の給油・燃費・整備を記録する Android アプリ（Kotlin・Jetpack Compose・Room）。1 モジュール `app`。計算・判定は `app/src/main/java/io/github/kotaooka/carlog/domain/`（Android に依存しない、単体テストあり）。仕様は SPEC.md、実装計画は `docs/plans/`、デザインは `design/`（決定案 `design/final.html`、アイコンは `design/icon/`）。

## 作業の規則
- 作業の進め方・確かめ方・Issue・コミットの規則は app-dev-workflow スキルに従う。ここにはこのリポジトリ固有のことだけを書く。
- コミットの作者・コミッタは `kotaooka <115392256+kotaooka@users.noreply.github.com>`。コミット前にこのリポジトリで次を実行する。
  ```
  git config user.name "kotaooka"
  git config user.email "115392256+kotaooka@users.noreply.github.com"
  ```

## 作業ルール
- 「できた」と言う前に実際に動かして確かめる（単体テスト、エミュレーター、実機）。確かめていないものは未確認と書く。
- 挙動を変えたら README も同じコミットで直す。
- **このリポジトリは公開。** PC のユーザー名・パス、端末のシリアル番号や機種、IP アドレス、手持ちの他のアプリの名前は、CLAUDE.md・SPEC.md・README・コミット・PR・Issue に書かない。そうした手元の環境の情報は `CLAUDE.local.md`（git 管理外）に書く。スクリーンショットはエミュレーターのものだけをコミットする。

## 環境
- この PC の JDK・SDK の場所、エミュレーター、実機のつなぎ方は `CLAUDE.local.md` を読む。無ければ利用者に聞き、分かったことは `CLAUDE.local.md` に書く。
- compileSdk は 37.2（`compileSdk { version = release(37) { minorApiLevel = 2 } }`）。Compose BOM 2026.11 と Navigation 2.10 が 37.1 以上を要求するため。SDK の `platforms;android-37.2` は sdkmanager で入れる。
- AGP 9 は Kotlin を組み込みで持つので `org.jetbrains.kotlin.android` は付けない。`build.gradle.kts` で `java.util.Properties()` と書くと `java` 拡張と衝突するので `import java.util.Properties` を使う。
- `local.properties`（git 管理外）の `sdk.dir` はバックスラッシュをエスケープする（エスケープしないと `Malformed \uxxxx encoding` で失敗する）。
- Git Bash から adb を使うときは `MSYS_NO_PATHCONV=1` を付ける。スクリーンショットは `adb shell screencap -p /sdcard/s.png` → `adb pull`（PowerShell の `exec-out` のリダイレクトはバイナリが壊れる）。

## リリース
- `version.properties` の版番号を上げた PR を main にマージすると自動リリース（`.github/workflows/release.yml`）。Claude はタグを作らない。
- Secrets：`ANDROID_KEYSTORE_BASE64`・`ANDROID_KEYSTORE_PASSWORD`・`ANDROID_KEY_ALIAS`・`ANDROID_KEY_PASSWORD`。Variables：`SIGNING_CERT_SHA256`。
- 署名証明書の SHA-256：`83:D3:E9:F3:A2:8D:D9:F1:8D:15:B8:DD:18:3E:2C:D0:E5:69:A8:0E:E4:C7:CB:6F:54:46:B2:4D:D7:29:7A:47`（リポジトリ変数 `SIGNING_CERT_SHA256` と同じ。APK から誰でも読める公開情報）
- release は R8 とリソース縮小をかける（`isMinifyEnabled`・`isShrinkResources`）。リフレクションで作るクラス（シリアライズ、Worker など）を足したら、release の APK で動くことを確かめ、要るなら `app/proguard-rules.pro` に keep 規則を書く。CI は PR ごとに `:app:minifyReleaseWithR8` を通す。Release には APK と一緒に R8 の対応表（`car-log-vX.Y.Z-mapping.txt`）が付くので、release のクラッシュのスタックトレースはそれで読み解く。
- ML Kit は部品（`ComponentRegistrar`）を名前から作るので、`app/proguard-rules.pro` の keep 規則が要る。無いと release だけ写真の読み取りが必ず失敗する（debug では気づけない）。
- release の APK は arm64-v8a と armeabi-v7a だけを入れる。x86_64 のエミュレーターで release を試すときは、`abiFilters` に `x86_64` を一時的に足し、別の `applicationIdSuffix` とデバッグ鍵で組む。
- 地図は MapLibre の OpenGL 版（`android-sdk-opengl`）を使う。Vulkan 版は、地図のある画面から別の地図のある画面へ戻るときに、エミュレーターの Vulkan ドライバーのロック待ちで一度固まった。
- アイコンは `material-icons-core` だけを使う（extended は APK が 50 MB になるので入れない）。core に無いものは `res/drawable` にベクターで置く。
- versionCode は版番号から `major×1000000 + minor×10000 + patch×100`。実機で試すローカルビルドは「出す版の値 − 1」を使う。

## 実機
- 実機のアプリとデータを消さない（データを消す試験はエミュレーターで行う）。上書きできるのは同じ署名鍵で versionCode が上のものだけ。
- 実機の画面を操作する前に利用者に声をかける。つなぎ方は `CLAUDE.local.md`。
