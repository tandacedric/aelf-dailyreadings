package co.epitre.aelf_lectures;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.ViewGroupCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;

import java.io.File;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import co.epitre.aelf_lectures.base.BaseActivity;
import co.epitre.aelf_lectures.base.DialogsKt;
import co.epitre.aelf_lectures.base.SectionFragment;
import co.epitre.aelf_lectures.bible.SectionBibleFragment;
import co.epitre.aelf_lectures.home.HomeFragment;
import co.epitre.aelf_lectures.gospel.UnreadFragment;
import co.epitre.aelf_lectures.home.Meditation;
import co.epitre.aelf_lectures.lectures.SectionLecturesFragment;
import co.epitre.aelf_lectures.library.Library;
import co.epitre.aelf_lectures.library.LibraryFragment;
import co.epitre.aelf_lectures.mood.MoodFragment;
import co.epitre.aelf_lectures.pray.PrayFragment;
import co.epitre.aelf_lectures.notes.NoteFragment;
import co.epitre.aelf_lectures.notes.Notes;
import co.epitre.aelf_lectures.notes.NotesFragment;
import co.epitre.aelf_lectures.reminders.GospelQuestion;
import co.epitre.aelf_lectures.reminders.ReminderNotifier;
import co.epitre.aelf_lectures.reminders.Reminders;
import co.epitre.aelf_lectures.reminders.RemindersFragment;
import co.epitre.aelf_lectures.settings.SettingsActivity;
import co.epitre.aelf_lectures.shell.Links;
import co.epitre.aelf_lectures.shell.NavTab;
import co.epitre.aelf_lectures.shell.Shell;
import co.epitre.aelf_lectures.shell.ShellBarKt;
import co.epitre.aelf_lectures.speech.Speech;
import co.epitre.aelf_lectures.speech.VoiceFragment;
import co.epitre.aelf_lectures.sync.SyncManager;
import co.epitre.aelf_lectures.ui.Appearance;
import co.epitre.aelf_lectures.ui.AppearanceFragment;
import co.epitre.aelf_lectures.ui.DayAccent;

