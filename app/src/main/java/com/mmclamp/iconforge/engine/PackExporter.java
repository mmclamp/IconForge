package com.mmclamp.iconforge.engine;

import com.android.apksig.ApkSigner;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * Icon-pack exporter: precompiled template APK + binary resource injection +
 * zipalign + apksig signing, following the researched pipeline with three
 * deliberate improvements (custom package name, user-held signing key, no
 * DEX shell / piracy check).
 *
 * <p>Four steps, reported through {@link Progress}:
 * <ol>
 *   <li>Check the template contains the required entries.</li>
 *   <li>Unzip to {@code workDir/template}, inject icons/masks/wallpapers,
 *       rewrite resources.arsc (strings, drawable/raw entries, package name),
 *       rewrite binary Manifest/appfilter/drawable XML, generate the plaintext
 *       assets/appfilter.xml + assets/drawable.xml twins, drop old signatures.</li>
 *   <li>Repack with {@link ZipAlignWriter} (arsc Stored+4-aligned, .so
 *       Stored+4096-aligned, everything else Deflate).</li>
 *   <li>Sign with apksig (v1+v2+v3, minSdk 26) using the caller's key.</li>
 * </ol>
 * Failures throw with a Chinese explanation; the aligned temp file and any
 * partial output are removed, while {@code workDir} is kept for diagnosis and
 * named in the exception message.
 */
public final class PackExporter {
    private PackExporter() {}

    public interface Progress {
        void onStep(int step, String label);
    }

    public static final class IconEntry {
        public String drawableName;
        public String displayName;
        public File png;
        /** Each item: [packageName, activityName, appName]. */
        public List<String[]> components;
    }

    public static final class Request {
        public File templateApk, workDir, outputApk;
        public String appName, author, description, versionName, requestEmail, packageName;
        public int versionCode;
        public float scaleFactor;
        public List<IconEntry> icons;
        public File iconBack, iconMask, iconUpon, launcherIcon;
        public List<File> wallpapers;
        public PrivateKey privateKey;
        public X509Certificate certificate;
        public Progress progress;
    }

    private static final String[] REQUIRED_ENTRIES = {
            "resources.arsc",
            "AndroidManifest.xml",
            "res/xml/appfilter.xml",
            "res/xml/drawable.xml",
    };
    private static final int MAX_WALLPAPERS = 5;

    public static void export(Request r) throws Exception {
        validate(r);
        File aligned = new File(r.workDir, "output_aligned.apk");
        try {
            step(r, 1, "检查模板");
            checkTemplate(r.templateApk);

            step(r, 2, "注入资源");
            File templateDir = new File(r.workDir, "template");
            deleteRecursively(templateDir);
            Files.createDirectories(templateDir.toPath());
            unzip(r.templateApk, templateDir);
            inject(r, templateDir);

            step(r, 3, "打包对齐");
            pack(templateDir, aligned);

            step(r, 4, "签名");
            sign(r, aligned);
        } catch (Exception e) {
            deleteQuietly(aligned);
            deleteQuietly(r.outputApk);
            throw new Exception("导出图标包失败：" + e.getMessage()
                    + "（工作目录已保留供排查：" + r.workDir.getAbsolutePath() + "）", e);
        }
        deleteQuietly(aligned);
    }

    // ---- step 1: check -------------------------------------------------------

    private static void checkTemplate(File templateApk) throws IOException {
        if (templateApk == null || !templateApk.isFile()) {
            throw new IOException("模板 APK 不存在：" + templateApk);
        }
        try (ZipFile zip = new ZipFile(templateApk)) {
            for (String required : REQUIRED_ENTRIES) {
                if (zip.getEntry(required) == null) {
                    throw new IOException("模板 APK 缺少必需文件 " + required
                            + "，不是有效的图标包模板");
                }
            }
        }
    }

    // ---- step 2: inject --------------------------------------------------------

