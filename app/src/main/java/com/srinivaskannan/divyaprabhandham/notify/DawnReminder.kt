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
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.srinivaskannan.divyaprabhandham.R
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.SunPlace
import com.srinivaskannan.divyaprabhandham.data.SunTimes
import com.srinivaskannan.divyaprabhandham.data.TamilCalendarNames
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.data.UiText
import com.srinivaskannan.divyaprabhandham.prefs.AppState
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.ui.calendar.calFormat
import com.srinivaskannan.divyaprabhandham.ui.calendar.clock
import com.srinivaskannan.divyaprabhandham.ui.calendar.dayRuns
import com.srinivaskannan.divyaprabhandham.ui.calendar.dayYogam
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The dawn notification (KAN-105, from iOS KAN-82): half an hour before each
 * day's sunrise, at the place chosen in Calendar settings, the day's date and
 * Tamil date, sunrise and sunset, tithi, star, yogam and observances. Tapping
 * it opens that day in the Calendar.
 *
 * One alarm at a time: the receiver writes the notification from the bundled
 * calendar when it fires, then arms the next day's, so it keeps coming for
 * someone who doesn't open the app, always in the language, place and kinds of
 * day chosen by then. [ReminderScheduler.reschedule] re-arms it on every
 * launch, reboot and update.
 *
 * At dawn a phone has usually lain still all night and is in Doze, which holds
 * back setWindow alarms, so this uses setAndAllowWhileIdle. That needs no
 * exact-alarm permission but may come up to an hour late, so [nextWake] aims
 * early and the receiver, woken with time to spare, sets it again for what is
 * left.
 */
object DawnReminder {

    const val CHANNEL_ID = "dp.dawn"
    internal const val EXTRA_DAY = "day"
    private const val REQUEST = 4600
    private const val NOTIFICATION_ID = 4601
    private const val FILE = "dp.dawn"
    private const val KEY_LAST_DAY = "lastDay"

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    /** How long before sunrise the notification is for. */
    private const val LEAD = 30 * MINUTE
    /** Woken this close to its time, it is shown at once. */
    private const val CLOSE_ENOUGH = 10 * MINUTE
    /** Held up longer than this after sunrise, the day is let go. */
    private const val TOO_LATE = 3 * HOUR

