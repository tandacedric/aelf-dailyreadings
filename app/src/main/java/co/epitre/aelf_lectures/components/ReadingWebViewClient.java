package co.epitre.aelf_lectures.components;

import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.widget.Toast;
import android.net.Uri;
import android.util.Log;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;

import co.epitre.aelf_lectures.LecturesActivity;
import co.epitre.aelf_lectures.speech.Speech;

public class ReadingWebViewClient extends WebViewClient {
    private static final String TAG = "ReadingWebViewClient";

    private WebView mWebView;
    private LecturesActivity mActivity;
    private Runnable mOnPageLoaded;

    // Touching a line while listening moves the voice there, see "speech.js"
    private static final String SPEECH_URL = "aelf:speech/";

    static final String NEXT_PAGE_URL = "aelf:next-page";

    /**
     * Prefix of the links handled by the page itself
     */
    public static final String ACTION_URL = "aelf:page-action/";

    public interface ActionListener {
        void onAction(@NonNull String action);
    }

    private final ActionListener mOnAction;
    private final Runnable mOnNextPage;

    public ReadingWebViewClient(@NonNull LecturesActivity activity, @NonNull WebView webView, @NonNull Runnable onPageLoaded, @NonNull Runnable onNextPage, @NonNull ActionListener onAction) {
        mOnAction = onAction;
        mOnNextPage = onNextPage;
        mOnPageLoaded = onPageLoaded;
        mWebView = webView;
        mActivity = activity;
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, String url) {
        Log.w(TAG, "Got a URL: "+url);

        // Prepare URL
        url = url.replace("file:///android_asset/", "");
        if (url.startsWith("http%C2%A0:%20")) {
            url = "http:"+url.substring("http%C2%A0:%20".length());
        } else if (url.startsWith("https%C2%A0:%20")) {
            url = "https:"+url.substring("https%C2%A0:%20".length());
        } else if (url.startsWith("mailto%C2%A0:%20")) {
            url = "mailto:"+url.substring("mailto%C2%A0:%20".length());
        } else if (url.startsWith("aelf%C2%A0:%20")) {
            url = "aelf:"+url.substring("aelf%C2%A0:%20".length());
        }

        if (url.startsWith(SPEECH_URL)) {
            Speech.jumpTo(Uri.decode(url.substring(SPEECH_URL.length())));
            return true;
        }

        if (url.equals(NEXT_PAGE_URL)) {
            mOnNextPage.run();
            return true;
        }

        if (url.startsWith(ACTION_URL)) {
            mOnAction.onAction(url.substring(ACTION_URL.length()));
            return true;
        }

        // Parse URL
        Uri uri = Uri.parse(url);
        if (uri == null) {
            return true;
        }
        String host = uri.getHost();
        String scheme = uri.getScheme();

        if (host != null && host.equals("www.aelf.org") || url.startsWith("aelf:")) {
            // If this is a request to AELF website, forward it to the main activity
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            mActivity.onIntent(intent);
        } else if (url.startsWith("mailto:")) {
            // Send mail to dev
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setDataAndType(uri, "text/plain");
            try {
                mActivity.startActivity(Intent.createChooser(intent, "Envoyer un mail"));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(mActivity, "Aucune application de mail n'a été trouvée", Toast.LENGTH_SHORT).show();
            }
        } else if (scheme != null) {
            // Open external resources
            try {
                mActivity.startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(mActivity, "Aucun navigateur web n'a été trouvé", Toast.LENGTH_SHORT).show();
            }
        }

        // Always cancel default action
        return true;
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(mWebView, url);
        mOnPageLoaded.run();
    }
}
