package com.mmclamp.iconforge.engine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Editor for binary Android XML (AXML), e.g. AndroidManifest.xml,
 * res/xml/appfilter.xml, res/xml/drawable.xml.
 *
 * <p>Chunk types: string pool 0x0001, resource map 0x0180, start/end namespace
 * 0x0100/0x0101, start element 0x0102, end element 0x0103, text 0x0104.
 * A start-element chunk is ResXMLTree_node{header, lineNumber, comment}
 * (16 bytes) + ResXMLTree_attrExt{ns, name, attributeStart, attributeSize,
 * attributeCount, idIndex, classIndex, styleIndex} (20 bytes) + attributes.
 * Each attribute is 20 bytes: ns, name, rawValue (pool indices, -1 = none),
 * then Res_value{size u16, res0 u8, dataType u8, data u32}.
 *
 * <p>Strategy: parse the string pool and every start-element into a model,
 * keep all other chunks (namespace declarations, resource map, end elements,
 * text) as verbatim bytes, and only ever <em>append</em> to the string pool.
 * Appending keeps existing pool indices — and therefore the resource map,
 * which is parallel to the first pool entries — valid without modification.
 * New attributes get ns=-1 and no resource id, which is exactly how aapt2
 * encodes plain (non-android:) attributes in appfilter/drawable files.
 *
 * <p>New child elements clone the placeholder child's attribute layout
 * (attributeStart/attributeSize/line number) as in the researched sample:
 * appfilter clones child 1 (the placeholder item after scale), drawable
 * clones child 0. When no placeholder exists a standard layout is used.
 */
final class AxmlEditor {
    private static final int TYPE_XML = 0x0003;
    private static final int TYPE_START_NS = 0x0100;
    private static final int TYPE_END_NS = 0x0101;
    private static final int TYPE_START_ELEM = 0x0102;
    private static final int TYPE_END_ELEM = 0x0103;
    private static final int VALUE_TYPE_STRING = 3;
    private static final int VALUE_TYPE_FLOAT = 4;
    private static final int VALUE_TYPE_INT_DEC = 0x10;

    /** Attribute to write on a new/modified element. */
    static final class Attr {
        final String name;
        final String stringValue; // non-null => TYPE_STRING
        final int type;
        final int data;

        private Attr(String name, String stringValue, int type, int data) {
            this.name = name;
            this.stringValue = stringValue;
            this.type = type;
            this.data = data;
        }

        static Attr string(String name, String value) {
            return new Attr(name, value == null ? "" : value, VALUE_TYPE_STRING, 0);
        }

        static Attr floating(String name, float value) {
            return new Attr(name, null, VALUE_TYPE_FLOAT, Float.floatToIntBits(value));
        }

        static Attr integer(String name, int value) {
            return new Attr(name, null, VALUE_TYPE_INT_DEC, value);
        }
    }

    private static final class AttrModel {
        int ns, name, raw, type, data;
    }

    private static final class StartElement {
        int line, comment, ns, name;
        int attributeStart = 20, attributeSize = 20;
        int idIndex, classIndex, styleIndex;
        final List<AttrModel> attrs = new ArrayList<>();

        byte[] toBytes() throws IOException {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            int size = 16 + attributeStart + attrs.size() * attributeSize;
            Bin.w16(o, TYPE_START_ELEM);
            Bin.w16(o, 16);
            Bin.w32(o, size);
            Bin.w32(o, line);
            Bin.w32(o, comment);
            Bin.w32(o, ns);
            Bin.w32(o, name);
            Bin.w16(o, attributeStart);
            Bin.w16(o, attributeSize);
            Bin.w16(o, attrs.size());
            Bin.w16(o, idIndex);
            Bin.w16(o, classIndex);
            Bin.w16(o, styleIndex);
            // attributeStart is relative to the attrExt start (offset 16);
            // pad if a template ever uses a larger gap.
            while (o.size() < 16 + attributeStart) o.write(0);
            for (AttrModel a : attrs) {
                int start = o.size();
                Bin.w32(o, a.ns);
                Bin.w32(o, a.name);
                Bin.w32(o, a.raw);
                Bin.w16(o, 8);
                o.write(0);
                o.write(a.type);
                Bin.w32(o, a.data);
                while (o.size() - start < attributeSize) o.write(0);
            }
            return o.toByteArray();
        }
    }

    /** One chunk: either a modelled start element or verbatim bytes. */
    private static final class Chunk {
        final int type;
        final byte[] raw;            // null when start != null
        final StartElement start;    // null for verbatim chunks

        Chunk(int type, byte[] raw) { this.type = type; this.raw = raw; this.start = null; }
        Chunk(StartElement start) { this.type = TYPE_START_ELEM; this.raw = null; this.start = start; }
    }

    private final StringPool pool;
    private final List<Chunk> chunks = new ArrayList<>(); // pool chunk excluded

    private AxmlEditor(StringPool pool) {
        this.pool = pool;
    }

