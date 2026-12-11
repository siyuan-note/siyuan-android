package org.b3log.siyuan;

import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;

import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowInfoTracker;
import androidx.window.layout.WindowLayoutInfo;

final class FoldableLayout {
    private final MainActivity activity;
    private final WindowInfoTrackerCallbackAdapter tracker;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable update = this::update;
    private final Consumer<WindowLayoutInfo> listener = this::onLayoutInfo;
    private final ScreenTransition transition = new ScreenTransition();
    private Boolean hasFold;
    private String layout;
    private boolean closed;

    FoldableLayout(final MainActivity activity) {
        this.activity = activity;
        tracker = new WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(activity));
        tracker.addWindowLayoutInfoListener(activity, ContextCompat.getMainExecutor(activity), listener);
    }

    private void onLayoutInfo(final WindowLayoutInfo info) {
        hasFold = info.getDisplayFeatures().stream().anyMatch(feature -> feature instanceof FoldingFeature);
        configurationChanged();
    }

    void configurationChanged() {
        if (closed) return;
        // 窗口折叠信息和新的屏幕尺寸可能先后到达，使用稳定后的状态。
        handler.removeCallbacks(update);
        handler.postDelayed(update, 250);
    }

    private void update() {
        final String target = transition.update(hasFold, Utils.isTablet(activity), activity.isInMultiWindowMode());
        if (target != null) {
            layout = target;
            applyTo(activity.webView);
        }
    }

    void applyTo(final WebView view) {
        if (layout == null || view == null || activity.isInMultiWindowMode()
                || !ClipboardImagePolicy.isEditorPage(view.getUrl())) return;
        if ("desktop".equals(layout) && Utils.isDesktopMode(view) && !view.isFocusable()) {
            Utils.setWebViewFocusable(view, true);
        }
        view.evaluateJavascript("if (location.origin === '" + ClipboardImagePolicy.ORIGIN + "' && "
                + "/^\\/stage\\/build\\/(desktop|mobile)\\/(index\\.html)?$/.test(location.pathname)) "
                + "document.documentElement.dataset.androidFoldableLayout = '" + layout + "';", null);
    }

    void close() {
        closed = true;
        handler.removeCallbacks(update);
        tracker.removeWindowLayoutInfoListener(listener);
    }

    static final class ScreenTransition {
        private Boolean innerScreen;

        String update(final Boolean hasFold, final boolean wide, final boolean multiWindow) {
            if (hasFold == null || multiWindow || hasFold != wide) return null;
            final Boolean previous = innerScreen;
            innerScreen = hasFold;
            if (previous == null || previous.equals(hasFold)) return null;
            return hasFold ? "desktop" : "mobile";
        }
    }
}
