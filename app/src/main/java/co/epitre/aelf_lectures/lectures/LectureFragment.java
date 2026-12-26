package co.epitre.aelf_lectures.lectures;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import co.epitre.aelf_lectures.LecturesActivity;
import co.epitre.aelf_lectures.components.ReadingFragment;
import co.epitre.aelf_lectures.components.ReadingWebViewClient;
import co.epitre.aelf_lectures.gospel.GospelPage;
import co.epitre.aelf_lectures.lectures.data.OfficeTypes;
import co.epitre.aelf_lectures.lectures.data.office.Lecture;
import co.epitre.aelf_lectures.lectures.data.office.LectureVariants;
import co.epitre.aelf_lectures.highlights.HighlightPage;
import co.epitre.aelf_lectures.library.LibraryItem;
import co.epitre.aelf_lectures.library.Readings;

/**
 * "Lecture" renderer
 */
public class LectureFragment extends ReadingFragment {
    private static final String TAG = "LectureFragment";

    /**
     * The fragment arguments
     */
    public static final String ARG_POSITION = "position";
    public static final String ARG_VARIANT = "variant";
    public static final String ARG_WHAT = "office";
    public static final String ARG_WHEN = "date";

    @Nullable
    private GospelPage gospelPage;

    @Nullable
    @Override
    protected String getReadingKey() {
        Bundle args = getArguments();
        SectionLecturesFragment parent = (SectionLecturesFragment)getParentFragment();
        if (args == null || parent == null) {
            return null;
        }
        return parent.getReadingKey(args.getInt(ARG_POSITION));
    }

    @Nullable
    @Override
    protected HighlightPage getHighlightPage() {
        String key = getReadingKey();
        Bundle args = getArguments();
        SectionLecturesFragment parent = (SectionLecturesFragment)getParentFragment();
        if (key == null || args == null || parent == null) {
            return null;
        }
        return new HighlightPage("", key, () -> parent.getReadingItem(args.getInt(ARG_POSITION)));
    }

    @Nullable
    @Override
    protected LibraryItem createPassage(@NonNull String text, int firstVerse, int lastVerse) {
        Bundle args = getArguments();
        SectionLecturesFragment parent = (SectionLecturesFragment)getParentFragment();
        if (args == null || parent == null) {
            return null;
        }
        LibraryItem reading = parent.getReadingItem(args.getInt(ARG_POSITION));
        return reading == null ? null : Readings.passage(reading, text);
    }

    //
    // Is the Gospel read ?
    //

    @Override
    protected void onPageLoaded() {
        super.onPageLoaded();
        Bundle args = getArguments();
        SectionLecturesFragment parent = (SectionLecturesFragment)getParentFragment();
        if (args == null || parent == null || mWebView == null) {
            return;
        }
        stopGospel();
        gospelPage = GospelPage.of((LecturesActivity) requireActivity(), mWebView, parent.getReadingItem(args.getInt(ARG_POSITION)));
        // The pages around the displayed one are loaded in advance
        if (gospelPage != null && isResumed()) {
            gospelPage.start();
        }
    }

    @Override
    protected void onPageAction(@NonNull String action) {
        if (gospelPage != null) {
            gospelPage.onAction(action);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (gospelPage != null) {
            gospelPage.start();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (gospelPage != null) {
            gospelPage.stop();
        }
    }

    @Override
    public void onDestroyView() {
        stopGospel();
        super.onDestroyView();
    }

    private void stopGospel() {
        if (gospelPage != null) {
            gospelPage.stop();
            gospelPage = null;
        }
    }

    @Override
    protected void loadText() {
        Bundle args = getArguments();
        if (args == null) {
            return;
        }

        // Get the lecture
        int position = args.getInt(ARG_POSITION);
        int variant = args.getInt(ARG_VARIANT);
        String officeName = args.getString(ARG_WHAT, "");
        String officeDate = args.getString(ARG_WHEN, "");

        SectionLecturesFragment parent = (SectionLecturesFragment)getParentFragment();
        if (parent == null) {
            return;
        }

        LectureVariants lectureVariants = parent.getLectureVariants(position);
        if (lectureVariants == null) {
            return;
        }

        Lecture lecture = lectureVariants.get(variant);

        // Did the reader ask for one of the highlights of this page ?
        String target = parent.getTargetHighlight();
        if (hasHighlight(target)) {
            parent.clearTargetHighlight();
        } else {
            target = null;
        }

        // Build HTML
        String body = Readings.pageHtml(parent.getOfficeType(), lecture);
        StringBuilder htmlString = new StringBuilder();
        htmlString.append("<!DOCTYPE html><html").append(target == null ? "" : " class=\"target-pending\"").append("><head>");
        htmlString.append("<link href=\"css/common.css\" type=\"text/css\" rel=\"stylesheet\" media=\"screen\" />");
        htmlString.append("<link href=\"");
        htmlString.append(getThemeCss());
        htmlString.append("\" type=\"text/css\" rel=\"stylesheet\" media=\"screen\" />");
        htmlString.append("<style id=\"page-css\">");
        htmlString.append(getPageCss());
        htmlString.append("</style>");
        htmlString.append("</head>");
        // The numbers of the verses are in the margin
        htmlString.append(body.contains("class=\"verse\"") ? "<body class=\"numbered\">" : "<body>");
        htmlString.append(body);
        if (parent.getOfficeType() == OfficeTypes.MESSE && Readings.isGospel(lecture)) {
            htmlString.append(GospelPage.html(ReadingWebViewClient.ACTION_URL));
        }
        htmlString.append(getNextPageHtml(parent.getNextPageTitle(position)));
        htmlString.append("<script src=\"js/lecture.js\" charset=\"utf-8\"></script>\n");
        htmlString.append(getHighlightsHtml(target));
        htmlString.append("<script src=\"js/copy.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("<script src=\"js/speech.js\" charset=\"utf-8\"></script>\n");
        htmlString.append("</body></html>");

        String reading = htmlString.toString();

        // Build history URL
        StringBuilder UrlString = new StringBuilder();
        if (!officeName.isEmpty()) {
            UrlString.append("aelf:office/");
            UrlString.append(officeDate);
            UrlString.append("/");
            UrlString.append("/");
            UrlString.append(officeName);
            UrlString.append("/");
            UrlString.append(position);
            UrlString.append("#variant=");
            UrlString.append(variant);
        }

        // load content
        this.setWebViewContent(reading, UrlString.toString());
    }
}