    private static void inject(Request r, File dir) throws IOException {
        List<IconEntry> icons = r.icons == null ? Collections.emptyList() : r.icons;
        List<File> wallpapers = existingFiles(r.wallpapers);
        if (wallpapers.size() > MAX_WALLPAPERS) {
            wallpapers = wallpapers.subList(0, MAX_WALLPAPERS);
        }

        ArscEditor arsc = ArscEditor.parse(read(new File(dir, "resources.arsc")));
        AxmlEditor manifest = AxmlEditor.parse(read(new File(dir, "AndroidManifest.xml")));
        AxmlEditor appfilter = AxmlEditor.parse(read(new File(dir, "res/xml/appfilter.xml")));
        AxmlEditor drawable = AxmlEditor.parse(read(new File(dir, "res/xml/drawable.xml")));

        // Package name: arsc package chunk + global pool, Manifest attribute.
        // Template classes keep their compiled fully-qualified names, so
        // relative android:name=".MainActivity" values are first expanded
        // against the OLD package; provider authorities move to the new
        // package so several exported packs can coexist.
        if (r.packageName != null && !r.packageName.trim().isEmpty()) {
            String pkg = r.packageName.trim();
            if (!pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")) {
                throw new IOException("应用包名不合法：" + pkg);
            }
            final String oldPkg = manifest.rootAttributeString("package");
            if (oldPkg != null && !oldPkg.equals(pkg)) {
                manifest.transformStringAttributes("name",
                        v -> v.startsWith(".") ? oldPkg + v : v);
                manifest.transformStringAttributes("authorities",
                        v -> v.replace(oldPkg, pkg));
                manifest.transformStringAttributes("targetPackage",
                        v -> v.equals(oldPkg) ? pkg : v);
            }
            arsc.renamePackage(pkg);
            manifest.setRootAttribute(AxmlEditor.Attr.string("package", pkg));
        }
        manifest.setRootAttribute(AxmlEditor.Attr.integer("versionCode", r.versionCode));
        if (r.versionName != null) {
            manifest.setRootAttribute(AxmlEditor.Attr.string("versionName", r.versionName));
        }

        // String resources (only those the template actually declares).
        setStringIfPresent(arsc, "app_name", r.appName);
        setStringIfPresent(arsc, "author", r.author);
        setStringIfPresent(arsc, "version", r.versionName);
        setStringIfPresent(arsc, "description", r.description);
        setStringIfPresent(arsc, "request_email", r.requestEmail);
        int wallpaperCount = Math.max(1, wallpapers.size());
        setStringIfPresent(arsc, "num_wallpapers", String.valueOf(wallpaperCount));

        // Placeholder clone indices must be captured before appending/deleting.
        // Locate the placeholder <item> by tag: relying on a fixed position silently
        // deleted the <scale> element when the template listed <item> before <scale>.
        int appfilterClone = firstChildByTag(appfilter, "item");
        int drawableClone = firstChildByTag(drawable, "item");

        // Scale factor on the existing <scale> child.
        float scale = r.scaleFactor > 0 ? r.scaleFactor : 1.0f;
        appfilter.setChildAttributeByTag("scale", AxmlEditor.Attr.floating("factor", scale));

        StringBuilder plainAppfilter = new StringBuilder();
        StringBuilder plainDrawable = new StringBuilder();
        plainAppfilter.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");
        plainAppfilter.append("    <scale factor=\"").append(formatScale(scale)).append("\" />\n");
        plainDrawable.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");

        // Masks: iconback / iconmask / iconupon, single set (img1).
        injectMask(r.iconBack, "iconback", dir, arsc, appfilter, appfilterClone, plainAppfilter);
        injectMask(r.iconMask, "iconmask", dir, arsc, appfilter, appfilterClone, plainAppfilter);
        injectMask(r.iconUpon, "iconupon", dir, arsc, appfilter, appfilterClone, plainAppfilter);

        // Icons + adaptations.
        for (IconEntry icon : icons) {
            if (icon == null || icon.png == null || !icon.png.isFile()) continue;
            String name = icon.drawableName;
            if (name == null || !name.matches("[a-z][a-z0-9_]*")) {
                throw new IOException("图标 drawable 名不合法（需小写字母开头，仅小写字母/数字/下划线）："
                        + name);
            }
            String relPath = "res/drawable-nodpi/" + name + ".png";
            copy(icon.png, new File(dir, relPath));
            arsc.addFileEntry("drawable", name, relPath);

            String display = icon.displayName == null ? name : icon.displayName;
            drawable.appendChild("item", Arrays.asList(
                    AxmlEditor.Attr.string("name", display),
                    AxmlEditor.Attr.string("drawable", name)), drawableClone);
            plainDrawable.append("    <item name=\"").append(xmlEscape(display))
                    .append("\" drawable=\"").append(xmlEscape(name)).append("\" />\n");

            if (icon.components == null) continue;
            for (String[] comp : icon.components) {
                if (comp == null || comp.length < 2) continue;
                String component = cleanComponent(
                        "ComponentInfo{" + comp[0] + "/" + comp[1] + "}");
                appfilter.appendChild("item", Arrays.asList(
                        AxmlEditor.Attr.string("component", component),
                        AxmlEditor.Attr.string("drawable", name)), appfilterClone);
                String appName = comp.length > 2 ? comp[2] : null;
                if (appName != null && !appName.trim().isEmpty()) {
                    plainAppfilter.append("    <!-- ")
                            .append(xmlCommentSafe(appName.trim())).append(" -->\n");
                }
                plainAppfilter.append("    <item component=\"").append(xmlEscape(component))
                        .append("\" drawable=\"").append(xmlEscape(name)).append("\" />\n");
            }
        }

        // Wallpapers as raw resources wallpaper0..N-1.
        for (int i = 0; i < wallpapers.size(); i++) {
            String relPath = "res/raw/wallpaper" + i + ".png";
            copy(wallpapers.get(i), new File(dir, relPath));
            arsc.addFileEntry("raw", "wallpaper" + i, relPath);
        }

        // Launcher icon: overwrite the template's ic_launcher.png wherever it
        // lives (mipmap densities), else create one and register it.
        if (r.launcherIcon != null && r.launcherIcon.isFile()) {
            List<File> existing = findLauncherIcons(dir);
            if (!existing.isEmpty()) {
                for (File f : existing) copy(r.launcherIcon, f);
            } else {
                String relPath = "res/mipmap-xxxhdpi/ic_launcher.png";
                copy(r.launcherIcon, new File(dir, relPath));
                try {
                    arsc.addFileEntry("mipmap", "ic_launcher", relPath);
                } catch (IOException noMipmapType) {
                    // Template without a mipmap type: file alone cannot be
                    // referenced; keep going, manifest icon may be a drawable.
                }
            }
        }

        // Remove placeholders now that clones have been taken from them.
        if (appfilterClone >= 0) appfilter.deleteChild(appfilterClone);
        if (drawableClone >= 0) drawable.deleteChild(drawableClone);

        plainAppfilter.append("</resources>\n");
        plainDrawable.append("</resources>\n");

        write(new File(dir, "resources.arsc"), arsc.toBytes());
        write(new File(dir, "AndroidManifest.xml"), manifest.toBytes());
        write(new File(dir, "res/xml/appfilter.xml"), appfilter.toBytes());
        write(new File(dir, "res/xml/drawable.xml"), drawable.toBytes());
        write(new File(dir, "assets/appfilter.xml"),
                plainAppfilter.toString().getBytes(StandardCharsets.UTF_8));
        write(new File(dir, "assets/drawable.xml"),
                plainDrawable.toString().getBytes(StandardCharsets.UTF_8));

        deleteOldSignatures(dir);
    }

