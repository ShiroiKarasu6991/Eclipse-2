package io.github.somilkhan.instaeclipse2.mods.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;

/**
 * Following-only feed runtime signal: when a feed request is actually forced or
 * appended, {@code noteRuntimeHit} must move health from INSTALLED to
 * RUNTIME_OBSERVED (install alone must not claim the feature ran). Robolectric
 * because the first-hit line goes through ModuleLog/Logging static init.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class FollowingOnlyFeedSignalTest {

    private static AtomicBoolean firstHitLogged;

    @Before public void resetFirstHitLog() throws Exception {
        Field f = FollowingOnlyFeedHook.class.getDeclaredField("RUNTIME_HIT_LOGGED");
        f.setAccessible(true);
        firstHitLogged = (AtomicBoolean) f.get(null);
        firstHitLogged.set(false);
    }

    @Test public void runtimeHitEmitsRuntimeObservedSignal() {
        FeatureStatusTracker.setEnabled("FollowingOnlyFeed", 0);
        FeatureStatusTracker.setHooked("FollowingOnlyFeed");
        assertEquals(FeatureStatusTracker.HealthState.INSTALLED,
                FeatureStatusTracker.getHealthState("FollowingOnlyFeed"));

        FollowingOnlyFeedHook.noteRuntimeHit("forced");

        assertEquals(FeatureStatusTracker.HealthState.RUNTIME_OBSERVED,
                FeatureStatusTracker.getHealthState("FollowingOnlyFeed"));
        assertTrue("first hit of the process is logged exactly once",
                firstHitLogged.get());
    }
}
