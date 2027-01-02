package com.mmclamp.iconforge.engine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Editor for resources.arsc (ResTable).
 *
 * <p>Structure handled:
 * <pre>
 * ResTable_header            type 0x0002, headerSize 12, packageCount
 *   global string pool       type 0x0001 (values / file paths live here)
 *   ResTable_package         type 0x0200, headerSize 284 or 288
 *     typeStrings pool       type names; typeId = index + 1 + typeIdOffset
 *     keyStrings pool        entry names; ResTable_entry.key indexes this pool
 *     ResTable_typeSpec      type 0x0202, one per type, config-mask per entry
 *     ResTable_type          type 0x0201, one per (type, configuration)
 *     other chunks           preserved verbatim (library etc.)
 * </pre>
 *
 * <p>ResTable_type: header(8) + id u8 + flags u8 + reserved u16 + entryCount u32
 * + entriesStart u32 + ResTable_config (config.size u32 first). Then entryCount
 * u32 offsets relative to entriesStart (0xFFFFFFFF = no entry in this config),
 * then the entries. A simple entry is ResTable_entry{size u16=8, flags u16,
 * key u32} followed by Res_value{size u16=8, res0 u8, dataType u8, data u32};
 * for file/string resources dataType=TYPE_STRING(3) and data is an index into
 * the global pool. Complex (bag) entries have FLAG_COMPLEX and a map list;
 * they are preserved as raw bytes.
 *
 * <p>Appending a file entry mirrors the researched sample: the path is appended
 * to the global pool (no de-duplication), the entry name is appended to the
 * keyStrings pool (entry.key must index that pool, not the global pool), the
 * first simple entry of the default configuration is cloned, and the entry
 * counts / offset tables of the typeSpec and of <em>every</em> configuration of
 * that type are extended (non-default configurations get NO_ENTRY) so all
 * counts stay consistent. Resource id = pkgId&lt;&lt;24 | typeId&lt;&lt;16 | index.
 *
 * <p>Limitations: single package only; sparse-encoded type chunks
 * (FLAG_SPARSE) are preserved but cannot be appended to; compact entries
 * (FLAG_COMPACT) cannot be cloned or repointed.
 */
final class ArscEditor {
    private static final int TYPE_TABLE = 0x0002;
    private static final int TYPE_PACKAGE = 0x0200;
    private static final int TYPE_TYPE = 0x0201;
    private static final int TYPE_SPEC = 0x0202;
    private static final int NO_ENTRY = 0xFFFFFFFF;
    private static final int FLAG_COMPLEX = 0x0001;
    private static final int FLAG_COMPACT = 0x0008;
    private static final int TYPE_FLAG_SPARSE = 0x01;
    private static final int VALUE_TYPE_STRING = 3;

    private final StringPool globalPool;
    private final StringPool typePool;
    private final StringPool keyPool;
    private final byte[] packageHeader; // headerSize bytes, patched on write
    private final int packageId;
    private final int typeIdOffset;
    private String packageName;
    private final List<Chunk> chunks = new ArrayList<>();

    private interface Chunk {
        byte[] toBytes() throws IOException;
    }

    private static final class RawChunk implements Chunk {
        final byte[] raw;
        RawChunk(byte[] raw) { this.raw = raw; }
        public byte[] toBytes() { return raw; }
    }

    private static final class TypeSpec implements Chunk {
        final int id;
        final List<Integer> masks = new ArrayList<>();
        TypeSpec(int id) { this.id = id; }
        public byte[] toBytes() {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            Bin.w16(o, TYPE_SPEC);
            Bin.w16(o, 16);
            Bin.w32(o, 16 + masks.size() * 4);
            o.write(id);
            o.write(0);
            Bin.w16(o, 0);
            Bin.w32(o, masks.size());
            for (int m : masks) Bin.w32(o, m);
            return o.toByteArray();
        }
    }

    private static final class TypeChunk implements Chunk {
        final int id;
        final int flags;
        /** Bytes from offset 20 to headerSize: the ResTable_config, verbatim. */
        final byte[] config;
        /** Entry raw bytes per index, null = NO_ENTRY in this configuration. */
        final List<byte[]> entries = new ArrayList<>();

        TypeChunk(int id, int flags, byte[] config) {
            this.id = id;
            this.flags = flags;
            this.config = config;
        }

        boolean isDefaultConfig() {
            // ResTable_config: u32 size, then fields; default = all zero after size.
            for (int i = 4; i < config.length; i++) {
                if (config[i] != 0) return false;
            }
            return true;
        }

