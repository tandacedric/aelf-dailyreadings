package co.epitre.aelf_lectures.base

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.net.toUri
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.shell.NavTab
import co.epitre.aelf_lectures.ui.AelfTheme

/** A section which draws the whole screen, including its title. */
abstract class ComposeSectionFragment : SectionFragment() {
    protected abstract val link: String
    protected abstract val tab: NavTab?

    @Composable
    protected abstract fun Content(activity: LecturesActivity)

    override fun getUri(): Uri = link.toUri()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        super.onCreateView(inflater, container, savedInstanceState)
        val lecturesActivity = requireActivity() as LecturesActivity
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { AelfTheme { Content(lecturesActivity) } }
        }
    }

    override fun onStart() {
        super.onStart()
        activity.shell.showNavigation(tab)
    }
}

/** Open any link known by the application */
fun LecturesActivity.open(link: String) = onIntent(Intent(Intent.ACTION_VIEW, link.toUri()))
