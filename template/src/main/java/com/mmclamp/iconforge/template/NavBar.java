package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 三个页面共用的底部导航（图标 / 壁纸 / 关于）。
 * 用 CLEAR_TOP|SINGLE_TOP 切换而不 finish 当前页：主页始终留在返回栈底，
 * 在壁纸/关于页按系统返回键会回到主页，而不是直接退出。
 */
final class NavBar {
    private NavBar() {}

    static LinearLayout create(final Activity a, int activeIndex) {
        final String[] labels = {Ui.string(a, "main_title").isEmpty() ? "图标" : Ui.string(a, "main_title"),
                "壁纸", "关于"};
        final Class<?>[] targets = {MainActivity.class, WallpaperActivity.class, AboutActivity.class};

        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFFFFFFFF);
        bar.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
        for (int i = 0; i < labels.length; i++) {
            TextView t = new TextView(a);
            t.setText(labels[i]);
            t.setTextSize(13);
            t.setGravity(Gravity.CENTER);
            t.setContentDescription(labels[i]);
            t.setTextColor(i == activeIndex ? MainActivity.ACCENT : MainActivity.COL);
            final int idx = i;
            t.setOnClickListener(v -> {
                if (idx == activeIndex) return;
                a.startActivity(new Intent(a, targets[idx])
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            });
            bar.addView(t, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }
}