public class LecturesActivity extends BaseActivity implements
        AccessibilityManager.AccessibilityStateChangeListener {

    public static final String TAG = "AELFLecturesActivity";

    /**
     * Intent extras: start listening as soon as the text is loaded, reminder which opened the application
     */
    public static final String EXTRA_LISTEN = "co.epitre.aelf_lectures.LISTEN";
    public static final String EXTRA_REMINDER_ID = "co.epitre.aelf_lectures.REMINDER_ID";

    /**
     * After this time away, start again from the home page: this is probably another day
     */
    private static final long MAX_PAUSE_MINUTES = 60;

    /**
     * Global managers / resources
     */

    // action bar

    /**
     * Navigation
     */

    private Shell shell;

    /**
     * Accessibility
     */

    private AccessibilityManager accessibilityManager;
    private boolean accessibilityWasEnabledAtStartup = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Call parent (handles night mode)
        super.onCreate(savedInstanceState);

        // Accessibility
        accessibilityManager = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        accessibilityWasEnabledAtStartup = accessibilityManager.isEnabled();
        accessibilityManager.addAccessibilityStateChangeListener(this);

        // ---- need upgrade ?
        int currentVersion, savedVersion;

        // current version
        PackageInfo packageInfo;
        try {
            packageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
        } catch (NameNotFoundException e) {
            throw new RuntimeException("Could not determine current version");
        }
        currentVersion = packageInfo.versionCode;

        // load saved version, if any
        savedVersion = settings.getInt(SettingsActivity.KEY_APP_VERSION, -1);

        // upgrade logic, primitive at the moment...
        SharedPreferences.Editor editor = settings.edit();
        if (savedVersion != currentVersion) {
            // update saved version
            editor.putInt(SettingsActivity.KEY_APP_VERSION, currentVersion);
            editor.putInt(SettingsActivity.KEY_APP_PREVIOUS_VERSION, savedVersion);

            // Major/minor changelog: upgrades from <= breakpoint show the major (feature) changelog;
            // upgrades from > breakpoint show the minor changelog. Nothing is "new" for new installs.
            int majorBreakpoint = getResources().getInteger(R.integer.changelog_major_breakpoint);
            if (savedVersion < 0) {
                Log.i(TAG, "New install");
            } else if (savedVersion <= majorBreakpoint) {
                DialogsKt.displayMajorWhatsNewDialog(this);
            } else {
                DialogsKt.displayMinorWhatsNewDialog(this);
            }

            // Purge cache on upgrade (get new Bible index if any, ...)
            deleteCache();

            // Trigger a new sync, in case the DB needs a refresh
            SyncManager.getInstance(this).triggerSync();
        }

        // migrate SettingsActivity.KEY_PREF_DISP_FONT_SIZE from text to int
        try {
            String fontSize = settings.getString(SettingsActivity.KEY_PREF_DISP_FONT_SIZE, "normal");
            int zoom;
            switch (fontSize) {
                case "big":
                    zoom = 150;
                    break;
                case "huge":
                    zoom = 200;
                    break;
                default:
                    // small is deprecated. Treat as "normal".
                    zoom = 100;
            }
            editor.putInt(SettingsActivity.KEY_PREF_DISP_FONT_SIZE, zoom);
        } catch (ClassCastException e) {
            // Ignore: already migrated :)
        }

        // migrate SettingsActivity.KEY_PREF_SYNC_DUREE
        String syncDuree = settings.getString(SettingsActivity.KEY_PREF_SYNC_DUREE, "mois");
        if (syncDuree.equals("auj") || syncDuree.equals("auj-dim")) {
            editor.putString(SettingsActivity.KEY_PREF_SYNC_DUREE, "semaine");
        }

        // delete legacy preference
        editor.remove(SettingsActivity.KEY_PREF_DISP_NIGHT_MODE);

        editor.apply();
        // ---- end upgrade

        // Load what is needed by the screens
        DayAccent.load(this);
        Library.INSTANCE.load(this);
        Meditation.load(this);
        Notes.load(this);
        Reminders.INSTANCE.load(this);
        GospelQuestion.load(this);

        // some UI. Most UI init are done in the prev async task
        shell = new Shell(this);
        setContentView(R.layout.activity_lectures);

        // Bottom bars
        ComposeView shellBar = findViewById(R.id.shell_bar);
        ShellBarKt.showShellBar(shellBar, this);

        setupInsets();

        // Route the application. The home page is always at the bottom of the back stack.
        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .setReorderingAllowed(true)
                    .replace(R.id.section_container, new HomeFragment())
                    .commitNow();
            handleIntent(getIntent());
        }
    }

    // The sections take care of the top of the screen and the bottom bars of its bottom. There may
    // also be something on the sides in landscape.
    private void setupInsets() {
        View root = findViewById(R.id.root);
        ViewGroupCompat.installCompatInsetsDispatch(root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(insets.left, 0, insets.right, 0);
            return windowInsets.inset(insets.left, 0, insets.right, 0);
        });
    }

    // Everything on the screen follows by itself, except the window
    @Override
    protected void onAppearanceChanged() {
        getTheme().applyStyle(Appearance.paletteStyle(getNightMode()), true);
        getWindow().setBackgroundDrawable(new ColorDrawable(Appearance.backgroundColor(getNightMode())));
    }

    public Shell getShell() {
        return shell;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        accessibilityManager.removeAccessibilityStateChangeListener(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        lastStopRestartIfNeeded();
    }

    @Override
    protected void onStop() {
        super.onStop();
        lastStopRecord();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    public void onIntent(Intent intent) {
        onNewIntent(intent);
    }

    private boolean handleIntent(Intent intent) {
        Uri uri = intent.getData();

        // Coming from a notification: it did its job
        int reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1);
        if (reminderId >= 0) {
            ReminderNotifier.INSTANCE.cancel(this, reminderId);
        }

        // Finally, load inner fragment
        if (uri != null) {
            // Do not start to speak when going back to the application from the recent applications
            boolean isFromHistory = (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
            onLink(uri, intent.getBooleanExtra(EXTRA_LISTEN, false) && !isFromHistory);
        } else if(Intent.ACTION_SEARCH.equals(intent.getAction())) {
            onSearch();
        } else {
            return false;
        }

        // Reset the "pause" timer so we don't reset after handling the intent
        lastStopReset();

        return true;
    }

    @Nullable
    private SectionFragment getCurrentSectionFragment() {
        return (SectionFragment) getSupportFragmentManager().findFragmentById(R.id.section_container);
    }

    private void setSection(SectionFragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.section_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    private void setSection(SectionFragment fragment, Uri uri, boolean listen) {
        Bundle args = new Bundle();
        args.putString(SectionFragment.ARG_URI, uri.toString());
        args.putBoolean(SectionFragment.ARG_LISTEN, listen);
        fragment.setArguments(args);
        setSection(fragment);
    }

    private void openNote(String id, String start) {
        try {
            setSection(NoteFragment.newInstance(Long.parseLong(id), start));
        } catch (NumberFormatException e) {
            openTab(NavTab.NOTES);
        }
    }

    private void goHome() {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
    }

    /**
     * Main sections do not pile up: going back from any of them leads to the home page
     */
    public void openTab(NavTab tab) {
        goHome();
        switch (tab) {
            case PRAY:
                setSection(new PrayFragment());
                break;
            case BIBLE:
                setSection(new SectionBibleFragment(), Uri.parse(Links.BIBLE), false);
                break;
            case NOTES:
                setSection(new NotesFragment());
                break;
            case LIBRARY:
                setSection(new LibraryFragment());
                break;
            default:
                break;
        }
    }

    public void shareText(String subject, String text) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text);
        intent.putExtra(Intent.EXTRA_SUBJECT, subject);
        startActivity(Intent.createChooser(intent, getString(R.string.action_share)));
    }

    public boolean onSyncPref() {
        Intent intent = new Intent(this, SettingsActivity.class);
        startActivity(intent);
        return true;
    }

    public boolean onSyncDo() {
        SyncManager.getInstance(this).triggerSync(5, TimeUnit.SECONDS);
        return true;
    }

    public boolean onApplyOptimalSyncSettings() {
        SharedPreferences.Editor editor = settings.edit();

        // Reset sync settings
        editor.putString(SettingsActivity.KEY_PREF_SYNC_DUREE, "mois");
        editor.putString(SettingsActivity.KEY_PREF_SYNC_LECTURES, "messe-offices");
        editor.putBoolean(SettingsActivity.KEY_PREF_SYNC_WIFI_ONLY, false);

        // Reset test settings
        editor.putString(SettingsActivity.KEY_PREF_PARTICIPATE_SERVER, "");
        editor.putBoolean(SettingsActivity.KEY_PREF_PARTICIPATE_BETA, false);
        editor.putBoolean(SettingsActivity.KEY_PREF_PARTICIPATE_NOCACHE, false);

        editor.apply();

        onRefresh("applied-settings");

        return true;
    }

    public boolean onRefresh(String reason) {
        SectionFragment section = getCurrentSectionFragment();
        return section != null && section.onRefresh(reason);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        try {
            return super.dispatchTouchEvent(event);
        } catch (IndexOutOfBoundsException|NullPointerException e) {
            // Ignore: most likely caused because the app is loading and the pager view is not yet ready
        }
        return false; // Fallback: consider event as not consumed
    }

    private boolean onLink(Uri link, boolean listen) {
        // Handle special URLs
        String scheme = link.getScheme();
        if (scheme == null) {
            scheme = "";
        }

        String host = link.getHost();
        if (host == null) {
            host = "";
        }

        String path = link.getPath();
        if (path == null) {
            path = "";
        }

        String[] chunks = path.split("/");

        if (scheme.equals("aelf")) {
            if (host.equals("app.epitre.co")) {
                // Handle action URL
                if (path.equals("/action/refresh")) {
                    onRefresh("lectureLink");
                } else if (path.equals("/action/apply-optimal-sync-settings")) {
                    onApplyOptimalSyncSettings();
                } else if (path.equals("/home")) {
                    goHome();
                } else if (path.equals("/pray")) {
                    openTab(NavTab.PRAY);
                } else if (path.equals("/library")) {
                    openTab(NavTab.LIBRARY);
                } else if (path.equals("/notes")) {
                    openTab(NavTab.NOTES);
                } else if (path.startsWith("/notes/") && chunks.length == 3) {
                    openNote(chunks[2], link.getQueryParameter("start"));
                } else if (path.equals("/reminders")) {
                    setSection(new RemindersFragment());
                } else if (path.equals("/unread")) {
                    setSection(new UnreadFragment());
                } else if (path.equals("/voice")) {
                    setSection(new VoiceFragment());
                } else if (path.equals("/appearance")) {
                    setSection(new AppearanceFragment());
                } else if (path.startsWith("/mood/") && chunks.length == 3) {
                    setSection(MoodFragment.newInstance(chunks[2]));
                }
            }
        } else if (host.equals("www.aelf.org")) {
            // Route to the appropriate fragment
            if (chunks.length >= 2 && (chunks[1].equals("bible") || chunks[1].equals("search"))) {
                // Bible link
                setSection(new SectionBibleFragment(), link, listen);
            } else if (chunks.length >= 2) {
                // Office link
                setSection(new SectionLecturesFragment(), link, listen);
            } else {
                // Home page
                goHome();
            }
        }

        // All good
        return true;
    }

    private boolean onSearch() {
        // Search is only supported by the Bible
        setSection(new SectionBibleFragment());

        // All good
        return true;
    }

    //
    // Last pause helpers (back to the home page if paused for too long)
    //

    private void lastStopReset() {
        SharedPreferences.Editor editor = settings.edit();
        editor.remove(SettingsActivity.KEY_APP_SYNC_LAST_STOP);
        editor.apply();
    }

    private void lastStopRecord() {
        long currentTimeMillis = System.currentTimeMillis();
        SharedPreferences.Editor editor = settings.edit();
        editor.putLong(SettingsActivity.KEY_APP_SYNC_LAST_STOP, currentTimeMillis);
        editor.apply();
    }

    private void lastStopRestartIfNeeded() {
        // Check last pause time
        long currentTimeMillis = System.currentTimeMillis();
        long lastStopTimeMillis = settings.getLong(SettingsActivity.KEY_APP_SYNC_LAST_STOP, -1);
        if (lastStopTimeMillis < 0) {
            return;
        }

        long pauseDurationMinutes = (currentTimeMillis - lastStopTimeMillis) / 1000 / 60;
        if (pauseDurationMinutes <= MAX_PAUSE_MINUTES || Speech.getState().isActive()) {
            return;
        }

        // The activity may have been started again to open a link: let it be handled first
        findViewById(R.id.root).post(() -> {
            if (!settings.contains(SettingsActivity.KEY_APP_SYNC_LAST_STOP) || getSupportFragmentManager().isStateSaved()) {
                return;
            }
            Log.i(TAG, "The application has been paused for "+pauseDurationMinutes+" minutes. Going back to the home page.");
            lastStopReset();
            goHome();
        });
    }

    //
    // Accessibility
    //


    @Override
    public void onAccessibilityStateChanged(boolean isEnabled) {
        // If TalkBack is enabled after the application has started, it will get stuck on the last element
        // of the tab strip and never be able to enter the webview. This bug is not present when TalkBack
        // was enabled when the application starts.
        // This function is a terrible workaround that will restart the application if such a case occurs.

        if (!isEnabled) {
            // Disabling accessibility services: nothing to do
            return;
        }

        if (LecturesApplication.getInstance().accessibilityWasEnabledAtStartup()) {
            // Accessibility services were enabled when the application started. The bug is not present.
            return;
        }

        // Prepare restart Intent
        PackageManager packageManager = this.getPackageManager();
        Intent intent = packageManager.getLaunchIntentForPackage(this.getPackageName());
        ComponentName componentName = intent.getComponent();
        Intent mainIntent = Intent.makeRestartActivityTask(componentName);
        mainIntent.setPackage(this.getPackageName());

        // Build URI to the current location to restore current state (back stack will be lost)
        SectionFragment currentSection = getCurrentSectionFragment();
        Uri currentUri = null;
        if (currentSection != null) {
            currentUri = currentSection.getUri();
        }

        if (currentUri != null) {
            mainIntent.setData(currentUri);
        }

        // Restart
        this.startActivity(mainIntent);
        Runtime.getRuntime().exit(0);
    }

    //
    // Utils
    //

    public void deleteCache() {
        try {
            File dir = getCacheDir();
            deleteDir(dir);
        } catch (Exception e) {}
    }

    public boolean deleteDir(File dir) {
        if (dir != null && dir.isDirectory()) {
            String[] children = dir.list();
            for (int i = 0; i < Objects.requireNonNull(children).length; i++) {
                boolean success = deleteDir(new File(dir, children[i]));
                if (!success) {
                    return false;
                }
            }
            return dir.delete();
        } else if(dir!= null && dir.isFile()) {
            return dir.delete();
        } else {
            return false;
        }
    }
}
