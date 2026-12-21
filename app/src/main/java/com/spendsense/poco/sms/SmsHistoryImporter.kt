package com.spendsense.poco.sms

import android.content.Context
import android.provider.Telephony
import com.spendsense.poco.data.repository.BatchImportSummary
import com.spendsense.poco.data.repository.ExpenseRepository
import com.spendsense.poco.domain.parser.SmsExpenseParser
import com.spendsense.poco.domain.parser.TransactionSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Optional on-demand historical SMS importer.
 * Reads SMS stored in the device inbox (where Google Messages stores SMS messages)
 * ONLY when explicitly triggered by the user in Settings, filtering via [SmsExpenseParser.mightBeFinancialMessage]
 * before allocating message objects to keep RAM and CPU minimal.
 */
object SmsHistoryImporter {

    private const val MAX_SCAN_MESSAGES = 5_000

    suspend fun importPastSms(
        context: Context,
        repository: ExpenseRepository,
        daysBack: Int = 90
    ): BatchImportSummary = withContext(Dispatchers.IO) {
        val cutoffMs = if (daysBack <= 0) {
            0L
        } else {
            System.currentTimeMillis() - (daysBack.toLong() * 86_400_000L)
        }

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(cutoffMs.toString())
        val sortOrder = "${Telephony.Sms.DATE} DESC"

        val messages = mutableListOf<Triple<String, String, Long>>()
        var scanned = 0

        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
            if (addrIdx < 0 || bodyIdx < 0 || dateIdx < 0) {
                return@withContext BatchImportSummary(0, 0, 0, 0, 0, 0)
            }
            while (cursor.moveToNext() && scanned < MAX_SCAN_MESSAGES) {
                scanned++
                val body = cursor.getString(bodyIdx) ?: continue
                if (!SmsExpenseParser.mightBeFinancialMessage(body)) continue
                val sender = cursor.getString(addrIdx).orEmpty()
                val dateMs = cursor.getLong(dateIdx)
                messages.add(Triple(body, sender, dateMs))
            }
        }

        val summary = repository.ingestBatchMessages(messages, source = TransactionSource.SMS_IMPORT)
        summary.copy(scannedMessages = scanned)
    }
}
