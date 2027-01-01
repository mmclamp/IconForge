package com.mmclamp.iconforge.engine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Android ResStringPool (chunk type 0x0001) reader/writer.
 *
 * <p>Layout: ResChunk_header(8) + stringCount, styleCount, flags, stringsStart,
 * stylesStart (5 x u32) = 28 byte header, then string offsets, style offsets,
 * string data, style data. String offsets are relative to stringsStart.
 *
 * <p>UTF-8 strings carry two length prefixes (UTF-16 code-unit count, then byte
 * count), each 1 byte, or 2 bytes with the high bit set when >= 0x80.
 * UTF-16 strings carry one code-unit count (2 u16 when >= 0x8000).
 *
 * <p>Writing policy: if every string is ASCII the pool is written as UTF-8,
 * otherwise the whole pool switches to UTF-16LE. This deliberately avoids the
 * classic bug of computing UTF-8 byte lengths from Java char counts for
 * non-ASCII text. The SORTED flag is always cleared because appends and
 * replacements break sort order; Android does not require it.
 * Style spans (rare in templates) are preserved verbatim; their offsets are
 * relative to stylesStart and span entries reference string indices, which we
 * never renumber.
 */
final class StringPool {
    static final int TYPE = 0x0001;
    private static final int UTF8_FLAG = 0x00000100;
    private static final int HEADER_SIZE = 28;

    final List<String> strings = new ArrayList<>();
    private int styleCount;
    private int[] styleOffsets = new int[0];
    private byte[] styleData = new byte[0];
    /** Size of the chunk as parsed, so callers can advance past it. */
    int parsedChunkSize;

    static StringPool parse(byte[] b, int off) throws IOException {
        if (off + HEADER_SIZE > b.length || Bin.u16(b, off) != TYPE) {
            throw new IOException("字符串池 chunk 头无效，偏移=" + off);
        }
        int headerSize = Bin.u16(b, off + 2);
        int chunkSize = Bin.u32(b, off + 4);
        if (chunkSize < headerSize || off + chunkSize > b.length) {
            throw new IOException("字符串池 chunk 大小无效：" + chunkSize);
        }
        int stringCount = Bin.u32(b, off + 8);
        int styleCount = Bin.u32(b, off + 12);
        int flags = Bin.u32(b, off + 16);
        int stringsStart = Bin.u32(b, off + 20);
        int stylesStart = Bin.u32(b, off + 24);
        boolean utf8 = (flags & UTF8_FLAG) != 0;

        StringPool pool = new StringPool();
        pool.parsedChunkSize = chunkSize;
        pool.styleCount = styleCount;
        for (int i = 0; i < stringCount; i++) {
            int rel = Bin.u32(b, off + headerSize + i * 4);
            pool.strings.add(readString(b, off + stringsStart + rel, utf8));
        }
        if (styleCount > 0 && stylesStart > 0) {
            pool.styleOffsets = new int[styleCount];
            for (int i = 0; i < styleCount; i++) {
                pool.styleOffsets[i] = Bin.u32(b, off + headerSize + (stringCount + i) * 4);
            }
            int styleLen = chunkSize - stylesStart;
            if (styleLen > 0) pool.styleData = Bin.slice(b, off + stylesStart, styleLen);
        }
        return pool;
    }

    private static String readString(byte[] b, int p, boolean utf8) throws IOException {
        if (utf8) {
            int[] r = readUtf8Length(b, p);      // code-unit count (unused)
            r = readUtf8Length(b, r[1]);          // byte count
            int byteLen = r[0];
            p = r[1];
            if (p + byteLen > b.length) throw new IOException("UTF-8 字符串越界");
            return Bin.utf8(b, p, byteLen);
        } else {
            int len = Bin.u16(b, p);
            p += 2;
            if ((len & 0x8000) != 0) {
                len = ((len & 0x7FFF) << 16) | Bin.u16(b, p);
                p += 2;
            }
            if (p + len * 2 > b.length) throw new IOException("UTF-16 字符串越界");
            return new String(b, p, len * 2, StandardCharsets.UTF_16LE);
        }
    }

    /** Returns {value, nextOffset}. */
    private static int[] readUtf8Length(byte[] b, int p) {
        int v = b[p] & 0xFF;
        if ((v & 0x80) != 0) {
            return new int[]{((v & 0x7F) << 8) | (b[p + 1] & 0xFF), p + 2};
        }
        return new int[]{v, p + 1};
    }

    private static void writeUtf8Length(ByteArrayOutputStream o, int len) {
        if (len >= 0x80) {
            o.write(0x80 | (len >>> 8));
            o.write(len & 0xFF);
        } else {
            o.write(len);
        }
    }

    int size() {
        return strings.size();
    }

    String get(int index) {
        return (index >= 0 && index < strings.size()) ? strings.get(index) : null;
    }

    /** Append without de-duplication (arsc global pool semantics). */
    int add(String s) {
        strings.add(s == null ? "" : s);
        return strings.size() - 1;
    }

    int find(String s) {
        return strings.indexOf(s);
    }

    int findOrAdd(String s) {
        int i = strings.indexOf(s);
        return i >= 0 ? i : add(s);
    }

    void set(int index, String s) {
        strings.set(index, s == null ? "" : s);
    }

    byte[] toBytes() throws IOException {
        boolean utf8 = true;
        for (String s : strings) {
            if (!Bin.isAscii(s)) { utf8 = false; break; }
        }
        int stringCount = strings.size();
        int stringsStart = HEADER_SIZE + (stringCount + styleCount) * 4;

        ByteArrayOutputStream data = new ByteArrayOutputStream();
        int[] offsets = new int[stringCount];
        for (int i = 0; i < stringCount; i++) {
            offsets[i] = data.size();
            String s = strings.get(i);
            if (utf8) {
                byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
                writeUtf8Length(data, s.length());
                writeUtf8Length(data, bytes.length);
                data.write(bytes);
                data.write(0);
            } else {
                int len = s.length();
                if (len >= 0x8000) {
                    Bin.w16(data, 0x8000 | (len >>> 16));
                    Bin.w16(data, len & 0xFFFF);
                } else {
                    Bin.w16(data, len);
                }
                Bin.writeUtf16Le(data, s);
                Bin.w16(data, 0);
            }
        }
        // Pad string data so styles / next chunk start 4-byte aligned.
        while ((data.size() & 3) != 0) data.write(0);

        int stylesStart = styleCount > 0 ? stringsStart + data.size() : 0;
        int chunkSize = stringsStart + data.size() + (styleCount > 0 ? styleData.length : 0);
        chunkSize = (chunkSize + 3) & ~3;

        ByteArrayOutputStream o = new ByteArrayOutputStream(chunkSize);
        Bin.w16(o, TYPE);
        Bin.w16(o, HEADER_SIZE);
        Bin.w32(o, chunkSize);
        Bin.w32(o, stringCount);
        Bin.w32(o, styleCount);
        Bin.w32(o, utf8 ? UTF8_FLAG : 0);
        Bin.w32(o, stringsStart);
        Bin.w32(o, stylesStart);
        for (int off : offsets) Bin.w32(o, off);
        for (int off : styleOffsets) Bin.w32(o, off);
        o.write(data.toByteArray());
        if (styleCount > 0) o.write(styleData);
        Bin.pad4(o);
        return o.toByteArray();
    }
}
