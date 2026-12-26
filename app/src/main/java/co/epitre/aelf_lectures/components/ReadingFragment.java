package co.epitre.aelf_lectures.components;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.ActionMode;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.preference.PreferenceManager;
import androidx.lifecycle.Lifecycle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import co.epitre.aelf_lectures.LecturesActivity;
import co.epitre.aelf_lectures.R;
import co.epitre.aelf_lectures.components.webviewpool.WebViewPoolManager;
import co.epitre.aelf_lectures.highlights.HighlightPage;
import co.epitre.aelf_lectures.highlights.PageHighlights;
import co.epitre.aelf_lectures.library.LibraryItem;
import co.epitre.aelf_lectures.library.Readings;
import co.epitre.aelf_lectures.notes.NoteFragment;
import co.epitre.aelf_lectures.shell.ReadingHost;
import co.epitre.aelf_lectures.speech.Speech;
import co.epitre.aelf_lectures.speech.SpeechSegment;
import co.epitre.aelf_lectures.speech.SpeechState;
import co.epitre.aelf_lectures.speech.SpeechWord;
import co.epitre.aelf_lectures.ui.Appearance;


public abstract class ReadingFragment extends Fragment implements AelfWebView.ContextMenuListener, Speech.Listener {
    private static final String TAG = "ReadingFragment";

    /**
     * Views
     */
    private View mWebviewPlaceHolder;
    protected AelfWebView mWebView;

    /**
     * Internals
     */

    private LecturesActivity lecturesActivity;
    private boolean isPageLoaded = false;
    private boolean isListening = false;
    private List<String> speakingIds = Collections.emptyList();
    private PageHighlights highlights;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Get context
        this.lecturesActivity = (LecturesActivity) getActivity();

