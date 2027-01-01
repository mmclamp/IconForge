package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * T2 壁纸页：按 num_wallpapers 读 raw/wallpaperN，可设为壁纸/保存。
 * 引擎导出时按 num_wallpapers 注入 raw/wallpaperN.png。
 */
public class WallpaperActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFAF6F0);
        int pad = dp(20);
        root.setPadding(pad, dp(32), pad, pad);

        TextView title = new TextView(this);
        title.setText("壁纸");
        title.setTextSize(28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(MainActivity.COL);
        root.addView(title);

        int count;
        try {
            count = Integer.parseInt(getString(getIdentifier("num_wallpapers")).trim());
        } catch (Exception e) {
            count = 1;
        }
        for (int i = 0; i < Math.max(count, 1); i++) {
            final int index = i;
            int rawId = getResources().getIdentifier("wallpaper" + i, "raw", getPackageName());
            if (rawId == 0) rawId = getResources().getIdentifier("wallpaper0", "raw", getPackageName());
            if (rawId == 0) continue;
            final int id = rawId;

            ImageView card = new ImageView(this);
            card.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.setBackgroundResource(R_drawable_placeholder());
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(320));
            lp.topMargin = dp(16);
            root.addView(card, lp);
            try {
                InputStream in = getResources().openRawResource(id);
                card.setImageBitmap(BitmapFactory.decodeStream(in));
                in.close();
            } catch (Exception ignore) { }

            // 按钮行：设为壁纸 / 保存
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(12), 0, dp(8));
            TextView setBtn = actionButton("设为壁纸", MainActivity.ACCENT, 0xFFFFFFFF);
            setBtn.setOnClickListener(v -> applyWallpaper(id));
            TextView saveBtn = actionButton("保存", 0xFFFFFFFF, MainActivity.COL);
            saveBtn.setOnClickListener(v -> saveWallpaper(id, index));
            row.addView(setBtn, weight());
            row.addView(saveBtn, weight());
            root.addView(row);
        }
        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(6), 0, dp(6), 0);
        return p;
    }

    private TextView actionButton(String text, int bg, int fg) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setGravity(android.view.Gravity.CENTER);
        b.setPadding(0, dp(12), 0, dp(12));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bg);
        gd.setCornerRadius(dp(16));
        b.setBackground(gd);
        return b;
    }

    private int R_drawable_placeholder() {
        return getResources().getIdentifier("placeholder", "drawable", getPackageName());
    }

    private void applyWallpaper(int rawId) {
        try {
            InputStream in = getResources().openRawResource(rawId);
            Bitmap bmp = BitmapFactory.decodeStream(in);
            in.close();
            WallpaperManager.getInstance(this).setBitmap(bmp);
            android.widget.Toast.makeText(this, "已设为壁纸",
                    android.widget.Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "设置失败：" + e.getMessage(),
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void saveWallpaper(int rawId, int index) {
        try {
            File dir = new File(getExternalFilesDir(null), "wallpapers");
            if (!dir.exists()) dir.mkdirs();
            InputStream in = getResources().openRawResource(rawId);
            File out = new File(dir, "wallpaper" + index + ".png");
            FileOutputStream fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.close();
            in.close();
            android.widget.Toast.makeText(this, "已保存：" + out.getName(),
                    android.widget.Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            android.widget.Toast.makeText(this, "保存失败", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    int getIdentifier(String name) {
        return getResources().getIdentifier(name, "string", getPackageName());
    }
}
