package io.github.kotaooka.carlog.ui.fuel

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Input
import io.github.kotaooka.carlog.domain.receipt.OdometerParser
import io.github.kotaooka.carlog.ui.AppData
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.components.FormPage
import io.github.kotaooka.carlog.ui.components.Group
import io.github.kotaooka.carlog.ui.components.InputLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.scan.CameraScreen
import io.github.kotaooka.carlog.ui.scan.ScanTarget
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle

@Composable
fun MeterScreen(data: AppData, onSave: (Int) -> Unit, onClose: () -> Unit) {
    val c = CarTheme.colors
    var text by rememberSaveable { mutableStateOf(data.odometer?.let { Fmt.km(it.km) } ?: "") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var unsure by rememberSaveable { mutableStateOf(false) }
    var shooting by rememberSaveable { mutableStateOf(false) }
    val km = Input.wholeNumber(text)
    if (shooting) {
        CameraScreen(ScanTarget.METER, { shooting = false }, { shooting = false }) { _, lines ->
            val read = OdometerParser.parse(lines, data.odometer?.km)
            if (read != null) {
                text = Fmt.km(read.value)
                unsure = !read.sure
                shooting = false
            }
            read != null
        }
        return
    }
    val now = data.odometer
    FormPage("メーターの値", onClose, bottom = {
        PrimaryButton("この値にする", {
            tried = true
            if (km != null) {
                onSave(km)
                onClose()
            }
        }, Modifier.fillMaxWidth())
    }) {
        Text(
            "車のメーターに出ている総走行距離（ODO）を入れます。走行を記録すると、この値に走った距離を足していきます。",
            style = textStyle(14, line = 1.65f), color = c.sub, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        )
        Group(Modifier.padding(top = 10.dp)) {
            InputLine(
                "総走行距離", text,
                {
                    text = it.filter { ch -> ch.isDigit() || ch == ',' }
                    unsure = false
                },
                "km",
                hint = if (now?.estimated == true) "今は推定の値です" else null,
                warning = when {
                    unsure -> "自信がありません。メーターと見比べてください"
                    km != null && now != null && km < now.km -> "${if (now.estimated) "推定" else "前回"}の ${Fmt.km(now.km)} km より小さい値です。合っているか確かめてください"
                    else -> null
                },
                error = if (tried && km == null) "数字で入れてください（例：48,746）" else null,
            )
        }
        SecondaryButton("メーターを撮って入れる", { shooting = true }, Modifier.fillMaxWidth().padding(top = 18.dp), icon = R.drawable.ic_gauge)
    }
}
