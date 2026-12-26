package co.epitre.aelf_lectures.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.annotation.WorkerThread
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.R
import co.epitre.aelf_lectures.gospel.GospelDays
import co.epitre.aelf_lectures.gospel.ShareGospelActivity
import co.epitre.aelf_lectures.home.DayLoader
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.SectionLecturesFragment
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import co.epitre.aelf_lectures.library.Library
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.pray.Hour
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.speech.SpeechText
import co.epitre.aelf_lectures.ui.LiturgicalColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** What the notification says */
data class ReminderContent(
    val title: String,
    val text: String,
    /** Text once the notification is expanded */
    val longText: String,
    val context: String?,
    val uri: String,
    val color: LiturgicalColor?,
    val item: LibraryItem?
) {
    /** Ex: "« Ce n’est pas vous qui parlerez » (Mt 10, 17-22)" */
    val headline: String get() = listOfNotNull(text, item?.reference?.let { "($it)" }).joinToString(" ")
}

object ReminderNotifier {
    // The importance of a channel can not be changed afterwards: use another name to do so
    private const val CHANNEL_ID = "alerts"
    private const val OLD_CHANNEL_ID = "reminders"
    private const val NOTIFICATION_TAG = "reminder"

    // Whatever the number of reminders, there is only one Gospel a day: the last call replaces the
    // previous ones
    private const val GOSPEL_ID = 200_000
    private const val SHARE_ID = 200_001
    private const val UNREAD_ID = 200_002

    /** Null content: it could not be loaded, or there is nothing to say. */
    fun notify(context: Context, reminder: Reminder, content: ReminderContent?) {
        when (reminder.kind) {
            ReminderKind.GOSPEL -> {
                val gospel = content ?: fallback(context, reminder)
                val isAgain = reminder.comesAgain(Reminders.read(context), Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
                notifyGospel(context, gospel, if (isAgain) "Évangile pas encore lu" else reminder.kind.title)
            }
            ReminderKind.SHARE -> notifyShare(context, content ?: return)
            ReminderKind.UNREAD -> notifyUnread(context, content ?: loadUnread(context, isFast = true) ?: return)
            // Everything was read: do not disturb
            ReminderKind.TO_READ -> post(context, reminder.id, builder(context, reminder.id, content ?: return).addSnooze(context, reminder))
            else -> {
                val shown = content ?: fallback(context, reminder)
                val builder = builder(context, reminder.id, shown)
                    .addAction(0, "Écouter", openIntent(context, reminder.id, shown.uri, true))
                    .addSnooze(context, reminder)
                if (shown.item != null) {
                    builder.addAction(0, "À lire plus tard", broadcastIntent(context, reminder.id, ReminderReceiver.ACTION_TO_READ))
                }
                post(context, reminder.id, builder)
            }
        }
    }

    /** The Gospel comes to the reader, who can open it, listen to it or share it right away. */
    private fun notifyGospel(context: Context, gospel: ReminderContent, title: String) {
        val date = AelfDate().toIsoString()
        val builder = builder(context, GOSPEL_ID, gospel)
            .setContentTitle(title)
            .addAction(0, "Écouter", openIntent(context, GOSPEL_ID, gospel.uri, true))
            .addAction(0, "J’ai lu", broadcastIntent(context, GOSPEL_ID, ReminderReceiver.ACTION_MEDITATED, date))
            .addAction(0, "Partager", shareIntent(context, GOSPEL_ID, date))
        if (!asBubble(context, builder, GOSPEL_ID, gospel, title, date)) {
            builder.setLargeIcon(GospelBubble.icon(context, accent(gospel), isAdaptive = false))
        }
        post(context, GOSPEL_ID, builder)
    }

    /** Asks whether the Gospel was read. The same notification is used all day long. */
    fun ask(context: Context, gospel: ReminderContent) {
        val date = AelfDate().toIsoString()
        val builder = builder(context, GOSPEL_ID, gospel)
            .setContentTitle(GospelQuestion.SHORT_TITLE)
            .setStyle(NotificationCompat.BigTextStyle().bigText(gospel.headline))
            .addAction(0, "Oui", broadcastIntent(context, GOSPEL_ID, ReminderReceiver.ACTION_MEDITATED, date))
            .addAction(0, "Lire", openIntent(context, GOSPEL_ID, gospel.uri, false))
            .addAction(0, "Écouter", openIntent(context, GOSPEL_ID, gospel.uri, true))
        asBubble(context, builder, GOSPEL_ID, gospel, GospelQuestion.TITLE, date)
        post(context, GOSPEL_ID, builder)
    }

    private fun notifyShare(context: Context, gospel: ReminderContent) {
        val date = AelfDate().toIsoString()
        val builder = builder(context, SHARE_ID, gospel)
            .addAction(0, "Je partage", shareIntent(context, SHARE_ID, date))
            .addAction(0, "Copier", broadcastIntent(context, SHARE_ID, ReminderReceiver.ACTION_COPY, date))
            .addAction(0, "Déjà partagé", broadcastIntent(context, SHARE_ID, ReminderReceiver.ACTION_SHARED, date))
        asBubble(context, builder, SHARE_ID, gospel, gospel.title, date)
        post(context, SHARE_ID, builder)
    }

    private fun notifyUnread(context: Context, unread: ReminderContent) {
        val builder = builder(context, UNREAD_ID, unread)
            .addAction(0, "Les retrouver", openIntent(context, UNREAD_ID, unread.uri, false))
        post(context, UNREAD_ID, builder)
    }

    /** Today's Gospel floats above the other applications, if the reader allowed it */
    private fun asBubble(context: Context, builder: NotificationCompat.Builder, id: Int, gospel: ReminderContent, message: String, date: String): Boolean {
        builder
            // Tomorrow has its own Gospel
            .setTimeoutAfter(millisUntilMidnight())
            // There is not much room when the notification shows up: keep it for the title
            .setSubText(null)
        if (!GospelBubble.isAllowed(context)) {
            return false
        }
        // The name of the bubble already says that this is the Gospel of the day
        val headline = if (message == ReminderKind.GOSPEL.title) gospel.item?.reference else message
        GospelBubble.addTo(builder, context, id, date, listOfNotNull(headline, gospel.text).joinToString("\n"), accent(gospel))
        return true
    }

    private fun builder(context: Context, id: Int, content: ReminderContent) = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(accent(content))
        .setContentTitle(content.title)
        .setContentText(content.text)
        .setSubText(content.context)
        .setStyle(NotificationCompat.BigTextStyle().bigText(content.longText))
        .setContentIntent(openIntent(context, id, content.uri, false))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        // Shows up on top of the current application, for the phones without any channel
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setDefaults(NotificationCompat.DEFAULT_ALL)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)

