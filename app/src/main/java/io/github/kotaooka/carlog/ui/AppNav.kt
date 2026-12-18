package io.github.kotaooka.carlog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Build
import androidx.compose.ui.res.vectorResource
import io.github.kotaooka.carlog.R
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.kotaooka.carlog.ui.fuel.FuelEditScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import io.github.kotaooka.carlog.ui.drive.DriveTrialScreen
import io.github.kotaooka.carlog.ui.settings.LicensesScreen
import io.github.kotaooka.carlog.ui.settings.SettingsScreen
import io.github.kotaooka.carlog.ui.charts.ChartsScreen
import io.github.kotaooka.carlog.ui.history.HistoryScreen
import io.github.kotaooka.carlog.ui.home.HomeScreen
import io.github.kotaooka.carlog.ui.home.Placeholder
import io.github.kotaooka.carlog.ui.items.ItemEditScreen
import io.github.kotaooka.carlog.ui.items.ItemsScreen
import io.github.kotaooka.carlog.ui.maintenance.MaintenanceEditScreen
import io.github.kotaooka.carlog.ui.theme.CarTheme

private data class Tab(val route: String, val label: String, val icon: @Composable () -> ImageVector)

private val tabs = listOf(
    Tab("home", "ホーム") { ImageVector.vectorResource(R.drawable.ic_tab_speed) },
    Tab("history", "履歴") { Icons.AutoMirrored.Outlined.List },
    Tab("charts", "グラフ") { ImageVector.vectorResource(R.drawable.ic_tab_chart) },
    Tab("items", "整備項目") { Icons.Outlined.Build },
)

@Composable
fun AppNav(vm: CarViewModel) {
    val nav = rememberNavController()
    val data by vm.data.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showTabs = tabs.any { it.route == route }
    val c = CarTheme.colors

    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.message.value = null
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(c.bg)) {
        NavHost(nav, startDestination = "home", modifier = Modifier.weight(1f)) {
            composable("home") {
                Column(Modifier.statusBarsPadding()) {
                    HomeScreen(
                        data = data,
                        onAddFuel = { nav.navigate("fuel?id=-1") },
                        onAddMaintenance = { nav.navigate("maintenance?id=-1") },
                        onSettings = { nav.navigate("settings") },
                        onOpenItems = { nav.navigateTab("items") },
                        onOpenItem = { nav.navigate("item?id=$it") },
                        onReviewed = { vm.setIntervalsReviewed() },
                    )
                }
            }
            composable("history") {
                Column(Modifier.statusBarsPadding()) {
                    HistoryScreen(data, onOpenFuel = { nav.navigate("fuel?id=$it") }, onOpenMaintenance = { nav.navigate("maintenance?id=$it") })
                }
            }
            composable("charts") {
                Column(Modifier.statusBarsPadding()) { ChartsScreen(data) }
            }
            composable("items") {
                Column(Modifier.statusBarsPadding()) {
                    ItemsScreen(data, onOpen = { nav.navigate("item?id=$it") }, onAdd = { nav.navigate("item?id=-1") })
                }
            }
            composable(
                "item?id={id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
            ) { back ->
                val id = back.arguments?.getLong("id")?.takeIf { it > 0 }
                if (data.loaded) {
                    ItemEditScreen(data, id, onSave = { vm.saveItem(it) }, onDelete = { vm.deleteItem(it) }, onClose = { nav.popBackStack() })
                }
            }
            composable("settings") {
                val pending by vm.pendingImport.collectAsStateWithLifecycle()
                SettingsScreen(
                    data = data,
                    pendingImport = pending,
                    onCarName = { vm.setCarName(it) },
                    onExport = { vm.exportTo(it) },
                    onImport = { vm.readImport(it) },
                    onConfirmImport = { vm.confirmImport() },
                    onCancelImport = { vm.cancelImport() },
                    onLicenses = { nav.navigate("licenses") },
                    onDriveTrial = { nav.navigate("drive-trial") },
                    onBack = { nav.popBackStack() },
                )
            }
            composable("drive-trial") { DriveTrialScreen(onBack = { nav.popBackStack() }) }
            composable("licenses") { LicensesScreen(onBack = { nav.popBackStack() }) }
            composable(
                "fuel?id={id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
            ) { back ->
                val id = back.arguments?.getLong("id")?.takeIf { it > 0 }
                if (data.loaded) {
                    FuelEditScreen(data, id, onSave = { vm.saveFuel(it) }, onDelete = { vm.deleteFuel(it) }, onClose = { nav.popBackStack() })
                }
            }
            composable(
                "maintenance?id={id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
            ) { back ->
                val id = back.arguments?.getLong("id")?.takeIf { it > 0 }
                if (data.loaded) {
                    MaintenanceEditScreen(data, id, onSave = { vm.saveRecord(it) }, onDelete = { vm.deleteRecord(it) }, onClose = { nav.popBackStack() })
                }
            }
        }
        if (showTabs) BottomTabs(nav, route)
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
    }
}

private fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BottomTabs(nav: NavHostController, route: String?) {
    val c = CarTheme.colors
    NavigationBar(containerColor = c.bg, modifier = Modifier.navigationBarsPadding(), windowInsets = androidx.compose.foundation.layout.WindowInsets(0)) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = route == tab.route,
                onClick = { nav.navigateTab(tab.route) },
                icon = { Icon(tab.icon(), contentDescription = null) },
                label = { Text(tab.label, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = c.ink, selectedTextColor = c.ink, indicatorColor = c.track,
                    unselectedIconColor = c.sub, unselectedTextColor = c.sub,
                ),
            )
        }
    }
}
