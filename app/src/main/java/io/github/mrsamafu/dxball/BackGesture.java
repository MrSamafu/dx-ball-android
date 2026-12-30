package io.github.mrsamafu.dxball;

import android.annotation.TargetApi;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/** The back gesture of Android 13 and later, in its own class so that older phones never load it. */
@TargetApi(33)
final class BackGesture {
    private BackGesture() {}

    static void register(final MainActivity activity) {
        activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, new OnBackInvokedCallback() {
                    @Override public void onBackInvoked() {
                        activity.back();
                    }
                });
    }
}
