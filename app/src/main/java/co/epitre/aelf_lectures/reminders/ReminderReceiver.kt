package co.epitre.aelf_lectures.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import co.epitre.aelf_lectures.gospel.GospelDays
import co.epitre.aelf_lectures.gospel.GospelShare
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.library.LibraryItem
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Receives the alarms and the actions of the notifications. The alarms do not survive a reboot, nor
 * an upgrade: they are also scheduled again from here.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
        val date = intent.getStringExtra(EXTRA_DATE) ?: AelfDate().toIsoString()

        when (intent.action) {
            ACTION_REMIND -> inBackground {
                val reminder = Reminders.read(app).firstOrNull { it.id == reminderId } ?: return@inBackground
                Reminders.schedule(app, reminder)
                if (shouldRing(app, reminder.kind)) {
                    ReminderNotifier.notify(app, reminder, loadContent(app, reminder))
                }
            }

            ACTION_SNOOZE -> {
                ReminderNotifier.cancel(app, reminderId)
                Reminders.snooze(app, reminderId, SNOOZE_DELAY_MS)
            }

            ACTION_TO_READ -> inBackground {
                val reminder = Reminders.read(app).firstOrNull { it.id == reminderId } ?: return@inBackground
                loadContent(app, reminder)?.item?.let { co.epitre.aelf_lectures.library.Library.addToRead(app, it) }
                ReminderNotifier.cancel(app, reminderId)
            }

            ACTION_ASK -> inBackground {
                GospelQuestion.schedule(app)
                if (shouldRing(app, ReminderKind.GOSPEL)) {
                    ReminderNotifier.ask(app, loadContent(app, GOSPEL) ?: return@inBackground)
                }
            }

            // Whether it was read or not
            ACTION_TEST -> inBackground { ReminderNotifier.notify(app, GOSPEL, loadContent(app, GOSPEL)) }

            // On the main thread: the screens may be displayed
            ACTION_MEDITATED -> Meditation.set(app, date, true)
            ACTION_SHARED -> Meditation.setShared(app, date, true)

            ACTION_COPY -> inBackground {
                val gospel = loader.submit<LibraryItem?> { GospelShare.load(app, date) }.get(LOAD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                if (gospel != null) {
                    Handler(Looper.getMainLooper()).post { GospelShare.copy(app, gospel) }
                }
            }

            else -> inBackground { Reminders.scheduleAll(app) }
        }
    }

    /** Once the Gospel is read, or shared, there is no need to insist */
    private fun shouldRing(context: Context, kind: ReminderKind): Boolean {
        val today = AelfDate().toIsoString()
        return when (kind) {
            ReminderKind.GOSPEL -> !Meditation.isDone(context, today)
            ReminderKind.SHARE -> !Meditation.isShared(context, today)
            ReminderKind.UNREAD -> Meditation.streak(context) >= GospelDays.STREAK_TO_NOTIFY
            else -> true
        }
    }

    // The network may be slow or missing, and a receiver only has a few seconds: a simple reminder
    // is better than no reminder.
    private fun loadContent(context: Context, reminder: Reminder): ReminderContent? {
        val loading: Future<ReminderContent?> = loader.submit<ReminderContent?> { ReminderNotifier.loadContent(context, reminder) }
        return try {
            loading.get(LOAD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            loading.cancel(true)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load the content of the reminder", e)
            null
        }
    }

    private fun inBackground(action: () -> Unit) {
        val result = goAsync()
        worker.execute {
            try {
                action()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to handle the reminder", e)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderReceiver"
        private const val LOAD_TIMEOUT_MS = 7_000L
        private const val SNOOZE_DELAY_MS = 60 * 60 * 1000L

        const val ACTION_REMIND = "co.epitre.aelf_lectures.REMIND"
        const val ACTION_SNOOZE = "co.epitre.aelf_lectures.SNOOZE"
        const val ACTION_TO_READ = "co.epitre.aelf_lectures.TO_READ"
        const val ACTION_ASK = "co.epitre.aelf_lectures.ASK"
        const val ACTION_MEDITATED = "co.epitre.aelf_lectures.MEDITATED"
        const val ACTION_SHARED = "co.epitre.aelf_lectures.SHARED"
        const val ACTION_COPY = "co.epitre.aelf_lectures.COPY"
        const val ACTION_TEST = "co.epitre.aelf_lectures.TEST"
        const val EXTRA_REMINDER_ID = "reminder_id"

        /** ISO date of the Gospel */
        const val EXTRA_DATE = "date"

        private val GOSPEL = Reminder(0, ReminderKind.GOSPEL, 0, 0)

        private val worker = Executors.newSingleThreadExecutor()
        private val loader = Executors.newCachedThreadPool()
    }
}
