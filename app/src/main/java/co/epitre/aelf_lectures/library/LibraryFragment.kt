package co.epitre.aelf_lectures.library

import androidx.compose.runtime.Composable
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab

class LibraryFragment : ComposeSectionFragment() {
    override val link = Links.LIBRARY
    override val tab = NavTab.LIBRARY

    @Composable
    override fun Content(activity: LecturesActivity) = LibraryScreen(activity)
}
