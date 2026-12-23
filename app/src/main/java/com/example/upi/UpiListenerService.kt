package com.example.upi

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class UpiPaymentEvent(
    val amount: Double,
    val rawText: String,
    val packageName: String,
    val timestamp: Long = System.currentTimeMillis(),
)

/**
 * Listens for incoming UPI payment received notifications via Android's
 * NotificationListenerService (no restricted SMS permissions required).
 */
class UpiListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg !in UPI_PACKAGES) return

        val extras = posted.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = listOf(title, bigText.ifBlank { text })
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        if (combined.isBlank()) return

        val amount = parseIncomingUpiAmount(combined) ?: return
        val now = System.currentTimeMillis()
        val dedupeKey = "$pkg|$amount|${combined.take(48)}"
        if (dedupeKey == lastEventKey && (now - lastEventTimeMs) < DEDUPE_WINDOW_MS) {
            return
        }
        lastEventKey = dedupeKey
        lastEventTimeMs = now

        _events.tryEmit(
            UpiPaymentEvent(
                amount = amount,
                rawText = combined,
                packageName = pkg,
                timestamp = now,
            )
        )
    }

    companion object {
        private const val DEDUPE_WINDOW_MS = 3_000L

        private val UPI_PACKAGES = setOf(
            "com.phonepe.app",
            "com.phonepe.app.business",
            "com.google.android.apps.nbu.paisa.user",
            "com.google.android.apps.nbu.paisa.merchant",
            "net.one97.paytm",
            "com.paytm.business",
            "in.org.npci.upiapp",
            "in.amazon.mShop.android.shopping",
            "com.whatsapp",
            "com.bharatpe.merchant",
            "com.freecharge.android",
            "com.mobikwik_new",
        )

        private val RECEIVED_KEYWORDS = listOf(
            "received",
            "credited",
            "paid you",
            "sent you",
            "payment of",
            "deposited",
        )

        private val DEBIT_KEYWORDS = listOf(
            "debited",
            "you paid",
            "paid to",
            "sent to",
            "payment failed",
            "declined",
            "request from",
            "requested",
        )

        private val AMOUNT_REGEX = Regex(
            pattern = """(?:₹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
            options = setOf(RegexOption.IGNORE_CASE),
        )

        private val _events = MutableSharedFlow<UpiPaymentEvent>(extraBufferCapacity = 16)
        val events: SharedFlow<UpiPaymentEvent> = _events.asSharedFlow()

        @Volatile
        private var lastEventKey: String = ""

        @Volatile
        private var lastEventTimeMs: Long = 0L

        fun parseIncomingUpiAmount(rawText: String): Double? {
            val lower = rawText.lowercase()
            if (DEBIT_KEYWORDS.any { lower.contains(it) }) return null
            if (RECEIVED_KEYWORDS.none { lower.contains(it) }) return null

            val match = AMOUNT_REGEX.find(rawText) ?: return null
            val numeric = match.groupValues.getOrNull(1)?.replace(",", "") ?: return null
            return numeric.toDoubleOrNull()?.takeIf { it > 0.0 }
        }

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ) ?: return false
            val componentName = ComponentName(context, UpiListenerService::class.java)
            return enabledListeners.contains(componentName.flattenToString()) ||
                enabledListeners.contains(componentName.flattenToShortString())
        }

        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
