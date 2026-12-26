package co.epitre.aelf_lectures.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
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

        when (intent.action) {
            ACTION_REMIND -> inBackground {
                val reminder = Reminders.read(app).firstOrNull { it.id == reminderId } ?: return@inBackground
                Reminders.schedule(app, reminder)
                ReminderNotifier.notify(app, reminder, loadContent(app, reminder))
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
                if (!Meditation.isDone(app, AelfDate())) {
                    val gospel = Reminder(0, ReminderKind.GOSPEL, 0, 0)
                    ReminderNotifier.ask(app, loadContent(app, gospel) ?: return@inBackground)
                }
            }

            // On the main thread: the screens may be displayed
            ACTION_MEDITATED -> Meditation.set(app, AelfDate().toIsoString(), true)

            else -> inBackground { Reminders.scheduleAll(app) }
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
        const val EXTRA_REMINDER_ID = "reminder_id"

        private val worker = Executors.newSingleThreadExecutor()
        private val loader = Executors.newCachedThreadPool()
    }
}
