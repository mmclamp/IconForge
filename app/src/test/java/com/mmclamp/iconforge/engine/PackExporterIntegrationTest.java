package com.mmclamp.iconforge.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Full export against a real template APK. Opt-in:
 *   -Diconforge.templateApk=/path/to/template.apk
 * Skipped when the property is absent (e.g. in CI before the template is built).
 */
public class PackExporterIntegrationTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    /** 1x1 transparent PNG. */
    private static final byte[] PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D,
            0x49, 0x48, 0x44, 0x52, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4, (byte) 0x89,
            0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54, 0x78, (byte) 0x9C, 0x63,
            0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, (byte) 0xB4,
            0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE, 0x42, 0x60,
            (byte) 0x82};

    @Test
    public void exportWithRealTemplate() throws Exception {
        // Default to the template APK produced by :template:copyTemplateApk so this test
        // always runs against the real template (never opt-in only). Override with
        // -Diconforge.templateApk=... to point at a different build.
        File template = new File(System.getProperty("iconforge.templateApk",
                "src/main/assets/template.apk"));
        assumeTrue("template missing: " + template.getAbsolutePath(), template.isFile());

        File iconPng = new File(tmp.getRoot(), "weixin.png");
        Files.write(iconPng.toPath(), PNG);
        File maskPng = new File(tmp.getRoot(), "mask.png");
        Files.write(maskPng.toPath(), PNG);
        File wallpaper = new File(tmp.getRoot(), "wallpaper.png");
        Files.write(wallpaper.toPath(), PNG);

        PackExporter.IconEntry icon = new PackExporter.IconEntry();
        icon.drawableName = "weixin";
        icon.displayName = "微信";
        icon.png = iconPng;
        icon.components = Collections.singletonList(
                new String[]{"com.tencent.mm", "com.tencent.mm.ui.LauncherUI", "微信"});

        KeyPair kp = SigningIdentity.generateKeyPair();
        PackExporter.Request r = new PackExporter.Request();
        r.templateApk = template;
        r.workDir = new File(tmp.getRoot(), "work");
        r.outputApk = new File(tmp.getRoot(), "out/iconpack.apk");
        r.appName = "测试图标包";
        r.author = "ll";
        r.description = "integration test";
        r.versionName = "1.2.3";
        r.versionCode = 7;
        r.requestEmail = "dev@example.com";
        r.packageName = "com.example.iconpack.test";
        r.scaleFactor = 0.9f;
        r.icons = Collections.singletonList(icon);
        r.iconMask = maskPng;
        r.launcherIcon = iconPng;
        r.wallpapers = Collections.singletonList(wallpaper);
        r.privateKey = kp.getPrivate();
        r.certificate = SigningIdentity.createSelfSignedCertificate(kp, "IconForge Test");
        final List<Integer> steps = new ArrayList<>();
        r.progress = (step, label) -> steps.add(step);

        PackExporter.export(r);

        assertEqualsSteps(steps);
        assertTrue(r.outputApk.isFile() && r.outputApk.length() > 0);
        try (ZipFile zip = new ZipFile(r.outputApk)) {
            assertNotNull(zip.getEntry("resources.arsc"));
            assertNotNull(zip.getEntry("AndroidManifest.xml"));
            assertNotNull(zip.getEntry("res/xml/appfilter.xml"));
            assertNotNull(zip.getEntry("assets/appfilter.xml"));
            assertNotNull(zip.getEntry("assets/drawable.xml"));
            assertNotNull(zip.getEntry("res/drawable-nodpi/weixin.png"));
            assertNotNull(zip.getEntry("res/drawable-nodpi/iconmask1.png"));
            assertNotNull(zip.getEntry("res/raw/wallpaper0.png"));
            // v1 signature present.
            assertTrue(zip.stream().anyMatch(e -> e.getName().startsWith("META-INF/")
                    && e.getName().endsWith(".SF")));
            String appfilter = new String(readAll(zip, "assets/appfilter.xml"),
                    java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(appfilter.contains(
                    "ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}"));
            assertTrue(appfilter.contains("drawable=\"weixin\""));
            assertTrue(appfilter.contains("iconmask"));
            // Regression: the placeholder must go, the <scale> element must stay.
            assertTrue("scale element lost: " + appfilter, appfilter.contains("scale factor=\"0.9\""));
            assertTrue("placeholder item survived: " + appfilter, !appfilter.contains("placeholder"));

            // Same checks on the compiled (binary) appfilter that launchers actually read.
            AxmlEditor compiled = AxmlEditor.parse(readAll(zip, "res/xml/appfilter.xml"));
            int scaleTags = 0, itemTags = 0, maskTags = 0;
            for (int i = 0; i < compiled.childCount(); i++) {
                String tag = compiled.childTag(i);
                if ("scale".equals(tag)) scaleTags++;
                else if ("item".equals(tag)) itemTags++;
                else if ("iconmask".equals(tag)) maskTags++;
            }
            assertEquals("scale elements", 1, scaleTags);
            assertEquals("item elements (placeholder must be removed)", 1, itemTags);
            assertEquals("iconmask elements", 1, maskTags);

            // Package rename must reach the manifest.
            String manifestPkg = AxmlEditor.parse(readAll(zip, "AndroidManifest.xml"))
                    .rootAttributeString("package");
            assertEquals("com.example.iconpack.test", manifestPkg);
        }
    }

    private static byte[] readAll(ZipFile zip, String name) throws Exception {
        try (java.io.InputStream in = zip.getInputStream(zip.getEntry(name))) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            return o.toByteArray();
        }
    }

    private static void assertEqualsSteps(List<Integer> steps) {
        assertTrue("steps=" + steps, steps.equals(Arrays.asList(1, 2, 3, 4)));
    }
}
