package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * T3 关于：包信息卡（含「找到我」联系邮箱入口）+ 申请适配入口。
 * 申请流程：点入口弹底部勾选弹窗（RequestSheet），确认后经邮件发起申请；
 * 包作者未留邮箱时点击入口直接提示，不进弹窗。
 * 未适配应用判定：有桌面入口且不在 assets/appfilter.xml 中；
 * 扫描应用依赖 QUERY_ALL_PACKAGES（Manifest 已声明并说明理由）。
 */
public class AboutActivity extends Activity {

    /** 本项目主页：关于页按开源惯例展示源码仓库入口。 */
    private static final String PROJECT_URL = "https://github.com/mmclamp/IconForge";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyWindowTheme(this);
        int pad = Ui.dp(this, 20);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(this, 16), pad, pad);

        // ── 包信息卡 ──
        LinearLayout info = card();
        addInfoLine(info, Ui.string(this, "app_name"));
        addInfoLine(info, Ui.string(this, "author") + " · v" + Ui.string(this, "version"));
        String desc = Ui.string(this, "description");
        if (!desc.isEmpty()) addInfoLine(info, desc);
        // MIT 许可声明：模板代码嵌入导出 APK 分发，副本须携带本声明
        TextView lic = new TextView(this);
        lic.setText("模板框架 © 2026 mmclamp · MIT License");
        lic.setTextSize(11);
        lic.setTextColor(Ui.muted(this));
        lic.setPadding(0, Ui.dp(this, 8), 0, 0);
        info.addView(lic);

        // 项目主页：开源项目关于页惯例——给出源码仓库入口，点击浏览器打开
        TextView home = new TextView(this);
        home.setText("项目主页 · github.com/mmclamp/IconForge");
        home.setTextSize(12);
        home.setTextColor(Ui.accent());
        home.setPadding(0, Ui.dp(this, 4), 0, 0);
        home.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_URL)));
            } catch (Exception e) {
                Toast.makeText(this, "未找到可用的浏览器", Toast.LENGTH_SHORT).show();
            }
        });
        info.addView(home);

        // 找到我：包作者在制作端填的联系邮箱，留了才显示，点击直接唤起邮件应用
        String email = Ui.string(this, "request_email").trim();
        if (!email.isEmpty()) {
            TextView find = new TextView(this);
            find.setText("找到我 · " + email);
            find.setTextSize(12);
            find.setTextColor(Ui.accent());
            find.setPadding(0, Ui.dp(this, 4), 0, 0);
            find.setOnClickListener(v -> openMailer(email));
            info.addView(find);
        }
        root.addView(info);

        // ── 申请适配入口卡：不直接铺应用列表，点进弹窗勾选 ──
        LinearLayout req = card();
        req.setOnClickListener(v -> openRequestSheet());
        TextView rt = new TextView(this);
        rt.setText("申请适配");
        rt.setTextSize(16);
        rt.setTypeface(null, Typeface.BOLD);
        rt.setTextColor(Ui.ink(this));
        req.addView(rt);
        List<String[]> apps = findUnadaptedApps();
        TextView rh = new TextView(this);
        rh.setText(apps.isEmpty()
                ? "所有应用均已适配"
                : "还有 " + apps.size() + " 个应用未适配，点击勾选并发起申请");
        rh.setTextSize(13);
        rh.setTextColor(Ui.muted(this));
        rh.setPadding(0, Ui.dp(this, 2), 0, 0);
        req.addView(rh);
        TextView go = new TextView(this);
        go.setText("选择应用 ›");
        go.setTextSize(14);
        go.setTextColor(Ui.accent());
        go.setPadding(0, Ui.dp(this, 10), 0, 0);
        req.addView(go);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dp(this, 12);
        root.addView(req, rp);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);

        // ── 外层：内容 + 底部导航 ──
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.bg(this));
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(NavBar.create(this, 2));
        Ui.applySystemBarsPadding(outer);
        setContentView(outer);
        Ui.applySystemBarAppearance(this);
    }

    /** 进入申请弹窗前先校验：无联系邮箱直接提示（不进弹窗）；全部已适配也直接提示。 */
    private void openRequestSheet() {
        String email = Ui.string(this, "request_email").trim();
        if (email.isEmpty()) {
            toast("该图标包未提供联系邮箱，无法申请适配");
            return;
        }
        List<String[]> apps = findUnadaptedApps();
        if (apps.isEmpty()) {
            toast("所有应用均已适配");
            return;
        }
        RequestSheet.show(this, apps, selected -> {
            if (selected.isEmpty()) toast("请先勾选要申请的应用");
            else sendRequest(email, selected);
        });
    }

    private void sendRequest(String email, List<String[]> selected) {
        StringBuilder body = new StringBuilder();
        body.append("包名：").append(Ui.string(this, "app_name")).append('\n');
        body.append("版本：").append(Ui.string(this, "version")).append('\n');
        body.append("申请适配以下应用：\n");
        for (String[] a : selected) body.append("- ").append(a[1]).append('\n');
        Intent i = new Intent(Intent.ACTION_SENDTO);
        i.setData(Uri.parse("mailto:" + email));
        i.putExtra(Intent.EXTRA_SUBJECT, "[" + Ui.string(this, "app_name") + "] 图标适配申请");
        i.putExtra(Intent.EXTRA_TEXT, body.toString());
        try {
            startActivity(Intent.createChooser(i, "发送申请"));
        } catch (Exception e) {
            toast("没有可用的邮件应用");
        }
    }

    private void openMailer(String email) {
        Intent i = new Intent(Intent.ACTION_SENDTO);
        i.setData(Uri.parse("mailto:" + email));
        try {
            startActivity(Intent.createChooser(i, "发送邮件"));
        } catch (Exception e) {
            toast("没有可用的邮件应用");
        }
    }

    private android.graphics.drawable.GradientDrawable makeRoundRect(int color, int radiusDp) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(Ui.dp(this, radiusDp));
        return gd;
    }

    /** 有桌面入口、且未出现在 assets/appfilter.xml 中的应用，按应用名排序。 */
    private List<String[]> findUnadaptedApps() {
        PackageManager pm = getPackageManager();
        Set<String> adapted = adaptedPackages();
        Map<String, String> byPackage = new HashMap<>();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(launcher, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || adapted.contains(pkg)) continue;
            CharSequence label = pm.getApplicationLabel(ri.activityInfo.applicationInfo);
            byPackage.putIfAbsent(pkg, label == null ? pkg : label.toString());
        }
        List<String[]> out = new ArrayList<>();
        for (Map.Entry<String, String> e : byPackage.entrySet()) {
            out.add(new String[]{e.getValue(), e.getKey()});
        }
        Collator collator = Collator.getInstance();
        out.sort((a, b) -> collator.compare(a[0], b[0]));
        return out;
    }

    /** 解析明文 assets/appfilter.xml，收集已适配的包名。 */
    private Set<String> adaptedPackages() {
        Set<String> out = new HashSet<>();
        try (InputStream in = getAssets().open("appfilter.xml")) {
            XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(in, "UTF-8");
            int e;
            while ((e = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (e == XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    String c = p.getAttributeValue(null, "component");
                    if (c != null && c.startsWith("ComponentInfo{")) {
                        String rest = c.substring("ComponentInfo{".length());
                        int slash = rest.indexOf('/');
                        out.add(slash > 0 ? rest.substring(0, slash) : rest);
                    }
                }
            }
        } catch (Exception e) {
            android.util.Log.w("IconForgeTemplate", "读取 assets/appfilter.xml 失败", e);
        }
        return out;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        c.setBackground(makeRoundRect(Ui.tile(this), 20));
        return c;
    }

    private void addInfoLine(LinearLayout card, String text) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(15);
        v.setTextColor(Ui.ink(this));
        v.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        card.addView(v);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
