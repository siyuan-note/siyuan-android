/*
 * SiYuan - From thought to insight, with agents
 * Copyright (c) 2020-present, b3log.org
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.b3log.siyuan;

import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import mobile.Mobile;

final class WorkspaceChooser {
    private final MainActivity activity;
    private final String base;
    private ScrollView page;
    private List<Choice> choices;
    private Runnable onReady;
    private boolean selecting;

    WorkspaceChooser(MainActivity activity, String base) {
        this.activity = activity;
        this.base = base;
    }

    void show(Runnable onReady) {
        this.onReady = onReady;
        load(true);
    }

    static final class Choice {
        final String name;
        final boolean recent;

        Choice(JSONObject item) throws JSONException {
            name = item.getString("name");
            recent = item.getBoolean("recent");
        }
    }

    static List<Choice> parseChoices(String json) throws JSONException {
        final JSONArray array = new JSONArray(json);
        final List<Choice> result = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            result.add(new Choice(array.getJSONObject(i)));
        }
        return result;
    }

    // 只有首次探测返回空列表时可以直接启动。用户选择失败后必须重新选择。
    private void load(boolean initial) {
        selecting = true;
        new Thread(() -> {
            try {
                final List<Choice> loaded = parseChoices(Mobile.workspaceChoices("android", base));
                activity.runOnUiThread(() -> showChoices(loaded, initial));
            } catch (JSONException error) {
                Utils.logError("kernel", "invalid workspace choices", error);
                activity.runOnUiThread(() -> showChoices(new ArrayList<>(), false));
            }
        }).start();
    }

    private void showChoices(List<Choice> loaded, boolean initial) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        choices = loaded;
        selecting = false;
        if (initial && choices.isEmpty()) {
            finish();
        } else {
            refreshTheme();
        }
    }

    private void choose(BooleanSupplier select) {
        if (selecting) return;
        selecting = true;
        new Thread(() -> {
            final boolean saved = select.getAsBoolean();
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (saved) {
                    finish();
                } else {
                    Toast.makeText(activity, R.string.workspace_choice_error, Toast.LENGTH_SHORT).show();
                    load(false);
                }
            });
        }).start();
    }

    private void removePage() {
        if (page != null) {
            ((ViewGroup) page.getParent()).removeView(page);
            page = null;
        }
    }

    private void finish() {
        if (activity.isDestroyed() || activity.isFinishing()) return;
        removePage();
        SystemBars.configure(activity, false);
        onReady.run();
    }

    private int dp(int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private GradientDrawable background(int color, int radius) {
        final GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void addRecoveryAction(LinearLayout list, int label, int accent, Runnable action) {
        final Button button = new Button(activity);
        button.setText(label);
        button.setTextColor(accent);
        button.setMinimumHeight(dp(56));
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        button.setOnClickListener(v -> {
            if (!selecting) action.run();
        });
        list.addView(button, -1, -2);
    }

    void refreshTheme() {
        if (choices == null) return;
        removePage();
        final Configuration config = activity.getResources().getConfiguration();
        final boolean dark = (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        final int accent = dark ? 0xff84afff : 0xff346bdd;
        SystemBars.configure(activity, !dark);
        page = new ScrollView(activity);
        page.setBackgroundColor(dark ? 0xff191a1d : 0xfff5f6fa);
        ViewCompat.setAccessibilityPaneTitle(page, activity.getString(R.string.workspace_choice));
        ViewCompat.setOnApplyWindowInsetsListener(page, (view, insets) -> {
            final androidx.core.graphics.Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        final LinearLayout content = new LinearLayout(activity);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(Math.min(88, config.screenHeightDp / 9)), dp(18), dp(32));
        final ImageView logo = new ImageView(activity);
        logo.setImageResource(R.drawable.icon);
        logo.setBackground(background(0xffffffff, 16));
        content.addView(logo, dp(72), dp(72));
        final LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackground(background(dark ? 0xff292b30 : 0xffffffff, 16));
        list.setClipToOutline(true);
        final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                config.screenWidthDp > 556 ? dp(520) : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(32);
        content.addView(list, params);
        if (choices.isEmpty()) {
            final TextView error = new TextView(activity);
            error.setText(R.string.workspace_choice_error);
            error.setGravity(Gravity.CENTER);
            error.setPadding(dp(16), dp(20), dp(16), 0);
            error.setTextColor(dark ? 0xfff2f3f5 : 0xff1a1b20);
            list.addView(error, -1, -2);
            addRecoveryAction(list, R.string.workspace_default, accent,
                    () -> choose(() -> Mobile.chooseDefaultWorkspace("android", base)));
            addRecoveryAction(list, R.string.workspace_reload, accent, () -> load(false));
        }
        for (int i = 0; i < choices.size(); i++) {
            final Choice choice = choices.get(i);
            if (i > 0) {
                final View divider = new View(activity);
                divider.setBackgroundColor(dark ? 0xff414348 : 0xffe2e4e9);
                final LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, 1);
                line.setMarginStart(dp(56));
                list.addView(divider, line);
            }
            final LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(dp(16), dp(14), dp(16), dp(14));
            row.setMinimumHeight(dp(68));
            row.setFocusable(true);
            row.setBackgroundResource(android.R.drawable.list_selector_background);
            row.setOnClickListener(v -> choose(() -> Mobile.chooseWorkspace("android", base, choice.name)));
            final ImageView folder = new ImageView(activity);
            folder.setImageResource(R.drawable.workspace_folder);
            folder.setColorFilter(accent);
            row.addView(folder, dp(24), dp(24));
            final TextView label = new TextView(activity);
            label.setText(choice.name);
            label.setTextSize(17);
            label.setTextColor(dark ? 0xfff2f3f5 : 0xff1a1b20);
            label.setPaddingRelative(dp(16), 0, dp(8), 0);
            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            if (choice.recent) {
                final TextView recent = new TextView(activity);
                recent.setText(R.string.workspace_recent);
                recent.setTextSize(12);
                recent.setTypeface(Typeface.DEFAULT_BOLD);
                recent.setTextColor(accent);
                recent.setMaxWidth(dp(108));
                recent.setPadding(dp(8), dp(4), dp(8), dp(4));
                recent.setBackground(background(dark ? 0xff253856 : 0xffeaf1ff, 9));
                row.addView(recent);
            }
            final ImageView arrow = new ImageView(activity);
            arrow.setImageResource(R.drawable.workspace_chevron);
            arrow.setColorFilter(dark ? 0xffa5a7ae : 0xff91949d);
            row.addView(arrow, dp(24), dp(20));
            list.addView(row, -1, -2);
        }
        page.addView(content, new FrameLayout.LayoutParams(-1, -2));
        activity.addContentView(page, new ViewGroup.LayoutParams(-1, -1));
        ViewCompat.requestApplyInsets(page);
    }
}
