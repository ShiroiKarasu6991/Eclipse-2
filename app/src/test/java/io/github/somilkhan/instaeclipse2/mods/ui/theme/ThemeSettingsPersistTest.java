package io.github.somilkhan.instaeclipse2.mods.ui.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pure half of #82: what the customizer stores after an edit. A picked colour must store
 * preset id 0 so the resolver reads the palette JSON; storing the old preset id is what made
 * the reload after leaving the screen silently revert the pick. The JSON round-trip itself
 * needs Robolectric (org.json) and is covered by ThemeCustomizerPersistTest.
 */
public class ThemeSettingsPersistTest {

    @Test
    public void customColorStoresZeroSoThePaletteJsonBranchIsUsed() {
        int storedId = ThemeSettingsHelper.presetIdToStore(true, 1);

        assertEquals(ThemeSettingsHelper.CUSTOM_PRESET_ID, storedId);
        assertTrue(ThemeSettingsHelper.isCustomMode(storedId));
    }

    @Test
    public void presetSelectionStoresThePresetId() {
        int storedId = ThemeSettingsHelper.presetIdToStore(false, 7);

        assertEquals(7, storedId);
        assertFalse(ThemeSettingsHelper.isCustomMode(storedId));
    }
}
