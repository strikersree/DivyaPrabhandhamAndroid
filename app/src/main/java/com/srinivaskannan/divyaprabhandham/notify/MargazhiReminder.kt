package com.srinivaskannan.divyaprabhandham.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.srinivaskannan.divyaprabhandham.R
import com.srinivaskannan.divyaprabhandham.data.PrabandhamRepository
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.data.UiText
import com.srinivaskannan.divyaprabhandham.prefs.AppState
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Margazhi (KAN-66): at 6 AM on each day of Margazhi, that day's Thiruppavai
 * pasuram, with its opening lines; tapping it opens the pasuram. Mirrors iOS.
 *
 * Two halves, because the alarm's receiver may run in a cold process where
 * loading the whole corpus would be far too slow:
 * - [prepare], in the running app, writes the 30 notifications' text and
 *   targets to a small file, in the reader's script and menu language.
 * - [schedule] arms one alarm per coming Margazhi day. It needs only dates,
 *   so [BootReceiver] can re-arm it after a reboot through
 *   [ReminderScheduler.reschedule].
 *
 * A ten-minute window rather than an exact alarm, like the streak reminder:
 * a devotional verse does not warrant SCHEDULE_EXACT_ALARM.
 */
object MargazhiReminder {

    const val CHANNEL_ID = "dp.margazhi"
    const val EXTRA_DAY = "day"
    private const val REQUEST_BASE = 4500
    private const val NOTIFICATION_ID = 4501
    private const val HOUR = 6
    private const val WINDOW_MS = 10L * 60 * 1000
    /** Enough to reach the last day from a week before Margazhi starts. */
    private const val DAYS_AHEAD = 40L
    private const val FILE_NAME = "margazhi_notifications.json"

    @Serializable
    data class Entry(val day: Int, val title: String, val body: String, val section: String, val key: String)

    private val json = Json { ignoreUnknownKeys = true }

    /** Margazhi day (1–30) for a date: 16 December to 14 January, as on Home. */
    fun margazhiDay(date: LocalDate): Int? = when {
        date.monthValue == 12 && date.dayOfMonth >= 16 -> date.dayOfMonth - 15
        date.monthValue == 1 && date.dayOfMonth <= 14 -> 16 + date.dayOfMonth
        else -> null
    }

    /** Whether Margazhi is on, or starts within the coming week. */
    fun isNear(today: LocalDate = LocalDate.now()): Boolean =
        (0L..7L).any { margazhiDay(today.plusDays(it)) != null }

    /** Writes the 30 notifications in the reader's script and menu language. */
    fun prepare(context: Context, repository: PrabandhamRepository, appState: AppState) {
        val english = appState.uiEnglish
        val entries = (1..30).mapNotNull { day ->
            val number = repository.thiruppavaiPasuram(day) ?: return@mapNotNull null
            val (section, key) = repository.location(number) ?: return@mapNotNull null
            val text = repository.stanzaForKey(key, appState.scriptChoice)?.second?.text.orEmpty()
            Entry(
                day = day,
                title = UiText.string(Ui.MARGAZHI_NOTIFY_TITLE, english).format(day, day),
                body = openingLines(text),
                section = section,
                key = key,
            )
        }
        runCatching { File(context.filesDir, FILE_NAME).writeText(json.encodeToString(entries)) }
    }

    /** The first two lines, without the book's recitation marks (`*`). */
    fun openingLines(text: String): String =
        text.lines()
            .map { it.replace("*", "").split(' ').filter(String::isNotBlank).joinToString(" ") }
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("\n")

    fun ensureChannel(context: Context, english: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                UiText.string(Ui.MARGAZHI_REMINDER, english),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = UiText.string(Ui.MARGAZHI_REMINDER_FOOTER, english) },
        )
    }

    /** Cancels every Margazhi alarm, then arms one for each coming Margazhi day. */
    fun schedule(context: Context, appState: AppState) {
        cancel(context)
        if (!appState.margazhiNotificationsEnabled) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        for (offset in 0L until DAYS_AHEAD) {
            val date = today.plusDays(offset)
            val day = margazhiDay(date) ?: continue
            val at = date.atTime(LocalTime.of(HOUR, 0)).atZone(zone).toInstant().toEpochMilli()
            if (at <= now) continue
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pendingIntent(context, day))
        }
    }

    fun cancel(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        for (day in 1..30) alarms.cancel(pendingIntent(context, day))
    }

    internal fun post(context: Context, day: Int) {
        val entries = runCatching {
            json.decodeFromString<List<Entry>>(File(context.filesDir, FILE_NAME).readText())
        }.getOrNull() ?: return
        val entry = entries.firstOrNull { it.day == day } ?: return
        val english = !entry.title.startsWith("மார்கழி")

        // divyaprabhandham://open?section=…&key=…, which MainActivity already
        // turns into DeepLink.OpenVerse. Uri.Builder encodes the key's '#'.
        val link = Uri.Builder().scheme("divyaprabhandham").authority("open")
            .appendQueryParameter("section", entry.section)
            .appendQueryParameter("key", entry.key)
            .build()
        val tapIntent = Intent(Intent.ACTION_VIEW, link).apply {
            setPackage(context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = PendingIntent.getActivity(
            context, REQUEST_BASE + day, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        ensureChannel(context, english)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(entry.title)
            .setContentText(entry.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(entry.body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun pendingIntent(context: Context, day: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_BASE + day,
            Intent(context, MargazhiReminderReceiver::class.java)
                .setAction("$CHANNEL_ID.$day")
                .putExtra(EXTRA_DAY, day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

/** Posts one day's Margazhi notification when its alarm fires. */
class MargazhiReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val day = intent.getIntExtra(MargazhiReminder.EXTRA_DAY, 0)
        if (day in 1..30) MargazhiReminder.post(context, day)
    }
}
