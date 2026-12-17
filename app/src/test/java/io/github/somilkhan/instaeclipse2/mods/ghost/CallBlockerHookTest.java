package io.github.somilkhan.instaeclipse2.mods.ghost;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Test;

import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;

/** Call blocker's answers, on call text shaped the way Instagram's call object writes it. */
public class CallBlockerHookTest {

    @After
    public void end() {
        CallBlockerHook.forgetDeclines();
    }

    private static Object call(String state, String id, String name) {
        String text = text(state, id, name, null);
        return new Object() {
            @Override
            public String toString() {
                return text;
            }
        };
    }

    private static String text(String state, String id, String name, String key) {
        return "RtcCallConnectionEntity(state=" + state + ", recipientUserId=1, threadId=2, callerId=" + id
                + ", callerName=" + name + ", displayUri=https://x/y.jpg, isAudioCall=true"
                + (key == null ? "" : ", callKey=" + key) + ")";
    }

    @Test
    public void everyoneRings() {
        assertFalse(CallBlockerHook.drops(CallBlockerHook.Mode.EVERYONE,
                text("Incoming", "42", "someone", null), CallBlockerHook.accounts("")));
    }

    @Test
    public void nobodyStopsEveryRingingCall() {
        assertTrue(CallBlockerHook.drops(CallBlockerHook.Mode.NOBODY,
                text("Incoming", "42", "someone", null), CallBlockerHook.accounts("")));
    }

    @Test
    public void onlyTheListRings() {
        List<String> list = CallBlockerHook.accounts("@Friend\nsecond");
        assertFalse("capitals and the @ don't matter",
                CallBlockerHook.drops(CallBlockerHook.Mode.ONLY_LIST, text("Incoming", "42", "friend", null), list));
        assertFalse(CallBlockerHook.drops(CallBlockerHook.Mode.ONLY_LIST, text("Incoming", "43", "Second", null), list));
        assertTrue("anyone else doesn't ring",
                CallBlockerHook.drops(CallBlockerHook.Mode.ONLY_LIST, text("Incoming", "44", "stranger", null), list));
    }

    @Test
    public void everyoneButTheListRings() {
        List<String> list = CallBlockerHook.accounts("pest");
        assertTrue(CallBlockerHook.drops(CallBlockerHook.Mode.EXCEPT_LIST, text("Incoming", "42", "PEST", null), list));
        assertFalse(CallBlockerHook.drops(CallBlockerHook.Mode.EXCEPT_LIST, text("Incoming", "43", "friend", null), list));
    }

    @Test
    public void aNumericIdOnTheListCounts() {
        assertTrue(CallBlockerHook.drops(CallBlockerHook.Mode.EXCEPT_LIST,
                text("Incoming", "1234567", "whoever", null), CallBlockerHook.accounts("1234567")));
    }

    @Test
    public void aNameWithSpacesReadsWhole() {
        assertTrue(CallBlockerHook.drops(CallBlockerHook.Mode.EXCEPT_LIST,
                text("Incoming", "42", "Jo Smith", null), CallBlockerHook.accounts("Jo Smith")));
    }

    @Test
    public void anEndedCallIsNotRinging() {
        assertFalse(CallBlockerHook.ringing(text("Ended", "42", "someone", null)));
        assertFalse(CallBlockerHook.ringing(text("Missed", "42", "someone", null)));
        assertFalse(CallBlockerHook.ringing(text("IncomingTransfer", "42", "someone", null)));
        assertTrue(CallBlockerHook.ringing(text("Incoming", "42", "someone", null)));
    }

    @Test
    public void otherCallKindsAreNotRinging() {
        assertFalse(CallBlockerHook.ringing("EndCallConnectionEntity(state=Incoming, reason=x)"));
        assertFalse(CallBlockerHook.ringing(null));
    }

    @Test
    public void aCallerThatCantBeReadRings() {
        List<String> list = CallBlockerHook.accounts("friend");
        assertFalse(CallBlockerHook.drops(CallBlockerHook.Mode.ONLY_LIST, text("Incoming", "null", "null", null), list));
        assertFalse(CallBlockerHook.drops(CallBlockerHook.Mode.EXCEPT_LIST, text("Incoming", "null", "null", null), list));
    }

