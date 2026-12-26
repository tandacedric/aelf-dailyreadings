package co.epitre.aelf_lectures.bible

import android.app.SearchManager
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceManager
import co.epitre.aelf_lectures.R
import co.epitre.aelf_lectures.base.SectionFragment
import co.epitre.aelf_lectures.bible.data.bible.BibleController
import co.epitre.aelf_lectures.settings.SettingsActivity
import co.epitre.aelf_lectures.shell.NavTab
import androidx.core.net.toUri
import androidx.core.content.edit

/**
 * Created by jean-tiare on 12/03/18.
 */
class SectionBibleFragment : SectionFragment() {

    private var initialized = false
    private var mFragmentManager: FragmentManager? = null
    private var settings: SharedPreferences? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        super.onCreateView(inflater, container, savedInstanceState)

        // Init the search engine asynchronously
        BibleController.getInstance()

        val act = activity ?: return null

        // Load settings
        settings = PreferenceManager.getDefaultSharedPreferences(act.applicationContext)

        // Inflate the layout for this fragment
        val view = inflater.inflate(R.layout.fragment_section_bible, container, false)

        // Get fragment manager
        mFragmentManager = childFragmentManager

        // Load intent
        val intent = act.intent
        val uri = requestedUri

        // Load selected state
        if (initialized) {
            // Coming from back button. Re-Attach fragment
        } else if (savedInstanceState != null) {
            // Nothing to do
        } else if (uri != null) {
            // Load requested URL
            onLink(uri)
        } else if (Intent.ACTION_SEARCH == intent.action) {
            onSearch(intent.getStringExtra(SearchManager.QUERY))
        } else {
            // load default page
            onLink(null)
        }

        initialized = true
        return view
    }

    fun onLink(uri: Uri?) {
        if (mFragmentManager == null) {
            return
        }

        // Route
        var newBibleFragment: Fragment? = if (uri == null) {
            // To the menu fragment, first page
            BibleMenuFragment.newInstance(0)
        } else {
            val path = uri.path
            when (path) {
                null -> BibleBookFragment.newInstance(uri)
                "/bible", "/bible/home" -> BibleMenuFragment.newInstance(uri)
                "/search" -> BibleSearchFragment.newInstance(uri)
                else -> BibleBookFragment.newInstance(uri)
            }
        }

        // Handle errors when parsing the URL
        if (newBibleFragment == null) {
            // Fallback on the menu fragment (instead of crashing miserably)
            newBibleFragment = if (uri != null) {
                BibleMenuFragment.newInstance(uri)
            } else {
                BibleMenuFragment.newInstance(0)
            }
        }

        // Start selected fragment
        setFragment(newBibleFragment)
    }

    override fun onSearch(query: String?) {
        var url = "https://www.aelf.org/search?query=" + (if (query != null) Uri.encode(query) else "")
        val current = currentBibleFragment
        if (current is BibleBookFragment) {
            val bookRef = current.bookRef
            if (!bookRef.isNullOrEmpty() && bookRef.trim().isNotEmpty()) {
                url += "&filter=" + Uri.encode(bookRef.trim())
            }
        }
        val uri = url.toUri()
        onLink(uri)
    }

    private val currentBibleFragment: BibleFragment?
        get() = mFragmentManager?.findFragmentById(R.id.bible_container) as? BibleFragment

    private fun setFragment(newBibleFragment: Fragment) {
        val fm = mFragmentManager ?: return
        val fragmentTransaction = fm.beginTransaction()
        fragmentTransaction.replace(R.id.bible_container, newBibleFragment)
        fragmentTransaction.addToBackStack(null)
        fragmentTransaction.commit()
    }

    //
    // API
    //

    override fun getUri(): Uri {
        var route = ""
        val currentBibleFragment = currentBibleFragment
        if (currentBibleFragment != null) {
            route = currentBibleFragment.route
        }
        return "https://www.aelf.org$route".toUri()
    }

    fun getTitle(): String {
        val currentBibleFragment = currentBibleFragment
        if (currentBibleFragment != null) {
            return currentBibleFragment.title
        }
        return "Bible de la liturgie"
    }

    //
    // Lifecycle
    //

    override fun onStart() {
        super.onStart()
        // The pages of a book change this, see their own "onStart"
        activity.shell.showNavigation(NavTab.BIBLE)
    }

    override fun onPause() {
        val lastPage = getUri()
        val path = lastPage.path

        if (path != null && path.startsWith("/bible/") && path.split("/").size == 4) {
            // Persist the last read location in a Bible Book
            settings?.edit {
                this.putString(SettingsActivity.KEY_BIBLE_LAST_PAGE, lastPage.toString())
            }
        }

        super.onPause()
    }

    //
    // Events
    //

    fun onShare(): Boolean {
        // Get current URL
        val uri = getUri().toString()

        // Get current webview title
        val title = getTitle()

        // Build share message
        val message = "$title: $uri"

        activity.shareText(title, message)

        // All done !
        return true
    }

    companion object {
        const val TAG = "SectionBibleFragment"
    }
}
