package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;

public class HdrUploadsHookTest {

    @Test
    public void keepsInstagramAnswerWhenSwitchIsOff() {
        assertEquals(0, HdrUploadsHook.ultraHdrAnswer(0, 34, false));
        assertEquals(1, HdrUploadsHook.ultraHdrAnswer(1, 34, false));
    }

    @Test
    public void answersYesOnAndroid14AndNewerWhenSwitchIsOn() {
        assertEquals(1, HdrUploadsHook.ultraHdrAnswer(0, 34, true));
        assertEquals(1, HdrUploadsHook.ultraHdrAnswer(0, 35, true));
    }

    @Test
    public void leavesOlderPhonesAndAnAlreadyYesAlone() {
        assertEquals(0, HdrUploadsHook.ultraHdrAnswer(0, 33, true));
        assertEquals(1, HdrUploadsHook.ultraHdrAnswer(1, 33, true));
    }

    @Test
    public void colorGainmapFlagFollowsTheSameRule() {
        assertEquals(1, HdrUploadsHook.colorGainmapAnswer(0, 34, true));
        assertEquals(0, HdrUploadsHook.colorGainmapAnswer(0, 33, true));
        assertEquals(0, HdrUploadsHook.colorGainmapAnswer(0, 34, false));
        assertEquals(1, HdrUploadsHook.colorGainmapAnswer(1, 34, true));
    }

    @Test
    public void switchFollowsTheFeatureFlag() {
        boolean before = FeatureFlags.keepHdrUploads;
        try {
            FeatureFlags.keepHdrUploads = false;
            assertFalse(HdrUploadsHook.featureFlagValue());
            FeatureFlags.keepHdrUploads = true;
            assertTrue(HdrUploadsHook.featureFlagValue());
        } finally {
            FeatureFlags.keepHdrUploads = before;
        }
    }

    @Test
    public void libraryTypesAreNotGainMapFlags() {
        assertTrue(HdrUploadsHook.isFrameworkType("android.view.Window"));
        assertTrue(HdrUploadsHook.isFrameworkType("java.util.Iterator"));
        assertTrue(HdrUploadsHook.isFrameworkType("com.facebook.common.executors.CallerThreadExecutor"));
        assertTrue(HdrUploadsHook.isFrameworkType(null));
        assertFalse(HdrUploadsHook.isFrameworkType("com.instagram.api.schemas.MediaConfig"));
        assertFalse(HdrUploadsHook.isFrameworkType("LX/0C6V;"));
    }
}
