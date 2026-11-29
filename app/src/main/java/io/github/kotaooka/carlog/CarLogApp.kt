package io.github.kotaooka.carlog

import android.app.Application
import io.github.kotaooka.carlog.data.AppDatabase
import io.github.kotaooka.carlog.data.Repository
import io.github.kotaooka.carlog.data.Settings

class CarLogApp : Application() {
    val repository: Repository by lazy {
        Repository(AppDatabase.build(this).dao(), Settings(this))
    }
}
