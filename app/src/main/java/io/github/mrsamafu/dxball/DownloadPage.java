package io.github.mrsamafu.dxball;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.Uri;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Shows the download site as it is, and tells the app when the player starts a download there. */
@SuppressLint("ViewConstructor")
final class DownloadPage extends WebView {
    interface Listener {
        void onDownload(String url, String referer, String userAgent);

        void onCrash();
    }

    @SuppressLint("SetJavaScriptEnabled")
    DownloadPage(Context context, final String address, final Listener listener) {
        super(context);
        WebSettings s = getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // The page may not open other apps.
                Uri to = request.getUrl();
                return !"https".equals(to.getScheme()) && !"http".equals(to.getScheme());
            }

            @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                listener.onCrash();
                return true;
            }
        });
        setDownloadListener(new DownloadListener() {
            @Override public void onDownloadStart(String url, String userAgent, String disposition, String type,
                    long length) {
                String from = getUrl();
                listener.onDownload(url, from == null ? address : from, userAgent);
            }
        });
        loadUrl(address);
    }

    static Download.Cookies cookies() {
        final CookieManager all = CookieManager.getInstance();
        return new Download.Cookies() {
            @Override public String of(String url) {
                return all.getCookie(url);
            }
        };
    }
}
