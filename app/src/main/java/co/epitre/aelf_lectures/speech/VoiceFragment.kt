package co.epitre.aelf_lectures.speech

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab
import co.epitre.aelf_lectures.ui.Aelf
import co.epitre.aelf_lectures.ui.AelfType
import co.epitre.aelf_lectures.ui.Huge
import co.epitre.aelf_lectures.ui.RoundIconButton

/** Choose who reads */
class VoiceFragment : ComposeSectionFragment() {
    override val link = Links.VOICE
    override val tab: NavTab? = null

    @Composable
    override fun Content(activity: LecturesActivity) {
        val colors = Aelf.colors
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            RoundIconButton(
                Huge.Back, "Retour",
                { activity.onBackPressedDispatcher.onBackPressed() },
                Modifier.padding(start = 12.dp, top = 6.dp)
            )
            Column(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 620.dp)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("La voix", style = AelfType.screenTitle, color = colors.ink)
                Text("Touche une voix pour l’écouter, et garde celle qui t’aide à prier.", style = AelfType.body, color = colors.inkSoft)
                VoiceChoice(Modifier.padding(top = 16.dp))
            }
        }
    }
}
