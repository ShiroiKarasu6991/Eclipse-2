package io.github.somilkhan.instaeclipse2.mods.feed;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Following-only feed cached-miss TTL: a "builder not found" miss must expire after
 * 24h instead of disabling the feature for the life of the cache. The runtime-signal
 * emit case lives in {@code FollowingOnlyFeedSignalTest} (Robolectric): the first-hit
 * log goes through {@code ModuleLog}/{@code Logging}, whose static init needs real
 * Android classes ({@code Uri.parse}) that plain unit tests do not mock.
 */
public class FollowingOnlyFeedHookTest {

    private static final long NOW = 1_700_000_000_000L;

    @Test public void freshStampedMissIsTrustedWithinTtl() {
        String marker = FollowingOnlyFeedHook.missingMarker(NOW);
        assertTrue(FollowingOnlyFeedHook.isMissingMarker(marker));
        assertTrue("just-stamped miss skips discovery",
                FollowingOnlyFeedHook.missingStillFresh(marker, NOW));
        assertTrue("miss just inside the TTL is still fresh",
                FollowingOnlyFeedHook.missingStillFresh(marker, NOW + FollowingOnlyFeedHook.MISSING_TTL_MS));
    }

    @Test public void stampedMissExpiresAfterTtl() {
        String marker = FollowingOnlyFeedHook.missingMarker(NOW);
        assertFalse("miss older than 24h re-runs discovery",
                FollowingOnlyFeedHook.missingStillFresh(marker, NOW + FollowingOnlyFeedHook.MISSING_TTL_MS + 1));
    }

    @Test public void legacyUnstampedMissIsNeverFresh() {
        // Pre-fix builds wrote a bare "missing" with no timestamp: treating it as
        // expired retries discovery once, so an already-poisoned cache recovers.
        assertTrue(FollowingOnlyFeedHook.isMissingMarker("missing"));
        assertFalse(FollowingOnlyFeedHook.missingStillFresh("missing", NOW));
    }

    @Test public void malformedOrForeignValuesAreNotFreshMisses() {
        assertFalse(FollowingOnlyFeedHook.missingStillFresh("missing@", NOW));
        assertFalse(FollowingOnlyFeedHook.missingStillFresh("missing@notanumber", NOW));
        assertFalse(FollowingOnlyFeedHook.missingStillFresh("missing@0", NOW));
        assertFalse(FollowingOnlyFeedHook.missingStillFresh(null, NOW));
        assertFalse(FollowingOnlyFeedHook.isMissingMarker(null));
        assertFalse(FollowingOnlyFeedHook.isMissingMarker(""));
        assertFalse(FollowingOnlyFeedHook.isMissingMarker("com.instagram.Foo.A01"));
    }
}
