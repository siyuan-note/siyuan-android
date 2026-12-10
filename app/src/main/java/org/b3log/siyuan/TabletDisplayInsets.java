package org.b3log.siyuan;

import android.annotation.TargetApi;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.Build;
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.WebView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** 平板桌面布局按窗口中的实际位置避让圆角和顶部切口。 */
final class TabletDisplayInsets {
    private int generation;
    private boolean supported;
    private Geometry last;

    void reset() {
        generation++;
        supported = false;
        last = null;
    }

    void enable(WebView webView, View root) {
        if (supported || !Utils.isTablet(root.getContext()) || !Utils.isDesktopMode(webView)) return;
        final int current = generation;
        webView.evaluateJavascript("document.documentElement.hasAttribute('data-android-tablet-insets')", result -> {
            if (current != generation || supported || !"true".equals(result)) return;
            supported = true;
            ViewCompat.requestApplyInsets(root);
        });
    }

    void apply(View root, WebView webView, WindowInsetsCompat insets) {
        if (!supported || root.getWidth() <= 0 || root.getHeight() <= 0) return;
        final int left = root.getPaddingLeft();
        final int right = root.getPaddingRight();
        final int width = root.getWidth() - left - right;
        if (width <= 0) return;
        final int[] location = new int[2];
        root.getLocationInWindow(location);
        final Insets system = insets.getInsets(WindowInsetsCompat.Type.systemBars());
        final var cutout = insets.getDisplayCutout();
        Rect topCutout = null;
        final Configuration configuration = root.getResources().getConfiguration();
        if (cutout != null && configuration.orientation == Configuration.ORIENTATION_PORTRAIT && location[1] == 0
                && system.top == 0 && cutout.getWaterfallInsets().top == 0
                && configuration.screenWidthDp >= 600) {
            for (Rect bounds : cutout.getBoundingRects()) {
                if (bounds.bottom <= cutout.getSafeInsetTop() && bounds.top < bounds.bottom
                        && bounds.left > location[0] + left && bounds.right < location[0] + root.getWidth() - right) {
                    topCutout = bounds;
                    break;
                }
            }
        }

        int topLeft = 0, topRight = 0, bottomLeft = 0, bottomRight = 0;
        final WindowInsets windowInsets = root.getRootWindowInsets();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowInsets != null
                && configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            final int contentLeft = location[0] + left;
            final int contentRight = contentLeft + width;
            final int contentTop = location[1] + root.getPaddingTop();
            final int contentBottom = location[1] + root.getHeight() - root.getPaddingBottom();
            topLeft = cornerInset(windowInsets, RoundedCorner.POSITION_TOP_LEFT, contentLeft, contentTop);
            topRight = cornerInset(windowInsets, RoundedCorner.POSITION_TOP_RIGHT, contentRight, contentTop);
            if (!insets.isVisible(WindowInsetsCompat.Type.ime())) {
                bottomLeft = cornerInset(windowInsets, RoundedCorner.POSITION_BOTTOM_LEFT, contentLeft, contentBottom);
                bottomRight = cornerInset(windowInsets, RoundedCorner.POSITION_BOTTOM_RIGHT, contentRight, contentBottom);
            }
        }

        final Geometry geometry = topCutout == null
                ? new Geometry(width, topLeft, topRight, bottomLeft, bottomRight, 0, 0, 0)
                : new Geometry(width, 0, 0, 0, 0, topCutout.left - location[0] - left,
                    topCutout.right - location[0] - left, root.getPaddingTop());
        if (geometry.cutoutTop > 0) {
            root.setPadding(left, 0, right, root.getPaddingBottom());
        }
        if (!geometry.equals(last)) {
            last = geometry;
            webView.evaluateJavascript(geometry.script(), null);
        }
    }

    @TargetApi(Build.VERSION_CODES.S)
    private static int cornerInset(WindowInsets insets, int position, int x, int y) {
        final RoundedCorner corner = insets.getRoundedCorner(position);
        if (corner == null) return 0;
        final boolean top = position == RoundedCorner.POSITION_TOP_LEFT || position == RoundedCorner.POSITION_TOP_RIGHT;
        final boolean left = position == RoundedCorner.POSITION_TOP_LEFT || position == RoundedCorner.POSITION_BOTTOM_LEFT;
        final int vertical = top ? corner.getCenter().y - y : y - corner.getCenter().y;
        return cornerInset(corner.getRadius(), left ? corner.getCenter().x - x : x - corner.getCenter().x, vertical);
    }

    static int cornerInset(int radius, int horizontal, int vertical) {
        if (vertical <= 0) return 0;
        final int distance = Math.min(vertical, radius);
        final int arc = (int) Math.sqrt((double) radius * radius - (double) distance * distance);
        return Math.max(0, horizontal - arc);
    }

    private record Geometry(int width, int topLeft, int topRight, int bottomLeft, int bottomRight,
                            int cutoutLeft, int cutoutRight, int cutoutTop) {
        String script() {
            return "dispatchEvent(new CustomEvent('siyuan-android-tablet-insets',{detail:["
                    + width + "," + topLeft + "," + topRight + "," + bottomLeft + "," + bottomRight + ","
                    + cutoutLeft + "," + cutoutRight + "," + cutoutTop + "]}))";
        }
    }
}