        public byte[] toBytes() throws IOException {
            int headerSize = 20 + config.length;
            int entriesStart = headerSize + entries.size() * 4;
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            int[] offsets = new int[entries.size()];
            for (int i = 0; i < entries.size(); i++) {
                byte[] e = entries.get(i);
                if (e == null) {
                    offsets[i] = NO_ENTRY;
                } else {
                    offsets[i] = body.size();
                    body.write(e);
                    while ((body.size() & 3) != 0) body.write(0);
                }
            }
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            Bin.w16(o, TYPE_TYPE);
            Bin.w16(o, headerSize);
            Bin.w32(o, entriesStart + body.size());
            o.write(id);
            o.write(flags);
            Bin.w16(o, 0);
            Bin.w32(o, entries.size());
            Bin.w32(o, entriesStart);
            o.write(config);
            for (int off : offsets) Bin.w32(o, off);
            o.write(body.toByteArray());
            return o.toByteArray();
        }
    }

    private ArscEditor(StringPool globalPool, StringPool typePool, StringPool keyPool,
                       byte[] packageHeader, int packageId, int typeIdOffset, String packageName) {
        this.globalPool = globalPool;
        this.typePool = typePool;
        this.keyPool = keyPool;
        this.packageHeader = packageHeader;
        this.packageId = packageId;
        this.typeIdOffset = typeIdOffset;
        this.packageName = packageName;
    }

    static ArscEditor parse(byte[] b) throws IOException {
        if (b.length < 12 || Bin.u16(b, 0) != TYPE_TABLE) {
            throw new IOException("resources.arsc 头无效");
        }
        int headerSize = Bin.u16(b, 2);
        int packageCount = Bin.u32(b, 8);
        if (packageCount != 1) {
            throw new IOException("resources.arsc 包含 " + packageCount
                    + " 个 package，仅支持单 package 模板");
        }
        int off = headerSize;
        StringPool globalPool = StringPool.parse(b, off);
        off += globalPool.parsedChunkSize;

        if (off + 288 > b.length || Bin.u16(b, off) != TYPE_PACKAGE) {
            throw new IOException("resources.arsc 缺少 ResTable_package chunk");
        }
        int pkgHeaderSize = Bin.u16(b, off + 2);
        int pkgSize = Bin.u32(b, off + 4);
        int packageId = Bin.u32(b, off + 8);
        String packageName = readPackageName(b, off + 12);
        int typeStringsOff = Bin.u32(b, off + 268);
        int keyStringsOff = Bin.u32(b, off + 276);
        int typeIdOffset = pkgHeaderSize >= 288 ? Bin.u32(b, off + 284) : 0;
        byte[] pkgHeader = Bin.slice(b, off, pkgHeaderSize);

        StringPool typePool = StringPool.parse(b, off + typeStringsOff);
        StringPool keyPool = StringPool.parse(b, off + keyStringsOff);

        ArscEditor ed = new ArscEditor(globalPool, typePool, keyPool,
                pkgHeader, packageId, typeIdOffset, packageName);

        int p = off + pkgHeaderSize;
        int end = off + pkgSize;
        while (p + 8 <= end) {
            int type = Bin.u16(b, p);
            int hs = Bin.u16(b, p + 2);
            int size = Bin.u32(b, p + 4);
            if (size < 8 || p + size > end) {
                throw new IOException("resources.arsc 子 chunk 大小无效，type=0x"
                        + Integer.toHexString(type));
            }
            if (type == StringPool.TYPE) {
                // typeStrings / keyStrings pools; rewritten from the models.
            } else if (type == TYPE_SPEC) {
                int id = b[p + 8] & 0xFF;
                int count = Bin.u32(b, p + 12);
                TypeSpec spec = new TypeSpec(id);
                for (int i = 0; i < count; i++) spec.masks.add(Bin.u32(b, p + hs + i * 4));
                ed.chunks.add(spec);
            } else if (type == TYPE_TYPE && ((b[p + 9] & TYPE_FLAG_SPARSE) == 0)) {
                ed.chunks.add(parseTypeChunk(b, p, hs, size));
            } else {
                // Sparse type chunks and unknown chunks: keep verbatim.
                ed.chunks.add(new RawChunk(Bin.slice(b, p, size)));
            }
            p += size;
        }
        return ed;
    }

    private static TypeChunk parseTypeChunk(byte[] b, int p, int hs, int size) throws IOException {
        int id = b[p + 8] & 0xFF;
        int flags = b[p + 9] & 0xFF;
        int entryCount = Bin.u32(b, p + 12);
        int entriesStart = Bin.u32(b, p + 16);
        byte[] config = Bin.slice(b, p + 20, hs - 20);
        TypeChunk tc = new TypeChunk(id, flags, config);
        int[] offsets = new int[entryCount];
        for (int i = 0; i < entryCount; i++) offsets[i] = Bin.u32(b, p + hs + i * 4);
        // Entry lengths come from neighbouring offsets; the last entry runs to
        // the chunk end. This preserves complex/compact entries untouched.
        int[] sorted = offsets.clone();
        Arrays.sort(sorted);
        for (int i = 0; i < entryCount; i++) {
            if (offsets[i] == NO_ENTRY) {
                tc.entries.add(null);
                continue;
            }
            int start = entriesStart + offsets[i];
            int limit = size;
            for (int s : sorted) {
                if (s != NO_ENTRY && s > offsets[i]) { limit = entriesStart + s; break; }
            }
            if (start < 0 || start >= size || limit > size || limit <= start) {
                throw new IOException("resources.arsc entry 偏移无效，type=" + id + " index=" + i);
            }
            tc.entries.add(Bin.slice(b, p + start, limit - start));
        }
        return tc;
    }

