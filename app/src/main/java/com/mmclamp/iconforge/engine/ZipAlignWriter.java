package com.mmclamp.iconforge.engine;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/**
 * Minimal ZIP writer with Android zipalign semantics.
 *
 * <p>java.util.zip cannot control where entry data lands, so the final APK is
 * written by hand: local file headers, central directory and EOCD are emitted
 * directly. Stored entries (resources.arsc, native .so) are aligned by padding
 * the local header's extra field so the <em>data offset</em> is a multiple of
 * the requested alignment (4 for arsc, 4096 for .so, matching zipalign -p).
 * The padding uses the Android alignment extra-field id 0xD935; apksig only
 * checks the resulting data offset. Everything else is raw Deflate
 * (nowrap, method 8). Alignment must happen before v2/v3 signing, because the
 * signing block covers the whole file.
 */
final class ZipAlignWriter {
    private static final int LOCAL_SIG = 0x04034B50;
    private static final int CENTRAL_SIG = 0x02014B50;
    private static final int EOCD_SIG = 0x06054B50;
    private static final int ALIGN_EXTRA_ID = 0xD935;
    private static final int FLAG_UTF8 = 0x0800;

    private static final class Entry {
        String name;
        byte[] data;
        boolean stored;
        int alignment;
        long lastModified;
    }

    private final List<Entry> entries = new ArrayList<>();

    void addStored(String name, byte[] data, int alignment) {
        Entry e = new Entry();
        e.name = name; e.data = data; e.stored = true; e.alignment = alignment;
        e.lastModified = System.currentTimeMillis();
        entries.add(e);
    }

    void addStored(String name, File file, int alignment) throws IOException {
        addStored(name, Files.readAllBytes(file.toPath()), alignment);
    }

    void addDeflated(String name, byte[] data) {
        Entry e = new Entry();
        e.name = name; e.data = data; e.stored = false; e.alignment = 1;
        e.lastModified = System.currentTimeMillis();
        entries.add(e);
    }

    void addDeflated(String name, File file) throws IOException {
        addDeflated(name, Files.readAllBytes(file.toPath()));
    }

    void writeTo(File out) throws IOException {
        File parent = out.getAbsoluteFile().getParentFile();
        if (parent != null) Files.createDirectories(parent.toPath());
        try (OutputStream os = new FileOutputStream(out)) {
            writeTo(os);
        }
    }

    void writeTo(OutputStream os) throws IOException {
        CountingOutputStream out = new CountingOutputStream(os);
        List<CentralRecord> central = new ArrayList<>();

        for (Entry e : entries) {
            byte[] nameBytes = e.name.getBytes(StandardCharsets.UTF_8);
            CRC32 crc = new CRC32();
            crc.update(e.data);
            byte[] payload = e.stored ? e.data : deflate(e.data);
            int method = e.stored ? 0 : 8;
            int versionNeeded = e.stored ? 10 : 20;
            int[] dos = dosTime(e.lastModified);

            long localOffset = out.count;
            int extraLen = 0;
            if (e.stored && e.alignment > 1) {
                long dataOffset = localOffset + 30 + nameBytes.length;
                int pad = (int) ((e.alignment - (dataOffset % e.alignment)) % e.alignment);
                // Extra field needs its own 4-byte header; bump by one
                // alignment period when the pad is too small to hold it.
                if (pad > 0 && pad < 4) pad += e.alignment;
                extraLen = pad;
            }

            write32(out, LOCAL_SIG);
            write16(out, versionNeeded);
            write16(out, FLAG_UTF8);
            write16(out, method);
            write16(out, dos[0]); // mod time
            write16(out, dos[1]); // mod date
            write32(out, (int) crc.getValue());
            write32(out, payload.length);
            write32(out, e.data.length);
            write16(out, nameBytes.length);
            write16(out, extraLen);
            out.write(nameBytes);
            if (extraLen > 0) {
                write16(out, ALIGN_EXTRA_ID);
                write16(out, extraLen - 4);
                for (int i = 4; i < extraLen; i++) out.write(0);
            }
            out.write(payload);

            CentralRecord r = new CentralRecord();
            r.nameBytes = nameBytes;
            r.method = method;
            r.versionNeeded = versionNeeded;
            r.dosTime = dos[0];
            r.dosDate = dos[1];
            r.crc = (int) crc.getValue();
            r.compressedSize = payload.length;
            r.size = e.data.length;
            r.localOffset = (int) localOffset;
            central.add(r);
        }

        long centralStart = out.count;
        for (CentralRecord r : central) {
            write32(out, CENTRAL_SIG);
            write16(out, 20); // version made by
            write16(out, r.versionNeeded);
            write16(out, FLAG_UTF8);
            write16(out, r.method);
            write16(out, r.dosTime);
            write16(out, r.dosDate);
            write32(out, r.crc);
            write32(out, r.compressedSize);
            write32(out, r.size);
            write16(out, r.nameBytes.length);
            write16(out, 0); // extra
            write16(out, 0); // comment
            write16(out, 0); // disk number
            write16(out, 0); // internal attrs
            write32(out, 0); // external attrs
            write32(out, r.localOffset);
            out.write(r.nameBytes);
        }
        long centralSize = out.count - centralStart;

        write32(out, EOCD_SIG);
        write16(out, 0);
        write16(out, 0);
        write16(out, central.size());
        write16(out, central.size());
        write32(out, (int) centralSize);
        write32(out, (int) centralStart);
        write16(out, 0);
        out.flush();
    }

    private static final class CentralRecord {
        byte[] nameBytes;
        int method, versionNeeded, dosTime, dosDate, crc, compressedSize, size, localOffset;
    }

    private static byte[] deflate(byte[] data) {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        try {
            deflater.setInput(data);
            deflater.finish();
            ByteArrayOutputStream o = new ByteArrayOutputStream(Math.max(64, data.length / 2));
            byte[] buf = new byte[8192];
            while (!deflater.finished()) {
                int n = deflater.deflate(buf);
                if (n > 0) o.write(buf, 0, n);
            }
            return o.toByteArray();
        } finally {
            deflater.end();
        }
    }

    /** DOS date/time pair, clamped to the representable range (1980..2107). */
    private static int[] dosTime(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int year = c.get(Calendar.YEAR);
        if (year < 1980) {
            return new int[]{0, (1 << 5) | 1}; // 1980-01-01 00:00:00
        }
        int time = (c.get(Calendar.HOUR_OF_DAY) << 11)
                | (c.get(Calendar.MINUTE) << 5)
                | (c.get(Calendar.SECOND) / 2);
        int date = ((year - 1980) << 9)
                | ((c.get(Calendar.MONTH) + 1) << 5)
                | c.get(Calendar.DAY_OF_MONTH);
        return new int[]{time, date};
    }

    private static void write16(OutputStream o, int v) throws IOException {
        o.write(v & 0xFF);
        o.write((v >>> 8) & 0xFF);
    }

    private static void write32(OutputStream o, int v) throws IOException {
        o.write(v & 0xFF);
        o.write((v >>> 8) & 0xFF);
        o.write((v >>> 16) & 0xFF);
        o.write((v >>> 24) & 0xFF);
    }

    private static final class CountingOutputStream extends OutputStream {
        private final OutputStream delegate;
        long count;

        CountingOutputStream(OutputStream delegate) { this.delegate = delegate; }

        @Override public void write(int b) throws IOException {
            delegate.write(b);
            count++;
        }

        @Override public void write(byte[] b, int off, int len) throws IOException {
            delegate.write(b, off, len);
            count += len;
        }

        @Override public void flush() throws IOException { delegate.flush(); }
    }
}
