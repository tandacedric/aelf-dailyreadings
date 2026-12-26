package co.epitre.aelf_lectures.bible;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;


import co.epitre.aelf_lectures.bible.data.bible.BibleBook;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookChapter;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookEntry;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookList;
import co.epitre.aelf_lectures.components.ReadingFragment;
import co.epitre.aelf_lectures.highlights.HighlightPage;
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
    protected HighlightPage getHighlightPage() {
        Bundle args = getArguments();
        if (args == null) {
            return null;
        }
        return new HighlightPage(args.getString(ARG_BOOK_REF, ""), args.getString(ARG_CHAPTER, ""), null);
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

    @NonNull
    private static String getBookName(String bookRef) {
        BibleBookEntry entry = BibleBookList.getInstance().findBookEntry(bookRef);
        return entry == null ? "" : entry.getBookName();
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
        String bookName = getBookName(book_ref);
        if (!bookName.isEmpty()) {
            htmlString.append("<p class=\"book-name\" aria-hidden=\"true\">").append(TextUtils.htmlEncode(bookName)).append("</p>");
        }
        htmlString.append(body);
        Fragment parent = getParentFragment();
        if (parent instanceof BibleBookFragment) {
            htmlString.append(getNextPageHtml(((BibleBookFragment) parent).getNextPageTitle(chapter)));
        }
        htmlString.append("<script>");
        htmlString.append("var highlight=").append(org.json.JSONObject.quote(highlight)).append(";\n");
        htmlString.append("var reference=").append(org.json.JSONObject.quote(reference)).append(";\n");
        htmlString.append("var current_chapter=").append(org.json.JSONObject.quote(chapter)).append(";\n");
        htmlString.append("</script>");
        htmlString.append("<script src=\"js/mark.8.11.1.min.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("<script src=\"js/chapter.js\" charset=\"utf-8\"></script>\n");
        htmlString.append(getHighlightsHtml(bookmark));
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
