package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Pure-logic checks for {@link CopyTextViaLensHook}: no Android framework needed. */
public class CopyTextViaLensHookTest {

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void featureIsOffUntilItIsWired() {
        assertFalse(CopyTextViaLensHook.featureFlagValue());
    }

    @Test
    public void rowGoesAtTheEndAndTheOriginalIsUntouched() {
        CharSequence[] original = {"Share", "Save video"};
        CharSequence[] extended = CopyTextViaLensHook.appendRow(original, CopyTextViaLensHook.ROW_LABEL);
        assertArrayEquals(new CharSequence[]{"Share", "Save video", CopyTextViaLensHook.ROW_LABEL}, extended);
        assertArrayEquals(new CharSequence[]{"Share", "Save video"}, original);
    }

    @Test
    public void rowIsNotAddedTwice() {
        CharSequence[] once = CopyTextViaLensHook.appendRow(new CharSequence[]{"Share"}, CopyTextViaLensHook.ROW_LABEL);
        assertSame(once, CopyTextViaLensHook.appendRow(once, CopyTextViaLensHook.ROW_LABEL));
    }

    @Test
    public void blankLabelOrNoMenuLeavesItAlone() {
        CharSequence[] menu = {"Share"};
        assertSame(menu, CopyTextViaLensHook.appendRow(menu, ""));
        assertSame(menu, CopyTextViaLensHook.appendRow(menu, "   "));
        assertSame(menu, CopyTextViaLensHook.appendRow(menu, null));
        assertNull(CopyTextViaLensHook.appendRow(null, CopyTextViaLensHook.ROW_LABEL));
    }

    @Test
    public void tappedRowIsMatchedByContentNotByInstance() {
        // Instagram re-creates the label, often as a styled builder: same text, other object.
        CharSequence styled = new StringBuilder(CopyTextViaLensHook.ROW_LABEL);
        assertTrue(CopyTextViaLensHook.isTappedRow(new Object[]{"Share", styled}, CopyTextViaLensHook.ROW_LABEL));
        assertFalse(CopyTextViaLensHook.isTappedRow(new Object[]{"Share", new StringBuilder("Copy")}, CopyTextViaLensHook.ROW_LABEL));
        assertFalse(CopyTextViaLensHook.isTappedRow(new Object[]{null, 3}, CopyTextViaLensHook.ROW_LABEL));
        assertFalse(CopyTextViaLensHook.isTappedRow(null, CopyTextViaLensHook.ROW_LABEL));
    }

    @Test
    public void authorityComesFromTheFileProviderWithoutTheProfileSuffix() {
        List<CopyTextViaLensHook.Provider> providers = Arrays.asList(
                new CopyTextViaLensHook.Provider("com.instagram.android", "com.instagram.android.other"),
                new CopyTextViaLensHook.Provider(CopyTextViaLensHook.FILE_PROVIDER, "com.instagram.android.fileprovider;1"),
                new CopyTextViaLensHook.Provider(CopyTextViaLensHook.FILE_PROVIDER, "com.instagram.android.fileprovider.work;2"));
        assertEquals("com.instagram.android.fileprovider", CopyTextViaLensHook.pickAuthority(providers));
    }

    @Test
    public void authorityIsNullWhenNoFileProviderIsDeclared() {
        assertNull(CopyTextViaLensHook.pickAuthority(null));
        assertNull(CopyTextViaLensHook.pickAuthority(Collections.emptyList()));
        assertNull(CopyTextViaLensHook.pickAuthority(Collections.singletonList(
                new CopyTextViaLensHook.Provider("com.instagram.android", "com.instagram.android.other"))));
        assertNull(CopyTextViaLensHook.pickAuthority(Collections.singletonList(
                new CopyTextViaLensHook.Provider(CopyTextViaLensHook.FILE_PROVIDER, " ; "))));
    }

    @Test
    public void uriPointsAtTheCacheFolderTheProviderShares() {
        assertEquals("content://com.instagram.android.fileprovider/cache/eclipse2-text/screen-42.jpg",
                CopyTextViaLensHook.cacheUri("com.instagram.android.fileprovider",
                        CopyTextViaLensHook.fileName(42)));
    }

    @Test
    public void fileNameIsAUniqueJpeg() {
        assertEquals("screen-1234.jpg", CopyTextViaLensHook.fileName(1234));
        assertTrue(CopyTextViaLensHook.fileName(1).endsWith(".jpg"));
        assertFalse(CopyTextViaLensHook.fileName(1).equals(CopyTextViaLensHook.fileName(2)));
    }

    @Test
    public void pruneLeavesNothingOldBehind() throws Exception {
        File folder = temporary.newFolder(CopyTextViaLensHook.CACHE_FOLDER);
        File first = new File(folder, CopyTextViaLensHook.fileName(1));
        File second = new File(folder, CopyTextViaLensHook.fileName(2));
        assertTrue(first.createNewFile());
        assertTrue(second.createNewFile());
        assertEquals(2, CopyTextViaLensHook.prune(folder));
        List<String> left = new ArrayList<>();
        File[] files = folder.listFiles();
        if (files != null) for (File file : files) left.add(file.getName());
        assertTrue(left.isEmpty());
    }

    @Test
    public void pruneToleratesAMissingFolder() {
        assertEquals(0, CopyTextViaLensHook.prune(null));
        assertEquals(0, CopyTextViaLensHook.prune(new File(temporary.getRoot(), "never-created")));
    }
}
