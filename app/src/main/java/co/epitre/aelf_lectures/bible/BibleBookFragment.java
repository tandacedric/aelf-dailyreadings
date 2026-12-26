package co.epitre.aelf_lectures.bible;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager.widget.ViewPager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import co.epitre.aelf_lectures.LecturesActivity;
import co.epitre.aelf_lectures.R;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookChapter;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookEntry;
import co.epitre.aelf_lectures.bible.data.bible.BibleBookList;
import co.epitre.aelf_lectures.bible.data.bible.BiblePart;
import co.epitre.aelf_lectures.components.ReadingFragment;
import co.epitre.aelf_lectures.library.Background;
import co.epitre.aelf_lectures.library.Readings;
import co.epitre.aelf_lectures.shell.ReadingHeader;
import co.epitre.aelf_lectures.shell.ReadingHost;
import co.epitre.aelf_lectures.shell.ReadingPage;
import co.epitre.aelf_lectures.speech.Speech;
import co.epitre.aelf_lectures.speech.SpeechState;
import co.epitre.aelf_lectures.speech.SpeechTrack;

public class BibleBookFragment extends BibleFragment implements ReadingHost, Speech.Listener {
    private final static String TAG = "BibleBookFragment";

    /**
     * Internal
     */

    private final static String BIBLE_PART_ID = "biblePartId";
    private final static String BIBLE_BOOK_ID = "bibleBookId";
    private final static String BIBLE_CHAPTER_ID = "bibleChapterId";
    private final static String BIBLE_SEARCH_QUERY = "bibleSearchQuery";
    private final static String BIBLE_REFERENCE = "bibleReference";
    private final static String BIBLE_BOOKMARK = "bibleBookmark";

    /**
     * Global Views
     */
    protected LecturesActivity activity;

    /**
     * Pager
     */
    private BibleBookEntry mBibleBookEntry;
    protected BibleChapterPagerAdapter mBibleChapterPagerAdapter;
    protected ViewPager mViewPager;
    private ReadingHeader mHeader;
    private String followedKey = null;

    // FIXME: this is *very* ineficient
    public static BibleBookFragment newInstance(Uri uri) {
        String path = uri.getPath();
        if (path == null) {
            path = "";
        }
        String[] chunks = path.split("/");
        String query = uri.getQueryParameter("query");
        String reference = uri.getQueryParameter("reference");
        String bookmark = uri.getQueryParameter("bookmark");

        int biblePartId = 0;
        int bibleBookId = 0;
        int bibleChapterId = 0;
        BibleBookEntry bibleBookEntry = null;

        // Locate book
        if (chunks.length > 2) {
            String bookRef = chunks[2];

            BibleBookList bibleBookList = BibleBookList.getInstance();
            search:
            for (BiblePart candidateBiblePart: bibleBookList.getParts()) {
                bibleBookId = 0;
                for (BibleBookEntry candidateBibleBookEntry: candidateBiblePart.getBibleBookEntries()) {
                    String candidateBookRef = candidateBibleBookEntry.getBookRef();

                    if (candidateBookRef != null && candidateBookRef.equals(bookRef)) {
                        bibleBookEntry = candidateBibleBookEntry;
                        break search;
                    }
                    bibleBookId++;
                }
                biblePartId++;
            }

            // Not found
            if (bibleBookEntry == null) {
                Log.e(TAG, "Failed to route book URI "+uri);
                return null;
            }
        }

        // Locate chapter
        if (chunks.length > 3 && bibleBookEntry != null) {
            String chapterRef = chunks[3];
            boolean found = false;

            for (BibleBookChapter bibleBookChapter: bibleBookEntry.getChapters()) {
                if (bibleBookChapter.getChapterRef().equals(chapterRef)) {
                    found = true;
                    break;
                }
                bibleChapterId++;
            }

            // Not found
            if (!found) {
                bibleChapterId = 0;
            }
        }

        return newInstance(biblePartId, bibleBookId, bibleChapterId, query, reference, bookmark);
    }

