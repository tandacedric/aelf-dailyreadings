package co.epitre.aelf_lectures.speech

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.R
import co.epitre.aelf_lectures.ui.DayAccent

/**
 * Keeps the voice alive when the screen is off, and controllable from the lock screen.
 */
class SpeechService : Service(), Speech.Listener {
    private lateinit var session: MediaSession
    private lateinit var wakeLock: PowerManager.WakeLock
    private var isForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, TAG).apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = Speech.resume()
                override fun onPause() = Speech.pause()
                override fun onSkipToNext() = Speech.nextTrack()
                override fun onSkipToPrevious() = Speech.previousTrack()
                override fun onStop() = Speech.stop()
            })
            isActive = true
        }
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "aelf:speech").apply {
            setReferenceCounted(false)
        }
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> Speech.toggle()
            ACTION_NEXT -> Speech.nextTrack()
            ACTION_PREVIOUS -> Speech.previousTrack()
            ACTION_STOP -> Speech.stop()
        }

        // The system requires a notification, even if there is nothing left to say
        showForeground(Speech.state)
        Speech.addListener(this)
        return START_NOT_STICKY
    }

    override fun onSpeechChanged(state: SpeechState) {
        if (!state.isActive) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        if (state.isPlaying) {
            wakeLock.acquire(WAKE_LOCK_TIMEOUT_MS)
        } else if (wakeLock.isHeld) {
            wakeLock.release()
        }

        updateSession(state)
        if (isForeground) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, buildNotification(state))
        }
    }

    override fun onDestroy() {
        Speech.removeListener(this)
        if (wakeLock.isHeld) {
            wakeLock.release()
        }
        session.release()
        super.onDestroy()
    }

    /** The application was swiped away: do not leave a voice without a face. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        Speech.stop()
    }

    private fun showForeground(state: SpeechState) {
        val notification = buildNotification(state)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForeground = true
        } catch (e: RuntimeException) {
            // The system may refuse if the application just went to the background. The voice still
            // works, as long as the application is visible.
            Log.w(TAG, "Failed to move to the foreground", e)
        }
    }

    private fun updateSession(state: SpeechState) {
        val track = state.track ?: return
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.subtitle)
                .build()
        )
        val playbackState = if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session.setPlaybackState(
            PlaybackState.Builder()
                .setState(playbackState, PlaybackState.PLAYBACK_POSITION_UNKNOWN, Speech.rate)
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE
                        or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
                        or PlaybackState.ACTION_STOP
                )
                .build()
        )
    }

    private fun buildNotification(state: SpeechState): Notification {
        val track = state.track

        val open = Intent(this, LecturesActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            track?.uri?.let {
                action = Intent.ACTION_VIEW
                data = Uri.parse(it)
            }
        }
        val contentIntent = PendingIntent.getActivity(
            this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(DayAccent.accent(false))
            .setContentTitle(track?.title ?: getString(R.string.app_name))
            .setContentText(track?.subtitle)
            .setContentIntent(contentIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(state.isPlaying)
            .setShowWhen(false)
            .addAction(action(R.drawable.ic_speech_previous, "Précédent", ACTION_PREVIOUS))
            .addAction(
                if (state.isPlaying) action(R.drawable.ic_speech_pause, "Pause", ACTION_TOGGLE)
                else action(R.drawable.ic_speech_play, "Reprendre", ACTION_TOGGLE)
            )
            .addAction(action(R.drawable.ic_speech_next, "Suivant", ACTION_NEXT))
            .addAction(action(R.drawable.ic_speech_stop, "Arrêter", ACTION_STOP))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun action(icon: Int, title: String, action: String): Notification.Action {
        val intent = Intent(this, SpeechService::class.java).setAction(action)
        val pendingIntent = PendingIntent.getService(
            this, action.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Action.Builder(Icon.createWithResource(this, icon), title, pendingIntent).build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Lecture à voix haute", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Commandes de la lecture en cours"
            channel.setShowBadge(false)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "SpeechService"
        private const val CHANNEL_ID = "speech"
        private const val NOTIFICATION_ID = 1
        private const val WAKE_LOCK_TIMEOUT_MS = 60 * 60 * 1000L

        private const val ACTION_TOGGLE = "toggle"
        private const val ACTION_NEXT = "next"
        private const val ACTION_PREVIOUS = "previous"
        private const val ACTION_STOP = "stop"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, SpeechService::class.java))
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Can not start the service from the background", e)
            }
        }
    }
}