    static AxmlEditor parse(byte[] b) throws IOException {
        if (b.length < 8 || Bin.u16(b, 0) != TYPE_XML) {
            throw new IOException("二进制 XML 头无效");
        }
        int headerSize = Bin.u16(b, 2);
        int off = headerSize;
        StringPool pool = null;
        List<Chunk> parsed = new ArrayList<>();
        while (off + 8 <= b.length) {
            int type = Bin.u16(b, off);
            int hs = Bin.u16(b, off + 2);
            int size = Bin.u32(b, off + 4);
            if (size < 8 || off + size > b.length) {
                throw new IOException("二进制 XML chunk 大小无效，type=0x"
                        + Integer.toHexString(type) + " offset=" + off);
            }
            if (type == StringPool.TYPE && pool == null) {
                pool = StringPool.parse(b, off);
            } else if (type == TYPE_START_ELEM) {
                parsed.add(new Chunk(parseStartElement(b, off, hs)));
            } else {
                parsed.add(new Chunk(type, Bin.slice(b, off, size)));
            }
            off += size;
        }
        if (pool == null) throw new IOException("二进制 XML 缺少字符串池");
        AxmlEditor ed = new AxmlEditor(pool);
        ed.chunks.addAll(parsed);
        if (ed.rootElement() == null) throw new IOException("二进制 XML 缺少根元素");
        return ed;
    }

    private static StartElement parseStartElement(byte[] b, int off, int hs) {
        StartElement e = new StartElement();
        e.line = Bin.u32(b, off + 8);
        e.comment = Bin.u32(b, off + 12);
        int ext = off + hs;
        e.ns = Bin.u32(b, ext);
        e.name = Bin.u32(b, ext + 4);
        e.attributeStart = Bin.u16(b, ext + 8);
        e.attributeSize = Bin.u16(b, ext + 10);
        int count = Bin.u16(b, ext + 12);
        e.idIndex = Bin.u16(b, ext + 14);
        e.classIndex = Bin.u16(b, ext + 16);
        e.styleIndex = Bin.u16(b, ext + 18);
        for (int i = 0; i < count; i++) {
            int a = ext + e.attributeStart + i * e.attributeSize;
            AttrModel m = new AttrModel();
            m.ns = Bin.u32(b, a);
            m.name = Bin.u32(b, a + 4);
            m.raw = Bin.u32(b, a + 8);
            m.type = b[a + 15] & 0xFF;
            m.data = Bin.u32(b, a + 16);
            e.attrs.add(m);
        }
        return e;
    }

    // ---- structure helpers -------------------------------------------------

    private StartElement rootElement() {
        for (Chunk c : chunks) if (c.start != null) return c.start;
        return null;
    }

    String rootTag() {
        StartElement r = rootElement();
        return r == null ? null : pool.get(r.name);
    }

    /** Chunk indices of the root's direct child start-elements, in order. */
    private List<Integer> childChunkIndices() {
        List<Integer> out = new ArrayList<>();
        int depth = 0;
        boolean seenRoot = false;
        for (int i = 0; i < chunks.size(); i++) {
            Chunk c = chunks.get(i);
            if (c.type == TYPE_START_ELEM) {
                if (!seenRoot) { seenRoot = true; depth = 1; continue; }
                if (depth == 1) out.add(i);
                depth++;
            } else if (c.type == TYPE_END_ELEM) {
                depth--;
                if (depth == 0) break;
            }
        }
        return out;
    }

    int childCount() {
        return childChunkIndices().size();
    }

    String childTag(int childIndex) {
        List<Integer> idx = childChunkIndices();
        if (childIndex < 0 || childIndex >= idx.size()) return null;
        return pool.get(chunks.get(idx.get(childIndex)).start.name);
    }

    /** Index of the root end-element chunk (insertion point for new children). */
    private int rootEndChunkIndex() {
        int depth = 0;
        boolean seenRoot = false;
        for (int i = 0; i < chunks.size(); i++) {
            Chunk c = chunks.get(i);
            if (c.type == TYPE_START_ELEM) {
                if (!seenRoot) { seenRoot = true; depth = 1; } else depth++;
            } else if (c.type == TYPE_END_ELEM) {
                depth--;
                if (depth == 0) return i;
            }
        }
        return chunks.size();
    }

    // ---- attribute editing ---------------------------------------------------

    private void applyAttr(StartElement e, Attr attr) {
        int nameIdx = pool.findOrAdd(attr.name);
        AttrModel target = null;
        for (AttrModel m : e.attrs) {
            if (attr.name.equals(pool.get(m.name))) { target = m; break; }
        }
        if (target == null) {
            target = new AttrModel();
            target.ns = -1;
            target.name = nameIdx;
            e.attrs.add(target);
        }
        if (attr.stringValue != null) {
            int idx = pool.add(attr.stringValue);
            target.raw = idx;
            target.type = VALUE_TYPE_STRING;
            target.data = idx;
        } else {
            target.raw = -1;
            target.type = attr.type;
            target.data = attr.data;
        }
    }

