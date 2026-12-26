package co.epitre.aelf_lectures.bible;

import android.os.Bundle;
import android.util.Log;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.webkit.WebView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import org.json.JSONArray;

import java.util.List;

import co.epitre.aelf_lectures.R;
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmark;
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkRepository;
import co.epitre.aelf_lectures.bible.data.bookmark.BibleBookmarkWebBridge;
import co.epitre.aelf_lectures.bible.data.bible.BibleBook;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookChapter;
import co.epitre.aelf_lectures.components.ReadingFragment;
import co.epitre.aelf_lectures.library.LibraryItem;
import co.epitre.aelf_lectures.library.Readings;


public class BibleChapterFragment extends ReadingFragment {
    private static final String TAG = "BibleChapterFragment";

    /**
     * The fragment arguments
     */
    public static final String ARG_HIGHLIGHT = "highlight";
    public static final String ARG_REFERENCE = "reference";
    public static final String ARG_BOOKMARK = "bookmark";
    public static final String ARG_BOOK_REF = "book_ref";
    public static final String ARG_CHAPTER = "chapter";

    private BibleBookmarkWebBridge webBridge;

    @Override
    protected void onWebViewCreated(@NonNull WebView webView) {
        super.onWebViewCreated(webView);
        if (getContext() != null) {
            webBridge = new BibleBookmarkWebBridge(getContext());
            webView.addJavascriptInterface(
                    webBridge,
                    BibleBookmarkWebBridge.INTERFACE_NAME
            );
        }
    }

    @Override
    protected void onWebViewDestroyed(@NonNull WebView webView) {
        super.onWebViewDestroyed(webView);
        webView.removeJavascriptInterface(BibleBookmarkWebBridge.INTERFACE_NAME);
        webBridge = null;
    }

    @Override
    public boolean onContextMenuCreate(ActionMode mode, Menu menu) {
        MenuInflater inflater = mode.getMenuInflater();
        inflater.inflate(R.menu.context_bible, menu);
        return super.onContextMenuCreate(mode, menu);
    }