    @Test
    public void anEmptyListStillMeansTheChoice() {
        assertTrue("only your list, and it's empty", CallBlockerHook.drops(CallBlockerHook.Mode.ONLY_LIST,
                text("Incoming", "42", "someone", null), CallBlockerHook.accounts("")));
        assertFalse(CallBlockerHook.drops(CallBlockerHook.Mode.EXCEPT_LIST,
                text("Incoming", "42", "someone", null), CallBlockerHook.accounts("")));
    }

    @Test
    public void anUnknownModeRings() {
        assertFalse(CallBlockerHook.drops(null, text("Incoming", "42", "someone", null), CallBlockerHook.accounts("")));
    }

    @Test
    public void dropChangesNothingWhileTheFeatureIsOff() {
        boolean before = FeatureFlags.callBlocker;
        FeatureFlags.callBlocker = false;
        try {
            assertFalse(CallBlockerHook.featureFlagValue());
            assertFalse(CallBlockerHook.drop(call("Incoming", "42", "someone")));
            assertFalse(CallBlockerHook.drop(null));
            assertFalse(CallBlockerHook.drop("not a call"));
        } finally {
            FeatureFlags.callBlocker = before;
        }
    }

    @Test
    public void betweenReadsNothingForMissingOrNull() {
        assertNull(CallBlockerHook.between("a=1", "b=", ","));
        assertNull(CallBlockerHook.between("a=null, b", "a=", ","));
        assertNull(CallBlockerHook.between(null, "a=", ","));
        assertEquals("1", CallBlockerHook.between("a=1, b", "a=", ","));
    }

    @Test
    public void theListDropsTheAtCapitalsAndDuplicates() {
        assertEquals(Arrays.asList("friend", "123", "second"),
                CallBlockerHook.accounts("@Friend, 123\nSECOND,friend,,@"));
        assertTrue(CallBlockerHook.accounts(null).isEmpty());
        assertTrue(CallBlockerHook.accounts(" , \n ").isEmpty());
    }

    @Test
    public void aCallIsToldApartByItsCallKey() {
        String first = text("Incoming", "42", "someone", "RtcCallKey(callKey=a)");
        String renamed = text("Incoming", "42", "someone else", "RtcCallKey(callKey=a)");
        String next = text("Incoming", "42", "someone", "RtcCallKey(callKey=b)");
        assertEquals(CallBlockerHook.callKey(first), CallBlockerHook.callKey(renamed));
        assertNotEquals(CallBlockerHook.callKey(first), CallBlockerHook.callKey(next));
        assertEquals("without one, the whole text", "x(state=Incoming)", CallBlockerHook.callKey("x(state=Incoming)"));
    }

    @Test
    public void aCallIsDeclinedOnceAMinute() {
        assertTrue(CallBlockerHook.claimDecline("k1", 1_000L));
        assertFalse("the same call rung twice", CallBlockerHook.claimDecline("k1", 2_000L));
        assertTrue("another call", CallBlockerHook.claimDecline("k2", 2_000L));
        assertFalse(CallBlockerHook.claimDecline("k1", 1_000L + CallBlockerHook.SAME_CALL_MS - 1));
        assertTrue("the same call after a minute", CallBlockerHook.claimDecline("k1", 1_000L + CallBlockerHook.SAME_CALL_MS));
    }

    @Test
    public void aFailedDeclineCanBeTriedAgain() {
        assertTrue(CallBlockerHook.claimDecline("k", 1_000L));
        CallBlockerHook.releaseDecline("k");
        assertTrue(CallBlockerHook.claimDecline("k", 1_001L));
    }

    @Test
    public void aDeclineWithoutACallOrContextDoesNothing() {
        CallBlockerHook.decline(null, null, text("Incoming", "42", "someone", "k"), 1_000L);
        assertTrue("no claim was taken", CallBlockerHook.claimDecline(
                CallBlockerHook.callKey(text("Incoming", "42", "someone", "k")), 1_000L));
    }
}
