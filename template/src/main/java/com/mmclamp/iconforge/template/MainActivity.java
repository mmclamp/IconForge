package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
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

import org.xmlpull.v1.XmlPullParser;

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
        Ui.applySystemBarsPadding(root);

        // 顶部标题：包名 + 作者/版本
        int pad = Ui.dp(this, 20);
        TextView title = new TextView(this);
        title.setText(Ui.string(this, "app_name"));
        title.setTextSize(28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(COL);
        title.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 4));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText(Ui.string(this, "author") + " · v" + Ui.string(this, "version"));
        sub.setTextSize(13);
        sub.setTextColor(0xFF78716C);
        sub.setPadding(pad, 0, pad, Ui.dp(this, 16));
        root.addView(sub);

        // 图标网格
        final List<String> names = readDrawableNames();
        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(Ui.dp(this, 12));
        grid.setHorizontalSpacing(Ui.dp(this, 12));
        grid.setPadding(pad, pad, pad, pad);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return names.size(); }
            @Override public Object getItem(int i) { return names.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convertView, ViewGroup parent) {
                Tile tile = convertView instanceof Tile ? (Tile) convertView : new Tile(MainActivity.this);
                String name = names.get(i);
                int id = getResources().getIdentifier(name, "drawable", getPackageName());
                // 复用的 tile 必须重置图片，否则资源缺失时会残留上一个位置的图标
                tile.icon.setImageDrawable(null);
                if (id != 0) tile.icon.setImageResource(id);
                tile.label.setText(name);
                return tile;
            }
        });
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部导航（图标/壁纸/关于）
        root.addView(NavBar.create(this, 0));
        setContentView(root);
    }

    /** 从 assets/drawable.xml 读取图标名列表；失败回退为仅 placeholder。 */
    private List<String> readDrawableNames() {
        List<String> out = new ArrayList<>();
        try (InputStream in = getAssets().open("drawable.xml")) {
            XmlPullParser p = android.util.Xml.newPullParser();
            p.setInput(in, "UTF-8");
            int e;
            while ((e = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (e == XmlPullParser.START_TAG && "item".equals(p.getName())) {
                    String v = p.getAttributeValue(null, "drawable");
                    if (v == null) continue;
                    // 引擎可能写入 @drawable/xxx 或裸资源名，两种都取最后一段
                    out.add(v.substring(v.lastIndexOf('/') + 1));
                }
            }
        } catch (Exception e) {
            android.util.Log.w("IconForgeTemplate", "读取 assets/drawable.xml 失败", e);
        }
        if (out.isEmpty()) out.add("placeholder");
        return out;
    }

    /** 图标格子：白底圆角 + 图标 + 名称，供 GridView 复用。 */
    private static final class Tile extends FrameLayout {
        final ImageView icon;
        final TextView label;

        Tile(Activity a) {
            super(a);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFFFFFFFF);
            bg.setCornerRadius(Ui.dp(a, 18));
            setBackground(bg);
            setClipToOutline(true);

            icon = new ImageView(a);
            icon.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 72), Gravity.CENTER));
            label = new TextView(a);
            label.setTextSize(11);
            label.setTextColor(COL);
            label.setGravity(Gravity.CENTER);
            label.setPadding(Ui.dp(a, 4), 0, Ui.dp(a, 4), Ui.dp(a, 6));
            addView(icon);
            addView(label, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        }
    }
}
