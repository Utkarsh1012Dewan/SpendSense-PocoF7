package com.spendsense.poco.data.preferences

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("spendsense_prefs", Context.MODE_PRIVATE)

    var isLiveAlertsEnabled: Boolean
        get() = prefs.getBoolean(KEY_LIVE_ALERTS, true)
        set(value) = prefs.edit().putBoolean(KEY_LIVE_ALERTS, value).apply()

    var isDarkModeForced: Boolean
        get() = prefs.getBoolean(KEY_DARK_MODE, true)
        set(value) = prefs.edit().putBoolean(KEY_DARK_MODE, value).apply()

    var includeTransfersInSpend: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_TRANSFERS, false)
        set(value) = prefs.edit().putBoolean(KEY_INCLUDE_TRANSFERS, value).apply()

    var lastSmsImportMs: Long
        get() = prefs.getLong(KEY_LAST_SMS_IMPORT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SMS_IMPORT, value).apply()

    var listenerPacketsCaptured: Int
        get() = prefs.getInt(KEY_CAPTURED_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_CAPTURED_COUNT, value).apply()

    var listenerLastSeenMs: Long
        get() = prefs.getLong(KEY_LISTENER_LAST_SEEN, 0L)
        set(value) = prefs.edit().putLong(KEY_LISTENER_LAST_SEEN, value).apply()

    fun incrementCaptured() {
        prefs.edit()
            .putInt(KEY_CAPTURED_COUNT, listenerPacketsCaptured + 1)
            .putLong(KEY_LISTENER_LAST_SEEN, System.currentTimeMillis())
            .apply()
    }

    companion object {
        private const val KEY_LIVE_ALERTS = "live_alerts_enabled"
        private const val KEY_DARK_MODE = "dark_mode_forced"
        private const val KEY_INCLUDE_TRANSFERS = "include_transfers_in_spend"
        private const val KEY_LAST_SMS_IMPORT = "last_sms_import_ms"
        private const val KEY_CAPTURED_COUNT = "listener_captured_count"
        private const val KEY_LISTENER_LAST_SEEN = "listener_last_seen_ms"
    }
}
