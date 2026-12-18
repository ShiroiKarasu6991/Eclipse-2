package io.github.somilkhan.instaeclipse2.mods.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Pure decisions of the refresh rate hook: which display mode a window should ask for, with and
 * without a 60 / 90 / 120 Hz cap. No Android display involved.
 */
public class RefreshRateHookTest {

    private static RefreshRateHook.Mode mode(int id, int width, int height, float hertz) {
        return new RefreshRateHook.Mode(id, width, height, hertz);
    }

    /** A 1080x2400 panel with 60, 90 and 120 Hz modes, ids 1, 2, 3; the current one is 60. */
    private static RefreshRateHook.Mode[] panel() {
        return new RefreshRateHook.Mode[]{
                mode(1, 1080, 2400, 60f),
                mode(2, 1080, 2400, 90f),
                mode(3, 1080, 2400, 120f),
        };
    }

    @Test public void noModesMeansNoPreference() {
        assertEquals(0, RefreshRateHook.bestModeId(1, null, 0f));
    }

    @Test public void unknownCurrentModeMeansNoPreference() {
        assertEquals(0, RefreshRateHook.bestModeId(99, panel(), 0f));
    }

    @Test public void withoutACapTheFastestModeWins() {
        assertEquals(3, RefreshRateHook.bestModeId(1, panel(), 0f));
        assertEquals("already fastest: the same mode stays", 3, RefreshRateHook.bestModeId(3, panel(), 0f));
        assertEquals("a negative cap is no cap", 3, RefreshRateHook.bestModeId(1, panel(), -1f));
    }

    @Test public void aCapPicksTheFastestModeUnderIt() {
        assertEquals(2, RefreshRateHook.bestModeId(3, panel(), 90f));
        assertEquals(1, RefreshRateHook.bestModeId(3, panel(), 60f));
        assertEquals(3, RefreshRateHook.bestModeId(1, panel(), 120f));
        assertEquals("a cap between modes takes the lower one", 2, RefreshRateHook.bestModeId(1, panel(), 100f));
    }

    @Test public void aCapBelowEveryModeKeepsTheCurrentOne() {
        assertEquals(1, RefreshRateHook.bestModeId(1, panel(), 30f));
    }

    @Test public void modesOfAnotherResolutionAreIgnored() {
        RefreshRateHook.Mode[] modes = {
                mode(1, 1080, 2400, 60f),
                mode(2, 720, 1600, 120f),
                mode(3, 1080, 2401, 120f),
        };
        assertEquals("only same width and height count", 1, RefreshRateHook.bestModeId(1, modes, 0f));
    }

    @Test public void theFirstOfEqualRatesWins() {
        RefreshRateHook.Mode[] modes = {
                mode(7, 1080, 2400, 120f),
                mode(8, 1080, 2400, 120f),
        };
        assertEquals(7, RefreshRateHook.bestModeId(7, modes, 0f));
    }

    @Test public void reportedRatesWithinSlackCountAsEqual() {
        RefreshRateHook.Mode[] modes = {
                mode(1, 1080, 2400, 59.94f),
                mode(2, 1080, 2400, 90.0f),
                mode(3, 1080, 2400, 119.88f),
        };
        assertEquals("119.88 is a 120 Hz mode", 3, RefreshRateHook.bestModeId(1, modes, 0f));
        assertEquals("119.88 is over a 120 cap by nothing", 3, RefreshRateHook.bestModeId(1, modes, 120f));
        assertEquals(2, RefreshRateHook.bestModeId(1, modes, 90f));
    }

    @Test public void nullEntriesInTheModeListAreSkipped() {
        RefreshRateHook.Mode[] modes = {null, mode(1, 1080, 2400, 60f), null, mode(3, 1080, 2400, 120f)};
        assertEquals(3, RefreshRateHook.bestModeId(1, modes, 0f));
    }
}
