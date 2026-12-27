package io.github.kotaooka.carlog.ui

import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import io.github.kotaooka.carlog.ui.settings.BackupActions
import io.github.kotaooka.carlog.ui.settings.BackupScreen
import io.github.kotaooka.carlog.ui.home.HomeAlert
import io.github.kotaooka.carlog.notify.Alerts
import io.github.kotaooka.carlog.drive.CarLink
import io.github.kotaooka.carlog.domain.Trouble
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.kotaooka.carlog.Open
import io.github.kotaooka.carlog.domain.InsightKind
import io.github.kotaooka.carlog.domain.model.MaintenanceRecord
import io.github.kotaooka.carlog.drive.TripService
import io.github.kotaooka.carlog.notify.DueNotifications
import io.github.kotaooka.carlog.ui.car.ColorScreen
import io.github.kotaooka.carlog.ui.car.PhotoScreen
import io.github.kotaooka.carlog.ui.care.CareActions
import io.github.kotaooka.carlog.ui.care.CareScreen
import io.github.kotaooka.carlog.ui.charts.ChartsScreen
import io.github.kotaooka.carlog.ui.drive.CarLinkScreen
import io.github.kotaooka.carlog.ui.drive.RoadsScreen
import io.github.kotaooka.carlog.ui.drive.TripScreen
import io.github.kotaooka.carlog.ui.fuel.FuelEditScreen
import io.github.kotaooka.carlog.ui.fuel.MeterScreen
import io.github.kotaooka.carlog.ui.home.HomeActions
import io.github.kotaooka.carlog.ui.home.HomeScreen
import io.github.kotaooka.carlog.ui.home.insights
import io.github.kotaooka.carlog.ui.items.ItemEditScreen
import io.github.kotaooka.carlog.ui.items.ItemsScreen
import io.github.kotaooka.carlog.ui.maintenance.MaintenanceEditScreen
import io.github.kotaooka.carlog.ui.settings.LicensesScreen
import io.github.kotaooka.carlog.ui.settings.SettingsActions
import io.github.kotaooka.carlog.ui.settings.SettingsScreen
import io.github.kotaooka.carlog.ui.theme.CarTheme
import io.github.kotaooka.carlog.ui.theme.LocalAppColor
import io.github.kotaooka.carlog.ui.theme.textStyle
import io.github.kotaooka.carlog.ui.welcome.WelcomeScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import io.github.kotaooka.carlog.domain.model.WashKind
import io.github.kotaooka.carlog.ui.wash.WashEditScreen
import io.github.kotaooka.carlog.ui.wash.WashKindScreen
import io.github.kotaooka.carlog.ui.wash.WashScreen
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable

private const val LOOK_AGAIN_MS = 10_000L
private val idArgument = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L })

private fun NavBackStackEntry.id(name: String = "id"): Long? = arguments?.getLong(name)?.takeIf { it > 0 }