    public static BibleBookFragment newInstance(int biblePartId, int bibleBookId) {
        return newInstance(biblePartId, bibleBookId, -1);
    }

    public static BibleBookFragment newInstance(int biblePartId, int bibleBookId, int bibleChapterId) {
        return newInstance(biblePartId, bibleBookId, bibleChapterId, null, null, null);
    }

    public static BibleBookFragment newInstance(int biblePartId, int bibleBookId, int bibleChapterId, String query, String reference) {
        return newInstance(biblePartId, bibleBookId, bibleChapterId, query, reference, null);
    }

    public static BibleBookFragment newInstance(int biblePartId, int bibleBookId, int bibleChapterId, String query, String reference, String bookmark) {
        BibleBookFragment fragment = new BibleBookFragment();

        Bundle args = new Bundle();
        args.putInt(BIBLE_PART_ID, biblePartId);
        args.putInt(BIBLE_BOOK_ID, bibleBookId);
        args.putInt(BIBLE_CHAPTER_ID, bibleChapterId);
        args.putString(BIBLE_SEARCH_QUERY, query);
        args.putString(BIBLE_REFERENCE, reference);
        args.putString(BIBLE_BOOKMARK, bookmark);
        fragment.setArguments(args);

        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        super.onCreateView(inflater, container, savedInstanceState);

        // Load global views
        activity = (LecturesActivity) requireActivity();

        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.fragment_section_bible_book, container, false);

        // Load the Bible part book list
        Bundle args = getArguments();
        int biblePartId = 0;
        int bibleBookId = 0;
        int bibleChapterId = -1;
        String query = null;
        String reference = null;
        String bookmark = null;

        if (args != null) {
            biblePartId = args.getInt(BIBLE_PART_ID, 0);
            bibleBookId = args.getInt(BIBLE_BOOK_ID, 0);
            bibleChapterId = args.getInt(BIBLE_CHAPTER_ID, -1);
            query = args.getString(BIBLE_SEARCH_QUERY);
            reference = args.getString(BIBLE_REFERENCE);
            bookmark = args.getString(BIBLE_BOOKMARK);
        }

        BiblePart biblePart = BibleBookList.getInstance().getParts().get(biblePartId);
        mBibleBookEntry = biblePart.getBibleBookEntries().get(bibleBookId);

        // Get the first chapter
        if (bibleChapterId < 0) {
            bibleChapterId = mBibleBookEntry.getChapterRefPosition();
        }

        // Setup the pager
        mBibleChapterPagerAdapter = new BibleChapterPagerAdapter(getChildFragmentManager(), mBibleBookEntry, bibleChapterId, query, reference, bookmark);
        mViewPager = view.findViewById(R.id.bible_chapter_pager);
        mViewPager.setAdapter(mBibleChapterPagerAdapter);

        // Select requested chapter
        mViewPager.setCurrentItem(bibleChapterId);

        // Setup the header: the title leads to the other chapters
        mHeader = view.findViewById(R.id.reading_header);
        mHeader.setOnBack(() -> activity.getOnBackPressedDispatcher().onBackPressed());
        mHeader.setOnSearch(() -> {
            Fragment parent = getParentFragment();
            if (parent instanceof SectionBibleFragment) {
                ((SectionBibleFragment) parent).onSearch("");
            }
        });
        mHeader.setOnPage((position, variant) -> {
            if (mViewPager != null) {
                mViewPager.setCurrentItem(position);
            }
        });
        List<ReadingPage> pages = new ArrayList<>();
        for (BibleBookChapter chapter: mBibleBookEntry.getChapters()) {
            pages.add(new ReadingPage(chapter.getChapterRef(), chapter.getChapterName(), Collections.emptyList(), 0));
        }
        mHeader.setPages(mBibleBookEntry.getBookName(), pages, true);
        updateHeader();

