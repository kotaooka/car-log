package io.github.kotaooka.carlog.ui.scan

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import io.github.kotaooka.carlog.CarLogApp
import io.github.kotaooka.carlog.R
import io.github.kotaooka.carlog.domain.Zoom
import io.github.kotaooka.carlog.domain.receipt.TextLine
import io.github.kotaooka.carlog.ui.components.PrimaryButton
import io.github.kotaooka.carlog.ui.components.SecondaryButton
import io.github.kotaooka.carlog.ui.home.Glyph
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.capped
import io.github.kotaooka.carlog.ui.theme.numStyle
import io.github.kotaooka.carlog.ui.theme.textStyle
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private const val LONG_SIDE = 2400

private val Shade = Color(0xFF101719)
private val Light = Color(0xFFF4F8F8)

enum class ScanTarget(val title: String, val hint: String, val failure: String) {
    RECEIPT("給油を撮る", "レシート全体を枠に入れてください", "給油量も金額も見つかりませんでした。明るい所で、文字がはっきり写るように撮ってください"),
    METER("メーターを撮る", "総走行距離（ODO）の数字を枠に入れてください", "総走行距離の数字が見つかりませんでした。反射を避けて、数字を大きく写してください"),
}

private sealed interface Stage {
    data object Aim : Stage
    data object Shoot : Stage
    data class Work(val photo: Bitmap?) : Stage
    data class Failed(val photo: Bitmap?, val text: String) : Stage
}

@Composable
fun CameraScreen(target: ScanTarget, onClose: () -> Unit, onManual: () -> Unit, given: Uri? = null, onGiven: () -> Unit = {}, onRead: (Bitmap, List<TextLine>) -> Boolean) {
    val context = LocalContext.current
    val settings = (context.applicationContext as CarLogApp).repository.settings
    var told by rememberSaveable { mutableStateOf(settings.scanNoticeSeen) }
    BackHandler(onBack = onClose)
    if (!told) {
        Notice(
            shared = given != null,
            onAgree = {
                settings.scanNoticeSeen = true
                told = true
            },
            onManual = onManual, onClose = onClose,
        )
        return
    }
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf(given != null) }
    var stage by remember { mutableStateOf<Stage>(Stage.Aim) }
    var granted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val zoom = rememberSaveable { mutableFloatStateOf(1f) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        refused = !it
    }
    LaunchedEffect(waiting, stage) { if (!waiting && stage == Stage.Aim && !granted && !refused) ask.launch(Manifest.permission.CAMERA) }
    LifecycleResumeEffect(Unit) {
        granted = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }

    fun read(first: Stage, done: () -> Unit = {}, load: suspend () -> Bitmap) {
        if (stage is Stage.Work || stage == Stage.Shoot) return
        stage = first
        scope.launch {
            var photo: Bitmap? = null
            stage = try {
                photo = load()
                stage = Stage.Work(photo)
                if (onRead(photo, recognize(photo))) {
                    done()
                    return@launch
                }
                Stage.Failed(photo, target.failure)
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                Stage.Failed(null, "写真が大きすぎて読めませんでした。もう一度撮るか、別の写真を選んでください")
            } catch (e: Exception) {
                Stage.Failed(photo, "写真を読めませんでした。もう一度撮るか、別の写真を選んでください")
            }
            done()
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) read(Stage.Work(null)) { withContext(Dispatchers.IO) { decode(context, uri) } }
    }
    val choose = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LaunchedEffect(Unit) {
        if (given != null) {
            read(Stage.Work(null), onGiven) { withContext(Dispatchers.IO) { decode(context, given) } }
            waiting = false
        }
    }

    DarkScreen(stage !is Stage.Failed && granted)
    Box(Modifier.fillMaxSize().background(Shade)) {
        when (val s = stage) {
            Stage.Aim, Stage.Shoot -> if (waiting) {
                Working(null)
            } else if (granted) {
                Finder(target, zoom, s == Stage.Shoot, { shot -> read(Stage.Shoot) { shot() } }, choose, onManual, onClose)
            } else {
                Blocked(refused, { ask.launch(Manifest.permission.CAMERA) }, choose, onManual, onClose)
            }
            is Stage.Work -> Working(s.photo)
            is Stage.Failed -> Failure(s, { stage = Stage.Aim }, choose, onManual, onClose)
        }
    }
}

