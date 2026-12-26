package co.epitre.aelf_lectures.base;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import co.epitre.aelf_lectures.LecturesActivity;

/**
 * Created by jean-tiare on 7/01/18.
 */

public abstract class SectionFragment extends Fragment {
    /**
     * Fragment arguments
     */
    public static final String ARG_URI = "uri";
    public static final String ARG_LISTEN = "listen";

    /**
     * Global Views
     */
    protected LecturesActivity activity;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Load global views
        activity = (LecturesActivity) requireActivity();

        return super.onCreateView(inflater, container, savedInstanceState);
    }

    /**
     * Link that opened this section, if any
     */
    @Nullable
    protected Uri getRequestedUri() {
        Bundle args = getArguments();
        String uri = args == null ? null : args.getString(ARG_URI);
        return uri == null ? null : Uri.parse(uri);
    }

    //
    // Callback
    //

    public abstract Uri getUri();

    //
    // Events
    //

    public boolean onRefresh(String reason) {
        return true;
    }

    public void onSearch(String query) {}
}
