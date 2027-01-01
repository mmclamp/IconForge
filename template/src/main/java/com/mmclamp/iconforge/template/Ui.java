package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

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

    // ---- 明暗模式：默认跟随系统深浅色（平台惯例），设置页可手动覆盖 ----

    /** 当前是否用暗色板：用户手动切换过（已持久化）则以其为准，否则跟随系统深浅色。 */
    static boolean night(Context c) {
        SharedPreferences sp = c.getSharedPreferences("template_ui", Context.MODE_PRIVATE);
        if (sp.contains("night")) return sp.getBoolean("night", false);
        return systemNight(c);
    }

    /**
     * 当前明暗模式："system"（跟随系统，无手动记录）/ "light" / "dark"。
     * 设置页三选（跟随系统/浅色/深色）以此为准；[night] 是它的布尔视图。
     */
    static String nightMode(Context c) {
        SharedPreferences sp = c.getSharedPreferences("template_ui", Context.MODE_PRIVATE);
        if (!sp.contains("night")) return "system";
        return sp.getBoolean("night", false) ? "dark" : "light";
    }

    /** 系统当前是否处于深色模式。 */
    static boolean systemNight(Context c) {
        int mode = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 手动切换明暗模式并持久化；传 "system" 清除覆盖、恢复跟随系统。 */
    static void setNightMode(Context c, String mode) {
        SharedPreferences.Editor ed =
                c.getSharedPreferences("template_ui", Context.MODE_PRIVATE).edit();
        if ("system".equals(mode)) ed.remove("night");
        else ed.putBoolean("night", "dark".equals(mode));
        ed.apply();
    }

    /**
     * 按当前明暗模式套用窗口主题，setContentView 前调用（决定弹窗等主题派生样式）。
     * 系统栏前景对比度由 [applySystemBarAppearance] 在 setContentView 后处理：
     * DecorView 尚未安装时 Window#getInsetsController 会 NPE。
     */
    static void applyWindowTheme(Activity a) {
        a.setTheme(night(a) ? R.style.AppThemeDark : R.style.AppThemeLight);
    }

    /** 系统栏前景对比度跟随明暗模式：亮色板用深色前景、暗色板用浅色前景。setContentView 后调用。 */
    static void applySystemBarAppearance(Activity a) {
        boolean n = night(a);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController ic = a.getWindow().getInsetsController();
            if (ic != null) {
                int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ic.setSystemBarsAppearance(n ? 0 : light, light);
            }
        } else {
            View decor = a.getWindow().getDecorView();
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(n
                    ? decor.getSystemUiVisibility() & ~flags
                    : decor.getSystemUiVisibility() | flags);
        }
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

    /** 卡片底色（暗色略提亮，让卡片从底色上浮出来）。 */
    static int tile(Context c) {
        return night(c) ? 0xFF262019 : 0xFFFFFFFF;
    }

    /** 强调色（明暗共用珊瑚橙）。 */
    static int accent() {
        return 0xFFFF5C38;
    }

    /** 底栏玻璃面（暗色用深色半透明玻璃，白叠加在黑底上会发灰）。 */
    static int navGlass(Context c) {
        return night(c) ? 0xE626211C : 0x66FFFFFF;
    }

    /** 底栏指示器（亮色压暗玻璃、暗色提亮玻璃）。 */
    static int navIndicator(Context c) {
        return night(c) ? 0x2EFFFFFF : 0x1A000000;
    }

    /** 底栏高光描边（暗色下更亮才看得见轮廓）。 */
    static int navEdge(Context c) {
        return night(c) ? 0x59FFFFFF : 0x1FFFFFFF;
    }
}