    private static String readPackageName(byte[] b, int off) {
        String s = new String(b, off, 256, StandardCharsets.UTF_16LE);
        int nul = s.indexOf('\0');
        return nul >= 0 ? s.substring(0, nul) : s;
    }

    String packageName() {
        return packageName;
    }

    private int typeId(String typeName) {
        int idx = typePool.find(typeName);
        return idx < 0 ? -1 : idx + 1 + typeIdOffset;
    }

    private List<TypeChunk> typeChunks(int id) {
        List<TypeChunk> out = new ArrayList<>();
        for (Chunk c : chunks) {
            if (c instanceof TypeChunk && ((TypeChunk) c).id == id) out.add((TypeChunk) c);
        }
        return out;
    }

    private TypeSpec typeSpec(int id) {
        for (Chunk c : chunks) {
            if (c instanceof TypeSpec && ((TypeSpec) c).id == id) return (TypeSpec) c;
        }
        return null;
    }

    private TypeChunk defaultChunk(List<TypeChunk> list) {
        for (TypeChunk tc : list) if (tc.isDefaultConfig()) return tc;
        return list.isEmpty() ? null : list.get(0);
    }

    /** Key name of a raw entry, or null for compact/unparseable entries. */
    private String entryKeyName(byte[] entry) {
        if (entry == null || entry.length < 8) return null;
        int flags = Bin.u16(entry, 2);
        if ((flags & FLAG_COMPACT) != 0) return null;
        return keyPool.get(Bin.u32(entry, 4));
    }

    /** Current value of a string resource, or null if absent. */
    String getString(String name) {
        int id = typeId("string");
        if (id < 0) return null;
        TypeChunk def = defaultChunk(typeChunks(id));
        if (def == null) return null;
        for (byte[] e : def.entries) {
            if (name.equals(entryKeyName(e)) && e.length >= 16
                    && (e[11] & 0xFF) == VALUE_TYPE_STRING) {
                return globalPool.get(Bin.u32(e, 12));
            }
        }
        return null;
    }

    /**
     * Read-only map of "entry name → file path" for one resource type (simple
     * TYPE_STRING entries; first configuration wins per name). Import uses this
     * when resource-path obfuscation flattened res/drawable-x/name.png into
     * res/X.png and the only name→file mapping left is resources.arsc itself.
     */
    static Map<String, String> fileEntriesOfType(byte[] b, String typeName) throws IOException {
        ArscEditor ed = parse(b);
        int id = ed.typeId(typeName);
        if (id < 0) return Collections.emptyMap();
        Map<String, String> out = new LinkedHashMap<>();
        for (TypeChunk tc : ed.typeChunks(id)) {
            for (byte[] e : tc.entries) {
                if (e == null || e.length < 16 || (Bin.u16(e, 2) & (FLAG_COMPLEX | FLAG_COMPACT)) != 0
                        || (e[11] & 0xFF) != VALUE_TYPE_STRING) continue;
                String name = ed.entryKeyName(e);
                String path = ed.globalPool.get(Bin.u32(e, 12));
                if (name != null && path != null && !out.containsKey(name)) {
                    out.put(name, path);
                }
            }
        }
        return out;
    }

    /**
     * Set a string resource in every configuration. The new value is appended
     * to the global pool and entries are repointed, instead of editing the old
     * pool slot in place (aapt2 de-duplicates identical values, so in-place
     * edits could corrupt unrelated resources sharing the slot).
     * Returns false when the template has no such string.
     */
    boolean setString(String name, String value) throws IOException {
        int id = typeId("string");
        if (id < 0) return false;
        int valueIndex = -1;
        boolean found = false;
        for (TypeChunk tc : typeChunks(id)) {
            for (byte[] e : tc.entries) {
                if (!name.equals(entryKeyName(e))) continue;
                if (e.length < 16 || (Bin.u16(e, 2) & FLAG_COMPLEX) != 0) {
                    throw new IOException("字符串资源 " + name + " 不是简单条目，无法改写");
                }
                if (valueIndex < 0) valueIndex = globalPool.add(value);
                e[8] = 8; e[9] = 0; e[10] = 0; e[11] = VALUE_TYPE_STRING;
                Bin.put32(e, 12, valueIndex);
                found = true;
            }
        }
        return found;
    }

