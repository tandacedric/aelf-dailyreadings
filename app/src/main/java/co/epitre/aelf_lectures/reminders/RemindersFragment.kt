package co.epitre.aelf_lectures.reminders

import androidx.compose.runtime.Composable
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab

class RemindersFragment : ComposeSectionFragment() {
    override val link = Links.REMINDERS
    override val tab: NavTab? = null

    @Composable
    override fun Content(activity: LecturesActivity) = RemindersScreen(activity)
}