    private fun NotificationCompat.Builder.addSnooze(context: Context, reminder: Reminder) =
        addAction(0, "Dans 1 heure", broadcastIntent(context, reminder.id, ReminderReceiver.ACTION_SNOOZE))

    private fun accent(content: ReminderContent): Int = (content.color ?: LiturgicalColor.RED).accent(false)

    @SuppressLint("MissingPermission") // Checked by canNotify
    private fun post(context: Context, id: Int, builder: NotificationCompat.Builder) {
        if (Reminders.canNotify(context)) {
            createChannel(context)
            NotificationManagerCompat.from(context).notify(NOTIFICATION_TAG, id, builder.build())
        }
    }

    private fun millisUntilMidnight(): Long {
        val now = Calendar.getInstance()
        val midnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        return midnight.timeInMillis - now.timeInMillis
    }

    fun cancelGospel(context: Context) = cancel(context, GOSPEL_ID)

    fun cancelShare(context: Context) = cancel(context, SHARE_ID)

    fun cancelUnread(context: Context) = cancel(context, UNREAD_ID)

    @JvmStatic
    fun cancel(context: Context, notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_TAG, notificationId)
    }

    //
    // Content
    //

    @WorkerThread
    fun loadContent(context: Context, reminder: Reminder): ReminderContent? = when (reminder.kind) {
        ReminderKind.TO_READ -> loadToRead(context)
        ReminderKind.UNREAD -> loadUnread(context)
        ReminderKind.SHARE -> loadMass(context, ReminderKind.GOSPEL)?.let {
            it.copy(title = "As-tu partagé l’Évangile ?", longText = "${it.headline}\n\nUne parole partagée peut éclairer la journée de quelqu’un.")
        }
        ReminderKind.GOSPEL, ReminderKind.MASS -> loadMass(context, reminder.kind)
        else -> loadOffice(context, reminder.kind)
    }

    private fun loadMass(context: Context, kind: ReminderKind): ReminderContent? {
        val date = AelfDate()
        val day = DayLoader.load(context, date) ?: return null
        val reading = (if (kind == ReminderKind.GOSPEL) day.gospel else day.readings.firstOrNull()) ?: return null

        val headline = reading.longTitle ?: reading.excerpt
        val longText = if (kind == ReminderKind.GOSPEL) {
            listOfNotNull(headline, reading.item.reference?.let { "($it)" }).joinToString(" ") + "\n\n${reading.excerpt}"
        } else {
            day.readings.joinToString("\n") { "${it.shortTitle} · ${it.item.reference.orEmpty()}" }
        }
        return ReminderContent(
            title = kind.title,
            text = headline,
            longText = longText,
            context = day.celebrations.firstOrNull()?.name ?: day.name,
            uri = reading.item.uri,
            color = day.color,
            item = reading.item
        )
    }

    private fun loadOffice(context: Context, kind: ReminderKind): ReminderContent? {
        val what = kind.what ?: return null
        val date = if (what == OfficeTypes.COMPLIES) Hour.currentDate() else AelfDate()
        val office = DayLoader.loadOffice(context, what, date) ?: return null
        val hour = Hour.of(what)

        // The word of the day of this office
        val lectures = office.lectures.map { it.get(0) }
        val word = lectures.firstOrNull { it.key == "office_pericope" } ?: lectures.firstOrNull { it.key == "office_lecture" }
        val excerpt = word?.let { SpeechText.excerpt(it.toHtml().replaceFirst(Regex("^<h3.*?</h3>"), ""), 240) }

        val celebration = office.informations.liturgyOptions.firstOrNull()
        val invitation = hour?.invitation ?: kind.title
        return ReminderContent(
            title = "${kind.title} · ${hour?.moment.orEmpty().replaceFirstChar { it.lowercase() }}",
            text = excerpt ?: invitation,
            longText = listOfNotNull("$invitation.", excerpt?.let { "« $it »" + word.reference?.let { reference -> " ($reference)" }.orEmpty() })
                .joinToString("\n\n"),
            context = celebration?.name?.replaceFirstChar { it.uppercase() },
            uri = SectionLecturesFragment.buildUri(what, date, Readings.region(context), null).toString(),
            color = LiturgicalColor.fromKey(celebration?.color),
            item = null
        )
    }

    private fun loadToRead(context: Context): ReminderContent? {
        val items = Library.loadToRead(context)
        if (items.isEmpty()) {
            return null
        }
        val oldest = items.minByOrNull { it.createdAt } ?: return null
        val title = if (items.size == 1) "Un texte t’attend" else "${items.size} textes t’attendent"
        return ReminderContent(
            title = title,
            text = oldest.title,
            longText = items.sortedBy { it.createdAt }.take(5).joinToString("\n") { "• ${it.title}" },
            context = null,
            uri = Links.LIBRARY,
            color = null,
            item = null
        )
    }

    /** The Gospels left behind, by name when they can be loaded in time */
    private fun loadUnread(context: Context, isFast: Boolean = false): ReminderContent? {
        val days = Meditation.unread(context)
        if (days.isEmpty()) {
            return null
        }
        val deadline = SystemClock.elapsedRealtime() + LOAD_UNREAD_MS
        val lines = days.take(MAX_LINES).mapNotNull { iso ->
            val date = GospelDays.parse(iso) ?: return@mapNotNull null
            val gospel = if (!isFast && SystemClock.elapsedRealtime() < deadline) DayLoader.load(context, date)?.gospel else null
            val name = SimpleDateFormat("EEEE d", Locale.FRANCE).format(date.time).replaceFirstChar { it.uppercase() }
            listOfNotNull(name, gospel?.longTitle, gospel?.item?.reference).joinToString(" · ")
        }
        val others = days.size - lines.size
        val count = if (days.size == 1) "Un Évangile t’attend" else "${days.size} Évangiles t’attendent"
        val streak = Meditation.streak(context)
        return ReminderContent(
            title = count,
            text = if (streak > 1) "Tu n’as pas lu l’Évangile depuis $streak jours" else "Tu peux les reprendre quand tu veux",
            longText = (lines.map { "• $it" } + listOfNotNull(if (others > 0) "… et $others de plus" else null)).joinToString("\n"),
            context = null,
            uri = Links.UNREAD,
            color = null,
            item = null
        )
    }

    // Nothing could be loaded, most likely because there is no network
    private fun fallback(context: Context, reminder: Reminder): ReminderContent {
        val what = reminder.kind.what ?: OfficeTypes.MESSE
        val invitation = Hour.of(what)?.invitation ?: "Quelques minutes pour lire la Parole du jour"
        return ReminderContent(
            title = reminder.kind.title,
            text = invitation,
            longText = invitation,
            context = null,
            uri = SectionLecturesFragment.buildUri(what, AelfDate(), Readings.region(context), null).toString(),
            color = null,
            item = null
        )
    }

    //
    // Intents
    //

    private fun openIntent(context: Context, notificationId: Int, uri: String, listen: Boolean): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, LecturesActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(LecturesActivity.EXTRA_LISTEN, listen)
            .putExtra(LecturesActivity.EXTRA_REMINDER_ID, notificationId)
        val requestCode = notificationId * 2 + if (listen) 1 else 0
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun shareIntent(context: Context, notificationId: Int, date: String): PendingIntent {
        val intent = Intent(context, ShareGospelActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(ReminderReceiver.EXTRA_DATE, date)
        return PendingIntent.getActivity(context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcastIntent(context: Context, notificationId: Int, action: String, date: String? = null): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(ReminderReceiver.EXTRA_REMINDER_ID, notificationId)
            .putExtra(ReminderReceiver.EXTRA_DATE, date)
        return PendingIntent.getBroadcast(context, notificationId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        // This importance makes the notifications show up on top of the current application
        val channel = NotificationChannel(CHANNEL_ID, "Rappels", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Évangile du jour, offices et textes à lire"
        channel.enableVibration(true)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
        manager.deleteNotificationChannel(OLD_CHANNEL_ID)
    }

    private const val MAX_LINES = 5
    private const val LOAD_UNREAD_MS = 4_000L
}
