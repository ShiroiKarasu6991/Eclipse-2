package io.github.somilkhan.instaeclipse2.mods.ui.theme;

import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;

/**
 * Pure helpers for resolving the effective palette from a preset id / custom JSON pair.
 * Preset id 0 means "use the custom JSON palette"; any other id looks up a built-in preset.
 */
public final class ThemeSettingsHelper {

    public static final int CUSTOM_PRESET_ID = 0;

    private ThemeSettingsHelper() {}

    public static boolean isCustomMode(int presetId) {
        return presetId == CUSTOM_PRESET_ID;
    }

    /**
     * The preset id to store for the current editor state: 0 while the custom palette is being
     * edited, otherwise the selected preset. Storing 0 is what keeps a picked colour alive after
     * the screen reloads; a stale preset id would resolve back to the preset and drop the pick.
     */
    public static int presetIdToStore(boolean customMode, int selectedPresetId) {
        return customMode ? CUSTOM_PRESET_ID : selectedPresetId;
    }

    public static IgThemePalette resolveEffectivePalette() {
        return resolveEffectivePalette(FeatureFlags.themePresetId, FeatureFlags.themePaletteJson);
    }

    public static IgThemePalette resolveEffectivePalette(int presetId, String paletteJson) {
        if (presetId > 0) return ThemePresets.getById(presetId).palette.copy();
        return IgThemePalette.fromJson(paletteJson);
    }
}
