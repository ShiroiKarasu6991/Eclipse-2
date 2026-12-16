package io.github.somilkhan.instaeclipse2.mods.ui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;

import org.junit.Test;

/**
 * Tagged notes tray: the {@code kotlin.Unit} singleton is fetched lazily after a
 * DexKit match (from the matched method's return type when it is Unit), and a
 * missing Unit must degrade to "skip tagged tray" instead of throwing — the old
 * fetch-before-query aborted the whole installTaggedTray on such variants.
 */
public class HideNotesTrayHookTest {

    @Test public void unitLookupNeverThrows() {
        // Any of these may legitimately answer null on a classpath without
        // kotlin.Unit; the contract is that nothing throws.
        HideNotesTrayHook.unitInstanceFor(null);
        HideNotesTrayHook.unitInstanceFor(String.class);
        HideNotesTrayHook.unitInstanceFor(void.class);
    }

    @Test public void unitInstanceResolvesSingletonWhenUnitClassPresent() throws Exception {
        Class<?> unitClass;
        try {
            unitClass = Class.forName("kotlin.Unit");
        } catch (Throwable t) {
            return; // no kotlin.Unit on this test classpath: never-throws case above covers it
        }
        Object instance = HideNotesTrayHook.unitInstanceFor(unitClass);
        assertNotNull(instance);
        assertSame("the matched method's own Unit class yields its INSTANCE singleton",
                unitClass.getField("INSTANCE").get(null), instance);
        assertSame(instance, HideNotesTrayHook.unitInstanceFor(unitClass));
    }
}
