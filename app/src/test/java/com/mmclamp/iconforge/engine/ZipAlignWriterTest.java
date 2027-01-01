package com.mmclamp.iconforge.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class ZipAlignWriterTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void storedEntriesAreAlignedAndZipIsReadable() throws Exception {
        File out = new File(tmp.getRoot(), "aligned.apk");
        byte[] arsc = new byte[1000];
        byte[] so = new byte[5000];
        byte[] xml = "<resources><item drawable=\"weixin\"/></resources>"
                .getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < arsc.length; i++) arsc[i] = (byte) i;
        for (int i = 0; i < so.length; i++) so[i] = (byte) (i * 7);

        ZipAlignWriter writer = new ZipAlignWriter();
        writer.addDeflated("AndroidManifest.xml", xml);
        writer.addStored("resources.arsc", arsc, 4);
        writer.addStored("lib/arm64-v8a/libx.so", so, 4096);
        writer.addDeflated("assets/appfilter.xml", xml);
        writer.writeTo(out);

        byte[] zip = Files.readAllBytes(out.toPath());
        assertEquals(0, dataOffset(zip, "resources.arsc") % 4);
        assertEquals(0, dataOffset(zip, "lib/arm64-v8a/libx.so") % 4096);

        try (ZipFile zf = new ZipFile(out)) {
            assertEquals(4, zf.size());
            assertEquals(ZipEntry.STORED, zf.getEntry("resources.arsc").getMethod());
            assertEquals(ZipEntry.STORED, zf.getEntry("lib/arm64-v8a/libx.so").getMethod());
            assertEquals(ZipEntry.DEFLATED, zf.getEntry("AndroidManifest.xml").getMethod());
            ByteArrayOutputStream read = new ByteArrayOutputStream();
            try (java.io.InputStream in = zf.getInputStream(zf.getEntry("resources.arsc"))) {
                byte[] buf = new byte[512];
                int n;
                while ((n = in.read(buf)) > 0) read.write(buf, 0, n);
            }
            assertTrue(java.util.Arrays.equals(arsc, read.toByteArray()));
        }
    }

    /** Walk local headers and return the data offset of the named entry. */
    private static int dataOffset(byte[] zip, String wanted) {
        int off = 0;
        while (off + 30 <= zip.length && Bin.u32(zip, off) == 0x04034B50) {
            int method = Bin.u16(zip, off + 8);
            int compSize = Bin.u32(zip, off + 18);
            int nameLen = Bin.u16(zip, off + 26);
            int extraLen = Bin.u16(zip, off + 28);
            String name = new String(zip, off + 30, nameLen, StandardCharsets.UTF_8);
            int data = off + 30 + nameLen + extraLen;
            if (name.equals(wanted)) {
                assertTrue(method == 0);
                return data;
            }
            off = data + compSize;
        }
        throw new AssertionError("entry not found: " + wanted);
    }
}
