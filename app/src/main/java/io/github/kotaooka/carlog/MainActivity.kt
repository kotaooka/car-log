package io.github.kotaooka.carlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.kotaooka.carlog.notify.DueNotifications
import io.github.kotaooka.carlog.ui.AppNav
import io.github.kotaooka.carlog.ui.CarViewModel
import io.github.kotaooka.carlog.ui.theme.CarLogTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: CarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val paint by vm.paint.collectAsStateWithLifecycle()
            CarLogTheme(paint) {
                AppNav(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshToday()
        lifecycleScope.launch { DueNotifications.check(applicationContext) }
    }
}
