package io.github.mrsamafu.dxball;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Fetches the file that the player asked for on the download page, as the page's browser would. */
final class Download {
    /** The file could not be fetched, which says nothing about the file itself. */
    static final class FailedException extends IOException {
        FailedException(String why, Throwable cause) {
            super(why, cause);
        }
    }

    interface Cookies {
        /** The cookies that the page's browser would send there, or null. */
        String of(String url);
    }

    private static final int MAX_REDIRECTS = 8;
    private static final int TIMEOUT_MS = 20000;

    private Download() {}

    static InputStream open(String address, String referer, String userAgent, Cookies cookies) throws IOException {
        String at = address;
        try {
            for (int i = 0; i <= MAX_REDIRECTS; i++) {
                URL url = new URL(at);
                if (!url.getProtocol().equals("https") && !url.getProtocol().equals("http")) {
                    throw new IOException("not a web address");
                }
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                // Followed by hand, so that each address gets its own cookies.
                c.setInstanceFollowRedirects(false);
                c.setConnectTimeout(TIMEOUT_MS);
                c.setReadTimeout(TIMEOUT_MS);
                if (userAgent != null) c.setRequestProperty("User-Agent", userAgent);
                if (referer != null) c.setRequestProperty("Referer", referer);
                String cookie = cookies.of(at);
                if (cookie != null) c.setRequestProperty("Cookie", cookie);
                int status = c.getResponseCode();
                if (status == 200) return c.getInputStream();
                String next = c.getHeaderField("Location");
                c.disconnect();
                if (status < 300 || status > 399 || next == null) throw new IOException("status " + status);
                at = new URL(url, next).toString();
            }
            throw new IOException("too many redirects");
        } catch (IOException | RuntimeException e) {
            throw new FailedException("cannot download", e);
        }
    }
}
