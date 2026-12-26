package co.epitre.aelf_lectures.gospel

import android.app.Activity
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.annotation.WorkerThread
import co.epitre.aelf_lectures.home.DayLoader
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.library.Background
import co.epitre.aelf_lectures.library.ItemKind
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.reminders.ReminderReceiver
import java.text.SimpleDateFormat
import java.util.Locale

/** Give the whole Gospel to someone, and remember that it was done. */
object GospelShare {
    private const val SOURCE = "https://www.aelf.org"

    /** The Gospel, as it is received by someone who does not have the application */
    fun text(gospel: LibraryItem, date: AelfDate): String {
        val day = SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(date.time)
        val title = gospel.title.removePrefix("Évangile").trimStart(' ', '\u00A0', ':').takeIf { it.isNotEmpty() }
        val reference = gospel.reference?.takeIf { it.isNotEmpty() }?.let { "($it)" }
        val headline = listOfNotNull(title, reference).joinToString(" ")
        return listOf("Évangile du $day\n$headline".trim(), gospel.text.trim(), "Texte : AELF, $SOURCE").joinToString("\n\n")
    }

    /** ISO date of a Gospel of the mass. Null for any other text. */
    @JvmStatic
    fun dateOf(item: LibraryItem?): String? =
        if (item != null && item.kind == ItemKind.READING && item.title.startsWith("Évangile") && "/messe#" in item.key) {
            item.key.substringBefore('/')
        } else {
            null
        }

    @WorkerThread
    fun load(context: Context, date: String): LibraryItem? =
        GospelDays.parse(date)?.let { DayLoader.load(context, it) }?.gospel?.item

    @JvmStatic
    fun share(activity: Activity, gospel: LibraryItem) {
        val date = dateOf(gospel) ?: return
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, gospel.title)
            .putExtra(Intent.EXTRA_TEXT, text(gospel, GospelDays.parse(date) ?: return))
        // Called once the reader chose where to share it
        val onShared = PendingIntent.getBroadcast(
            activity, date.hashCode(),
            Intent(activity, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_SHARED).putExtra(ReminderReceiver.EXTRA_DATE, date),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        activity.startActivity(Intent.createChooser(intent, "Partager l’Évangile", onShared.intentSender))
    }

    /** Must be called from the main thread */
    fun copy(context: Context, gospel: LibraryItem) {
        val date = dateOf(gospel) ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Évangile", text(gospel, GospelDays.parse(date) ?: return)))
        Meditation.setShared(context, date, true)
        // Starting with Android 13, the system itself shows what was copied
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Évangile copié : colle-le où tu veux", Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Opens the list of the applications, right from a notification: only an activity is allowed to do so.
 * It does not show anything by itself.
 */
class ShareGospelActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val date = intent.getStringExtra(ReminderReceiver.EXTRA_DATE) ?: AelfDate().toIsoString()
        val app = applicationContext
        Background.load({ GospelShare.load(app, date) }) { gospel ->
            if (isFinishing || isDestroyed) {
                return@load
            }
            if (gospel == null) {
                Toast.makeText(app, "L’Évangile n’a pas pu être chargé. Vérifie ta connexion.", Toast.LENGTH_LONG).show()
            } else {
                GospelShare.share(this, gospel)
            }
            finish()
        }
    }
}