    void setRootAttribute(Attr attr) {
        applyAttr(rootElement(), attr);
    }

    /** Read a root attribute's string value, or null. */
    String rootAttributeString(String name) {
        StartElement r = rootElement();
        if (r == null) return null;
        for (AttrModel m : r.attrs) {
            if (name.equals(pool.get(m.name))) {
                return m.raw >= 0 ? pool.get(m.raw)
                        : (m.type == VALUE_TYPE_STRING ? pool.get(m.data) : null);
            }
        }
        return null;
    }

    boolean setChildAttribute(int childIndex, Attr attr) {
        List<Integer> idx = childChunkIndices();
        if (childIndex < 0 || childIndex >= idx.size()) return false;
        applyAttr(chunks.get(idx.get(childIndex)).start, attr);
        return true;
    }

    /** Set an attribute on the first direct child with the given tag. */
    boolean setChildAttributeByTag(String tag, Attr attr) {
        List<Integer> idx = childChunkIndices();
        for (int i = 0; i < idx.size(); i++) {
            if (tag.equals(childTag(i))) {
                applyAttr(chunks.get(idx.get(i)).start, attr);
                return true;
            }
        }
        return false;
    }

    /**
     * Rewrite string values of every attribute with the given name, anywhere
     * in the document. Used when renaming the package: relative class names
     * (android:name=".MainActivity") must be expanded against the OLD package
     * first, otherwise the system would resolve them against the new package
     * and fail to find the template's classes; provider authorities must move
     * to the new package to avoid install conflicts between icon packs.
     */
    void transformStringAttributes(String attrName,
                                   java.util.function.Function<String, String> fn) {
        for (Chunk c : chunks) {
            if (c.start == null) continue;
            for (AttrModel m : c.start.attrs) {
                if (!attrName.equals(pool.get(m.name))) continue;
                String value = m.raw >= 0 ? pool.get(m.raw)
                        : (m.type == VALUE_TYPE_STRING ? pool.get(m.data) : null);
                if (value == null) continue;
                String changed = fn.apply(value);
                if (changed != null && !changed.equals(value)) {
                    int idx = pool.add(changed);
                    m.raw = idx;
                    m.type = VALUE_TYPE_STRING;
                    m.data = idx;
                }
            }
        }
    }

    // ---- child insertion / deletion -------------------------------------------

    /**
     * Append a child element to the root, cloning the placeholder child's
     * attribute layout (cloneChildIndex may be -1 / out of range for defaults).
     */
    void appendChild(String tag, List<Attr> attrs, int cloneChildIndex) {
        StartElement e = new StartElement();
        List<Integer> idx = childChunkIndices();
        if (cloneChildIndex >= 0 && cloneChildIndex < idx.size()) {
            StartElement proto = chunks.get(idx.get(cloneChildIndex)).start;
            e.attributeStart = proto.attributeStart;
            e.attributeSize = proto.attributeSize;
            e.line = proto.line + 2;
            e.ns = proto.ns;
        } else {
            e.line = 2;
            e.ns = -1;
        }
        e.comment = -1;
        e.name = pool.findOrAdd(tag);
        for (Attr a : attrs) applyAttr(e, a);

        int insertAt = rootEndChunkIndex();
        chunks.add(insertAt, new Chunk(e));
        chunks.add(insertAt + 1, new Chunk(TYPE_END_ELEM, endElementBytes(e)));
    }

    private byte[] endElementBytes(StartElement e) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(24);
        Bin.w16(o, TYPE_END_ELEM);
        Bin.w16(o, 16);
        Bin.w32(o, 24);
        Bin.w32(o, e.line);
        Bin.w32(o, -1); // comment
        Bin.w32(o, e.ns);
        Bin.w32(o, e.name);
        return o.toByteArray();
    }

    /** Delete the root's child at childIndex, including its whole subtree. */
    boolean deleteChild(int childIndex) {
        List<Integer> idx = childChunkIndices();
        if (childIndex < 0 || childIndex >= idx.size()) return false;
        int start = idx.get(childIndex);
        int depth = 0;
        int end = start;
        for (int i = start; i < chunks.size(); i++) {
            Chunk c = chunks.get(i);
            if (c.type == TYPE_START_ELEM) depth++;
            else if (c.type == TYPE_END_ELEM) {
                depth--;
                if (depth == 0) { end = i; break; }
            }
            end = i;
        }
        chunks.subList(start, end + 1).clear();
        return true;
    }

    byte[] toBytes() throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(pool.toBytes());
        for (Chunk c : chunks) {
            body.write(c.start != null ? c.start.toBytes() : c.raw);
        }
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        Bin.w16(o, TYPE_XML);
        Bin.w16(o, 8);
        Bin.w32(o, 8 + body.size());
        o.write(body.toByteArray());
        return o.toByteArray();
    }
}
