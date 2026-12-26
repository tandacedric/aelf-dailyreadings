package co.epitre.aelf_lectures.mood

import android.os.Bundle
import androidx.compose.runtime.Composable
import co.epitre.aelf_lectures.LecturesActivity
import co.epitre.aelf_lectures.base.ComposeSectionFragment
import co.epitre.aelf_lectures.shell.Links
import co.epitre.aelf_lectures.shell.NavTab

class MoodFragment : ComposeSectionFragment() {
    private val mood: Mood get() = Mood.fromId(arguments?.getString(ARG_MOOD)) ?: Mood.ANXIOUS

    override val link get() = Links.mood(mood.id)
    override val tab = NavTab.TODAY

    @Composable
    override fun Content(activity: LecturesActivity) = MoodScreen(activity, mood)

    companion object {
        private const val ARG_MOOD = "mood"

        @JvmStatic
        fun newInstance(id: String?) = MoodFragment().apply {
            arguments = Bundle().apply { putString(ARG_MOOD, id) }
        }
    }
}
