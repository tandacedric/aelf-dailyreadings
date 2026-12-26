package co.epitre.aelf_lectures.reminders

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.app.NotificationCompat
import androidx.core.app.PendingIntentCompat
import androidx.core.app.Person
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.R
import co.epitre.aelf_lectures.shell.Links

/**
 * The Gospel in a bubble which floats above the other applications. The phone only allows it to the
 * conversations, and once the reader agreed from its settings: the notification remains the rule.
 */
object GospelBubble {
    private const val SHORTCUT_ID = "gospel"
    private const val NAME = "Évangile du jour"
    private const val WINDOW_HEIGHT_DP = 620

    /** Since Android 11, the bubbles are part of the settings of the phone */
    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun isAllowed(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                manager.areBubblesEnabled() && manager.bubblePreference != NotificationManager.BUBBLE_PREFERENCE_NONE
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                @Suppress("DEPRECATION") manager.areBubblesAllowed()
            else -> false
        }
    }

    /** The phone only has a setting for it: nothing can be asked from here */
    @RequiresApi(Build.VERSION_CODES.R)
    fun openSettings(context: Context) {
        val intents = listOf(Settings.ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS, Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        for (action in intents) {
            try {
                context.startActivity(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                return
            } catch (e: ActivityNotFoundException) {
                // Not available on this phone: try the next one
            }
        }
    }

    /** Turns the notification into a bubble. The message is what the bubble says when it shows up. */
    fun addTo(builder: NotificationCompat.Builder, context: Context, notificationId: Int, date: String, message: String, color: Int) {
        val icon = IconCompat.createWithAdaptiveBitmap(icon(context, color, isAdaptive = true))
        val gospel = Person.Builder().setKey(SHORTCUT_ID).setName(NAME).setIcon(icon).setImportant(true).build()
        ShortcutManagerCompat.pushDynamicShortcut(
            context,
            ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
                .setShortLabel(NAME)
                .setIcon(icon)
                .setPerson(gospel)
                .setLongLived(true)
                .setIntent(Intent(Intent.ACTION_VIEW, Uri.parse(Links.HOME), context, LecturesActivity::class.java))
                .build()
        )

        // The system adds what it needs to the intent
        val window = PendingIntentCompat.getActivity(
            context, notificationId,
            Intent(context, GospelBubbleActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(ReminderReceiver.EXTRA_DATE, date)
                .putExtra(GospelBubbleActivity.EXTRA_NOTIFICATION_ID, notificationId),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT, true
        ) ?: return
        builder
            .setShortcutId(SHORTCUT_ID)
            .addPerson(gospel)
            .setStyle(
                NotificationCompat.MessagingStyle(Person.Builder().setName("Moi").build())
                    .addMessage(message, System.currentTimeMillis(), gospel)
            )
            .setBubbleMetadata(
                NotificationCompat.BubbleMetadata.Builder(window, icon)
                    .setDesiredHeight(WINDOW_HEIGHT_DP)
                    .setAutoExpandBubble(false)
                    .setSuppressNotification(false)
                    .build()
            )
    }

    /** A cross on a disc. The adaptive icons are cut by the system: only their center is visible. */
    fun icon(context: Context, color: Int, isAdaptive: Boolean): Bitmap {
        val density = context.resources.displayMetrics.density
        val size = ((if (isAdaptive) 108 else 48) * density).toInt()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        if (isAdaptive) {
            canvas.drawColor(color)
        } else {
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }
        AppCompatResources.getDrawable(context, R.drawable.ic_notification)?.mutate()?.run {
            val glyph = ((if (isAdaptive) 40 else 26) * density).toInt()
            val start = (size - glyph) / 2
            setBounds(start, start, start + glyph, start + glyph)
            setTint(android.graphics.Color.WHITE)
            draw(canvas)
        }
        return bitmap
    }
}
