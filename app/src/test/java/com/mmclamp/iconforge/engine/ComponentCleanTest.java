package com.mmclamp.iconforge.engine;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ComponentCleanTest {

    @Test
    public void keepsValidComponent() {
        assertEquals("ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}",
                PackExporter.cleanComponent(
                        "ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}"));
    }

    @Test
    public void stripsIllegalCharacters() {
        assertEquals("ComponentInfo{com.example.app/com.example.app.MainActivity}",
                PackExporter.cleanComponent(
                        " ComponentInfo{ com.example.app / com.example.app.MainActivity } "));
        assertEquals("ComponentInfo{com.example/com.example.Outer$Inner}",
                PackExporter.cleanComponent("ComponentInfo{com.example/com.example.Outer$Inner}"));
    }

    @Test
    public void dollarAndUnderscoreSurvive() {
        assertEquals("ComponentInfo{a_b.c/a_b.c.Outer$Inner}",
                PackExporter.cleanComponent("ComponentInfo{a_b.c/a_b.c.Outer$Inner}"));
    }

    @Test
    public void nullAndEmpty() {
        assertEquals("", PackExporter.cleanComponent(null));
        assertEquals("", PackExporter.cleanComponent(""));
        assertEquals("", PackExporter.cleanComponent("  \"'<>"));
    }
}
