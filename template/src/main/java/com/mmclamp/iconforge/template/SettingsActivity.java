package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * T2 设置页：明暗模式三选（跟随系统 / 浅色 / 深色）。
 * 默认跟随系统深浅色；任选浅色/深色即手动覆盖并持久化，选回「跟随系统」恢复跟随。
 * 选择立即生效：重建页面套用整套明暗色板。
 */
public class SettingsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyWindowTheme(this);
        int pad = Ui.dp(this, 20);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(this, 16), pad, pad);

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(24);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Ui.ink(this));
        root.addView(title);

        TextView group = new TextView(this);
        group.setText("主题");
        group.setTextSize(13);
        group.setTextColor(Ui.muted(this));
        group.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 8));
        root.addView(group);

        String mode = Ui.nightMode(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(Ui.tile(this), 20));
        card.addView(themeRow("跟随系统", "与系统深浅色保持一致", "system", mode));
        card.addView(divider());
        card.addView(themeRow("浅色", "暖白底 + 珊瑚橙强调", "light", mode));
        card.addView(divider());
        card.addView(themeRow("深色", "暖黑底，夜间更舒适", "dark", mode));
        root.addView(card);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);

        // ── 外层：内容 + 底部导航 ──
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.bg(this));
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(NavBar.create(this, 1));
        Ui.applySystemBarsPadding(outer);
        setContentView(outer);
        Ui.applySystemBarAppearance(this);
    }

    /** 单行主题选项：标题 + 说明 + 右侧强调色单选钮，点击整行生效。 */
    private View themeRow(String title, String summary, final String mode, final String current) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14));
        row.setOnClickListener(v -> {
            if (mode.equals(current)) return;
            Ui.setNightMode(this, mode);
            recreate(); // 重建以套用整套明暗色板
        });

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(Ui.ink(this));
        textCol.addView(t);
        TextView s = new TextView(this);
        s.setText(summary);
        s.setTextSize(12);
        s.setTextColor(Ui.muted(this));
        s.setPadding(0, Ui.dp(this, 1), 0, 0);
        textCol.addView(s);
        row.addView(textCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        RadioButton rb = new RadioButton(this);
        rb.setChecked(mode.equals(current));
        rb.setClickable(false); // 点击统一交给整行
        rb.setButtonTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Ui.accent(), Ui.muted(this)}));
        row.addView(rb);
        return row;
    }

    /** 卡片内分隔线：左内缩到文字起始位置。 */
    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(Ui.line(this));
        v.setAlpha(0.55f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 1));
        lp.leftMargin = Ui.dp(this, 16);
        v.setLayoutParams(lp);
        return v;
    }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(Ui.dp(this, radiusDp));
        return gd;
    }
}
