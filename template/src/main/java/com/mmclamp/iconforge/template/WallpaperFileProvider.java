package com.mmclamp.iconforge.template;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;


import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * 只读文件提供者：把缓存目录里的壁纸以 content:// 暴露给系统，
 * 供 ACTION_ATTACH_DATA（Android 13+ 设置壁纸必须经用户确认的官方流程）使用。
 *
 * <p>authorities 固定为「包名.wallpaper」，引擎改包名时会同步改写 Manifest 的 authorities。
 * 仅允许读取 cacheDir/wallpaper_share/ 下名为 wallpaperN.png 的文件。
 */
public class WallpaperFileProvider extends ContentProvider {

    static final String AUTHORITY_SUFFIX = ".wallpaper";
    private static final String DIR = "wallpaper_share";

    static Uri uriFor(android.content.Context c, String fileName) {
        return new Uri.Builder().scheme("content")
                .authority(c.getPackageName() + AUTHORITY_SUFFIX)
                .appendPath(fileName).build();
    }

    static File shareDir(android.content.Context c) {
        return new File(c.getCacheDir(), DIR);
    }

    @Override
    public boolean onCreate() {
        // 清掉上次分享残留
        File[] stale = shareDir(getContext()).listFiles();
        if (stale != null) for (File f : stale) f.delete();
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("只读");
        String name = uri.getLastPathSegment();
        if (name == null || !name.matches("wallpaper[0-9]+\\.png")) {
            throw new FileNotFoundException("非法路径");
        }
        File f = new File(shareDir(getContext()), name);
        if (!f.isFile()) throw new FileNotFoundException(name);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) { return "image/png"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }

    static void write(android.content.Context c, String fileName, byte[] data) throws IOException {
        File dir = shareDir(c);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建目录");
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(new File(dir, fileName))) {
            fos.write(data);
        }
    }
}
