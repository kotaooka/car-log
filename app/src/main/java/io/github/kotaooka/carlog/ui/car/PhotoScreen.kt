package io.github.kotaooka.carlog.ui.car

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.domain.CarPhoto
import io.github.kotaooka.carlog.domain.PhotoPlace
import io.github.kotaooka.carlog.domain.Zoom
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.components.TopBar
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.math.roundToInt

object PhotoFrame {
    var height by mutableFloatStateOf(0f)
}

private object Shown {
    var last: Pair<String, ImageBitmap>? = null

    fun of(photo: CarPhoto?): ImageBitmap? = last?.takeIf { it.first == photo?.file }?.second
}

private fun Bitmap.shown(): ImageBitmap = (copy(Bitmap.Config.HARDWARE, false) ?: this).asImageBitmap()

@Composable
fun rememberCarPhoto(photo: CarPhoto?): State<ImageBitmap?> {
    val photos = (LocalContext.current.applicationContext as CarLogApp).carPhotos
    return produceState(Shown.of(photo), photo?.file) {
        value = Shown.of(photo) ?: photo?.let { p ->
            try {
                photos.load(p)?.shown()?.also { Shown.last = p.file to it }
            } catch (e: OutOfMemoryError) {
                null
            }
        }
    }
}

@Composable
fun CarPicture(image: ImageBitmap, place: PhotoPlace, modifier: Modifier = Modifier) {
    val bg = CarTheme.colors.bg
    Canvas(modifier.clipToBounds()) {
        val at = place.on(image.width, image.height, size.width, size.height)
        drawImage(
            image, dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()), dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
            filterQuality = FilterQuality.High,
        )
        val top = maxOf(0f, at.top)
        val bottom = minOf(size.height, at.top + at.height)
        val fade = (bottom - top) * 0.27f
        drawRect(Brush.verticalGradient(FADE, top - 1f, top + fade), size = size.copy(height = top + fade), colorFilter = ColorFilter.tint(bg))
        drawRect(
            Brush.verticalGradient(FADE.reversed(), bottom - fade, bottom + 1f), topLeft = Offset(0f, bottom - fade),
            size = size.copy(height = size.height - bottom + fade), colorFilter = ColorFilter.tint(bg),
        )
    }
}

private val FADE = List(9) { i -> Color.Black.copy(alpha = (i / 8f).let { 1f - it * it * (3 - 2 * it) }) }

private val PlaceSaver = listSaver<PhotoPlace, Float>({ listOf(it.x, it.y, it.zoom) }, { PhotoPlace(it[0], it[1], it[2]) })

@Composable
fun PhotoScreen(photo: CarPhoto?, tell: (String) -> Unit, onBack: () -> Unit) {
    val c = CarTheme.colors
    val photos = (LocalContext.current.applicationContext as CarLogApp).carPhotos
    val scope = rememberCoroutineScope()
    val start = remember { photo }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var place by rememberSaveable(stateSaver = PlaceSaver) { mutableStateOf(start?.place ?: PhotoPlace()) }
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember { mutableStateOf(start != null || picked != null || wanted != null) }
    var busy by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            loading = true
            wanted = uri.toString()
        } else if (start == null && picked == null && wanted == null) leaving = true
    }
    val choose = { if (!busy) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    LaunchedEffect(Unit) {
        if (start == null && picked == null && wanted == null && !asked) {
            asked = true
            choose()
        }
    }
    LaunchedEffect(leaving) {
        if (leaving) {
            owner.lifecycle.withResumed { }
            onBack()
        }
    }
    suspend fun open(read: suspend () -> Bitmap?): Boolean {
        val next = try {
            read()?.let { it to it.shown() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        } ?: return false
        source = next.first
        image = next.second
        return true
    }
    LaunchedEffect(wanted) {
        val failed = "写真を開けませんでした。別の写真を選んでください"
        if (image == null) {
            val last = picked
            if (last != null && !open { photos.read(last.toUri()) }) {
                picked = null
                place = start?.place ?: PhotoPlace()
            }
            if (image == null && start != null && !open { photos.load(start) } && wanted == null) tell(failed)
        }
        val next = wanted
        if (next != null) {
            if (open { photos.read(next.toUri()) }) {
                picked = next
                place = PhotoPlace()
            } else tell(failed)
            wanted = null
        }
        loading = false
    }
    fun finish(failed: String, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                work()
                leaving = true
            } catch (e: IOException) {
                busy = false
                tell(failed)
            }
        }
    }
    fun save() {
        val whole = source ?: return
        finish("写真を保存できませんでした。端末の空き容量を確かめてください") {
            if (picked == null && start != null) photos.move(start.copy(place = place)) else photos.save(whole, place)
        }
    }

    val tall = LocalWindowInfo.current.containerDpSize.height
    val buttons = @Composable {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("この写真を使う", ::save, Modifier.fillMaxWidth(), enabled = !busy && !loading && image != null)
            SecondaryButton(if (image == null) "写真を選ぶ" else "別の写真を選ぶ", choose, Modifier.fillMaxWidth())
            if (start != null) SecondaryButton("写真を外す", { finish("写真を外せませんでした") { photos.clear() } }, Modifier.fillMaxWidth())
        }
    }
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        TopBar("車の写真", onBack)
        val shown = image
        val fixed = tall >= 600.dp
        var box by remember { mutableStateOf(IntSize.Zero) }
        val now by rememberUpdatedState(place)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                if (loading) "写真を読み込んでいます" else if (shown == null) "自分の車の写真を選んでください。" else "指で動かして、車が枠に収まるように合わせてください。2 本の指で広げると大きくなります。",
                style = textStyle(14, line = 1.6f), color = c.sub, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 14.dp),
            )
            if (shown != null) {
                val frame = if (PhotoFrame.height > 0f) PhotoFrame.height.dp else (LocalWindowInfo.current.containerDpSize.width * 0.78f).coerceIn(200.dp, 420.dp)
                Box(
                    Modifier.fillMaxWidth().height(frame.coerceAtMost(tall * 0.5f)).onSizeChanged { box = it }
                        .semantics { contentDescription = "自分の車の写真" }
                        .pointerInput(shown) {
                            detectTransformGestures { _, pan, factor, _ ->
                                if (!loading && !busy) place = now.moved(pan.x, pan.y, factor, shown.width, shown.height, size.width.toFloat(), size.height.toFloat())
                            }
                        },
                ) { CarPicture(shown, place, Modifier.fillMaxSize()) }
                Text("写真の大きさ", style = textStyle(14, FontWeight.Bold), color = c.ink, modifier = Modifier.padding(horizontal = 24.dp).padding(top = 16.dp))
                Slider(
                    place.zoom, { to -> if (box != IntSize.Zero) place = place.moved(0f, 0f, to / place.zoom, shown.width, shown.height, box.width.toFloat(), box.height.toFloat()) },
                    enabled = !loading && !busy, valueRange = 1f..PhotoPlace.MAX_ZOOM,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.track),
                    modifier = Modifier.padding(horizontal = 24.dp).semantics {
                        contentDescription = "写真の大きさ"
                        stateDescription = "${Zoom.label(place.zoom)} 倍"
                    },
                )
            }
            Text(
                "写真は端末の中だけに保存します。外へは送らず、Google のバックアップと「書き出す」のファイルにも入れません。", style = textStyle(13, line = 1.6f), color = c.sub,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
            if (!fixed) buttons()
        }
        if (fixed) buttons()
    }
}
