package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.core.di.AppContainer
import com.example.core.update.UpdateCheckWorker

class IncomeExpenseApp : Application(), ImageLoaderFactory {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        UpdateCheckWorker.schedulePeriodic(this)
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader

    private fun createNotificationChannels() {
        val channel = NotificationChannel(
            CHANNEL_UPDATES,
            getString(R.string.notification_channel_updates),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager?.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_UPDATES = "updates"
    }
}
