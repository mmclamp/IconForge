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

    // ---- 明暗模式（右上角 🌛/☀️ 按钮切换，持久化到 SharedPreferences）----

    static boolean night(Context c) {
        return c.getSharedPreferences("template_ui", Context.MODE_PRIVATE)
                .getBoolean("night", false);
    }

    static void setNight(Context c, boolean v) {
        c.getSharedPreferences("template_ui", Context.MODE_PRIVATE)
                .edit().putBoolean("night", v).apply();
    }

    /** 页面底色。 */
    static int bg(Context c) {
        return night(c) ? 0xFF161311 : 0xFFFAF6F0;
    }

    /** 主文字。 */
    static int ink(Context c) {
        return night(c) ? 0xFFF2EDE7 : 0xFF1C1917;
    }

    /** 次要文字。 */
    static int muted(Context c) {
        return night(c) ? 0xFFA8A29E : 0xFF78716C;
    }

    /** 分隔线/描边。 */
    static int line(Context c) {
        return night(c) ? 0xFF2E2925 : 0xFFD9CFC2;
    }

    /** 卡片底色。 */
    static int tile(Context c) {
        return night(c) ? 0xFF231F1B : 0xFFFFFFFF;
    }

    /** 强调色（明暗共用珊瑚橙）。 */
    static int accent() {
        return 0xFFFF5C38;
    }

    /** 底栏玻璃面（暗色下降低不透明度避免发灰）。 */
    static int navGlass(Context c) {
        return night(c) ? 0x40FFFFFF : 0x66FFFFFF;
    }

    /** 底栏指示器（亮色压暗玻璃、暗色提亮玻璃）。 */
    static int navIndicator(Context c) {
        return night(c) ? 0x33FFFFFF : 0x1A000000;
    }

    /** 底栏高光描边（暗色下更亮才看得见轮廓）。 */
    static int navEdge(Context c) {
        return night(c) ? 0x3DFFFFFF : 0x1FFFFFFF;
    }
}
