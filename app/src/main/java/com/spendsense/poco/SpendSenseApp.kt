package com.spendsense.poco

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.spendsense.poco.data.db.AppDatabase
import com.spendsense.poco.data.preferences.AppPreferences
import com.spendsense.poco.data.repository.ExpenseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SpendSenseApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var repository: ExpenseRepository
        private set
    lateinit var preferences: AppPreferences
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = ExpenseRepository(database)
        preferences = AppPreferences(this)

        createNotificationChannel()

        // Ensure default categories (including Video Gaming, Food, Groceries, Health, Unknown) exist immediately
        appScope.launch {
            repository.ensureDefaultsSeeded()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ALERTS,
                "Expense Capture Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shows quick local alerts when SpendSense logs or flags a Google Messages payment"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ALERTS = "spendsense_alerts"
    }
}
