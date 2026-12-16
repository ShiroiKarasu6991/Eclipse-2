package io.github.somilkhan.instaeclipse2.utils.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.luckypray.dexkit.query.FindClass;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.ClassMatcher;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import io.github.somilkhan.instaeclipse2.Xposed.Module;

/**
 * Cold-process dedupe: results resolved earlier in the same process must be readable
 * while the persisted cache is still cold (mid-sweep), so a repeated query inside one
 * sweep does not re-scan the APK. {@link DexKitQueryCache#load} consults this map before
 * the validity-gated prefs.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class DexKitQueryCacheMemoryTest {

    private static final String KEY = "q_fm_aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    @Before public void reset() {
        Module.moduleSourceDir = null;
        DexKitCache.clearCache();
    }

    @After public void cleanup() {
        DexKitCache.clearCache();
        Module.moduleSourceDir = null;
    }

    @Test public void rememberedResultSurvivesTheColdValidityGate() {
        Context context = ApplicationProvider.getApplicationContext();
        // An unknown IG build: no seed, cache invalid — the mid-sweep state.
        DexKitCache.init(context, "999999999");
        assertFalse(DexKitCache.isCacheValid());

        DexKitQueryCache.remember(KEY, "Lcom/example/A;.m()V");
        assertEquals("Lcom/example/A;.m()V", DexKitQueryCache.recall(KEY));
    }

    @Test public void unknownKeyRecallsNull() {
        assertNull(DexKitQueryCache.recall("q_fm_never-resolved"));
        DexKitQueryCache.remember(null, "x");
        assertNull(DexKitQueryCache.recall(null));
    }

    /** GitHub #85: a failed bridge must degrade to empty results, never an NPE per hook. */
    @Test public void missingBridgeDegradesToEmptyResults() {
        assertTrue(DexKitQueryCache.findMethod(null,
                FindMethod.create().matcher(MethodMatcher.create())).isEmpty());
        assertTrue(DexKitQueryCache.findClass(null,
                FindClass.create().matcher(ClassMatcher.create())).isEmpty());
    }
}
