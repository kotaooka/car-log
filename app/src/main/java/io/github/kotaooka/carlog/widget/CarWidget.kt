package io.github.kotaooka.carlog.widget

import io.github.kotaooka.carlog.ui.care.CarLine
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.Opens
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.domain.AppColor
import io.github.kotaooka.carlog.domain.CarPhoto
import io.github.kotaooka.carlog.domain.Due
import io.github.kotaooka.carlog.domain.MaintenanceDue
import io.github.kotaooka.carlog.domain.Odometer
import io.github.kotaooka.carlog.domain.OdometerEstimate
import io.github.kotaooka.carlog.domain.Range
import io.github.kotaooka.carlog.domain.RangeEstimate
import io.github.kotaooka.carlog.ui.Fmt
import io.github.kotaooka.carlog.ui.items.remainingText
import io.github.kotaooka.carlog.ui.theme.CarColors
import io.github.kotaooka.carlog.ui.theme.carColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

private class WidgetFacts(val odometer: Odometer?, val due: Due?, val range: Range?)

class CarWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = redraw(context)

    private fun redraw(context: Context) {
        val wait = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                refresh(context.applicationContext)
            } finally {
                wait.finish()
            }
        }
    }

    companion object {
        private const val CAR_WIDTH = 520
        private const val LINE_HEIGHT = 260
        private const val PHOTO_HEIGHT = 390
        private const val PHOTO_ROUND = 44f
        private const val SETTLE_MS = 800L
        private const val WIDE_DP = 240
        private const val SHORT_DP = 210
        private const val TALL_DP = 150
        private var cars: Triple<Pair<AppColor, CarPhoto?>, Bitmap, Bitmap>? = null
        private val lock = Mutex()

        fun name(context: Context) = ComponentName(context, CarWidget::class.java)

        private fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context)?.getAppWidgetIds(name(context)) ?: IntArray(0)

        suspend fun watch(context: Context, repo: Repository) {
            combine(
                combine(repo.fuel, repo.records, repo.items) { a, b, c -> listOf(a, b, c) },
                combine(repo.readings, repo.trips) { a, b -> a to b },
                combine(repo.settings.tankLiters, repo.settings.appColor, repo.settings.carPhoto) { a, b, c -> Triple(a, b, c) },
            ) { a, b, c -> Triple(a, b, c) }.collectLatest {
                delay(SETTLE_MS)
                refresh(context)
            }
        }

        suspend fun refresh(context: Context) {
            try {
                draw(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("CarWidget", "redraw failed", e)
            } catch (e: OutOfMemoryError) {
                Log.w("CarWidget", "redraw failed", e)
            }
        }

        private suspend fun draw(context: Context) = lock.withLock {
            val ids = ids(context)
            if (ids.isEmpty()) return@withLock
            val manager = AppWidgetManager.getInstance(context)
            val repo = (context as CarLogApp).repository
            val facts = facts(repo)
            val paint = repo.settings.appColor.value
            val photo = repo.settings.carPhoto.value
            val colors = paint.let { carColors(false, it) to carColors(true, it) }
            val (_, day, night) = cars?.takeIf { it.first == paint to photo }
                ?: (photo?.let { photo(context, it) }?.let { Triple(paint to photo, it, it) }
                    ?: Triple(paint to photo, car(colors.first), car(colors.second))).also { if (photo == null || it.second === it.third) cars = it }
            ids.forEach { id ->
                val views = if (Build.VERSION.SDK_INT >= 31) {
                    RemoteViews(
                        mapOf(
                            SizeF(110f, 100f) to views(context, R.layout.widget_small, facts, day, night, colors),
                            SizeF(SHORT_DP.toFloat(), 100f) to views(context, R.layout.widget_short, facts, day, night, colors),
                            SizeF(SHORT_DP.toFloat(), TALL_DP.toFloat()) to views(context, R.layout.widget_small, facts, day, night, colors),
                            SizeF(WIDE_DP.toFloat(), TALL_DP.toFloat()) to views(context, R.layout.widget_wide, facts, day, night, colors),
                        ),
                    )
                } else {
                    val size = manager.getAppWidgetOptions(id)
                    val width = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDE_DP)
                    val tall = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, TALL_DP) >= TALL_DP
                    views(context, if (tall && width >= WIDE_DP) R.layout.widget_wide else if (!tall && width >= SHORT_DP) R.layout.widget_short else R.layout.widget_small, facts, day, night, colors)
                }
                manager.updateAppWidget(id, views)
            }
        }

        private suspend fun facts(repo: Repository): WidgetFacts {
            val odometer = OdometerEstimate.of(repo.readings.first(), repo.trips.first())
            val records = repo.records.first()
            val today = LocalDate.now()
            val due = MaintenanceDue.sortForHome(repo.items.first().map { MaintenanceDue.compute(it, records, today, odometer?.km) }).firstOrNull { it.recorded }
            return WidgetFacts(odometer, due, RangeEstimate.of(repo.settings.tankLiters.value, repo.fuel.first(), odometer?.km))
        }

        private fun views(context: Context, layout: Int, f: WidgetFacts, day: Bitmap, night: Bitmap, colors: Pair<CarColors, CarColors>) = RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.widget_km, f.odometer?.let { Fmt.km(it.km) } ?: "未登録")
            setViewVisibility(R.id.widget_km_unit, if (f.odometer == null) View.GONE else View.VISIBLE)
            setTextViewText(R.id.widget_km_note, if (f.odometer?.estimated == true) "推定の総走行距離" else "総走行距離")
            val due = f.due
            val warn = due != null && (due.warn || due.overdue)
            setImageViewResource(R.id.widget_due_icon, if (warn) R.drawable.widget_warn else R.drawable.widget_wrench)
            setTextViewText(R.id.widget_due, due?.let { d -> d.item.name + (if (layout == R.layout.widget_wide) " " else "\n") + remainingText(d).let { (a, b) -> "$a $b".trim() } } ?: "整備の前回が未記録です")
            if (layout != R.layout.widget_small) {
                setViewVisibility(R.id.widget_range, if (f.range == null) View.GONE else View.VISIBLE)
                f.range?.let { setTextViewText(R.id.widget_range, "あと約 ${Fmt.km(it.km)} km 走れます") }
                setOnClickPendingIntent(R.id.widget_scan, tap(context, Open.Scan))
            }
            if (Build.VERSION.SDK_INT >= 31) {
                setIcon(R.id.widget_car, "setImageIcon", Icon.createWithBitmap(day), Icon.createWithBitmap(night))
            } else {
                val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                setImageViewBitmap(R.id.widget_car, if (dark) night else day)
            }
            if (layout != R.layout.widget_small && Build.VERSION.SDK_INT >= 31) {
                val (light, dark) = colors
                setColorStateList(R.id.widget_scan, "setBackgroundTintList", tint(light.fill), tint(dark.fill))
                setColorStateList(R.id.widget_scan, "setImageTintList", tint(light.onFill), tint(dark.onFill))
            }
            setOnClickPendingIntent(android.R.id.background, tap(context, Open.Home))
            setOnClickPendingIntent(R.id.widget_due_row, tap(context, Open.Care(due?.item?.id)))
        }

        private fun tint(color: Color) = ColorStateList.valueOf(color.toArgb())

        private fun tap(context: Context, open: Open): PendingIntent = Opens.pending(context, open)

        private suspend fun photo(context: Context, photo: CarPhoto): Bitmap? {
            val whole = (context as CarLogApp).carPhotos.load(photo) ?: return null
            val at = photo.place.on(whole.width, whole.height, CAR_WIDTH.toFloat(), PHOTO_HEIGHT.toFloat())
            val top = maxOf(0f, at.top)
            val bottom = minOf(PHOTO_HEIGHT.toFloat(), at.top + at.height)
            val out = createBitmap(CAR_WIDTH, (bottom - top).toInt().coerceAtLeast(1))
            val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(whole.scale(at.width.toInt().coerceAtLeast(1), at.height.toInt().coerceAtLeast(1)), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    .apply { setLocalMatrix(Matrix().apply { setTranslate(at.left, at.top - top) }) }
            }
            Canvas(out).drawRoundRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), PHOTO_ROUND, PHOTO_ROUND, pen)
            return out
        }

        private fun car(colors: CarColors): Bitmap {
            val out = createBitmap(CAR_WIDTH, LINE_HEIGHT)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out.asImageBitmap()), Size(CAR_WIDTH.toFloat(), LINE_HEIGHT.toFloat())) {
                withTransform({
                    translate(CAR_WIDTH / 2f, LINE_HEIGHT / 2f)
                    rotate(-90f, Offset.Zero)
                }) { CarLine().draw(this, colors) }
            }
            return out
        }
    }
}
