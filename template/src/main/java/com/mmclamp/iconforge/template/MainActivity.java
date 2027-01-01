package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * T1 图标包主页：读 assets/drawable.xml 网格展示全部图标，
 * 结合 assets/appfilter.xml 把「图标 ↔ 应用名」清楚对应起来。
 * 包名一律 getPackageName() 动态获取，配合引擎改包名实现多包共存。
 */
public class MainActivity extends Activity {

    private final List<IconEntry> entries = new ArrayList<>();
    private final List<IconEntry> visible = new ArrayList<>();
    private TileAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.applyWindowTheme(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg(this));
        Ui.applySystemBarsPadding(root);

        int pad = Ui.dp(this, 16);

        // 顶部标题行：包名 + 右上角明暗切换（明暗默认跟随系统，🌛/☀️ 为手动覆盖，切换后固定）
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(pad, Ui.dp(this, 14), pad, Ui.dp(this, 2));
        root.addView(head);

        TextView title = new TextView(this);
        title.setText(Ui.string(this, "app_name"));
        title.setTextSize(24);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Ui.ink(this));
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView modeBtn = new TextView(this);
        modeBtn.setText(Ui.night(this) ? "☀️" : "🌛");
        modeBtn.setTextSize(20);
        modeBtn.setContentDescription(Ui.night(this) ? "切换为亮色模式" : "切换为暗色模式");
        modeBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        modeBtn.setOnClickListener(v -> {
            Ui.setNight(this, !Ui.night(this));
            recreate(); // 重建以套用整套明暗色板
        });
        head.addView(modeBtn);

        Map<String, List<AppRef>> appMap = readAppRefs();
        entries.addAll(readDrawableEntries(appMap));
        int adaptedCount = 0;
        for (IconEntry e : entries) adaptedCount += e.apps.size();

        TextView sub = new TextView(this);
        sub.setText(Ui.string(this, "author") + " · v" + Ui.string(this, "version")
                + " · " + entries.size() + " 个图标 · " + adaptedCount + " 条适配");
        sub.setTextSize(12);
        sub.setTextColor(Ui.muted(this));
        sub.setPadding(pad, 0, pad, Ui.dp(this, 12));
        root.addView(sub);

        // 搜索：按应用名 / 图标名 / 包名过滤
        EditText search = new EditText(this);
        search.setHint("搜索应用名或图标名");
        search.setHintTextColor(Ui.muted(this));
        search.setTextColor(Ui.ink(this));
        search.setTextSize(14);
        search.setSingleLine(true);
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(Ui.tile(this));
        searchBg.setCornerRadius(Ui.dp(this, 12));
        searchBg.setStroke(Ui.dp(this, 1), Ui.line(this));
        search.setBackground(searchBg);
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.leftMargin = pad;
        sp.rightMargin = pad;
        root.addView(search, sp);

        // 图标网格：3 列，留足空间给「应用名 + 图标名」两行文字，不与图标混排
        final android.widget.GridView grid = new android.widget.GridView(this);
        grid.setNumColumns(3);
        grid.setStretchMode(android.widget.GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(Ui.dp(this, 12));
        grid.setHorizontalSpacing(Ui.dp(this, 10));
        grid.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 12));
        grid.setSelector(android.R.color.transparent);
        adapter = new TileAdapter();
        grid.setAdapter(adapter);
        filter("");
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                filter(s.toString().trim());
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        grid.setOnItemClickListener((parent, view, position, id) -> openEntry(visible.get(position)));
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部导航（图标/关于）
        root.addView(NavBar.create(this, 0));
        setContentView(root);
        Ui.applySystemBarAppearance(this);
    }

    private void filter(String query) {
        visible.clear();
        String q = query.toLowerCase(Locale.ROOT);
        for (IconEntry e : entries) {
            if (q.isEmpty() || e.searchText.contains(q)) visible.add(e);
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    /** 点击图标：已绑定应用时打开对应应用（多个则列出供选择），未绑定显示图标名。 */
    private void openEntry(IconEntry e) {
        if (e.apps.isEmpty()) {
            Toast.makeText(this, "图标「" + e.displayName + "」尚未绑定应用", Toast.LENGTH_SHORT).show();
            return;
        }
        if (e.apps.size() == 1) {
            launch(e.apps.get(0));
            return;
        }
        String[] names = new String[e.apps.size()];
        for (int i = 0; i < e.apps.size(); i++) names[i] = e.apps.get(i).label;
        new AlertDialog.Builder(this)
                .setTitle("选择要打开的应用")
                .setItems(names, (d, which) -> launch(e.apps.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void launch(AppRef app) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(app.packageName);
        if (intent != null) {
            try {
                startActivity(intent);
                return;
            } catch (Exception ignore) { }
        }
        Toast.makeText(this, app.label + "（" + app.packageName + "）未安装", Toast.LENGTH_SHORT).show();
    }

    /** 从 assets/drawable.xml 读取图标清单，并关联 assets/appfilter.xml 中的应用引用。 */
    private List<IconEntry> readDrawableEntries(Map<String, List<AppRef>> appMap) {
        List<IconEntry> out = new ArrayList<>();
        try (InputStream in = getAssets().open("drawable.xml")) {
            XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(in, "UTF-8");
            int e;
            while ((e = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (e == XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    String display = p.getAttributeValue(null, "name");
                    String drawable = p.getAttributeValue(null, "drawable");
                    if (drawable == null) continue;
                    String resName = drawable.substring(drawable.lastIndexOf('/') + 1);
                    IconEntry item = new IconEntry(
                            display == null || display.isEmpty() ? resName : display,
                            resName,
                            appMap.containsKey(resName) ? appMap.get(resName) : new ArrayList<>());
                    out.add(item);
                }
            }
        } catch (Exception ex) {
            android.util.Log.w("IconForgeTemplate", "读取 assets/drawable.xml 失败", ex);
        }
        if (out.isEmpty()) {
            out.add(new IconEntry("placeholder", "placeholder", new ArrayList<>()));
        }
        return out;
    }

    /** 解析 assets/appfilter.xml：<item component="ComponentInfo{pkg/act}" drawable="name" />，
     *  前一个 XML 注释即引擎写入的应用名。 */
    private Map<String, List<AppRef>> readAppRefs() {
        Map<String, List<AppRef>> out = new HashMap<>();
        try (InputStream in = getAssets().open("appfilter.xml")) {
            XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(in, "UTF-8");
            String comment = "";
            int e;
            while ((e = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (e == XmlPullParser.COMMENT) {
                    comment = p.getText() == null ? "" : p.getText().trim();
                } else if (e == XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    String component = p.getAttributeValue(null, "component");
                    String drawable = p.getAttributeValue(null, "drawable");
                    if (component == null || drawable == null || !component.startsWith("ComponentInfo{")) {
                        comment = "";
                        continue;
                    }
                    String resName = drawable.substring(drawable.lastIndexOf('/') + 1);
                    String rest = component.substring("ComponentInfo{".length());
                    int slash = rest.indexOf('/');
                    String pkg = slash > 0 ? rest.substring(0, slash) : rest.replace("}", "");
                    String label = comment.isEmpty() ? labelOf(pkg) : comment;
                    out.computeIfAbsent(resName, k -> new ArrayList<>()).add(new AppRef(pkg, label));
                    comment = "";
                }
            }
        } catch (Exception ex) {
            android.util.Log.w("IconForgeTemplate", "读取 assets/appfilter.xml 失败", ex);
        }
        return out;
    }

    private String labelOf(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            if (label != null && label.length() > 0) return label.toString();
        } catch (Exception ignore) { }
        return pkg;
    }

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(Ui.dp(this, radiusDp));
        return gd;
    }

    private final class TileAdapter extends BaseAdapter {
        @Override public int getCount() { return visible.size(); }
        @Override public Object getItem(int i) { return visible.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View convertView, ViewGroup parent) {
            Tile tile = convertView instanceof Tile ? (Tile) convertView : new Tile();
            IconEntry e = visible.get(i);
            int id = getResources().getIdentifier(e.drawableName, "drawable", getPackageName());
            // 复用的 tile 必须重置图片，否则资源缺失时会残留上一个位置的图标
            tile.icon.setImageDrawable(null);
            if (id != 0) tile.icon.setImageResource(id);

            String appLabel = null;
            if (!e.apps.isEmpty()) {
                appLabel = e.apps.get(0).label;
                if (e.apps.size() > 1) appLabel = appLabel + " 等 " + e.apps.size() + " 个";
            }
            tile.name.setText(appLabel != null ? appLabel : e.displayName);
            tile.name.setTextColor(Ui.ink(MainActivity.this));
            tile.name.setTypeface(null, Typeface.BOLD);
            tile.sub.setText(appLabel != null ? e.displayName : "");
            tile.sub.setVisibility(appLabel != null ? View.VISIBLE : View.GONE);
            return tile;
        }
    }

    /** 图标格：上半区独立放图标，下半区放「应用名 + 图标名」，避免文字压在图标上。 */
    private final class Tile extends LinearLayout {
        final android.widget.ImageView icon;
        final TextView name;
        final TextView sub;

        Tile() {
            super(MainActivity.this);
            setOrientation(LinearLayout.VERTICAL);
            setBackground(roundRect(Ui.tile(MainActivity.this), 18));
            setPadding(Ui.dp(MainActivity.this, 10), Ui.dp(MainActivity.this, 12),
                    Ui.dp(MainActivity.this, 10), Ui.dp(MainActivity.this, 12));

            LinearLayout iconBox = new LinearLayout(MainActivity.this);
            iconBox.setGravity(Gravity.CENTER);
            icon = new android.widget.ImageView(MainActivity.this);
            icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            iconBox.addView(icon, new LinearLayout.LayoutParams(
                    Ui.dp(MainActivity.this, 64), Ui.dp(MainActivity.this, 64)));
            addView(iconBox, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(MainActivity.this, 68)));

            name = new TextView(MainActivity.this);
            name.setTextSize(13);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            addView(name, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            sub = new TextView(MainActivity.this);
            sub.setTextSize(11);
            sub.setTextColor(Ui.muted(MainActivity.this));
            sub.setGravity(Gravity.CENTER);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(MainActivity.this, 2);
            addView(sub, lp);
        }
    }

    private static final class IconEntry {
        final String displayName;
        final String drawableName;
        final List<AppRef> apps;
        final String searchText;

        IconEntry(String displayName, String drawableName, List<AppRef> apps) {
            this.displayName = displayName;
            this.drawableName = drawableName;
            this.apps = apps;
            StringBuilder sb = new StringBuilder(displayName.toLowerCase(Locale.ROOT))
                    .append(' ').append(drawableName.toLowerCase(Locale.ROOT));
            for (AppRef a : apps) {
                sb.append(' ').append(a.label.toLowerCase(Locale.ROOT))
                        .append(' ').append(a.packageName.toLowerCase(Locale.ROOT));
            }
            this.searchText = sb.toString();
        }
    }

    private static final class AppRef {
        final String packageName;
        final String label;

        AppRef(String packageName, String label) {
            this.packageName = packageName;
            this.label = label;
        }
    }
}
