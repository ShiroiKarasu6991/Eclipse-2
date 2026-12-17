package io.github.somilkhan.instaeclipse2.mods.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pure decisions of the stop-tab-swipe hook: what a pager touch check reports, when a sweep
 * gates the main tab pager, and when a gated pager is handed back. No Android views involved.
 */
public class StopTabSwipeHookTest {

    @Test public void inputKeepsThePagerAnswerForOtherLists() {
        assertTrue(StopTabSwipeHook.input(1, false, true));
        assertTrue(StopTabSwipeHook.input(1, false, false));
    }

    @Test public void inputVetoesOnlyTheMainTabsWhileOn() {
        assertFalse(StopTabSwipeHook.input(1, true, true));
        assertTrue("switch off: the main tabs swipe as Instagram intends",
                StopTabSwipeHook.input(1, true, false));
    }

    @Test public void inputNeverEnablesWhatThePagerAlreadyRefused() {
        assertFalse(StopTabSwipeHook.input(0, false, false));
        assertFalse(StopTabSwipeHook.input(0, true, true));
    }

    @Test public void gateNeedsTheSwitchAndAResolvedPager() {
        assertTrue(StopTabSwipeHook.shouldGate(true, 42));
        assertFalse("switch off: leave the pager alone", StopTabSwipeHook.shouldGate(false, 42));
        assertFalse("unresolved id: nothing to gate", StopTabSwipeHook.shouldGate(true, 0));
    }

    @Test public void restoreOnlyWhenTurningOffSomethingGated() {
        assertTrue(StopTabSwipeHook.shouldRestore(false, true));
        assertFalse("still on: keep gating", StopTabSwipeHook.shouldRestore(true, true));
        assertFalse("nothing gated: nothing to restore", StopTabSwipeHook.shouldRestore(false, false));
    }
}
