package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.LinearLayout;
import android.widget.ListView;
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
 * T3 关于与申请：包信息卡 + 未适配应用勾选列表 + 邮件申请。
 * 只列出有桌面入口且尚未出现在 assets/appfilter.xml 中的应用；
 * 扫描应用依赖 QUERY_ALL_PACKAGES（Manifest 已声明并说明理由）。
 */
public class AboutActivity extends Activity {

    private ListView list;

    /** 本项目主页：关于页按开源惯例展示源码仓库入口。 */
    private static final String PROJECT_URL = "https://github.com/mmclamp/IconForge";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyWindowTheme(this);
        int pad = Ui.dp(this, 20);

        // ── 可滚动内容 ──
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, Ui.dp(this, 16), pad, pad);

        // 包信息卡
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
        root.addView(info);

        // 申请区标题
        TextView t = new TextView(this);
        t.setText("申请适配");
        t.setTextSize(20);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(Ui.ink(this));
        t.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 8));
        root.addView(t);

        // 未适配应用列表（ListView 自带复用与勾选状态保存，无条数上限）
        final List<String[]> apps = findUnadaptedApps();
        TextView hint = new TextView(this);
        hint.setText(apps.isEmpty() ? "所有应用均已适配" : "勾选需要的应用后发送申请（共 " + apps.size() + " 个）");
        hint.setTextSize(13);
        hint.setTextColor(Ui.muted(this));
        hint.setPadding(0, 0, 0, Ui.dp(this, 8));
        root.addView(hint);

        list = new ListView(this);
        list.setItemsCanFocus(false);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setDivider(new ColorDrawable(Ui.line(this)));
        list.setDividerHeight(Ui.dp(this, 1));
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public String[] getItem(int i) { return apps.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public boolean hasStableIds() { return true; }
            @Override public View getView(int i, View convertView, ViewGroup parent) {
                CheckedTextView v = convertView == null
                        ? (CheckedTextView) LayoutInflater.from(AboutActivity.this)
                                .inflate(R.layout.request_item, parent, false)
                        : (CheckedTextView) convertView;
                String[] a = apps.get(i);
                String text = a[0] + "\n" + a[1];
                // 应用名用主文字色、包名行弱化为次要色；勾选框统一强调色（明暗两态都可读）
                SpannableString ss = new SpannableString(text);
                ss.setSpan(new ForegroundColorSpan(Ui.ink(AboutActivity.this)),
                        0, a[0].length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ss.setSpan(new ForegroundColorSpan(Ui.muted(AboutActivity.this)),
                        a[0].length(), text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                v.setText(ss);
                v.setCheckMarkTintList(ColorStateList.valueOf(Ui.accent()));
                return v;
            }
        });
        // 高度取「最多 6 行」：列表内部自身滚动，避免把页面撑得过长
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52 * 6)));

        // 发送申请
        Button btn = new Button(this);
        btn.setText("发送申请");
        btn.setTextColor(0xFFFFFFFF);
        btn.setAllCaps(false);
        btn.setBackground(makeRoundRect(Ui.accent(), 16));
        btn.setOnClickListener(v -> sendRequest());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(this, 20);
        root.addView(btn, bp);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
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

    private void sendRequest() {
        List<String> selected = new ArrayList<>();
        for (long id : list.getCheckedItemIds()) {
            selected.add(((String[]) list.getItemAtPosition((int) id))[1]);
        }
        if (selected.isEmpty()) {
            toast("请先勾选要申请的应用");
            return;
        }
        String email = Ui.string(this, "request_email").trim();
        if (email.isEmpty()) {
            toast("该图标包未提供申请邮箱");
            return;
        }
        StringBuilder body = new StringBuilder();
        body.append("包名：").append(Ui.string(this, "app_name")).append('\n');
        body.append("版本：").append(Ui.string(this, "version")).append('\n');
        body.append("申请适配以下应用：\n");
        for (String pkg : selected) body.append("- ").append(pkg).append('\n');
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