    private static void injectMask(File mask, String kind, File dir, ArscEditor arsc,
                                   AxmlEditor appfilter, int cloneIndex,
                                   StringBuilder plain) throws IOException {
        if (mask == null || !mask.isFile()) return;
        String drawableName = kind + "1";
        String relPath = "res/drawable-nodpi/" + drawableName + ".png";
        copy(mask, new File(dir, relPath));
        arsc.addFileEntry("drawable", drawableName, relPath);
        appfilter.appendChild(kind,
                Collections.singletonList(AxmlEditor.Attr.string("img1", drawableName)),
                cloneIndex);
        plain.append("    <").append(kind).append(" img1=\"")
                .append(drawableName).append("\" />\n");
    }

    private static void setStringIfPresent(ArscEditor arsc, String name, String value)
            throws IOException {
        if (value != null) arsc.setString(name, value);
    }

    /** Index of the first direct child of the root with the given tag, or -1. */
    private static int firstChildByTag(AxmlEditor root, String tag) {
        for (int i = 0; i < root.childCount(); i++) {
            if (tag.equals(root.childTag(i))) return i;
        }
        return -1;
    }

    private static List<File> findLauncherIcons(File dir) {
        List<File> out = new ArrayList<>();
        File res = new File(dir, "res");
        File[] subdirs = res.listFiles();
        if (subdirs == null) return out;
        for (File sub : subdirs) {
            if (!sub.isDirectory()) continue;
            String n = sub.getName();
            if (n.startsWith("mipmap") || n.startsWith("drawable")) {
                File icon = new File(sub, "ic_launcher.png");
                if (icon.isFile()) out.add(icon);
            }
        }
        return out;
    }

    private static void deleteOldSignatures(File dir) {
        File metaInf = new File(dir, "META-INF");
        File[] files = metaInf.listFiles();
        if (files == null) return;
        for (File f : files) {
            String n = f.getName().toUpperCase(Locale.US);
            if (n.equals("MANIFEST.MF") || n.endsWith(".SF") || n.endsWith(".RSA")
                    || n.endsWith(".DSA") || n.endsWith(".EC")) {
                deleteQuietly(f);
            }
        }
    }

    // ---- step 3: pack ----------------------------------------------------------

