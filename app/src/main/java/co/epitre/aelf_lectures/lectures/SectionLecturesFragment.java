package co.epitre.aelf_lectures.lectures;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;
import androidx.viewpager.widget.ViewPager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

import co.epitre.aelf_lectures.R;
import co.epitre.aelf_lectures.base.SectionFragment;
import co.epitre.aelf_lectures.components.NetworkStatusMonitor;
import co.epitre.aelf_lectures.components.ReadingFragment;
import co.epitre.aelf_lectures.lectures.data.AelfDate;
import co.epitre.aelf_lectures.lectures.data.OfficeTypes;
import co.epitre.aelf_lectures.lectures.data.WhatWhen;
import co.epitre.aelf_lectures.lectures.data.office.Lecture;
import co.epitre.aelf_lectures.lectures.data.office.LectureVariants;
import co.epitre.aelf_lectures.lectures.data.office.Office;
import co.epitre.aelf_lectures.gospel.GospelShare;
import co.epitre.aelf_lectures.library.LibraryItem;
import co.epitre.aelf_lectures.library.Readings;
import co.epitre.aelf_lectures.settings.SettingsActivity;
import co.epitre.aelf_lectures.shell.LoadingView;
import co.epitre.aelf_lectures.shell.ReadingAction;
import co.epitre.aelf_lectures.shell.ReadingHeader;
import co.epitre.aelf_lectures.shell.ReadingHost;
import co.epitre.aelf_lectures.shell.ReadingPage;
import co.epitre.aelf_lectures.speech.Speech;
import co.epitre.aelf_lectures.speech.SpeechState;
import co.epitre.aelf_lectures.speech.SpeechTrack;
import co.epitre.aelf_lectures.ui.Huge;

/**
 * Created by jean-tiare on 05/12/17.
 */