    @Override
    public boolean onContextMenuPrepare(ActionMode mode, Menu menu) {
        super.onContextMenuPrepare(mode, menu);

        // Remove "Select all" (android.R.id.selectAll) to place bookmark button on main bar
        MenuItem selectAllItem = menu.findItem(android.R.id.selectAll);
        if (selectAllItem != null) {
            selectAllItem.setVisible(false);
        }

        MenuItem saveItem = menu.findItem(R.id.action_bookmark_save);
        MenuItem deleteItem = menu.findItem(R.id.action_bookmark_delete);

        boolean isEditingExisting = webBridge != null && webBridge.isEditingExistingBookmark();

        if (saveItem != null) {
            saveItem.setTitle(isEditingExisting ? R.string.action_bookmark_save : R.string.action_bookmark_add);
            saveItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS | MenuItem.SHOW_AS_ACTION_WITH_TEXT);
        }
        if (deleteItem != null) {
            deleteItem.setVisible(isEditingExisting);
            if (isEditingExisting) {
                deleteItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS | MenuItem.SHOW_AS_ACTION_WITH_TEXT);
            }
        }

        return true;
    }

    @Override
    public boolean onContextMenuItemClicked(ActionMode mode, MenuItem item) {
        if (item.getItemId() == R.id.action_bookmark_save) {
            if (mWebView != null) {
                mWebView.evaluateJavascript("window.AelfBookmarks.saveCurrentSelection();", null);
            }
            mode.finish();
            return true;
        } else if (item.getItemId() == R.id.action_bookmark_delete) {
            if (mWebView != null) {
                mWebView.evaluateJavascript("window.AelfBookmarks.deleteCurrentBookmark();", null);
            }
            mode.finish();
            return true;
        }
        return super.onContextMenuItemClicked(mode, item);
    }

    @Override
    public void onContextMenuDestroy(ActionMode mode) {
        if (mWebView != null) {
            mWebView.evaluateJavascript("window.AelfBookmarks.cancelEditing();", null);
        }
    }

    @Nullable
    @Override
    protected String getReadingKey() {
        Bundle args = getArguments();
        if (args == null) {
            return null;
        }
        return Readings.chapterKey(args.getString(ARG_BOOK_REF, ""), args.getString(ARG_CHAPTER, ""));
    }

    @Nullable
    @Override
    protected LibraryItem createPassage(@NonNull String text, int firstVerse, int lastVerse) {
        Bundle args = getArguments();
        if (args == null) {
            return null;
        }
        return Readings.passage(args.getString(ARG_BOOK_REF, ""), args.getString(ARG_CHAPTER, ""), text, firstVerse, lastVerse);
    }

    @Override
    protected void loadText() {
        // Get arguments
        Bundle args = getArguments();

        // Build content
        StringBuilder htmlString = new StringBuilder();
        String body = "";
        String highlight = "";
        String reference = "";
        String bookmark = "";
        String book_ref = "";
        String chapter = "";
        if (args != null) {
            highlight = args.getString(ARG_HIGHLIGHT, "");
            reference = args.getString(ARG_REFERENCE, "");
            bookmark = args.getString(ARG_BOOKMARK, "");
            book_ref = args.getString(ARG_BOOK_REF, "");
            chapter = args.getString(ARG_CHAPTER, "");
        }
        if (highlight == null) highlight = "";
        if (reference == null) reference = "";
        if (bookmark == null) bookmark = "";
        if (book_ref == null) book_ref = "";
        if (chapter == null) chapter = "";

        if (!book_ref.isEmpty() && !chapter.isEmpty()) {
            BibleBook book = BibleBook.getBook(book_ref);
            try {
                int pos = book.getChapterPosition(chapter);
                BibleBookChapter chapterObj = book.getChapter(pos);
                if (chapterObj != null) {
                    body = chapterObj.getContent();
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to load chapter content for " + book_ref + " " + chapter, e);
            }
        }

        if (body == null) {
            body = "";
        }

        // Fetch bookmarks for this chapter
        JSONArray bookmarksJsonArray = new JSONArray();
        if (getContext() != null && !book_ref.isEmpty() && !chapter.isEmpty()) {
            List<BibleBookmark> bookmarks = BibleBookmarkRepository.getInstance(getContext())
                    .getBookmarksForChapter(book_ref, chapter);
            for (BibleBookmark bm : bookmarks) {
                bookmarksJsonArray.put(bm.toJsonObject());
            }
        }

        if (!bookmark.isEmpty() || !reference.isEmpty()) {
            htmlString.append("<!DOCTYPE html><html class=\"target-pending\"><head>");
        } else {
            htmlString.append("<!DOCTYPE html><html><head>");
        }
        htmlString.append("<link href=\"css/common.css\" type=\"text/css\" rel=\"stylesheet\" media=\"screen\" />");
        htmlString.append("<link href=\"");
        htmlString.append(getThemeCss());
        htmlString.append("\" type=\"text/css\" rel=\"stylesheet\" media=\"screen\" />");
        htmlString.append("<style id=\"page-css\">");
        htmlString.append(getPageCss());
        htmlString.append("</style>");
        htmlString.append("</head><body class=\"bible-chapter\">");
        htmlString.append(body);
        Fragment parent = getParentFragment();
        if (parent instanceof BibleBookFragment) {
            htmlString.append(getNextPageHtml(((BibleBookFragment) parent).getNextPageTitle(chapter)));
        }
        htmlString.append("<script>");
        htmlString.append("var highlight=").append(org.json.JSONObject.quote(highlight)).append(";\n");
        htmlString.append("var reference=").append(org.json.JSONObject.quote(reference)).append(";\n");
        htmlString.append("var target_bookmark=").append(org.json.JSONObject.quote(bookmark)).append(";\n");
        htmlString.append("var current_chapter=").append(org.json.JSONObject.quote(chapter)).append(";\n");
        htmlString.append("var current_book=").append(org.json.JSONObject.quote(book_ref)).append(";\n");
        htmlString.append("var current_bookmarks=").append(bookmarksJsonArray).append(";\n");
        htmlString.append("</script>");
        htmlString.append("<script src=\"js/mark.8.11.1.min.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("<script src=\"js/chapter.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("<script src=\"js/bookmarks.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("<script src=\"js/copy.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("<script src=\"js/speech.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("</body></html>");

        // Build history URL
        StringBuilder UrlString = new StringBuilder();
        if (!book_ref.isEmpty()) {
            UrlString.append("aelf:bible/");
            UrlString.append(book_ref);
            UrlString.append("/");
            UrlString.append(chapter);
        }

        if (!reference.isEmpty()) {
            UrlString.append("#ref=");
            UrlString.append(reference);
        } else if (!bookmark.isEmpty()) {
            UrlString.append("#bookmark=");
            UrlString.append(bookmark);
        }

        // Load content
        this.setWebViewContent(htmlString.toString(), UrlString.toString());
    }
}
