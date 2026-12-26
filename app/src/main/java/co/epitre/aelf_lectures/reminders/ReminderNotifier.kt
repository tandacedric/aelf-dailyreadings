package co.epitre.aelf_lectures.reminders

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.WorkerThread
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.R
import co.epitre.aelf_lectures.home.DayLoader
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
import java.util.Calendar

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
)

object ReminderNotifier {
    private const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_TAG = "reminder"
    private const val QUESTION_ID = 200_000

    /** Returns null when there is nothing to say. */
    @SuppressLint("MissingPermission") // Checked by canNotify
    fun notify(context: Context, reminder: Reminder, content: ReminderContent?) {
        if (reminder.kind == ReminderKind.TO_READ && content == null) {
            return // Everything was read: do not disturb
        }
        if (!Reminders.canNotify(context)) {
            return
        }
        createChannel(context)

        val shown = content ?: fallback(context, reminder)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor((shown.color ?: LiturgicalColor.RED).accent(false))
            .setContentTitle(shown.title)
            .setContentText(shown.text)
            .setSubText(shown.context)
            .setStyle(NotificationCompat.BigTextStyle().bigText(shown.longText))
            .setContentIntent(openIntent(context, reminder, shown.uri, false))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        if (reminder.kind != ReminderKind.TO_READ) {
            builder.addAction(0, "Écouter", openIntent(context, reminder, shown.uri, true))
        }
        builder.addAction(0, "Dans 1 heure", broadcastIntent(context, reminder, ReminderReceiver.ACTION_SNOOZE))
        if (shown.item != null) {
            builder.addAction(0, "À lire plus tard", broadcastIntent(context, reminder, ReminderReceiver.ACTION_TO_READ))
        }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_TAG, reminder.id, builder.build())
    }

    /** Asks whether the Gospel was read. The same notification is used all day long. */
    @SuppressLint("MissingPermission") // Checked by canNotify
    fun ask(context: Context, gospel: ReminderContent) {
        if (!Reminders.canNotify(context)) {
            return
        }
        createChannel(context)
        val reminder = Reminder(QUESTION_ID, ReminderKind.GOSPEL, 0, 0)
        val reference = gospel.item?.reference
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor((gospel.color ?: LiturgicalColor.RED).accent(false))
            .setContentTitle(GospelQuestion.TITLE)
            .setContentText(listOfNotNull(gospel.text, reference).joinToString(" · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(gospel.text, reference).joinToString("\n")))
            .setContentIntent(openIntent(context, reminder, gospel.uri, false))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            // Tomorrow has its own Gospel
            .setTimeoutAfter(millisUntilMidnight())
            .addAction(0, "Oui", broadcastIntent(context, reminder, ReminderReceiver.ACTION_MEDITATED))
            .addAction(0, "Lire", openIntent(context, reminder, gospel.uri, false))
            .addAction(0, "Écouter", openIntent(context, reminder, gospel.uri, true))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_TAG, QUESTION_ID, notification)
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

    fun cancelQuestion(context: Context) = cancel(context, QUESTION_ID)

    @JvmStatic
    fun cancel(context: Context, reminderId: Int) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_TAG, reminderId)
    }

    //
    // Content
    //

    @WorkerThread
    fun loadContent(context: Context, reminder: Reminder): ReminderContent? = when (reminder.kind) {
        ReminderKind.TO_READ -> loadToRead(context)
        ReminderKind.GOSPEL, ReminderKind.MASS -> loadMass(context, reminder.kind)
        else -> loadOffice(context, reminder.kind)
    }

    private fun loadMass(context: Context, kind: ReminderKind): ReminderContent? {
        val date = AelfDate()
        val day = DayLoader.load(context, date) ?: return null
        val reading = (if (kind == ReminderKind.GOSPEL) day.gospel else day.readings.firstOrNull()) ?: return null

        val title = listOfNotNull(kind.title, reading.item.reference.takeIf { kind == ReminderKind.GOSPEL }).joinToString(" · ")
        val headline = reading.longTitle ?: reading.excerpt
        val longText = if (kind == ReminderKind.GOSPEL) {
            "$headline\n\n${reading.excerpt}"
        } else {
            day.readings.joinToString("\n") { "${it.shortTitle} · ${it.item.reference.orEmpty()}" }
        }
        return ReminderContent(
            title = title,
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

    private fun openIntent(context: Context, reminder: Reminder, uri: String, listen: Boolean): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri), context, LecturesActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(LecturesActivity.EXTRA_LISTEN, listen)
            .putExtra(LecturesActivity.EXTRA_REMINDER_ID, reminder.id)
        val requestCode = reminder.id * 2 + if (listen) 1 else 0
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun broadcastIntent(context: Context, reminder: Reminder, action: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminder.id)
        return PendingIntent.getBroadcast(context, reminder.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val channel = NotificationChannel(CHANNEL_ID, "Rappels", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Évangile du jour, offices et textes à lire"
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
    }
}
