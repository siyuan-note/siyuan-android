package org.b3log.siyuan;

import android.annotation.TargetApi;
import android.content.res.Configuration;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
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

        Corner topLeft = Corner.NONE, topRight = Corner.NONE, bottomLeft = Corner.NONE, bottomRight = Corner.NONE;
        final WindowInsets windowInsets = root.getRootWindowInsets();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && windowInsets != null
                && configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            final int contentLeft = location[0] + left;
            final int contentRight = contentLeft + width;
            final int contentTop = location[1] + root.getPaddingTop();
            final int contentBottom = location[1] + root.getHeight() - root.getPaddingBottom();
            topLeft = readCorner(windowInsets, RoundedCorner.POSITION_TOP_LEFT, contentLeft, contentTop);
            topRight = readCorner(windowInsets, RoundedCorner.POSITION_TOP_RIGHT, contentRight, contentTop);
            if (!insets.isVisible(WindowInsetsCompat.Type.ime())) {
                bottomLeft = readCorner(windowInsets, RoundedCorner.POSITION_BOTTOM_LEFT, contentLeft, contentBottom);
                bottomRight = readCorner(windowInsets, RoundedCorner.POSITION_BOTTOM_RIGHT, contentRight, contentBottom);
            }
        }

        final Geometry geometry = topCutout == null
                ? new Geometry(width, topLeft, topRight, bottomLeft, bottomRight, 0, 0, 0, "[]")
                : new Geometry(width, Corner.NONE, Corner.NONE, Corner.NONE, Corner.NONE, topCutout.left - location[0] - left,
                    topCutout.right - location[0] - left, root.getPaddingTop(),
                    cutoutProfile(root, windowInsets, topCutout, location[0] + left));
        if (geometry.cutoutTop > 0) {
            root.setPadding(left, 0, right, root.getPaddingBottom());
        }
        if (!geometry.equals(last)) {
            last = geometry;
            webView.evaluateJavascript(geometry.script(), null);
        }
    }

    private static String cutoutProfile(View root, WindowInsets insets, Rect bounds, int contentLeft) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || insets == null) return "[]";
        final int[] screen = new int[2];
        root.getLocationOnScreen(screen);
        if (screen[0] != 0 || screen[1] != 0) return "[]";
        return readCutoutProfile(insets, bounds, contentLeft);
    }

    @TargetApi(Build.VERSION_CODES.S)
    private static String readCutoutProfile(WindowInsets insets, Rect bounds, int contentLeft) {
        final var cutout = insets.getDisplayCutout();
        if (cutout == null || !bounds.equals(cutout.getBoundingRectTop())) return "[]";
        final Path path = cutout.getCutoutPath();
        if (path == null) return "[]";
        final Path area = new Path();
        final Path overlap = new Path();
        final RectF occupied = new RectF();
        final StringBuilder rows = new StringBuilder("[");
        final int step = Math.max(1, bounds.height() / 12);
        // 每项记录该高度及以下的最宽范围，前端可按控件上沿向下取最近的保守结果。
        for (int top = bounds.top; top < bounds.bottom; top += step) {
            area.reset();
            area.addRect(bounds.left, top, bounds.right, bounds.bottom, Path.Direction.CW);
            if (!overlap.op(path, area, Path.Op.INTERSECT)) return "[]";
            if (overlap.isEmpty()) break;
            overlap.computeBounds(occupied, true);
            final int left = (int) Math.floor(occupied.left) - contentLeft;
            final int right = (int) Math.ceil(occupied.right) - contentLeft;
            if (right <= left) break;
            if (rows.length() > 1) rows.append(',');
            rows.append('[').append(top).append(',').append(left).append(',').append(right).append(']');
        }
        return rows.append(']').toString();
    }

    @TargetApi(Build.VERSION_CODES.S)
    private static Corner readCorner(WindowInsets insets, int position, int x, int y) {
        final RoundedCorner corner = insets.getRoundedCorner(position);
        if (corner == null) return Corner.NONE;
        final boolean top = position == RoundedCorner.POSITION_TOP_LEFT || position == RoundedCorner.POSITION_TOP_RIGHT;
        final boolean left = position == RoundedCorner.POSITION_TOP_LEFT || position == RoundedCorner.POSITION_BOTTOM_LEFT;
        final int vertical = top ? corner.getCenter().y - y : y - corner.getCenter().y;
        final int horizontal = left ? corner.getCenter().x - x : x - corner.getCenter().x;
        return horizontal > 0 && vertical > 0 ? new Corner(corner.getRadius(), horizontal, vertical) : Corner.NONE;
    }

    static int cornerInset(int radius, int horizontal, int vertical) {
        if (vertical <= 0) return 0;
        final int distance = Math.min(vertical, radius);
        final int arc = (int) Math.sqrt((double) radius * radius - (double) distance * distance);
        return Math.max(0, horizontal - arc);
    }

    private record Corner(int radius, int horizontal, int vertical) {
        private static final Corner NONE = new Corner(0, 0, 0);

        int inset() {
            return cornerInset(radius, horizontal, vertical);
        }

        String coordinates() {
            return "[" + radius + "," + horizontal + "," + vertical + "]";
        }
    }

    private record Geometry(int width, Corner topLeft, Corner topRight, Corner bottomLeft, Corner bottomRight,
                            int cutoutLeft, int cutoutRight, int cutoutTop, String cutoutProfile) {
        String script() {
            // 八个数组元素留给旧页面，新页面用圆弧几何和按钮边界计算留白。
            return "dispatchEvent(new CustomEvent('siyuan-android-tablet-insets',{detail:Object.assign(["
                    + width + "," + topLeft.inset() + "," + topRight.inset() + "," + bottomLeft.inset() + ","
                    + bottomRight.inset() + "," + cutoutLeft + "," + cutoutRight + "," + cutoutTop
                    + "],{corners:[" + topLeft.coordinates() + "," + topRight.coordinates() + ","
                    + bottomLeft.coordinates() + "," + bottomRight.coordinates() + "],cutoutProfile:" + cutoutProfile + "})}))";
        }
    }
}
