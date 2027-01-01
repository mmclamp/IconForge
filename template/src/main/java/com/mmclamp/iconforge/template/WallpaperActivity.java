package com.mmclamp.iconforge.template;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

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
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 16), pad, pad);

        TextView title = new TextView(this);
        title.setText("壁纸");
        title.setTextSize(28);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(MainActivity.COL);
        root.addView(title);

        int count = 1;
        try {
            count = Integer.parseInt(Ui.string(this, "num_wallpapers").trim());
        } catch (NumberFormatException ignore) { }
        count = Math.max(count, 1);

        for (int i = 0; i < count; i++) {
            final int index = i;
            int rawId = resId("wallpaper" + i, "raw");
            if (rawId == 0) rawId = resId("wallpaper0", "raw");
            if (rawId == 0) continue;
            final int id = rawId;

            ImageView card = new ImageView(this);
            card.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.setBackgroundResource(resId("placeholder", "drawable"));
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 320));
            lp.topMargin = Ui.dp(this, 16);
            root.addView(card, lp);
            card.setImageBitmap(decodeSampled(id, getResources().getDisplayMetrics().widthPixels));

            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 8));
            TextView setBtn = actionButton("设为壁纸", MainActivity.ACCENT, 0xFFFFFFFF);
            setBtn.setOnClickListener(v -> applyWallpaper(id, index));
            TextView saveBtn = actionButton("保存", 0xFFFFFFFF, MainActivity.COL);
            saveBtn.setOnClickListener(v -> saveWallpaper(id, index));
            row.addView(setBtn, weight());
            row.addView(saveBtn, weight());
            root.addView(row);
        }
        scroll.addView(root);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(0xFFFAF6F0);
        Ui.applySystemBarsPadding(outer);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(NavBar.create(this, 1));
        setContentView(outer);
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        return p;
    }

    private TextView actionButton(String text, int bg, int fg) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bg);
        gd.setCornerRadius(Ui.dp(this, 16));
        b.setBackground(gd);
        return b;
    }

    private int resId(String name, String type) {
        return getResources().getIdentifier(name, type, getPackageName());
    }

    /**
     * Android 13+ 不再允许普通应用直接 setBitmap（会抛 SecurityException），
     * 官方做法是 ACTION_ATTACH_DATA：把壁纸以 content:// 交给系统，由用户在系统预览里确认。
     */
    private void applyWallpaper(int rawId, int index) {
        String name = "wallpaper" + index + ".png";
        try (InputStream in = getResources().openRawResource(rawId);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            WallpaperFileProvider.write(this, name, bos.toByteArray());
        } catch (IOException e) {
            toast("准备壁纸失败");
            return;
        }
        Uri uri = WallpaperFileProvider.uriFor(this, name);
        Intent intent = new Intent(Intent.ACTION_ATTACH_DATA)
                .setDataAndType(uri, "image/png")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(intent, "设为壁纸"));
        } catch (Exception e) {
            toast("系统没有可设置壁纸的应用");
        }
    }

    private void saveWallpaper(int rawId, int index) {
        File dir = new File(getExternalFilesDir(null), "wallpapers");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            toast("保存失败");
            return;
        }
        try (InputStream in = getResources().openRawResource(rawId);
             FileOutputStream fos = new FileOutputStream(new File(dir, "wallpaper" + index + ".png"))) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            toast("已保存：" + dir.getName() + "/wallpaper" + index + ".png");
        } catch (IOException e) {
            toast("保存失败");
        }
    }

    /** 按屏幕宽度降采样解码，避免多张全尺寸壁纸同时在内存中导致 OOM。 */
    private Bitmap decodeSampled(int rawId, int reqWidth) {
        byte[] data;
        try (InputStream in = getResources().openRawResource(rawId);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            data = bos.toByteArray();
        } catch (IOException | Resources.NotFoundException e) {
            return null;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        int sample = 1;
        while (bounds.outWidth / sample > reqWidth * 1.5f) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
