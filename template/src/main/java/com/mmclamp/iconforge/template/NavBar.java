package com.mmclamp.iconforge.template;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 三页共用的悬浮液态玻璃底部导航（图标 / 设置 / 关于）。
 * 与制作端 LiquidGlassBottomBar 同一套 UX：全圆角悬浮胶囊 + 第二块玻璃指示器 +
 * 阻尼弹簧/Q 弹缩放 + 触感反馈；模板零依赖纯框架 View，用半透明高光胶囊 +
 * OvershootInterpolator 实现等价观感与手感，不引入 miuix-blur。
 * 用 CLEAR_TOP|SINGLE_TOP 切换而不 finish 当前页：主页始终留在返回栈底。
 */
final class NavBar {
    private NavBar() {}

    static View create(final Activity a, final int activeIndex) {
        final String[] labels = {
                Ui.string(a, "main_title").isEmpty() ? "图标" : Ui.string(a, "main_title"),
                "设置",
                "关于",
        };
        final int[] icons = {
                R.drawable.nav_ic_icons, R.drawable.nav_ic_settings, R.drawable.nav_ic_about};
        final Class<?>[] targets = {MainActivity.class, SettingsActivity.class, AboutActivity.class};

        // 外层：把系统导航栏 inset 作为底部留白，胶囊再向上浮 8dp
        FrameLayout outer = new FrameLayout(a);
        outer.setClipChildren(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            outer.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.navigationBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, 0, bars.right, bars.bottom);
                return insets;
            });
        }

        // 悬浮玻璃胶囊：高 64dp、左右 28dp、圆角 32dp、高光描边 + 投影
        final FrameLayout capsule = new FrameLayout(a);
        int capsuleH = Ui.dp(a, 64);
        int slotH = Ui.dp(a, 56);
        int side = Ui.dp(a, 28);
        int bottom = Ui.dp(a, 8);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, capsuleH, Gravity.BOTTOM);
        cp.setMargins(side, 0, side, bottom);
        capsule.setLayoutParams(cp);

        GradientDrawable shell = new GradientDrawable();
        shell.setColor(Ui.navGlass(a));
        shell.setCornerRadius(Ui.dp(a, 32));
        shell.setStroke(Ui.dp(a, 1), Ui.navEdge(a));
        capsule.setBackground(shell);
        capsule.setElevation(Ui.dp(a, 8));
        capsule.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        capsule.setClipToOutline(true);

        // 指示器：第二块玻璃，弹簧跟随选中的 Tab 槽位
        final View indicator = new View(a);
        GradientDrawable ind = new GradientDrawable();
        ind.setColor(Ui.navIndicator(a));
        ind.setCornerRadius(Ui.dp(a, 28));
        ind.setStroke(Ui.dp(a, 1), Ui.navEdge(a));
        indicator.setBackground(ind);
        final FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(0, slotH);
        ip.topMargin = Ui.dp(a, 4);
        capsule.addView(indicator, ip);

        // 可交互 Tab 行
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int inner = Ui.dp(a, 4);
        row.setPadding(inner, inner, inner, inner);
        capsule.addView(row, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, capsuleH));

        final LinearLayout[] tabViews = new LinearLayout[labels.length];
        final ImageView[] tabIcons = new ImageView[labels.length];
        final TextView[] tabLabels = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            LinearLayout tab = new LinearLayout(a);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setContentDescription(labels[i]);

            ImageView iv = new ImageView(a);
            int iconSize = Ui.dp(a, 20);
            iv.setImageResource(icons[i]);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tab.addView(iv, new LinearLayout.LayoutParams(iconSize, iconSize));

            TextView tv = new TextView(a);
            tv.setText(labels[i]);
            tv.setTextSize(10);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, Ui.dp(a, 1), 0, 0);
            tab.addView(tv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            boolean selected = idx == activeIndex;
            styleTab(iv, tv, selected);
            float scale = selected ? 1.15f : 1f;
            tab.setScaleX(scale);
            tab.setScaleY(scale);

            // 按下 Q 弹压扁（跟主应用 FAB 液态按压同手感）。
            // ACTION_UP 不做动画：交给 click 的统一缩放，避免两个动画打架；
            // 拖出取消时回弹回原目标缩放。返回 false 不消费事件，click 正常触发。
            tab.setOnTouchListener((v, event) -> {
                float target = idx == activeIndex ? 1.15f : 1f;
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    tab.animate().scaleX(0.92f).scaleY(0.92f)
                            .setDuration(90)
                            .setInterpolator(new DecelerateInterpolator())
                            .start();
                } else if (action == MotionEvent.ACTION_CANCEL) {
                    tab.animate().scaleX(target).scaleY(target)
                            .setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2f))
                            .start();
                }
                return false;
            });

            tab.setOnClickListener(v -> {
                if (idx == activeIndex) return;
                int feedback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
                        ? HapticFeedbackConstants.TEXT_HANDLE_MOVE
                        : HapticFeedbackConstants.KEYBOARD_TAP;
                v.performHapticFeedback(feedback);
                for (int j = 0; j < tabViews.length; j++) {
                    styleTab(tabIcons[j], tabLabels[j], j == idx);
                    animateScale(tabViews[j], j == idx ? 1.15f : 1f);
                }
                // 指示器沿运动方向拉伸后回弹（液态 morph 手感，跟主应用一致）
                indicator.setPivotX(indicator.getWidth() / 2f);
                indicator.setScaleX(1.12f);
                indicator.animate().scaleX(1f)
                        .setDuration(300)
                        .setInterpolator(new OvershootInterpolator(2f))
                        .start();
                animateIndicator(indicator, ip, Ui.dp(a, 4) + tabWidth(capsule, labels.length) * idx);
                // 留出弹簧动画时间再切页；finish 当前页让目标页全新重建，
                // 否则 CLEAR_TOP 复用栈底 Activity 时其导航条停留在旧选中位，
                // 再点原 Tab 会被 idx==activeIndex 吞掉（表现成「切换几次就选中不了」）
                tab.postDelayed(() -> {
                    a.startActivity(new Intent(a, targets[idx])
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                    // 新页轻微缩放淡入盖在不透明的旧页上（交叉溶解），平台 fade_out
                    // 会把旧页淡成透明露出黑底，亮色主题下就是「一闪一闪」
                    a.overridePendingTransition(R.anim.page_enter, R.anim.page_hold);
                    a.finish();
                }, 180);
            });

            tabViews[i] = tab;
            tabIcons[i] = iv;
            tabLabels[i] = tv;
            row.addView(tab, new LinearLayout.LayoutParams(0, slotH, 1f));
        }

        outer.addView(capsule);
        // 布局完成后按实际宽度放置指示器
        capsule.post(() -> {
            int w = tabWidth(capsule, labels.length);
            ip.width = w;
            ip.leftMargin = Ui.dp(a, 4) + w * activeIndex;
            indicator.setLayoutParams(ip);
        });
        return outer;
    }

    private static int tabWidth(View capsule, int count) {
        return Math.max(0, (capsule.getWidth() - Ui.dp(capsule.getContext(), 8)) / Math.max(count, 1));
    }

    private static void styleTab(ImageView iv, TextView tv, boolean selected) {
        int color = selected ? Ui.accent() : Ui.muted(tv.getContext());
        iv.setImageTintList(ColorStateList.valueOf(color));
        tv.setTextColor(color);
        tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private static void animateScale(View v, float target) {
        v.animate().scaleX(target).scaleY(target)
                .setInterpolator(new OvershootInterpolator(2f))
                .setDuration(260)
                .start();
    }

    private static void animateIndicator(View indicator, FrameLayout.LayoutParams lp, int targetLeft) {
        ValueAnimator anim = ValueAnimator.ofInt(lp.leftMargin, targetLeft);
        anim.setInterpolator(new OvershootInterpolator(1.5f));
        anim.setDuration(280);
        anim.addUpdateListener(a -> {
            lp.leftMargin = (int) a.getAnimatedValue();
            indicator.setLayoutParams(lp);
        });
        anim.start();
    }
}