    private static void pack(File dir, File aligned) throws IOException {
        List<File> files = new ArrayList<>();
        collectFiles(dir, files);
        // Deterministic order; manifest and arsc first like aapt output.
        files.sort(Comparator.comparing(f -> relativePath(dir, f)));
        ZipAlignWriter writer = new ZipAlignWriter();
        for (File f : files) {
            String rel = relativePath(dir, f);
            if (rel.equals("resources.arsc")) {
                writer.addStored(rel, f, 4);
            } else if (rel.endsWith(".so")) {
                writer.addStored(rel, f, 4096);
            } else {
                writer.addDeflated(rel, f);
            }
        }
        writer.writeTo(aligned);
    }

    private static void collectFiles(File dir, List<File> out) {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) collectFiles(child, out);
            else out.add(child);
        }
    }

    private static String relativePath(File root, File f) {
        return root.toPath().relativize(f.toPath()).toString().replace(File.separatorChar, '/');
    }

    // ---- step 4: sign ------------------------------------------------------------

    private static void sign(Request r, File aligned) throws Exception {
        File parent = r.outputApk.getAbsoluteFile().getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        ApkSigner.SignerConfig signer = new ApkSigner.SignerConfig.Builder(
                "IconForge", r.privateKey, Collections.singletonList(r.certificate)).build();
        new ApkSigner.Builder(Collections.singletonList(signer))
                .setInputApk(aligned)
                .setOutputApk(r.outputApk)
                .setMinSdkVersion(26)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .build()
                .sign();
    }

    // ---- helpers -------------------------------------------------------------------

    /**
     * Component strings keep only [0-9A-Za-z._$/{}]; everything else (spaces,
     * quotes, stray punctuation from launcher data) is dropped.
     */
    public static String cleanComponent(String component) {
        if (component == null) return "";
        StringBuilder sb = new StringBuilder(component.length());
        for (int i = 0; i < component.length(); i++) {
            char c = component.charAt(i);
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || c == '.' || c == '_' || c == '$' || c == '/' || c == '{' || c == '}') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void validate(Request r) throws IOException {
        if (r == null) throw new IOException("导出请求为空");
        if (r.workDir == null) throw new IOException("未指定工作目录");
        if (r.outputApk == null) throw new IOException("未指定输出 APK 路径");
        if (r.privateKey == null || r.certificate == null) {
            throw new IOException("缺少签名私钥或证书");
        }
        Files.createDirectories(r.workDir.toPath());
    }

    private static void step(Request r, int step, String label) {
        if (r.progress != null) r.progress.onStep(step, label);
    }

    private static List<File> existingFiles(List<File> files) {
        List<File> out = new ArrayList<>();
        if (files != null) {
            for (File f : files) if (f != null && f.isFile()) out.add(f);
        }
        return out;
    }

    private static void unzip(File zipFile, File destDir) throws IOException {
        String destCanonical = destDir.getCanonicalPath();
        try (ZipInputStream in = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            byte[] buf = new byte[16384];
            while ((entry = in.getNextEntry()) != null) {
                File out = new File(destDir, entry.getName());
                // Zip-slip guard: entries must stay inside the template dir.
                if (!out.getCanonicalPath().startsWith(destCanonical + File.separator)) {
                    throw new IOException("模板 APK 包含非法路径条目：" + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(out.toPath());
                } else {
                    File parent = out.getParentFile();
                    if (parent != null) Files.createDirectories(parent.toPath());
                    try (OutputStream os = new FileOutputStream(out)) {
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    }
                }
                in.closeEntry();
            }
        }
    }

    private static byte[] read(File f) throws IOException {
        return Files.readAllBytes(f.toPath());
    }

    private static void write(File f, byte[] data) throws IOException {
        File parent = f.getAbsoluteFile().getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        Files.write(f.toPath(), data);
    }

    private static void copy(File from, File to) throws IOException {
        File parent = to.getAbsoluteFile().getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        Files.copy(from.toPath(), to.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static void deleteRecursively(File f) throws IOException {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteRecursively(c);
        }
        Files.deleteIfExists(f.toPath());
    }

    private static void deleteQuietly(File f) {
        try {
            if (f != null) Files.deleteIfExists(f.toPath());
        } catch (IOException ignored) {
            // best effort cleanup
        }
    }

    private static String formatScale(float scale) {
        // Keep plaintext twin readable: 1.0 instead of 1, 0.85 stays 0.85.
        String s = Float.toString(scale);
        return s;
    }

    private static String xmlEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&apos;"); break;
                default:
                    if (c >= 0x20 || c == '\t' || c == '\n' || c == '\r') sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String xmlCommentSafe(String s) {
        // XML comments must not contain "--" or end with "-".
        String cleaned = s.replace("--", "-").replace("<", "").replace(">", "");
        if (cleaned.endsWith("-")) cleaned += " ";
        return cleaned;
    }
}