@Composable
private fun DarkScreen(on: Boolean) {
    val view = LocalView.current
    val light = !CarTheme.colors.dark
    DisposableEffect(on, light) {
        val bars = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = light && !on
        bars?.isAppearanceLightNavigationBars = light && !on
        onDispose {
            bars?.isAppearanceLightStatusBars = light
            bars?.isAppearanceLightNavigationBars = light
        }
    }
}

private fun decode(context: android.content.Context, uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val long = maxOf(info.size.width, info.size.height)
        if (long > LONG_SIDE) decoder.setTargetSize(info.size.width * LONG_SIDE / long, info.size.height * LONG_SIDE / long)
    }

private suspend fun recognize(photo: Bitmap): List<TextLine> {
    val reader = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    try {
        val text = suspendCancellableCoroutine { wait ->
            reader.process(InputImage.fromBitmap(photo, 0))
                .addOnSuccessListener { wait.resume(it) }
                .addOnFailureListener { wait.resumeWithException(it) }
        }
        return text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
            line.boundingBox?.let { TextLine(line.text, it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
        }
    } finally {
        reader.close()
    }
}

private suspend fun ImageCapture.shoot(context: android.content.Context): Bitmap = suspendCancellableCoroutine { wait ->
    takePicture(
        Dispatchers.Default.asExecutor(),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val result = runCatching {
                    image.use {
                        val raw = it.toBitmap()
                        val turn = it.imageInfo.rotationDegrees
                        if (turn == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(turn.toFloat()) }, true)
                    }
                }
                result.fold({ bitmap -> wait.resume(bitmap) }, { e -> wait.resumeWithException(e) })
            }

            override fun onError(exception: ImageCaptureException) = wait.resumeWithException(exception)
        },
    )
}