    /**
     * Add (or repoint) a file-backed entry such as drawable/raw/mipmap.
     * Returns the resource id.
     */
    int addFileEntry(String typeName, String entryName, String path) throws IOException {
        int id = typeId(typeName);
        if (id < 0) throw new IOException("模板 resources.arsc 没有 " + typeName + " 资源类型");
        List<TypeChunk> list = typeChunks(id);
        TypeSpec spec = typeSpec(id);
        if (list.isEmpty() || spec == null) {
            throw new IOException("模板 resources.arsc 的 " + typeName
                    + " 类型缺少可克隆的条目（可能为 sparse 编码）");
        }
        TypeChunk def = defaultChunk(list);
        int pathIndex = globalPool.add(path);

        // Existing entry with the same key: repoint it instead of duplicating
        // the key, which would make name lookup ambiguous.
        for (int i = 0; i < def.entries.size(); i++) {
            byte[] e = def.entries.get(i);
            if (entryName.equals(entryKeyName(e))) {
                if (e.length < 16 || (Bin.u16(e, 2) & FLAG_COMPLEX) != 0) {
                    throw new IOException("资源 " + typeName + "/" + entryName + " 不是简单条目");
                }
                e[8] = 8; e[9] = 0; e[10] = 0; e[11] = VALUE_TYPE_STRING;
                Bin.put32(e, 12, pathIndex);
                return (packageId << 24) | (id << 16) | i;
            }
        }

        int keyIndex = keyPool.add(entryName);
        byte[] entry = cloneTemplateEntry(def);
        Bin.put16(entry, 0, 8);          // entry header size
        Bin.put16(entry, 2, 0);          // flags: simple, not public/complex/compact
        Bin.put32(entry, 4, keyIndex);
        entry[8] = 8; entry[9] = 0; entry[10] = 0; entry[11] = VALUE_TYPE_STRING;
        Bin.put32(entry, 12, pathIndex);

        int index = spec.masks.size();
        spec.masks.add(0);
        for (TypeChunk tc : list) {
            while (tc.entries.size() < index) tc.entries.add(null);
            tc.entries.add(tc == def ? entry : null);
        }
        return (packageId << 24) | (id << 16) | index;
    }

    private byte[] cloneTemplateEntry(TypeChunk def) {
        for (byte[] e : def.entries) {
            if (e != null && e.length >= 16
                    && (Bin.u16(e, 2) & (FLAG_COMPLEX | FLAG_COMPACT)) == 0) {
                return Arrays.copyOf(e, 16);
            }
        }
        return new byte[16];
    }

    /**
     * Rename the package: patch the fixed 128-char16 name field in the package
     * header and replace the old name inside global-pool strings. Class names
     * in the Manifest are intentionally not touched here (template classes keep
     * their original fully-qualified names).
     */
    void renamePackage(String newName) throws IOException {
        if (newName == null || newName.isEmpty() || newName.length() > 127) {
            throw new IOException("包名不合法：" + newName);
        }
        String old = packageName;
        if (newName.equals(old)) return;
        for (int i = 0; i < globalPool.size(); i++) {
            String s = globalPool.get(i);
            if (s != null && s.contains(old)) {
                globalPool.set(i, s.replace(old, newName));
            }
        }
        packageName = newName;
    }

    byte[] toBytes() throws IOException {
        byte[] globalBytes = globalPool.toBytes();
        byte[] typeBytes = typePool.toBytes();
        byte[] keyBytes = keyPool.toBytes();

        ByteArrayOutputStream pkgBody = new ByteArrayOutputStream();
        pkgBody.write(typeBytes);
        pkgBody.write(keyBytes);
        for (Chunk c : chunks) pkgBody.write(c.toBytes());

        byte[] header = packageHeader.clone();
        // name[128] char16 at offset 12, zero padded.
        Arrays.fill(header, 12, 12 + 256, (byte) 0);
        byte[] nameBytes = packageName.getBytes(StandardCharsets.UTF_16LE);
        System.arraycopy(nameBytes, 0, header, 12, Math.min(nameBytes.length, 254));
        int pkgSize = header.length + pkgBody.size();
        Bin.put32(header, 4, pkgSize);
        Bin.put32(header, 268, header.length);                       // typeStrings
        Bin.put32(header, 276, header.length + typeBytes.length);    // keyStrings

        ByteArrayOutputStream o = new ByteArrayOutputStream();
        Bin.w16(o, TYPE_TABLE);
        Bin.w16(o, 12);
        Bin.w32(o, 12 + globalBytes.length + pkgSize);
        Bin.w32(o, 1); // packageCount
        o.write(globalBytes);
        o.write(header);
        o.write(pkgBody.toByteArray());
        return o.toByteArray();
    }
}