public class SectionLecturesFragment extends SectionFragment implements
        LectureLoadProgressListener,
        NetworkStatusMonitor.NetworkStatusChangedListener,
        SharedPreferences.OnSharedPreferenceChangeListener,
        ReadingHost,
        Speech.Listener
{
    public static final String TAG = "SectionOfficesFragment";

    /**
     * Shared internal state
     */
    private static AelfDate defaultDate = new AelfDate();

    /**
     * Internal state
     */
    WhatWhen whatwhen = null;
    private Office office;
    private boolean isLoading = false;
    private boolean isSuccess = true;
    private int position = 0;
    DownloadOfficeTask currentRefresh = null;
    Lock preventCancel = new ReentrantLock();
    private boolean shouldListen = false;
    private String followedKey = null;
    private String targetHighlight = null;
    private int targetVariant = 0;

    /**
     * Global managers / resources
     */
    NetworkStatusMonitor networkStatusMonitor = NetworkStatusMonitor.getInstance();
    SharedPreferences settings = null;

    /**
     * The {@link ViewPager} that will host the section contents.
     */
    ViewPager mViewPager;
    private ReadingHeader mHeader;
    private LoadingView mLoadingView;
    LecturePagerAdapter lecturesPagerAdapter = null;

    // This is called number of screen rotate + 1. The last time with a null argument :/
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        super.onCreateView(inflater, container, savedInstanceState);

        // Load settings
        Resources res = getResources();
        settings = PreferenceManager.getDefaultSharedPreferences(activity.getApplicationContext());

        // Select where to go from here
        Uri uri = getRequestedUri();
        if (whatwhen != null) {
            // Coming from "back" button. Nothing to do.
        } else if (savedInstanceState != null) {
            whatwhen = new WhatWhen();

            // Restore saved instance state. Especially useful on screen rotate on older phones
            whatwhen.what = OfficeTypes.values()[savedInstanceState.getInt("what", 0)];
            position = savedInstanceState.getInt("position", 0);

            long timestamp = savedInstanceState.getLong("when", 0);
            if (timestamp == 0) {
                Log.e(TAG, "onCreateView: RESTORING TODAY");
                whatwhen.when = new AelfDate();
            } else {
                Log.e(TAG, "onCreateView: restore date");
                whatwhen.when = new AelfDate(timestamp);
            }
        } else if (uri != null) {
            parseIntentUri(uri);
            shouldListen = requireArguments().getBoolean(ARG_LISTEN, false);
        } else {
            whatwhen = new WhatWhen();

            // Load the lectures for now.
            whatwhen.when = new AelfDate();
            position = 0;

            if (settings.getString(SettingsActivity.KEY_PREF_SYNC_LECTURES, res.getString(R.string.pref_lectures_def)).equals("messe")) {
                whatwhen.what = OfficeTypes.MESSE;
            } else {
                computeCurrentOffice(true);
            }
        }

        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.fragment_section_offices, container, false);

        // Get view handles
        mViewPager = view.findViewById(R.id.pager);

        // Setup the header: the title leads to the other pages
        mHeader = view.findViewById(R.id.reading_header);
        mHeader.setOnBack(() -> activity.getOnBackPressedDispatcher().onBackPressed());
        mHeader.setOnDate(whatwhen.when, this::onDatePicked);
        mHeader.setOnPage(this::onPagePicked);
        updateHeader();

        // Keep the actions in sync with the displayed page
        mViewPager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override
            public void onPageSelected(int position) {
                updateReadingItem();
                updateHeader();
            }
        });

        // Install event handler
        mLoadingView = view.findViewById(R.id.loading);
        mLoadingView.setOnCancel(this::cancelLectureLoad);

        // Asynchronously load lectures
        loadLecture(true);

        // Return view
        return view;
    }

    //
    // Routing
    //

    // TODO: make real routing with "master" router in main activity, then delegate to fragments
    // FIXME: this method has a huge side-effect (sets the whatwhen). Make it a loader ?
    private void parseIntentUri(Uri uri) {
        // Parse intent URI, update whatwhen in place
        // http://www.aelf.org/                                        --> messe du jour, 1ère lecture
        // http://www.aelf.org/#messe1_lecture4                        --> messe du jour, lecture N
        // http://www.aelf.org/2017-01-27/romain/messe                 --> messe du 2017-01-27, calendrier romain
        // http://www.aelf.org/2017-01-27/romain/messe#messe1_lecture3 --> messe du 2017-01-27, calendrier romain, lecture N
        // http://www.aelf.org/2017-01-27/romain/complies              --> office des complies du 2017-01-27
        // http://www.aelf.org/2017-01-27/romain/complies#office_psaume1 --> office_TYPE[N]
        // Shortcut URLs:
        // http://www.aelf.org/shortcut/messe
        // http://www.aelf.org/shortcut/office
        // Legacy shortcut URLs:
        // https://www.aelf.org/office-[NOM]

        String path = uri.getPath();
        if (path == null) {
            path = "";
        }
        String host = uri.getHost();
        if (host == null) {
            host = "";
        }
        String fragment = uri.getFragment();

        // A highlight to show, along with the variant of the text it belongs to
        targetHighlight = uri.getQueryParameter("bookmark");
        try {
            String variant = uri.getQueryParameter("variant");
            targetVariant = variant == null ? 0 : Integer.parseInt(variant);
        } catch (NumberFormatException e) {
            targetVariant = 0;
        }

        // Set default values
        whatwhen = new WhatWhen();
        whatwhen.what = OfficeTypes.MESSE;
        whatwhen.when = new AelfDate();
        position = 0; // 1st lecture of the office

        if (host.equals("www.aelf.org")) {
            // AELF Website
            String[] chunks = path.split("/");

            if (chunks.length == 2 && chunks[1].startsWith("office-")) {
                // Attempt to parse a legacy URL
                String office_name = chunks[1].substring(7).toUpperCase();
                try {
                    whatwhen.what = OfficeTypes.valueOf(office_name);
                } catch (IllegalArgumentException e) {
                    Log.w(TAG, "Failed to parse office '" + chunks[1] + "', falling back to messe", e);
                    whatwhen.what = OfficeTypes.MESSE;
                }
            } else if (chunks[1].equals("shortcut")) {
                if (chunks[2].equals("messe")) {
                    whatwhen.what = OfficeTypes.MESSE;
                } else if (chunks[2].equals("office")) {
                    computeCurrentOffice(false);
                }
            } else {
                // Attempt to parse NEW url format, starting with a date
                if (chunks.length >= 2) {
                    // Does it look like a date ?
                    String potential_date = chunks[1];
                    if (potential_date.matches("20[0-9]{2}-[0-9]{2}-[0-9]{2}")) {
                        String[] date_chunks = potential_date.split("-");
                        whatwhen.when.set(
                                Integer.parseInt(date_chunks[0]),
                                Integer.parseInt(date_chunks[1]) - 1,
                                Integer.parseInt(date_chunks[2])
                        );
                    } else {
                        Log.w(TAG, "String '" + potential_date + "' should look like a date, but it does not!");
                    }
                }

                // Attempt to parse office
                if (chunks.length >= 4) {
                    String office_name = chunks[3].toUpperCase();
                    try {
                        whatwhen.what = OfficeTypes.valueOf(office_name);
                    } catch (IllegalArgumentException e) {
                        Log.w(TAG, "Failed to parse office '" + chunks[2] + "', falling back to messe", e);
                        whatwhen.what = OfficeTypes.MESSE;
                    }
                }

                // Finally, grab anchor
                whatwhen.anchor = fragment;
            }
        }
    }

    // Set the office based on the time of day
    void computeCurrentOffice(boolean includeMass) {
        long hour = whatwhen.when.get(Calendar.HOUR_OF_DAY);
        if (hour < 3) {
            whatwhen.what = OfficeTypes.COMPLIES;
            whatwhen.when.add(GregorianCalendar.DAY_OF_YEAR, -1);
        } else if (hour < 6) {
            whatwhen.what = OfficeTypes.LECTURES;
        } else if (hour < 9) {
            whatwhen.what = OfficeTypes.LAUDES;
        } else if (hour < 15 && includeMass) {
            whatwhen.what = OfficeTypes.MESSE;
        } else if (hour < 21) {
            whatwhen.what = OfficeTypes.VEPRES;
        } else {
            whatwhen.what = OfficeTypes.COMPLIES;
        }
    }

    //
    // API
    //

    public Uri getUri() {
        // Make sure we DO have something to share
        // FIXME: racy, the loader will update it and it's in a thread
        if (lecturesPagerAdapter == null || mViewPager == null) {
            return null;
        }

        // Get current lecture
        int position = mViewPager.getCurrentItem();
        Lecture lecture = lecturesPagerAdapter.getLecture(position);

        // Get current region
        String region = settings.getString(SettingsActivity.KEY_PREF_REGION, "romain");

        // Build URL
        return buildUri(whatwhen.what, whatwhen.when, region, lecture.getKey());
    }

    public static Uri buildUri(OfficeTypes what) {
        return buildUri(what, defaultDate, "romain", null);
    }

    public static Uri buildUri(OfficeTypes what, AelfDate when, String region, String key) {
        String url = "https://www.aelf.org/"+when.toIsoString()+"/"+region+"/"+what.urlName();
        if (key != null) {
            url += "#"+key;
        }
        return Uri.parse(url);
    }

    LectureVariants getLectureVariants(int position) {
        if (lecturesPagerAdapter == null) {
            return null;
        }

        return lecturesPagerAdapter.getLectureVariants(position);
    }

    //
    // Reading
    //

    /**
     * Get the lecture at a given position, unless there is nothing to read there
     */
    @Nullable
    private Lecture getReading(int position) {
        if (lecturesPagerAdapter == null || !isSuccess) {
            return null;
        }
        Lecture lecture = lecturesPagerAdapter.getLecture(position);
        if (lecture == null || lecture.getKey() == null || lecture.getKey().equals("navigation") || lecture.getKey().equals("error")) {
            return null;
        }
        return lecture;
    }

    @Nullable
    String getReadingKey(int position) {
        Lecture lecture = getReading(position);
        if (lecture == null) {
            return null;
        }
        return Readings.key(whatwhen.what, whatwhen.when, lecture, lecturesPagerAdapter.getLectureVariantId(position));
    }

    @Nullable
    LibraryItem getReadingItem(int position) {
        Lecture lecture = getReading(position);
        if (lecture == null) {
            return null;
        }
        return Readings.item(activity, whatwhen.what, whatwhen.when, lecture, lecturesPagerAdapter.getLectureVariantId(position));
    }

    @Nullable
    String getTargetHighlight() {
        return targetHighlight;
    }

    void clearTargetHighlight() {
        targetHighlight = null;
    }

    private void updateReadingItem() {
        if (mViewPager != null) {
            activity.getShell().setReadingItem(this, getReadingItem(mViewPager.getCurrentItem()));
        }
    }

    @NonNull
    public OfficeTypes getOfficeType() {
        return whatwhen.what;
    }

    @Override
    public void onDownloadAudio() {
        if (mViewPager == null || lecturesPagerAdapter == null) {
            return;
        }
        String key = getReadingKey(mViewPager.getCurrentItem());
        for (SpeechTrack track: Readings.tracks(activity, whatwhen.what, whatwhen.when, office, lecturesPagerAdapter::getLectureVariantId)) {
            if (track.getKey().equals(key)) {
                String title = track.getSubtitle() + " " + whatwhen.when.toShortPrettyString() + " " + track.getTitle();
                activity.getShell().saveAudio(Collections.singletonList(track), title);
                return;
            }
        }
    }

    @Override
    public void onListen() {
        if (mViewPager == null || lecturesPagerAdapter == null) {
            return;
        }

        // Start from the current page, then go on with the next ones
        String key = getReadingKey(mViewPager.getCurrentItem());
        List<SpeechTrack> tracks = Readings.tracks(activity, whatwhen.what, whatwhen.when, office, lecturesPagerAdapter::getLectureVariantId);
        for (int i = 0; i < tracks.size(); i++) {
            if (tracks.get(i).getKey().equals(key)) {
                Speech.play(activity, tracks, i);
                return;
            }
        }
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
        for (int i = 0; i < lecturesPagerAdapter.getCount(); i++) {
            if (key.equals(getReadingKey(i))) {
                mViewPager.setCurrentItem(i);
                return;
            }
        }
    }

    @Override
    public void onCopyText() {
        ReadingFragment.copyDisplayedText(requireContext(), getChildFragmentManager(), null);
    }

    @Override
    public void onShareText() {
        // Those who receive the Gospel want its text rather than a link
        LibraryItem item = mViewPager == null ? null : getReadingItem(mViewPager.getCurrentItem());
        if (GospelShare.dateOf(item) != null) {
            GospelShare.share(activity, item);
        } else {
            onShare();
        }
    }

    //
    // Lifecycle
    //

    @Override
    public void onStart() {
        super.onStart();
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
    public void onResume() {
        super.onResume();
        networkStatusMonitor.registerNetworkStatusChangeListener(this);
        settings.registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onPause() {
        super.onPause();
        networkStatusMonitor.unregisterNetworkStatusChangeListener(this);
        settings.unregisterOnSharedPreferenceChangeListener(this);
        if (mViewPager != null) {
            whatwhen.anchor = null;
            position = mViewPager.getCurrentItem();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        mViewPager = null;
        mHeader = null;
        mLoadingView = null;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        int position = 0; // first slide by default
        int what = 0; // "Messe" by default
        long when = 0;

        if (whatwhen != null) {
            if (whatwhen.what != null) what = whatwhen.what.getPosition();
            if (mViewPager != null) position = mViewPager.getCurrentItem();
            if (whatwhen.when != null) when = whatwhen.when.getTimeInMillis();
        }

        outState.putInt("what", what);
        outState.putInt("position", position);
        outState.putLong("when", when);
        outState.putLong("last-update", System.currentTimeMillis());
    }

    //
    // Preference changes
    //

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (key == null) {
            return;
        }

        if (key.equals(SettingsActivity.KEY_PREF_REGION)) {
            onRefresh("region-change");
        }
    }

    //
    // Views
    //

    private void applyOffice() {
        if (mViewPager == null) {
            return;
        }

        lecturesPagerAdapter = new LecturePagerAdapter(getChildFragmentManager(), office, whatwhen.copy());
        int variant = lecturesPagerAdapter.findVariantId(position, whatwhen.anchor);
        if (variant == 0 && lecturesPagerAdapter.hasVariants(position) && targetVariant < lecturesPagerAdapter.getVariantTitles(position).size()) {
            // Same key for all of them
            variant = targetVariant;
        }
        targetVariant = 0;
        if (variant > 0) {
            lecturesPagerAdapter.setLectureVariantId(position, variant);
        }
        mViewPager.setAdapter(lecturesPagerAdapter);
        mViewPager.setCurrentItem(position);

        updateHeader();
        updateReadingItem();

        if (shouldListen && isSuccess) {
            onListen();
        }
        shouldListen = false;
    }

    private void onPagePicked(int position, int variant) {
        if (mViewPager == null || lecturesPagerAdapter == null) {
            return;
        }
        if (variant != lecturesPagerAdapter.getLectureVariantId(position)) {
            lecturesPagerAdapter.setLectureVariantId(position, variant);
        }
        mViewPager.setCurrentItem(position);
        updateReadingItem();
        updateHeader();
    }

    @Override
    public void showNextPage() {
        if (mViewPager != null) {
            mViewPager.setCurrentItem(mViewPager.getCurrentItem() + 1);
        }
    }

    /**
     * Name of the page after this one, unless this is the last one
     */
    @Nullable
    String getNextPageTitle(int position) {
        if (lecturesPagerAdapter == null || position + 1 >= lecturesPagerAdapter.getCount()) {
            return null;
        }
        Lecture next = lecturesPagerAdapter.getLecture(position + 1);
        return next == null || next.getShortTitle() == null ? null : Readings.shortTitle(next);
    }

    @NonNull
    @Override
    public List<ReadingAction> getMoreActions() {
        List<ReadingAction> actions = new ArrayList<>();
        if (networkStatusMonitor.isNetworkAvailable()) {
            actions.add(new ReadingAction(getString(R.string.action_refresh), Huge.INSTANCE.getRefresh(), () -> onRefresh("menu")));
            actions.add(new ReadingAction(getString(R.string.action_sync_do), Huge.INSTANCE.getDownload(), activity::onSyncDo));
        }
        return actions;
    }

    //
    // Network
    //

    @Override
    public void onNetworkStatusChanged(NetworkStatusMonitor.NetworkStatusEvent networkStatusEvent) {
        switch (networkStatusEvent) {
            case NETWORK_ON:
                // Attempt to reload current slide, If there was an error.
                if (!this.isSuccess) {
                    onRefresh("networkUp");
                }
                break;
        }
    }

    //
    // Events
    //

    public boolean onRefresh(String reason) {
        if (whatwhen == null) {
            return true;
        }

        whatwhen.anchor = null;
        if (mViewPager != null) {
            position = mViewPager.getCurrentItem();
        } else {
            position = 0;
        }
        loadLecture(false);
        return true;
    }

    public boolean onShare() {
        // Make sure we DO have something to share
        // FIXME: racy, the loader will update it and it's in a thread
        if (lecturesPagerAdapter == null || mViewPager == null) {
            return false;
        }

        // Get current lecture
        int position = mViewPager.getCurrentItem();
        Lecture lecture = lecturesPagerAdapter.getLecture(position);

        // Build URL
        String url = getUri().toString();

        // Build the data
        String prettyDate = whatwhen.when.toPrettyString();

        // Build the subject and message
        String message;
        String subject;
        if (whatwhen.what == OfficeTypes.MESSE && whatwhen.when.isToday()) {
            // If this is Today's mass, let's be concise
            message = lecture.getShortTitle();
        } else {
            // Generic case
            message = lecture.getShortTitle()+" "+whatwhen.what.prettyName();

            // Append date if not today
            if (!whatwhen.when.isToday()) {
                message += " " + prettyDate;
            }

            // Append title if defined
            String title = lecture.getTitle();
            if (title != null) {
                message += ": "+title;
            }
        }

        // Append the reference, IF defined AND not the same as the title
        String reference = lecture.getReference();
        if (reference != null) {
            message += " ("+reference+")";
        }

        // Append the link
        message += ". "+url;

        // Generate the subject, let's be concise
        subject = lecture.getShortTitle()+" "+whatwhen.what.prettyName();
        if (!whatwhen.when.isToday()) {
            subject += " " + prettyDate;
        }

        activity.shareText(subject, message);

        // All done !
        return true;
    }

    private void onDatePicked(int year, int month, int day) {
        AelfDate date = new AelfDate(year, month, day);

        // do not refresh if date did not change to avoid unnecessary flickering
        if (whatwhen.when.isSameDay(date))
            return;

        // Send the new URI to the activity
        Uri uri = buildUri(whatwhen.what, date, "romain", null);
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        activity.onIntent(intent);
    }

    //
    // Loader
    //

    private void updateHeader() {
        if (mHeader == null || mViewPager == null) {
            return;
        }

        String office = whatwhen.what.actionBarName();
        String subtitle = office + " · " + whatwhen.when.toShortPrettyString();
        int position = mViewPager.getCurrentItem();
        Lecture lecture = lecturesPagerAdapter == null ? null : lecturesPagerAdapter.getLecture(position);
        if (lecture == null || lecture.getShortTitle() == null) {
            mHeader.setPages(office, Collections.emptyList(), false);
            mHeader.show(office, whatwhen.when.toShortPrettyString(), 0);
            return;
        }

        List<ReadingPage> pages = new ArrayList<>();
        for (int i = 0; i < lecturesPagerAdapter.getCount(); i++) {
            Lecture page = lecturesPagerAdapter.getLecture(i);
            String title = Readings.longTitle(page);
            pages.add(new ReadingPage(
                    Readings.shortTitle(page),
                    title == null ? page.getReference() : title,
                    lecturesPagerAdapter.hasVariants(i) ? lecturesPagerAdapter.getVariantTitles(i) : Collections.emptyList(),
                    lecturesPagerAdapter.getLectureVariantId(i)
            ));
        }
        mHeader.setPages(office, pages, false);
        mHeader.show(Readings.shortTitle(lecture), subtitle, position);
    }

    protected void setLoading(final boolean loading) {
        // Do not trigger animations. That causes flickering.
        if (isLoading == loading) {
            return;
        }
        isLoading = loading;

        View view = getView();
        Context ctx = getContext();
        if (ctx == null || view == null) {
            return;
        }

        final LoadingView loadingView = mLoadingView;
        if (loadingView == null) {
            return;
        }

        updateHeader();

        // Most of the time, the texts are already on the phone: do not flicker
        loadingView.removeCallbacks(showLoading);
        loadingView.removeCallbacks(allowCancel);
        loadingView.setCanCancel(false);
        if (loading) {
            loadingView.postDelayed(showLoading, 400);
            loadingView.postDelayed(allowCancel, 2500);
        } else {
            loadingView.setVisibility(View.GONE);
        }
    }

    private final Runnable showLoading = () -> {
        if (mLoadingView != null) {
            mLoadingView.setVisibility(View.VISIBLE);
        }
    };

    private final Runnable allowCancel = () -> {
        if (mLoadingView != null) {
            mLoadingView.setCanCancel(true);
        }
    };

    public void loadLecture(boolean useCache) {
        // Cancel any pending load
        cancelLectureLoad();

        // Set the new date as the default (manual action)
        defaultDate = whatwhen.when;

        // Start Loading
        preventCancel.lock();
        try {
            DownloadOfficeTask loader = new DownloadOfficeTask(getContext(), whatwhen, useCache, this);
            loader.execute();
            currentRefresh = loader;
        } finally {
            preventCancel.unlock();
        }
    }

    public void cancelLectureLoad() {
        preventCancel.lock();
        try {
            currentRefresh.cancel(true);
            Thread.sleep(100); // FIXME!!
        } catch (NullPointerException e) {
            // Asking for permission is racy
        } catch (InterruptedException e) {
        } finally {
            currentRefresh = null;
            setLoading(false); // FIXME: should be in the cancel code path in the task imho
            preventCancel.unlock();
        }
    }

    //
    // Async load callbacks. Guaranted to be called on main UI thread
    //

    public void onLectureLoadProgress(LectureLoadProgress progress) {
        switch (progress) {
            case LOAD_START:
                setLoading(true);
                break;
            case LOAD_FAIL:
                setLoading(false);
                Context context = getContext();
                if(context != null) {
                    Toast.makeText(context, "Oups... Impossible de charger cet office.", Toast.LENGTH_SHORT).show();
                }
                break;
            case LOAD_DONE:
                setLoading(false);
                break;
        }
    }


    public void onLectureLoaded(Office office, boolean isSuccess) {
        preventCancel.lock();
        this.isSuccess = isSuccess;

        try {
            // If we have an anchor, attempt to find corresponding position
            if (isSuccess) {
                if (whatwhen.anchor != null && office != null) {
                    // The text may be missing. Ex: the link comes from another day
                    position = Math.max(0, office.getLecturePosition(whatwhen.anchor));
                }
            }

            // Set up the ViewPager with the sections adapter.
            try {
                // 1 slide fragment <==> 1 lecture
                this.office = office;
                this.applyOffice();
                setLoading(false);
            } catch (IllegalStateException e) {
                // Fragment manager has gone away, will reload anyway so silently give up
            } finally {
                currentRefresh = null;
                preventCancel.unlock();
            }
        } catch (Exception e) {
            throw e;
        }
    }
}
