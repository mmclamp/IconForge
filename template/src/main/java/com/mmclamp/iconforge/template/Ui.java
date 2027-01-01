package com.mmclamp.iconforge.template;

import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

/** 模板端共用的轻量 UI 工具（零依赖，框架 View）。 */
final class Ui {
    private Ui() {}

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density);
    }

    /**
     * 按名取字符串资源；资源不存在时返回空串而不是抛 NotFoundException，
     * 避免引擎漏注入某个字符串时整个图标包闪退。
     */
    static String string(Context c, String name) {
        int id = c.getResources().getIdentifier(name, "string", c.getPackageName());
        return id == 0 ? "" : c.getString(id);
    }

    /**
     * targetSdk 35+ 强制 edge-to-edge，内容会绘制到状态栏/导航栏下面。
     * API 30+ 把系统栏 insets 作为根布局内边距；更低版本系统自行留出状态栏空间。
     */
    static void applySystemBarsPadding(View root) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }
}
