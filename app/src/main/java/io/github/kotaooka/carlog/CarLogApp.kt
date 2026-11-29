package io.github.kotaooka.carlog

import android.app.Application
import io.github.kotaooka.carlog.data.AppDatabase
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.data.Settings
import io.github.kotaooka.carlog.notify.DueNotifications

class CarLogApp : Application() {
    val repository: Repository by lazy {
        Repository(AppDatabase.build(this).dao(), Settings(this))
    }

    override fun onCreate() {
        super.onCreate()
        DueNotifications.schedule(this)
    }
}