@Composable
private fun Finder(target: ScanTarget, zoom: MutableFloatState, shooting: Boolean, onShot: (suspend () -> Bitmap) -> Unit, onPick: () -> Unit, onManual: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var broken by remember { mutableStateOf(false) }
    var light by remember { mutableStateOf(false) }
    val capture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setResolutionSelector(
            ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(Size(LONG_SIDE, 1800), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build(),
        ).build()
    }
    val scope = rememberCoroutineScope()
    var gliding by remember { mutableStateOf<Job?>(null) }
    val range = camera?.cameraInfo?.zoomState?.value
    val least = range?.minZoomRatio ?: 1f
    val most = range?.maxZoomRatio ?: 1f
    fun zoomTo(value: Float) {
        zoom.floatValue = value.coerceIn(least, most)
        camera?.cameraControl?.setZoomRatio(zoom.floatValue)
    }
    LaunchedEffect(camera) { if (camera != null) zoomTo(zoom.floatValue) }
    DisposableEffect(owner) {
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().apply { setSurfaceProvider { request = it } }
        val future = ProcessCameraProvider.getInstance(context)
        var gone = false
        future.addListener({
            if (gone) return@addListener
            try {
                provider = future.get()
                camera = provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            } catch (e: Exception) {
                broken = true
            }
        }, context.mainExecutor)
        onDispose {
            gone = true
            provider?.unbind(preview, capture)
        }
    }
    Box(
        Modifier.fillMaxSize().pointerInput(camera, shooting) {
            if (camera == null || shooting) return@pointerInput
            detectTransformGestures { _, _, factor, _ ->
                if (factor != 1f) {
                    gliding?.cancel()
                    zoomTo(Zoom.by(zoom.floatValue, factor, least, most))
                }
            }
        },
    ) {
        request?.let { CameraXViewfinder(it, Modifier.fillMaxSize()) }
        Guide(target)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                DarkRound("閉じる", R.drawable.ic_back, onClose)
                Text(target.title, style = textStyle(18, FontWeight.Bold), color = Light, modifier = Modifier.weight(1f).padding(start = 14.dp))
                if (camera?.cameraInfo?.hasFlashUnit() == true) {
                    DarkRound(if (light) "明かりを消す" else "明かりをつける", R.drawable.ic_flash, {
                        light = !light
                        camera?.cameraControl?.enableTorch(light)
                    }, on = light)
                }
            }
            Spacer(Modifier.weight(1f))
            val steps = remember(least, most) { Zoom.steps(least, most) }
            if (steps.size > 1) {
                ZoomSteps(steps, zoom.floatValue, !shooting, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp)) { to ->
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    gliding?.cancel()
                    gliding = scope.launch { animate(zoom.floatValue, to, animationSpec = tween(260)) { value, _ -> zoomTo(value) } }
                }
            }
            Text(
                if (broken) "カメラを使えません。写真を選ぶか、手で入れてください" else if (shooting) "撮っています。動かさないでください" else target.hint,
                style = textStyle(14, FontWeight.Bold), color = Light, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp).clip(CircleShape).background(Shade.copy(alpha = 0.72f)).padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Side("写真を選ぶ", R.drawable.ic_photo, onPick, Modifier.weight(1f))
                Shutter(camera != null && !shooting) {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onShot { capture.shoot(context) }
                }
                Side("手で入れる", R.drawable.ic_pen, onManual, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Guide(target: ScanTarget) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width * if (target == ScanTarget.RECEIPT) 0.78f else 0.86f
        val h = if (target == ScanTarget.RECEIPT) size.height * 0.52f else size.height * 0.16f
        val left = (size.width - w) / 2
        val top = (size.height * 0.46f - h / 2).coerceAtLeast(0f)
        drawRect(Brush.verticalGradient(0f to Shade.copy(alpha = 0.7f), 0.14f to Color.Transparent, 0.68f to Color.Transparent, 1f to Shade.copy(alpha = 0.85f)))
        val arm = 30.dp.toPx()
        val r = 14.dp.toPx()
        for (sx in listOf(1f, -1f)) for (sy in listOf(1f, -1f)) {
            val x = if (sx > 0) left else left + w
            val y = if (sy > 0) top else top + h
            val path = Path().apply {
                moveTo(x, y + sy * arm)
                lineTo(x, y + sy * r)
                quadraticTo(x, y, x + sx * r, y)
                lineTo(x + sx * arm, y)
            }
            drawPath(path, Light, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun ZoomSteps(steps: List<Float>, now: Float, enabled: Boolean, modifier: Modifier, onStep: (Float) -> Unit) {
    val chosen = Zoom.chosen(now, steps)
    Row(modifier.clip(CircleShape).background(Shade.copy(alpha = 0.6f)).padding(horizontal = 4.dp).selectableGroup()) {
        steps.forEach { step ->
            val on = step == chosen
            Box(
                Modifier.size(52.dp, 48.dp).selectable(on, remember { MutableInteractionSource() }, indication = null, enabled = enabled, role = Role.RadioButton) { onStep(step) }
                    .semantics {
                        contentDescription = "${Zoom.label(step)} 倍"
                        if (on) stateDescription = "今は ${Zoom.label(now)} 倍"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.height(36.dp).widthIn(min = 44.dp).clip(CircleShape).background(if (on) Light else Color.Transparent).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text("${Zoom.label(if (on) now else step)}×", style = numStyle(16).capped(1.2f), color = if (on) Shade else Light, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
    }
}

@Composable
private fun Shutter(enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, tween(120), label = "shutter")
    Box(
        Modifier.size(80.dp).border(4.dp, Light.copy(alpha = if (enabled) 1f else 0.4f), CircleShape)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "撮る" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(62.dp).graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(CircleShape).background(Light.copy(alpha = if (enabled) 1f else 0.4f)),
        )
    }
}

@Composable
private fun Side(label: String, icon: Int, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Glyph(icon, 26.dp, Light)
        Text(label, style = textStyle(13, FontWeight.Bold), color = Light, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DarkRound(label: String, icon: Int, onClick: () -> Unit, on: Boolean = false) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(if (on) Light else Shade.copy(alpha = 0.6f)).border(1.dp, Light.copy(alpha = 0.35f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Glyph(icon, 24.dp, if (on) Shade else Light) }
}

@Composable
private fun Working(photo: Bitmap?) {
    val sweep by rememberInfiniteTransition(label = "read").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "read")
    Box(Modifier.fillMaxSize()) {
        if (photo != null) {
            Image(photo.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit, alpha = 0.75f)
        }
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height * (0.12f + 0.7f * sweep)
            val half = 46.dp.toPx()
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Light.copy(alpha = 0.32f), Color.Transparent), y - half, y + half),
                Offset(0f, y - half), androidx.compose.ui.geometry.Size(size.width, half * 2),
            )
        }
        Text(
            "読み取っています", style = textStyle(16, FontWeight.Bold), color = Light,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 56.dp).clip(CircleShape).background(Shade.copy(alpha = 0.8f))
                .padding(horizontal = 20.dp, vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun Failure(stage: Stage.Failed, onAgain: () -> Unit, onPick: () -> Unit, onManual: () -> Unit, onClose: () -> Unit) {
    Sheet("読み取れませんでした", stage.text, onClose, stage.photo) {
        PrimaryButton("撮り直す", onAgain, Modifier.fillMaxWidth())
        SecondaryButton("別の写真を選ぶ", onPick, Modifier.fillMaxWidth())
        SecondaryButton("手で入れる", onManual, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Blocked(refused: Boolean, onAsk: () -> Unit, onPick: () -> Unit, onManual: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    Sheet(
        "カメラを使えるようにしてください", "撮った写真は端末の中で読み取り、保存しません。写真を選ぶか、手で入れることもできます", onClose, null,
    ) {
        if (refused) {
            PrimaryButton("端末の設定を開く", {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }, Modifier.fillMaxWidth())
        } else {
            PrimaryButton("カメラを許可する", onAsk, Modifier.fillMaxWidth())
        }
        SecondaryButton("写真を選ぶ", onPick, Modifier.fillMaxWidth())
        SecondaryButton("手で入れる", onManual, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Notice(shared: Boolean, onAgree: () -> Unit, onManual: () -> Unit, onClose: () -> Unit) {
    Sheet(
        "写真の読み取りについて",
        "写真は端末の中で読み取ります。写真と読み取った内容は、外へ送らず、保存もしません。\n\n読み取りには Google の ML Kit を使います。ML Kit は、端末の機種・アプリの版・処理にかかった時間などを Google に送ることがあります。送りたくないときは「手で入れる」を使ってください。",
        onClose, null,
    ) {
        PrimaryButton(if (shared) "分かりました。読み取る" else "分かりました。撮る", onAgree, Modifier.fillMaxWidth())
        SecondaryButton("手で入れる", onManual, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Sheet(title: String, text: String, onClose: () -> Unit, photo: Bitmap?, actions: @Composable () -> Unit) {
    val c = CarTheme.colors
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        io.github.kotaooka.carlog.ui.components.RoundButton("閉じる", onClose) { Glyph(R.drawable.ic_back) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 4.dp), verticalArrangement = Arrangement.Center) {
            if (photo != null) {
                Image(
                    photo.asImageBitmap(), contentDescription = "撮った写真", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp).height(220.dp).clip(RoundedCornerShape(22.dp)),
                )
            } else {
                Box(Modifier.padding(bottom = 18.dp, top = 12.dp)) { Glyph(R.drawable.ic_fuel_camera, 52.dp, c.accent) }
            }
            Text(title, style = textStyle(24, FontWeight.Bold, 1.35f), color = c.ink, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text(text, style = textStyle(15, line = 1.7f), color = c.sub, modifier = Modifier.padding(top = 10.dp, bottom = 20.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { actions() }
    }
}
