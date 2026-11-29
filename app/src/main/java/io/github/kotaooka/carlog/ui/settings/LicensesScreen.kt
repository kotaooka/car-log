package io.github.kotaooka.carlog.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val c = CarTheme.colors
    val context = LocalContext.current
    val texts = remember {
        listOf(
            "Chakra Petch（数字の書体）" to "licenses/chakra-petch-OFL.txt",
            "DSEG7 Classic（表示窓の書体）" to "licenses/dseg-OFL.txt",
        ).map { (title, path) -> title to context.assets.open(path).bufferedReader().use { it.readText() } }
    }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("ライセンス", onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("car-log", style = MaterialTheme.typography.titleMedium, color = c.ink)
            Text("MIT License　Copyright (c) 2026 kotaooka", style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(bottom = 16.dp))
            Text("Jetpack Compose・Room・WorkManager などの AndroidX と Kotlin のライブラリは Apache License 2.0 です。", style = MaterialTheme.typography.bodyMedium, color = c.sub, modifier = Modifier.padding(bottom = 16.dp))
            texts.forEach { (title, body) ->
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.ink)
                Text(body, style = MaterialTheme.typography.bodySmall, color = c.sub, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
            }
        }
    }
}
