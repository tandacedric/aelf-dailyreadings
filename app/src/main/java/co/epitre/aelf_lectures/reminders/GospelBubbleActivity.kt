package co.epitre.aelf_lectures.reminders

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.BaseActivity
import co.epitre.aelf_lectures.gospel.GospelDays
import co.epitre.aelf_lectures.gospel.GospelShare
import co.epitre.aelf_lectures.home.DayLoader
import co.epitre.aelf_lectures.home.DayReading
import co.epitre.aelf_lectures.home.Meditation
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.speech.Speech
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfTheme
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.Pill
import co.epitre.aelf_lectures.ui.PillStyle
import co.epitre.aelf_lectures.ui.RoundIconButton
import co.epitre.aelf_lectures.ui.Waiting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the bubble opens: the Gospel, without leaving the current application. */
class GospelBubbleActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Meditation.load(this)
        val date = intent.getStringExtra(ReminderReceiver.EXTRA_DATE) ?: AelfDate().toIsoString()
        setContent { AelfTheme { GospelWindow(date, ::openApplication) } }
    }

    private fun openApplication(link: String) {
        startActivity(
            Intent(Intent.ACTION_VIEW, link.toUri(), this, LecturesActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(LecturesActivity.EXTRA_REMINDER_ID, intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1))
        )
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun GospelWindow(date: String, onOpen: (String) -> Unit) {
        val colors = Aelf.colors
        var gospel by remember { mutableStateOf<DayReading?>(null) }
        var isLoading by remember { mutableStateOf(true) }
        LaunchedEffect(date) {
            gospel = withContext(Dispatchers.IO) { GospelDays.parse(date)?.let { DayLoader.load(applicationContext, it) }?.gospel }
            isLoading = false
        }

        Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
            val loaded = gospel
            if (loaded == null) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                    Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally
                ) {
                    if (isLoading) {
                        Waiting()
                    } else {
                        Text("L’Évangile du jour n’a pas pu être chargé. Vérifie ta connexion.", style = AelfType.body, color = colors.inkSoft)
                        Pill("Ouvrir l’application", { onOpen(Links.HOME) })
                    }
                }
                return@Column
            }

            Row(
                Modifier.padding(start = 24.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically
            ) {
                FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                    Text("Évangile du jour", style = AelfType.label, color = colors.accent)
                    Text(loaded.item.reference.orEmpty(), style = AelfType.label, color = colors.ink)
                }
                RoundIconButton(Huge.Copy, "Copier l’Évangile", { GospelShare.copy(this@GospelBubbleActivity, loaded.item) }, tint = colors.inkSoft, size = 44.dp)
                RoundIconButton(Huge.Share, "Partager l’Évangile", { GospelShare.share(this@GospelBubbleActivity, loaded.item) }, tint = colors.inkSoft, size = 44.dp)
            }
            SelectionContainer(Modifier.weight(1f)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
                    Text(loaded.longTitle ?: loaded.shortTitle, style = AelfType.reading, color = colors.accent)
                    Spacer(Modifier.size(14.dp))
                    Text(loaded.item.text, style = AelfType.scripture, color = colors.ink)
                }
            }
            HorizontalDivider(color = colors.line, thickness = 1.dp)
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                val isPlaying = Speech.state.isPlaying && Speech.isCurrent(loaded.track.key)
                Pill(
                    if (isPlaying) "Pause" else "Écouter",
                    { if (Speech.isCurrent(loaded.track.key)) Speech.toggle() else Speech.play(applicationContext, listOf(loaded.track)) },
                    icon = if (isPlaying) Huge.PauseFilled else Huge.PlayFilled,
                    style = PillStyle.FILLED
                )
                val isDone = date in Meditation.days
                Pill(if (isDone) "Lu" else "J’ai lu", { Meditation.set(applicationContext, date, !isDone) }, icon = Huge.Done, style = if (isDone) PillStyle.TINTED else PillStyle.OUTLINED)
                Spacer(Modifier.weight(1f))
                // The bubble may be narrow, and the characters large
                if (LocalConfiguration.current.run { screenWidthDp / fontScale } > 330) {
                    Pill("Ouvrir", { onOpen(loaded.item.uri) })
                } else {
                    RoundIconButton(Huge.Right, "Ouvrir dans l’application", { onOpen(loaded.item.uri) }, background = colors.surfaceSoft, size = 44.dp)
                }
            }
        }
    }

    companion object {
        const val EXTRA_NOTIFICATION_ID = "notification_id"
    }
}
