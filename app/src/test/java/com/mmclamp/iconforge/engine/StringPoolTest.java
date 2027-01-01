package com.mmclamp.iconforge.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class StringPoolTest {

    @Test
    public void asciiPoolRoundTripsAsUtf8() throws Exception {
        StringPool pool = new StringPool();
        pool.add("app_name");
        pool.add("res/drawable-nodpi/weixin.png");
        pool.add("");
        byte[] bytes = pool.toBytes();
        // UTF-8 flag set for pure-ASCII pools.
        assertTrue((Bin.u32(bytes, 16) & 0x100) != 0);
        assertEquals(0, bytes.length % 4);

        StringPool back = StringPool.parse(bytes, 0);
        assertEquals(Arrays.asList("app_name", "res/drawable-nodpi/weixin.png", ""),
                back.strings);
    }

    @Test
    public void nonAsciiPoolSwitchesToUtf16AndRoundTrips() throws Exception {
        StringPool pool = new StringPool();
        pool.add("微信");
        pool.add("IconForge 图标工坊 🎨");
        pool.add("plain");
        byte[] bytes = pool.toBytes();
        // Whole pool must switch to UTF-16LE once any string is non-ASCII.
        assertEquals(0, Bin.u32(bytes, 16) & 0x100);

        StringPool back = StringPool.parse(bytes, 0);
        assertEquals(pool.strings, back.strings);
    }

    @Test
    public void longStringsRoundTrip() throws Exception {
        char[] chars = new char[300];
        Arrays.fill(chars, 'a');
        String longAscii = new String(chars);
        char[] han = new char[200];
        Arrays.fill(han, '汉');
        String longHan = new String(han);

        StringPool pool = new StringPool();
        pool.add(longAscii);
        pool.add(longHan);
        StringPool back = StringPool.parse(pool.toBytes(), 0);
        assertEquals(longAscii, back.get(0));
        assertEquals(longHan, back.get(1));
    }

    @Test
    public void appendDoesNotDedupeButFindOrAddDoes() throws Exception {
        StringPool pool = new StringPool();
        int a = pool.add("same");
        int b = pool.add("same");
        assertTrue(a != b);
        assertEquals(a, pool.findOrAdd("same"));
        List<String> back = StringPool.parse(pool.toBytes(), 0).strings;
        assertEquals(2, back.size());
    }

    @Test
    public void setReplacesInPlace() throws Exception {
        StringPool pool = new StringPool();
        pool.add("old");
        pool.set(0, "新值");
        assertEquals("新值", StringPool.parse(pool.toBytes(), 0).get(0));
    }
}
