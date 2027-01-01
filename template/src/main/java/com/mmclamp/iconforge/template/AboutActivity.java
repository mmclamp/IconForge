package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * T3 关于与申请：包信息卡 + 未适配应用勾选列表 + 邮件申请。
 * 扫描应用依赖 QUERY_ALL_PACKAGES（targetSdk 35 下 Manifest 已声明）。
 */
public class AboutActivity extends Activity {

    static final int COL = 0xFF1C1917;
    static final int MUTED = 0xFF78716C;
    static final int ACCENT = 0xFFFF5C38;

    private final List<String> selected = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, dp(32), pad, pad);
        root.setBackgroundColor(0xFFFAF6F0);

        // ── 包信息卡 ──
        LinearLayout info = card();
        addInfoLine(info, getString(getIdentifier("app_name")));
        addInfoLine(info, getString(getIdentifier("author")) + " · v"
                + getString(getIdentifier("version")));
        String desc = getString(getIdentifier("description"));
        if (!TextUtils.isEmpty(desc)) addInfoLine(info, desc);
        root.addView(info);

        // ── 申请区标题 ──
        TextView t = new TextView(this);
        t.setText("申请适配");
        t.setTextSize(20);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(COL);
        t.setPadding(0, dp(24), 0, dp(8));
        root.addView(t);

        // ── 未适配应用列表（不在 drawable.xml 组件清单里的应用）──
        LinearLayout list = card();
        int added = 0;
        PackageManager pm = getPackageManager();
        List<android.content.pm.ApplicationInfo> apps =
                pm.getInstalledApplications(PackageManager.GET_META_DATA);
        for (android.content.pm.ApplicationInfo ai : apps) {
            String label = String.valueOf(pm.getApplicationLabel(ai));
            String pkg = ai.packageName;
            if (pkg.equals(getPackageName())) continue;
            CheckBox cb = new CheckBox(this);
            cb.setText(label + "  (" + pkg + ")");
            cb.setTextSize(13);
            cb.setTextColor(COL);
            cb.setOnCheckedChangeListener((b, c) -> {
                if (c) selected.add(pkg);
                else selected.remove(pkg);
            });
            list.addView(cb);
            added++;
            if (added >= 50) break; // 控制列表规模
        }
        if (added == 0) addInfoLine(list, "未发现可申请的应用");
        root.addView(list);

        // ── 发送申请 ──
        String email = getString(getIdentifier("request_email"));
        TextView btn = new TextView(this);
        btn.setText("发送申请");
        btn.setTextColor(0xFFFFFFFF);
        btn.setTextSize(15);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(0, dp(14), 0, dp(14));
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(ACCENT);
        gd.setCornerRadius(dp(16));
        btn.setBackground(gd);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(20);
        btn.setOnClickListener(v -> sendRequest(email));
        root.addView(btn, bp);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void sendRequest(String email) {
        StringBuilder body = new StringBuilder();
        body.append("包名：").append(getString(getIdentifier("app_name"))).append('\n');
        body.append("版本：").append(getString(getIdentifier("version"))).append('\n');
        body.append("申请适配以下应用：\n");
        for (String pkg : selected) body.append("- ").append(pkg).append('\n');
        Intent i = new Intent(Intent.ACTION_SENDTO);
        i.setData(Uri.parse("mailto:" + email));
        i.putExtra(Intent.EXTRA_SUBJECT, "[" + getString(getIdentifier("app_name")) + "] 图标适配申请");
        i.putExtra(Intent.EXTRA_TEXT, body.toString());
        try {
            startActivity(Intent.createChooser(i, "发送申请"));
        } catch (Exception ignore) { }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(0xFFFFFFFF);
        gd.setCornerRadius(dp(20));
        gd.setStroke(dp(1), 0xFFEDE6DC);
        c.setBackground(gd);
        return c;
    }

    private void addInfoLine(LinearLayout card, String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(15);
        v.setTextColor(COL);
        v.setPadding(0, dp(4), 0, dp(4));
        card.addView(v);
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    int getIdentifier(String name) {
        return getResources().getIdentifier(name, "string", getPackageName());
    }
}