        // Build UI
        return inflater.inflate(R.layout.fragment_lecture, container, false);
    }

    protected void setWebViewContent(@NonNull String content, String historyURL) {
        if (mWebView == null) {
            return;
        }

        isPageLoaded = false;
        mWebView.loadDataWithBaseURL(
                "file:///android_asset/",
                content,
                "text/html",
                "utf-8",
                historyURL
        );
    }

    /**
     * The reader touched one of the actions of the page
     */
    protected void onPageAction(@NonNull String action) {
    }

    protected void onPageLoaded() {
        isPageLoaded = true;
        isListening = false;
        speakingIds = Collections.emptyList();
        onSpeechChanged(Speech.getState());
    }

    /**
     * Link to the next page, at the end of the text
     */
    @NonNull
    protected static String getNextPageHtml(@Nullable String title) {
        if (title == null || title.isEmpty()) {
            return "";
        }
        return "<a class=\"next-page\" href=\"" + ReadingWebViewClient.NEXT_PAGE_URL + "\"><span>Suite</span>" + TextUtils.htmlEncode(title) + "</a>";
    }

    private void showNextPage() {
        Fragment parent = getParentFragment();
        if (parent instanceof ReadingHost) {
            ((ReadingHost) parent).showNextPage();
        }
    }

    /*
     * Listen
     */

    /**
     * Identify the text of the page, to follow the voice
     */
    @Nullable
    protected abstract String getReadingKey();

    @Override
    public void onSpeechChanged(@NonNull SpeechState state) {
        if (mWebView == null || !isPageLoaded) {
            return;
        }

        String key = getReadingKey();
        boolean isCurrent = key != null && Speech.isCurrent(key);
        SpeechSegment segment = isCurrent ? state.getSegment() : null;
        List<String> ids = segment == null ? Collections.emptyList() : segment.getIds();

        if (isCurrent != isListening) {
            isListening = isCurrent;
            mWebView.evaluateJavascript("set_listening("+isCurrent+");", null);
        }
        if (!ids.equals(speakingIds)) {
            speakingIds = ids;
            mWebView.evaluateJavascript("set_speaking("+new JSONArray(ids)+");", null);
        }
    }

    @Override
    public void onWord(@NonNull SpeechWord word) {
        if (mWebView != null && isPageLoaded && isListening) {
            mWebView.evaluateJavascript("set_word("+JSONObject.quote(word.getText())+","+word.getLinePosition()+");", null);
        }
    }

    /*
     * Highlights
     */

    /**
     * Identify the page, to store what is highlighted there
     */
    @Nullable
    protected abstract HighlightPage getHighlightPage();

    /**
     * Highlights of the page, to add at its end. The target is the one to show, if any.
     */
    @NonNull
    protected String getHighlightsHtml(@Nullable String target) {
        return highlights == null ? "" : highlights.html(target);
    }

    protected boolean hasHighlight(@Nullable String id) {
        return highlights != null && highlights.has(id);
    }

    /*
     * Actions on the selected text
     */

    /**
     * Build an item from the selected text. The verses are 0 when unknown.
     */
    @Nullable
    protected abstract LibraryItem createPassage(@NonNull String text, int firstVerse, int lastVerse);

    @Override
    public boolean onContextMenuCreate(ActionMode mode, Menu menu) {
        mode.getMenuInflater().inflate(R.menu.context_reading, menu);
        // The floating menu starts with these ones
        menu.findItem(R.id.action_passage_highlight).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        menu.findItem(R.id.action_passage_note).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onContextMenuPrepare(ActionMode mode, Menu menu) {
        // Remove "Translate" / "Traduire" if present
        for (int i = menu.size() - 1; i >= 0; i--) {
            MenuItem item = menu.getItem(i);
            CharSequence title = item.getTitle();
            if (title != null) {
                String titleStr = title.toString().toLowerCase(Locale.ROOT);
                if (titleStr.contains("translate") || titleStr.contains("traduire")) {
                    menu.removeItem(item.getItemId());
                }
            }
        }
        return true;
    }

    @Override
    public boolean onContextMenuItemClicked(ActionMode mode, MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.action_passage_highlight) {
            if (highlights != null) {
                // Closing the menu clears the selection
                highlights.addSelection(mode::finish);
            }
            return true;
        }
        if (itemId != R.id.action_passage_favorite && itemId != R.id.action_passage_to_read
                && itemId != R.id.action_passage_listen && itemId != R.id.action_passage_note) {
            return false;
        }
        if (mWebView == null) {
            return true;
        }

        mWebView.evaluateJavascript("get_selected_passage();", json -> {
            mode.finish();
            LibraryItem passage = parsePassage(json);
            if (passage == null) {
                Toast.makeText(lecturesActivity, R.string.copy_failed, Toast.LENGTH_SHORT).show();
            } else if (itemId == R.id.action_passage_favorite) {
                lecturesActivity.getShell().toggleFavorite(passage);
            } else if (itemId == R.id.action_passage_to_read) {
                lecturesActivity.getShell().toggleToRead(passage);
            } else if (itemId == R.id.action_passage_note) {
                NoteFragment.open(lecturesActivity, passage);
            } else {
                Speech.play(lecturesActivity, Collections.singletonList(Readings.track(passage)));
            }
        });
        return true;
    }

    @Nullable
    private LibraryItem parsePassage(@Nullable String json) {
        try {
            JSONObject passage = new JSONObject(json == null ? "" : json);
            String text = passage.getString("text");
            return text.isEmpty() ? null : createPassage(text, passage.getInt("first"), passage.getInt("last"));
        } catch (JSONException e) {
            return null;
        }
    }

    @Override
    public void onContextMenuDestroy(ActionMode mode) {
    }

    /*
     * Copy
     */

    /**
     * Copy the whole text of the currently displayed page of a pager to the clipboard.
     *
     * @param context UI context
     * @param fragmentManager Fragment manager of the pager
     * @param title Title to use instead of the title of the page, if any
     */
    public static void copyDisplayedText(@NonNull Context context, @NonNull FragmentManager fragmentManager, @Nullable String title) {
        // The pager only resumes the page being displayed
        for (Fragment fragment: fragmentManager.getFragments()) {
            if (fragment instanceof ReadingFragment && fragment.isResumed()) {
                ((ReadingFragment) fragment).copyText(context, title);
                return;
            }
        }

        // Still loading
        Toast.makeText(context, R.string.copy_failed, Toast.LENGTH_SHORT).show();
    }

    private void copyText(@NonNull Context context, @Nullable String title) {
        if (mWebView == null) {
            return;
        }

        String jsTitle = title == null ? "null" : JSONObject.quote(title);
        mWebView.evaluateJavascript("get_displayed_text("+jsTitle+");", jsonText -> {
            String text = parseJsString(jsonText);
            if (text.isEmpty()) {
                Toast.makeText(context, R.string.copy_failed, Toast.LENGTH_SHORT).show();
                return;
            }

            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text));

            // Starting with Android 13, the system itself tells the user that a text was copied
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(context, R.string.copy_done, Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Javascript results are JSON encoded
    private static String parseJsString(@Nullable String json) {
        if (json == null) {
            return "";
        }
        try {
            Object value = new JSONTokener(json).nextValue();
            return value instanceof String ? (String) value : "";
        } catch (JSONException e) {
            return "";
        }
    }

    /*
     * Lifecycle
     */

    @Override
    public void onViewCreated(@NonNull View rootView, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(rootView, savedInstanceState);

        // Get and install the WebView
        mWebView = WebViewPoolManager.getInstance().borrowWebView(requireContext());
        mWebviewPlaceHolder = replaceView(R.id.LectureView, rootView, mWebView);

        // Install theme and styling hooks
        mWebView.setWebViewClient(new ReadingWebViewClient(lecturesActivity, mWebView, this::onPageLoaded, this::showNextPage, this::onPageAction));

        // Install Zoom support
        mWebView.setOnTouchListener(new ReadingPinchToZoomListener(getContext(), mWebView));

        // Install the actions on the selected text
        mWebView.registerContextMenuListener(this);

        // Do not turn the screen off while reading
        rootView.setKeepScreenOn(true);

        // Install the highlights
        highlights = new PageHighlights(lecturesActivity, mWebView, this::getHighlightPage);
        highlights.attach();

        // Follow the choices of the reader
        PreferenceManager.getDefaultSharedPreferences(requireContext().getApplicationContext())
                .registerOnSharedPreferenceChangeListener(appearanceListener);

        // Load content
        loadText();

        // Accessibility
        setAccessibilityVisible(false);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        PreferenceManager.getDefaultSharedPreferences(requireContext().getApplicationContext())
                .unregisterOnSharedPreferenceChangeListener(appearanceListener);

        // Get rootView
        View rootView = getView();
        if (rootView == null) {
            return;
        }

        highlights.detach();
        highlights = null;

        // Release WebView references, allow them to be garbage collected
        replaceView(R.id.LectureView, rootView, mWebviewPlaceHolder);
        mWebView.setOnTouchListener(null);
        mWebView.registerContextMenuListener(null);
        mWebView.setWebViewClient(null);
        WebViewPoolManager.getInstance().releaseWebView(mWebView);
        mWebviewPlaceHolder = null;
        mWebView = null;
    }

    @Override
    public void onResume() {
        super.onResume();
        setAccessibilityVisible(true);
        Speech.addListener(this);
    }

    @Override
    public void onPause() {
        super.onPause();
        setAccessibilityVisible(false);
        Speech.removeListener(this);
        // Only when the reader turned the page: coming back from another application changes nothing
        if (highlights != null && lecturesActivity.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            highlights.close();
        }
    }

    private void setAccessibilityVisible(boolean visible) {
        View rootView = getView();
        if (rootView == null) {
            return;
        }

        rootView.setImportantForAccessibility(visible
                ? View.IMPORTANT_FOR_ACCESSIBILITY_YES
                : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        );
    }

    /*
     * Internal tools
     */

    private int getFontWeightAdjustment() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Configuration config = getResources().getConfiguration();
            return config.fontWeightAdjustment;
        }
        return 0;
    }

    protected String getThemeCss() {
        String themeName = this.lecturesActivity.getNightMode() ? "dark":"light";
        return "css/theme-"+themeName+".css";
    }

    /**
     * What the reader chose: colors, font and space between the lines
     */
    protected String getPageCss() {
        int baseFontWeight = 400 + getFontWeightAdjustment();
        return Appearance.pageCss(this.lecturesActivity.getNightMode()) + "body {font-weight: " + baseFontWeight + ";}";
    }

    private final SharedPreferences.OnSharedPreferenceChangeListener appearanceListener = (preferences, key) -> {
        if (Appearance.isAppearanceKey(key) && mWebView != null) {
            mWebView.evaluateJavascript("set_style("+JSONObject.quote(getPageCss())+");", null);
        }
    };

    private View replaceView(@IdRes int id, View rootView, View newView) {
        // Locate view location
        View oldView = rootView.findViewById(id);
        ViewGroup parentView = (ViewGroup)oldView.getParent();
        int viewIndex = parentView.indexOfChild(oldView);

        // Preserve IDs
        newView.setId(oldView.getId());

        // Swap views, preserving layout
        parentView.removeView(oldView);
        parentView.addView(
                newView,
                viewIndex,
                oldView.getLayoutParams()
        );

        return oldView;
    }

    /**
     * Interface
     */

    abstract protected void loadText();
}
