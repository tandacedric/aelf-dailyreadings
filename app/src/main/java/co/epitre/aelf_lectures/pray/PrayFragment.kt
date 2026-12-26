package co.epitre.aelf_lectures.pray

import androidx.compose.runtime.Composable
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab

class PrayFragment : ComposeSectionFragment() {
    override val link = Links.PRAY
    override val tab = NavTab.PRAY

    @Composable
    override fun Content(activity: LecturesActivity) = PrayScreen(activity)
}
