package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.content.res.XmlResourceParser;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * T1 图标包主页：读 assets/drawable.xml 网格展示全部图标。
 * 包名一律 getPackageName() 动态获取，配合引擎改包名实现多包共存。
 */
public class MainActivity extends Activity {

    static final int COL = 0xFF1C1917;   // ink
    static final int ACCENT = 0xFFFF5C38; // 珊瑚橙

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFAF6F0);

        // 顶部标题：包名 + 作者/版本
        TextView title = new TextView(this);
        title.setText(getString(getIdentifier("app_name")));
        title.setTextSize(28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(COL);
        int pad = dp(20);
        title.setPadding(pad, dp(32), pad, dp(4));
        root.addView(title);

        TextView sub = new TextView(this);
        String subText = getString(getIdentifier("author")) + " · v"
                + getString(getIdentifier("version"));
        sub.setText(subText);
        sub.setTextSize(13);
        sub.setTextColor(0xFF78716C);
        sub.setPadding(pad, 0, pad, dp(16));
        root.addView(sub);

        // 图标网格
        GridView grid = new GridView(this);
        final List<String> names = readDrawableNames();
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(12));
        grid.setHorizontalSpacing(dp(12));
        grid.setPadding(pad, pad, pad, dp(96));
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return names.size(); }
            @Override public Object getItem(int i) { return names.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup p) {
                FrameLayout tile = v instanceof FrameLayout ? (FrameLayout) v : null;
                if (tile == null) {
                    tile = new FrameLayout(MainActivity.this);
                    tile.setBackground(new android.graphics.drawable.GradientDrawable() {{
                        setColor(0xFFFFFFFF); setCornerRadius(dp(18)); }});
                    ImageView iv = new ImageView(MainActivity.this);
                    iv.setLayoutParams(new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(72), Gravity.CENTER));
                    TextView tv = new TextView(MainActivity.this);
                    tv.setTextSize(11); tv.setTextColor(COL);
                    tv.setGravity(Gravity.CENTER);
                    tv.setPadding(dp(4), 0, dp(4), dp(6));
                    FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
                    tile.addView(iv); tile.addView(tv, tp);
                }
                String name = names.get(i);
                ImageView iv = (ImageView) tile.getChildAt(0);
                TextView tv = (TextView) tile.getChildAt(1);
                int id = getIdentifier(name);
                if (id != 0) iv.setImageResource(id);
                iv.setClipToOutline(true);
                tv.setText(name);
                return tile;
            }
        });
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部导航（普通底栏，降级样式）
        root.addView(buildNavBar(0));

        setContentView(root);
    }

    /** 从 assets/drawable.xml 读取图标名列表；失败回退为仅 placeholder。 */
    private List<String> readDrawableNames() {
        List<String> out = new ArrayList<>();
        try {
            InputStream in = getAssets().open("drawable.xml");
            org.xmlpull.v1.XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(in, "UTF-8");
            int e;
            while ((e = p.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (e == org.xmlpull.v1.XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    for (int i = 0; i < p.getAttributeCount(); i++) {
                        if ("drawable".equals(p.getAttributeName(i))
                                && p.getAttributeValue(i).startsWith("@")) {
                            // 引用形如 @drawable/xxx，res/id 不适用，直接取名字
                            String v = p.getAttributeValue(i);
                            out.add(v.substring(v.lastIndexOf('/') + 1));
                        } else if ("drawable".equals(p.getAttributeName(i))) {
                            out.add(p.getAttributeValue(i));
                        }
                    }
                }
            }
            in.close();
        } catch (Exception ignore) {
            // 保持 assets 兼容性：解析失败不崩溃
        }
        if (out.isEmpty()) out.add("placeholder");
        return out;
    }

    /** 构建底部导航条（图标/壁纸/关于），activeIndex 为当前选中 Tab。 */
    LinearLayout buildNavBar(int activeIndex) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFFFFFFFF);
        bar.setPadding(0, dp(8), 0, dp(8));
        String[] labels = { getString(getIdentifier("main_title")), "壁纸", "关于" };
        final Class<?>[] targets = { MainActivity.class, WallpaperActivity.class, AboutActivity.class };
        for (int i = 0; i < labels.length; i++) {
            TextView t = new TextView(this);
            t.setText(labels[i]);
            t.setTextSize(13);
            t.setGravity(Gravity.CENTER);
            t.setTextColor(i == activeIndex ? ACCENT : COL);
            final int idx = i;
            t.setOnClickListener(v -> {
                if (idx != activeIndex) {
                    startActivity(new Intent(this, targets[idx]));
                    overridePendingTransition(0, 0);
                    finish();
                }
            });
            bar.addView(t, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    /** 动态资源 id（按名取 drawable/string/raw），包名动态。 */
    int getIdentifier(String name) {
        return getResources().getIdentifier(name, "drawable", getPackageName());
    }
}