@Composable
fun AppNav(vm: CarViewModel) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by vm.data.collectAsStateWithLifecycle()
    val live by TripService.live.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val pending by vm.pendingImport.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var linkNext by rememberSaveable { mutableStateOf(false) }
    val read by vm.readInsights.collectAsStateWithLifecycle()
    val open by vm.open.collectAsStateWithLifecycle()
    var park by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val c = CarTheme.colors

    LaunchedEffect(message) {
        message?.let {
            vm.message.value = null
            scope.launch { snackbar.showSnackbar(it) }
        }
    }
    val tell = { text: String ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
        Unit
    }
    val startTrip = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            TripService.connected(context, TripService.MANUAL)
        } else {
            tell("位置情報の「正確」を許可すると、記録できます")
        }
    }
    val settings = vm.repository.settings
    val askNotice = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { DueNotifications.check(context.applicationContext) }
    }
    fun askOnce() {
        if (Build.VERSION.SDK_INT < 33 || settings.notificationAsked || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        settings.notificationAsked = true
        askNotice.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    fun go(route: String) {
        if (nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) nav.navigate(route) { launchSingleTop = true }
    }
    fun back() {
        if (nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED && nav.previousBackStackEntry != null) nav.popBackStack()
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        if (data.loaded && !data.welcomed) {
            WelcomeScreen(
                data, vm::setAppColor,
                onCar = { name, km, tank ->
                    vm.setCarName(name)
                    if (km != null) vm.addReading(km)
                    vm.setTankLiters(tank)
                },
                onMap = { map, places ->
                    vm.setMapOn(map)
                    vm.setPlacesOn(places)
                },
                onDone = { link ->
                    linkNext = link
                    vm.setWelcomed()
                },
            )
        } else if (data.loaded) {
            NavHost(
                nav, "home",
                enterTransition = { slideInVertically(tween(420, easing = StopEasing)) { it / 9 } + fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = { slideOutVertically(tween(260)) { it / 9 } + fadeOut(tween(180)) },
            ) {
                composable("home") { entry ->
                    val actions = remember {
                        HomeActions(
                            scan = { go("fuel?id=-1&camera=true") },
                            fuel = { go("fuel?id=$it&camera=false") },
                            record = { go("maintenance?id=$it&item=-1") },
                            care = { go("care?id=${it ?: -1}") },
                            item = { go("item?id=$it") },
                            trip = { go("trip?id=$it") },
                            charts = { go("charts") },
                            roads = { go("roads") },
                            insight = {
                                vm.setInsightsRead(setOf(it.key), insights(vm.data.value).map { i -> i.key }.toSet())
                                go(if (it.kind == InsightKind.CARE_SOON) "care?id=${it.itemId}" else if (it.kind == InsightKind.METER) "meter" else "charts")
                            },
                            guide = { spot ->
                                val at = "${spot.lat},${spot.lon}"
                                val place = "geo:$at?q=$at(${Uri.encode("停めた場所")})".toUri()
                                if (runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, place).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) tell("地図アプリがありません")
                            },
                            items = { go("items") },
                            settings = { go("settings") },
                            meter = { go("meter") },
                            wash = { go("wash") },
                            photo = { go("photo") },
                            startTrip = {
                                startTrip.launch(
                                    listOfNotNull(
                                        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                                        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null,
                                    ).toTypedArray(),
                                )
                            },
                            stopTrip = { TripService.stop(context) },
                            tell = tell,
                        )
                    }
                    val photo by vm.photo.collectAsStateWithLifecycle()
                    val backup by vm.backup.collectAsStateWithLifecycle()
                    var trouble by remember { mutableStateOf<Trouble?>(null) }
                    LaunchedEffect(live != null) {
                        entry.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            while (true) {
                                trouble = CarLink(context).trouble()
                                if (trouble == null) Alerts.clear(context, Alerts.RECORD)
                                delay(LOOK_AGAIN_MS)
                            }
                        }
                    }
                    val alert = trouble?.let { HomeAlert(it.title) { go("car") } } ?: backup?.problem?.let { HomeAlert(it.title) { go("backup") } }
                    HomeScreen(data, photo, vm::path, live, alert, read, park, { park = false }, actions)
                }
                composable("care?id={id}", idArgument) { entry ->
                    CareScreen(
                        data, entry.id(),
                        CareActions(
                            back = ::back,
                            record = { due ->
                                val odometer = data.odometer
                                if (odometer == null) go("maintenance?id=-1&item=${due.item.id}") else if (!saving) {
                                    saving = true
                                    val record = MaintenanceRecord(0, data.today, odometer.km, 0, "", listOf(due.item.id))
                                    vm.saveRecord(record, !odometer.estimated) { id ->
                                        saving = false
                                        scope.launch {
                                            snackbar.currentSnackbarData?.dismiss()
                                            val result = snackbar.showSnackbar("${due.item.name}を記録しました", "元に戻す", duration = SnackbarDuration.Long)
                                            if (result == SnackbarResult.ActionPerformed) vm.deleteRecord(id) else askOnce()
                                        }
                                    }
                                }
                            },
                            detail = { go("maintenance?id=$it&item=-1") },
                            write = { go("maintenance?id=-1&item=-1") },
                            item = { go("item?id=$it") },
                            add = { go("item?id=-1") },
                            wash = { go("wash") },
                        ),
                    )
                }
                composable("wash") { WashScreen(data, { go("washrecord?id=-1") }, { go("washrecord?id=$it") }, { go("washkind?id=$it") }, { go("washkind?id=-1") }, ::back) }
                composable("washrecord?id={id}", idArgument) { entry ->
                    WashEditScreen(
                        data, entry.id(),
                        onAddKind = { name, then -> vm.saveWashKind(WashKind(0, name, null, data.wash.nextOrder), then) },
                        onSave = {
                            if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                                vm.saveWash(it)
                                tell("洗車を保存しました")
                            }
                        },
                        onDelete = {
                            vm.deleteWash(it)
                            tell("洗車の記録を削除しました")
                        },
                        onClose = ::back,
                    )
                }
                composable("washkind?id={id}", idArgument) { entry ->
                    val noticesOff = (Build.VERSION.SDK_INT < 33 || settings.notificationAsked) && !NotificationManagerCompat.from(context).areNotificationsEnabled()
                    WashKindScreen(
                        data, entry.id(), noticesOff,
                        onSave = {
                            if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                                vm.saveWashKind(it)
                                if (it.intervalMonths != null) askOnce()
                            }
                        },
                        onDelete = { vm.deleteWashKind(it) },
                        onClose = ::back,
                    )
                }
                composable("trip?id={id}", idArgument) { entry ->
                    val trip = data.trips.firstOrNull { it.id == entry.arguments?.getLong("id") }
                    if (trip != null) {
                        TripScreen(data, trip, remember(trip.id) { vm.path(trip.id) }, { spot, name -> vm.namePlace(spot, name) }, {
                            vm.deleteTrip(trip)
                            back()
                        }, ::back)
                    }
                }
                composable("roads") { RoadsScreen(data, vm::roads, { go("trip?id=$it") }, ::back) }
                composable("charts") { ChartsScreen(data, ::back) }
                composable("meter") { MeterScreen(data, { vm.addReading(it) }, ::back) }
                composable("items") { ItemsScreen(data, { go("item?id=$it") }, { go("item?id=-1") }, vm::setIntervalsReviewed, ::back) }
                composable("item?id={id}", idArgument) { entry ->
                    ItemEditScreen(data, entry.id(), { vm.saveItem(it) }, { vm.deleteItem(it) }, ::back)
                }
                composable("car") { CarLinkScreen(::back) }
                composable("backup") {
                    val backup by vm.backup.collectAsStateWithLifecycle()
                    val busy by vm.backingUp.collectAsStateWithLifecycle()
                    val overwriting by vm.overwriting.collectAsStateWithLifecycle()
                    BackupScreen(backup, data.today, busy, overwriting, BackupActions({ uri, all, over -> vm.chooseBackup(uri, all, over) }, vm::keepOldBackup, { vm.setBackupEverything(it) }, { vm.backupNow() }, { vm.stopBackup() }, tell, ::back))
                }
                composable("color") { ColorScreen(LocalAppColor.current, vm::setAppColor, ::back) }
                composable("photo") {
                    val photo by vm.photo.collectAsStateWithLifecycle()
                    PhotoScreen(photo, tell, ::back)
                }
                composable("licenses") { LicensesScreen(::back) }
                composable("settings") {
                    SettingsScreen(
                        data, pending, vm.backup.collectAsStateWithLifecycle().value,
                        SettingsActions(
                            carName = vm::setCarName, tank = vm::setTankLiters, map = vm::setMapOn, places = vm::setPlacesOn,
                            car = { go("car") }, items = { go("items") }, clearTrips = { vm.clearTrips() },
                            export = { uri, paths -> vm.exportTo(uri, paths) }, import = { vm.readImport(it) },
                            confirmImport = { vm.confirmImport() }, cancelImport = { vm.cancelImport() },
                            licenses = { go("licenses") }, color = { go("color") }, backup = { go("backup") }, photo = { go("photo") }, tell = tell, back = ::back,
                        ),
                    )
                }
                composable(
                    "fuel?id={id}&camera={camera}&photo={photo}",
                    idArgument + navArgument("camera") { type = NavType.BoolType; defaultValue = false } +
                        navArgument("photo") { type = NavType.StringType; nullable = true; defaultValue = null },
                ) { entry ->
                    FuelEditScreen(
                        data, entry.id(), entry.arguments?.getBoolean("camera") == true, entry.arguments?.getString("photo")?.toUri(),
                        onSave = { e, measured ->
                            if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                                vm.saveFuel(e, measured)
                                tell("給油を保存しました")
                            }
                        },
                        onDelete = {
                            vm.deleteFuel(it)
                            tell("給油を削除しました")
                        },
                        onClose = ::back,
                    )
                }
                composable("maintenance?id={id}&item={item}", idArgument + navArgument("item") { type = NavType.LongType; defaultValue = -1L }) { entry ->
                    MaintenanceEditScreen(
                        data, entry.id(), entry.id("item"),
                        onSave = { r, measured ->
                            if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) {
                                vm.saveRecord(r, measured)
                                tell("整備を保存しました")
                                askOnce()
                            }
                        },
                        onDelete = {
                            vm.deleteRecord(it)
                            tell("整備を削除しました")
                        },
                        onClose = ::back,
                    )
                }
            }
        }
        if (data.loaded && data.welcomed && linkNext) {
            LaunchedEffect(Unit) {
                nav.currentBackStackEntryFlow.first()
                nav.navigate("car") { launchSingleTop = true }
                linkNext = false
            }
        }
        val wanted = open
        if (data.loaded && data.welcomed && wanted != null) {
            LaunchedEffect(wanted) {
                nav.currentBackStackEntryFlow.first()
                vm.open.value = null
                val here = nav.currentBackStackEntry
                val page = here?.destination?.route?.substringBefore("?")
                when (wanted) {
                    Open.Home -> Unit
                    Open.Scan -> if (page != "fuel" || here.id() != null) nav.navigate("fuel?id=-1&camera=true")
                    Open.Write -> if (page != "maintenance" || here.id() != null) nav.navigate("maintenance?id=-1&item=-1")
                    is Open.Care -> if (page != "care" || here.id() != wanted.itemId) nav.navigate("care?id=${wanted.itemId ?: -1}")
                    is Open.Receipt -> nav.navigate("fuel?id=-1&camera=true&photo=${Uri.encode(wanted.photo.toString())}")
                    Open.Link -> if (page != "car") nav.navigate("car")
                    Open.Backup -> if (page != "backup") nav.navigate("backup")
                    Open.Wash -> if (page != "wash") nav.navigate("wash")
                    Open.WriteWash -> if (page != "washrecord" || here.id() != null) {
                        if (page != "wash") nav.navigate("wash")
                        nav.navigate("washrecord?id=-1")
                    }
                    Open.Parking -> {
                        park = true
                        if (page in listOf("fuel", "maintenance", "item", "meter", "washrecord", "washkind")) nav.navigate("home") else nav.popBackStack("home", false)
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 4.dp)) { shown ->
            Snackbar(
                shape = RoundedCornerShape(16.dp), containerColor = c.ink, contentColor = c.bg,
                action = shown.visuals.actionLabel?.let { label -> { TextButton(onClick = shown::performAction) { Text(label, style = textStyle(14, FontWeight.Bold), color = c.bg) } } },
            ) { Text(shown.visuals.message, style = textStyle(14, FontWeight.Bold)) }
        }
    }
}