    fun ensureChannel(context: Context, english: Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                UiText.string(Ui.DAWN_REMINDER, english),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = UiText.string(Ui.DAWN_REMINDER_FOOTER, english) },
        )
    }

    /** Cancels the alarm and arms the next one, if it is switched on. */
    fun schedule(context: Context, appState: AppState) {
        cancel(context)
        if (!appState.dawnNotificationsEnabled) return
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        armNext(context)
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context, null))
    }

    /** Sunrise on [day] at the chosen place, in epoch milliseconds. */
    private fun sunrise(day: LocalDate): Long? =
        SunTimes.riseSet(day.toString(), SunPlace.place)?.first?.toEpochMilli()

    /** Arms the first day whose half hour before sunrise is still ahead and
     *  that hasn't been shown. A week is enough to find one anywhere the sun
     *  rises daily. */
    private fun armNext(context: Context) {
        SunPlace.load(context)
        val now = System.currentTimeMillis()
        val last = lastShown(context)
        val today = LocalDate.now(SunPlace.place.zone)
        for (offset in 0L..6L) {
            val day = today.plusDays(offset)
            if (last != null && day.toString() <= last) continue
            val target = (sunrise(day) ?: continue) - LEAD
            if (target <= now) continue
            arm(context, day.toString(), now, target)
            return
        }
    }

    private fun arm(context: Context, day: String, now: Long, target: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val at = nextWake(now, target, hourAtMost = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent(context, day))
    }

    /**
     * When to set an inexact alarm so that the latest it can come is [target].
     * The system may hold one for three quarters of the wait again, and from
     * Android 12 for no more than an hour.
     */
    internal fun nextWake(now: Long, target: Long, hourAtMost: Boolean): Long {
        val left = target - now
        if (left <= 0) return now
        val at = now + left * 4 / 7
        return if (hourAtMost) maxOf(at, target - HOUR) else at
    }

    internal enum class Action { WAIT, SHOW, SKIP }

    /** What to do on waking at [now] for a day whose sun rises at [sunrise]. */
    internal fun action(now: Long, sunrise: Long): Action = when {
        now < sunrise - LEAD - CLOSE_ENOUGH -> Action.WAIT
        now > sunrise + TOO_LATE -> Action.SKIP
        else -> Action.SHOW
    }

    internal suspend fun wake(context: Context, day: String, scope: CoroutineScope) {
        val appState = AppState.create(context, scope)
        if (!appState.dawnNotificationsEnabled) return
        SunPlace.load(context)
        val date = runCatching { LocalDate.parse(day) }.getOrNull()
        val rise = date?.let(::sunrise)
        val shown = lastShown(context)?.let { day <= it } == true
        if (rise != null && !shown) {
            val now = System.currentTimeMillis()
            when (action(now, rise)) {
                Action.WAIT -> return arm(context, day, now, rise - LEAD)
                Action.SHOW -> {
                    // Marked first, so an app starting at this moment doesn't
                    // arm the same day again.
                    context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_LAST_DAY, day).apply()
                    CalendarStore.load(context)
                    post(context, text(context, day, appState.uiEnglish, appState.scriptChoice == ScriptChoice.TAMIL))
                }
                Action.SKIP -> Unit
            }
        }
        armNext(context)
    }

    private fun lastShown(context: Context): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_LAST_DAY, null)

    /** The notification's words, each line apart, so that the closed line and
     *  the opened view say the same thing. */
    internal data class Text(
        val day: String,
        val english: Boolean,
        /** "Friday, 1 January · Margazhi 17". */
        val title: String,
        val rise: String,
        val set: String,
        val place: String,
        /** Label and value: tithi, star, yogam. */
        val rows: List<Pair<String, String>>,
        val events: List<String>,
    )

    internal fun text(context: Context, day: String, english: Boolean, tamilNames: Boolean): Text {
        fun ui(key: Ui) = UiText.string(key, english)
        val date = calFormat(CalendarStore.date(day), "EEEE, d MMMM", english)
        val tamil = CalendarStore.tamilDate(day)?.let { "${TamilCalendarNames.month(it.first, english)} ${it.second}" }
        val place = SunPlace.place
        val times = SunTimes.riseSet(day, place)
        val p = CalendarStore.panchangamDay(day)
        val rows = if (p != null) {
            listOf(
                ui(Ui.TITHI_LABEL) to dayRuns(context, day, p.tithi, tithi = true, english),
                ui(Ui.STAR_LABEL) to dayRuns(context, day, p.star, tithi = false, english),
                ui(Ui.YOGAM_LABEL) to
                    dayYogam(p, english) + if (p.karinal == true) " · ${ui(Ui.KARINAL_LABEL)}" else "",
            )
        } else {
            listOfNotNull(
                CalendarStore.sunriseStar(day)?.let { ui(Ui.STAR_LABEL) to TamilCalendarNames.star(it, english) },
            )
        }
        return Text(
            day = day,
            english = english,
            title = listOfNotNull(date, tamil).joinToString(" · "),
            rise = times?.let { clock(context, it.first, place.zone, day, english) }.orEmpty(),
            set = times?.let { clock(context, it.second, place.zone, day, english) }.orEmpty(),
            place = if (SunPlace.usingHere) SunPlace.here?.name ?: ui(Ui.SUN_MY_LOCATION) else ui(Ui.SUN_THANJAVUR),
            rows = rows,
            events = CalendarStore.items(day, day).map { CalendarStore.name(it, tamilNames) }.distinct(),
        )
    }

    /** "6:35" for "முற்பகல் 6:35". Beside sunrise and sunset the Tamil words
     *  for am and pm say nothing new, and pushed the line off the edge. */
    internal fun short(time: String): String = time.removePrefix("முற்பகல் ").removePrefix("பிற்பகல் ")

    private fun post(context: Context, text: Text) {
        fun ui(key: Ui) = UiText.string(key, text.english)
        val link = Uri.Builder().scheme("divyaprabhandham").authority("calendar")
            .appendQueryParameter("day", text.day)
            .build()
        val tapIntent = Intent(Intent.ACTION_VIEW, link).apply {
            setPackage(context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = PendingIntent.getActivity(
            context, REQUEST, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        ensureChannel(context, text.english)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(text.title)
            .setContentText(ui(Ui.DAWN_SUN_LINE).format(short(text.rise), short(text.set)))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(opened(context, text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    /** The notification pulled open, with the coloured sunrise and sunset. */
    private fun opened(context: Context, text: Text): RemoteViews {
        fun ui(key: Ui) = UiText.string(key, text.english)
        val views = RemoteViews(context.packageName, R.layout.notification_dawn)
        fun line(id: Int, value: String) {
            views.setTextViewText(id, value)
            views.setViewVisibility(id, if (value.isEmpty()) View.GONE else View.VISIBLE)
        }
        line(R.id.dawn_title, text.title)
        views.setViewVisibility(R.id.dawn_sun, if (text.rise.isEmpty()) View.GONE else View.VISIBLE)
        views.setTextViewText(R.id.dawn_rise, short(text.rise))
        views.setTextViewText(R.id.dawn_set, short(text.set))
        views.setContentDescription(R.id.dawn_rise, "${ui(Ui.SUNRISE)} ${text.rise}")
        views.setContentDescription(R.id.dawn_set, "${ui(Ui.SUNSET)} ${text.set}")
        views.setTextViewText(R.id.dawn_place, text.place)
        line(R.id.dawn_rows, text.rows.joinToString("\n") { "${it.first}: ${it.second}" })
        line(R.id.dawn_events, text.events.joinToString("\n") { "• $it" })
        return views
    }

    /** The day is only an extra, so there is ever one alarm to cancel. */
    private fun pendingIntent(context: Context, day: String?): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST,
            Intent(context, DawnReminderReceiver::class.java).setAction(CHANNEL_ID).putExtra(EXTRA_DAY, day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}

/** Shows the day's panchangam when its alarm fires, and arms the next. */
class DawnReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val day = intent.getStringExtra(DawnReminder.EXTRA_DAY) ?: return
        val pending = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                DawnReminder.wake(appContext, day, scope)
            } finally {
                pending.finish()
            }
        }
    }
}
