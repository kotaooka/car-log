package io.github.kotaooka.carlog.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Heading
import io.github.kotaooka.carlog.ui.components.LinkLine
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle

private const val MODEL_URL = "https://sketchfab.com/3d-models/820a13c4831c41959ce75e6c2014e882"
private const val CC_URL = "https://creativecommons.org/licenses/by/4.0/deed.ja"

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    FormPage("ライセンス", onBack, close = false) {
        Heading("car-log")
        Body("MIT License。Copyright (c) 2026 kotaooka")

        Heading("アイコンと絵")
        Body("アプリのアイコンの車は、MMC Works の「Generic Sport Coupé Car」（CC BY 4.0）を真横から見た輪郭をもとに、平らな絵に描き直したものです。実在の車種ではありません。整備の画面の部品の絵は、このアプリのために作ったものです。")
        Open("元の 3D モデル", MODEL_URL)
        Open("CC BY 4.0", CC_URL)

        Heading("地図")
        Body("地図のデータは OpenStreetMap の協力者のもの（ODbL）で、OpenMapTiles の形式のものを OpenFreeMap から読み込みます。描くのに MapLibre Native（BSD 2-Clause）を使います。")
        Open("© OpenStreetMap contributors", "https://www.openstreetmap.org/copyright")
        Open("OpenMapTiles", "https://openmaptiles.org/")
        Open("OpenFreeMap", "https://openfreemap.org/")
        Open("MapLibre Native", "https://github.com/maplibre/maplibre-native/blob/main/LICENSE.md")

        Heading("写真の読み取り")
        Body("Google の ML Kit（日本語の文字認識）を使います。")
        Open("ML Kit の規約", "https://developers.google.com/ml-kit/terms")

        Heading("ライブラリ")
        Body("AndroidX（Jetpack Compose・Room・WorkManager・CameraX など）と Kotlin のライブラリは Apache License 2.0 です。")
        Open("Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0")

        Heading("書体")
        FontText("M PLUS 1p（文字）", "licenses/mplus1p-OFL.txt")
        FontText("Overpass（数字）", "licenses/overpass-OFL.txt")
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = textStyle(14, line = 1.65f), color = CarTheme.colors.sub, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
}

@Composable
private fun Open(label: String, url: String) {
    val context = LocalContext.current
    LinkLine(R.drawable.ic_open, label, null) { openLink(context, url) }
}

@Composable
private fun FontText(label: String, path: String) {
    val c = CarTheme.colors
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    LinkLine(R.drawable.ic_book, label, "SIL Open Font License 1.1", go = if (open) R.drawable.ic_up else R.drawable.ic_go) { open = !open }
    if (open) {
        val text = remember { context.assets.open(path).bufferedReader().use { it.readText() } }
        Column {
            Text(text, style = textStyle(12, line = 1.6f), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp))
            HorizontalDivider(color = c.track)
        }
    }
}
