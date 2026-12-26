package co.epitre.aelf_lectures.home

import androidx.compose.runtime.Composable
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab

class HomeFragment : ComposeSectionFragment() {
    override val link = Links.HOME
    override val tab = NavTab.TODAY

    @Composable
    override fun Content(activity: LecturesActivity) = HomeScreen(activity)
}
