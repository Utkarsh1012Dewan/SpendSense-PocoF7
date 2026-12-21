package com.spendsense.poco.sms

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spendsense.poco.MainActivity
import com.spendsense.poco.R
import com.spendsense.poco.SpendSenseApp
import com.spendsense.poco.domain.parser.SmsExpenseParser
import com.spendsense.poco.domain.parser.TransactionSource
import com.spendsense.poco.domain.util.Formatters
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * STRICTLY scoped to Google Messages (`com.google.android.apps.messaging`) ONLY.
 *
 * Battery, CPU & RAM guarantees for POCO F7 (HyperOS 3 / Android 16):
 * - Event-driven only: zero polling, zero foreground service, zero WakeLocks, zero timers.
 * - Non-Google-Messages notifications return on line 1 without reading notification extras.
 * - Personal/non-financial chats are rejected in microseconds via [SmsExpenseParser.mightBeFinancialMessage]
 *   BEFORE allocating coroutines, touching Room SQLite, or writing SharedPreferences.
 * - In-memory 64-entry LRU cache skips duplicate RCS/updated notifications in RAM without disk I/O.
 * - Android 16 sensitive/redacted notifications and BadParcelableException extras are caught safely.
 */
class GoogleMessagesListenerService : NotificationListenerService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ ->
        // Never crash the notification listener process on unexpected OEM/storage faults.
    }

    @Volatile
    private var serviceScope: CoroutineScope = newScope()

    // Bounded ~8 KB LRU cache avoiding duplicate SQLite lookups on repeated RCS updates.
    private val recentMessageCache = object : LinkedHashMap<String, Long>(MAX_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > MAX_CACHE_SIZE
        }
    }

    private fun newScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!serviceScope.isActive) {
            serviceScope = newScope()
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // HARD PRIVACY GATE: Google Messages ONLY
        if (sbn.packageName != GOOGLE_MESSAGES_PACKAGE) return

        val notification = sbn.notification ?: return

        // Skip ongoing status or group summary bundles to avoid duplicate/concatenated reads
        if (notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extractedMessages = runCatching {
            extractMessagesFromNotification(notification, sbn.postTime)
        }.getOrElse { return }

        if (extractedMessages.isEmpty()) return

        // Fast zero-regex financial pre-filter + RAM LRU dedupe before allocating coroutines or disk I/O
        val candidates = mutableListOf<Triple<String, String, Long>>()
        val nowMs = System.currentTimeMillis()
        synchronized(recentMessageCache) {
            for (item in extractedMessages) {
                val (sender, body, _) = item
                if (!SmsExpenseParser.mightBeFinancialMessage(body)) continue
                val key = "${sender.hashCode()}:${body.hashCode()}:${body.length}"
                val seenAt = recentMessageCache[key]
                if (seenAt != null && (nowMs - seenAt) < CACHE_TTL_MS) continue
                recentMessageCache[key] = nowMs
                candidates.add(item)
            }
        }
        if (candidates.isEmpty()) return

        val app = applicationContext as? SpendSenseApp ?: return
        if (!serviceScope.isActive) {
            serviceScope = newScope()
        }

        serviceScope.launch {
            for ((sender, body, timestampMs) in candidates) {
                val result = runCatching {
                    app.repository.ingestIncomingMessage(
                        rawMessage = body,
                        sender = sender,
                        timestampMs = timestampMs,
                        source = TransactionSource.GOOGLE_MESSAGES
                    )
                }.getOrNull() ?: continue

                if (result.inserted) {
                    // Only write SharedPreferences telemetry when a real transaction was saved!
                    app.preferences.incrementCaptured()

                    if (app.preferences.isLiveAlertsEnabled) {
                        val categoryName = runCatching {
                            app.database.categoryDao().getById(result.categoryId)?.name
                        }.getOrNull() ?: result.categoryId

                        showLocalAlert(
                            context = app,
                            title = if (result.isUnknown) {
                                "Needs Review: ${Formatters.formatInr(result.amount)}"
                            } else {
                                "Logged ${Formatters.formatInr(result.amount)} → $categoryName"
                            },
                            body = if (result.isUnknown) {
                                "Unrecognized payee: ${result.merchant}. Tap to assign & remember."
                            } else {
                                "${result.merchant}${if (result.matchedRule) " • Learned rule" else ""}"
                            },
                            openUnknown = result.isUnknown,
                            notificationId = ((result.transactionId ?: nowMs) and 0x7FFFFFFF).toInt()
                        )
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractMessagesFromNotification(
        notification: Notification,
        fallbackTimeMs: Long
    ): List<Triple<String, String, Long>> {
        val extras = notification.extras ?: return emptyList()
        val defaultTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: "Google Messages"

        val results = mutableListOf<Triple<String, String, Long>>()

        // 1. Prefer MessagingStyle structured messages (captures individual SMS/RCS cleanly)
        val rawMessages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES, Bundle::class.java)
            } else {
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.filterIsInstance<Bundle>()?.toTypedArray()
            }
        }.getOrNull()

        if (!rawMessages.isNullOrEmpty()) {
            // Only examine the newest 3 messages in the bundle to avoid re-scanning long threads
            val startIdx = (rawMessages.size - 3).coerceAtLeast(0)
            for (i in startIdx until rawMessages.size) {
                val bundle = rawMessages[i] ?: continue
                val text = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (text.isEmpty()) continue
                val sender = bundle.getCharSequence("sender")?.toString()?.trim()
                    .orEmpty()
                    .ifBlank { defaultTitle }
                val time = bundle.getLong("time", fallbackTimeMs).takeIf { it > 0L } ?: fallbackTimeMs
                results.add(Triple(sender, text, time))
            }
            if (results.isNotEmpty()) return results
        }

        // 2. Fallback to BigText / Text
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val plainText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val bestText = when {
            !bigText.isNullOrBlank() -> bigText
            !plainText.isNullOrBlank() -> plainText
            else -> return emptyList()
        }

        results.add(Triple(defaultTitle, bestText, fallbackTimeMs))
        return results
    }

    private fun showLocalAlert(
        context: Context,
        title: String,
        body: String,
        openUnknown: Boolean,
        notificationId: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, if (openUnknown) "unknown" else "home")
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, SpendSenseApp.CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_spendsense)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notif)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        synchronized(recentMessageCache) { recentMessageCache.clear() }
    }

    companion object {
        const val GOOGLE_MESSAGES_PACKAGE = "com.google.android.apps.messaging"
        private const val MAX_CACHE_SIZE = 64
        private const val CACHE_TTL_MS = 10 * 60 * 1000L // 10 minutes

        fun isNotificationAccessEnabled(context: Context): Boolean {
            return runCatching {
                val flat = Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
                ) ?: return false
                val componentName = ComponentName(context, GoogleMessagesListenerService::class.java)
                flat.split(":").any {
                    val cn = ComponentName.unflattenFromString(it)
                    cn != null && cn == componentName
                }
            }.getOrDefault(false)
        }

        fun openNotificationListenerSettings(context: Context) {
            val detailIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                    putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        ComponentName(context, GoogleMessagesListenerService::class.java).flattenToString()
                    )
                }
            } else {
                null
            }

            val launched = detailIntent != null && runCatching {
                context.startActivity(detailIntent)
                true
            }.getOrDefault(false)

            if (!launched) {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
        }
    }
}
