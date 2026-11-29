package io.github.kotaooka.carlog

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.kotaooka.carlog.notify.DueNotifications
import io.github.kotaooka.carlog.ui.AppNav
import io.github.kotaooka.carlog.ui.CarViewModel
import io.github.kotaooka.carlog.ui.theme.CarLogTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: CarViewModel by viewModels()

    private val askNotification = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) lifecycleScope.launch { DueNotifications.check(applicationContext) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CarLogTheme {
                AppNav(vm)
            }
        }
        val settings = vm.repository.settings
        if (Build.VERSION.SDK_INT >= 33 && !settings.notificationAsked &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            settings.notificationAsked = true
            askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshToday()
        lifecycleScope.launch { DueNotifications.check(applicationContext) }
    }
}