        // Keep the actions in sync with the displayed page
        mViewPager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                updateReadingItem();
                updateHeader();
            }
        });

        return view;
    }

    /**
     * The verses the reader asked for, if they are in this chapter. Ex: ", 28"
     */
    @NonNull
    private String getVerses(String chapterRef) {
        Bundle args = getArguments();
        String reference = args == null ? null : args.getString(BIBLE_REFERENCE);
        if (reference == null || !reference.matches("[0-9A-Za-z]+, ?[0-9a-z.,\\- ]+") || !reference.startsWith(chapterRef + ",")) {
            return "";
        }
        return ", " + reference.substring(chapterRef.length() + 1).trim();
    }

    private void updateHeader() {
        if (mHeader == null || mViewPager == null) {
            return;
        }
        int position = mViewPager.getCurrentItem();
        int count = mBibleChapterPagerAdapter.getCount();
        String chapterRef = getChapterRef(position);
        String bookName = mBibleBookEntry.getShortBookName();
        if (bookName == null) {
            bookName = mBibleBookEntry.getBookName();
        }
        if ("Ps".equals(mBibleBookEntry.getBookRef())) {
            mHeader.show("Psaume " + chapterRef + getVerses(chapterRef), "Livre des Psaumes", position);
        } else if (count > 1) {
            // Some chapters are not numbers. Ex: the additions to the book of Esther
            boolean isInOrder = String.valueOf(position + 1).equals(chapterRef);
            mHeader.show(bookName + " " + chapterRef + getVerses(chapterRef), isInOrder ? "Chapitre " + chapterRef + " sur " + count : count + " chapitres", position);
        } else {
            mHeader.show(bookName, "Bible", position);
        }
    }

    @Override
    public void showNextPage() {
        if (mViewPager != null) {
            mViewPager.setCurrentItem(mViewPager.getCurrentItem() + 1);
        }
    }

    /**
     * Name of the chapter after this one, unless this is the last one
     */
    @Nullable
    String getNextPageTitle(@NonNull String chapterRef) {
        List<BibleBookChapter> chapters = mBibleBookEntry.getChapters();
        for (int i = 0; i + 1 < chapters.size(); i++) {
            if (chapters.get(i).getChapterRef().equals(chapterRef)) {
                return chapters.get(i + 1).getChapterName();
            }
        }
        return null;
    }

    //
    // Reading
    //

    @Nullable
    private String getChapterRef(int position) {
        List<BibleBookChapter> chapters = mBibleBookEntry.getChapters();
        return position < chapters.size() ? chapters.get(position).getChapterRef() : null;
    }

    private String getReadingKey(int position) {
        return Readings.chapterKey(mBibleBookEntry.getBookRef(), String.valueOf(getChapterRef(position)));
    }

    private void updateReadingItem() {
        if (mViewPager == null) {
            return;
        }

        String bookRef = mBibleBookEntry.getBookRef();
        String chapterRef = getChapterRef(mViewPager.getCurrentItem());
        if (bookRef == null || chapterRef == null) {
            return;
        }

        Background.load(() -> Readings.chapterItem(bookRef, chapterRef), item -> {
            // The page may have changed in the meantime
            if (mViewPager != null && chapterRef.equals(getChapterRef(mViewPager.getCurrentItem()))) {
                activity.getShell().setReadingItem(this, item);
            }
        });
    }

    @Override
    public void onDownloadAudio() {
        if (mViewPager == null) {
            return;
        }
        String bookRef = mBibleBookEntry.getBookRef();
        String chapterRef = getChapterRef(mViewPager.getCurrentItem());
        LecturesActivity activity = (LecturesActivity) requireActivity();
        Background.load(
                () -> Readings.chapterTrack(bookRef, String.valueOf(chapterRef)),
                track -> activity.getShell().saveAudio(Collections.singletonList(track), "Bible " + track.getTitle())
        );
    }

    @Override
    public void onListen() {
        if (mViewPager == null) {
            return;
        }

        // Start from the current chapter, then go on with the next ones
        String bookRef = mBibleBookEntry.getBookRef();
        List<String> chapterRefs = new ArrayList<>();
        for (BibleBookChapter chapter: mBibleBookEntry.getChapters()) {
            chapterRefs.add(chapter.getChapterRef());
        }
        int position = mViewPager.getCurrentItem();
        Context context = requireContext().getApplicationContext();
        Background.load(() -> {
            List<SpeechTrack> tracks = new ArrayList<>();
            for (String chapterRef: chapterRefs) {
                tracks.add(Readings.chapterTrack(bookRef, chapterRef));
            }
            return tracks;
        }, tracks -> Speech.play(context, tracks, position));
    }

    // Turn the page along with the voice, unless the reader is looking at something else
    @Override
    public void onSpeechChanged(@NonNull SpeechState state) {
        String key = state.getTrack() == null ? null : state.getTrack().getKey();
        if (key == null || key.equals(followedKey)) {
            followedKey = key;
            return;
        }

        boolean wasFollowing = followedKey != null && mViewPager != null && followedKey.equals(getReadingKey(mViewPager.getCurrentItem()));
        followedKey = key;
        if (!wasFollowing) {
            return;
        }
        for (int i = 0; i < mBibleChapterPagerAdapter.getCount(); i++) {
            if (key.equals(getReadingKey(i))) {
                mViewPager.setCurrentItem(i);
                return;
            }
        }
    }

    @Override
    public void onCopyText() {
        // The page only displays the chapter: use the full title to include the book
        ReadingFragment.copyDisplayedText(requireContext(), getChildFragmentManager(), getTitle());
    }

    @Override
    public void onShareText() {
        Fragment parent = getParentFragment();
        if (parent instanceof SectionBibleFragment) {
            ((SectionBibleFragment) parent).onShare();
        }
    }

    public BibleBookEntry getBibleBookEntry() {
        return mBibleBookEntry;
    }

    public String getBookRef() {
        if (mBibleBookEntry != null) {
            return mBibleBookEntry.getBookRef();
        }
        Bundle args = getArguments();
        if (args != null) {
            int biblePartId = args.getInt(BIBLE_PART_ID, -1);
            int bibleBookId = args.getInt(BIBLE_BOOK_ID, -1);
            if (biblePartId >= 0 && bibleBookId >= 0) {
                try {
                    BiblePart biblePart = BibleBookList.getInstance().getParts().get(biblePartId);
                    BibleBookEntry entry = biblePart.getBibleBookEntries().get(bibleBookId);
                    return entry.getBookRef();
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    @Override
    public String getRoute() {
        if (mViewPager == null) {
            return null;
        }

        // Build base route
        int position = mViewPager.getCurrentItem();
        String route = "/bible"+mBibleChapterPagerAdapter.getRoute(position);

        // Inject specific parameters, if any
        Bundle args = getArguments();
        if (args == null) {
            return route;
        }

        String query = args.getString(BIBLE_SEARCH_QUERY);
        String reference = args.getString(BIBLE_REFERENCE);
        String bookmark = args.getString(BIBLE_BOOKMARK);
        String separator = "?";

        if (query != null ) {
            route += separator + "query=" + query;
            separator = "&";
        }

        if (reference != null ) {
            route += separator + "reference=" + reference;
            separator = "&";
        }

        if (bookmark != null ) {
            route += separator + "bookmark=" + bookmark;
        }

        return route;
    }

    @Override
    public String getTitle() {
        if (mViewPager == null || mBibleBookEntry == null || mBibleChapterPagerAdapter == null) {
            return null;
        }

        int position = mViewPager.getCurrentItem();
        String BookTitle = mBibleBookEntry.getBookName();
        String ChapterTitle = Objects.requireNonNull(mBibleChapterPagerAdapter.getPageTitle(position)).toString();

        return BookTitle + " — " + ChapterTitle;
    }

    //
    // Lifecycle
    //

    @Override
    public void onStart() {
        super.onStart();

        if (activity == null) {
            return;
        }

        activity.getShell().showReading(this);
        updateReadingItem();
        Speech.addListener(this);
    }

    @Override
    public void onStop() {
        super.onStop();
        Speech.removeListener(this);
        followedKey = null;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        mViewPager = null;
        mHeader = null;
    }
}
