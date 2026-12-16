package io.github.somilkhan.instaeclipse2.ui.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.widget.EditText;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import io.github.somilkhan.instaeclipse2.R;
import io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemePalette;

/**
 * Regression guard for #82: a confirmed colour pick or preset tap must be committed right away.
 * Leaving the screen runs onResume(), which reloads the cache, so a staged-only change used to
 * silently revert. Each test edits the real widgets and then reads the persisted cache.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ThemeCustomizerPersistTest {

    private static final String CACHE = "instaeclipse_cache";

    private SharedPreferences cache;

    @Before
    public void setUp() {
        Context ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext();
        cache = ctx.getSharedPreferences(CACHE, Context.MODE_PRIVATE);
        cache.edit().clear().commit();
    }

    @Test
    public void presetTapCommitsImmediately() {
        // Light mode is the default: the gallery edits themeLightPresetId.
        cache.edit().putInt("themeLightPresetId", 131).commit();
        ActivityController<ThemeCustomizerActivity> controller =
                Robolectric.buildActivity(ThemeCustomizerActivity.class).setup();
        ThemeCustomizerActivity activity = controller.get();

        clickBoundItem(activity.findViewById(R.id.theme_preset_list), 1);

        int stored = cache.getInt("themeLightPresetId", -1);
        assertNotEquals("a preset tap must persist the new id", 131, stored);
        assertTrue(stored > 0);
        controller.pause().stop().destroy();
    }

    @Test
    @Config(qualifiers = "+night")
    public void pickedColorSurvivesLeaveAndReturn() {
        cache.edit().putBoolean("customThemeEnabled", true).putInt("themePresetId", 1).commit();
        ActivityController<ThemeCustomizerActivity> controller =
                Robolectric.buildActivity(ThemeCustomizerActivity.class).setup();
        ThemeCustomizerActivity activity = controller.get();

        RecyclerView slots = activity.findViewById(R.id.theme_color_slots);
        RecyclerView.Adapter<?> adapter = slots.getAdapter();
        assertNotNull(adapter);
        RecyclerView.ViewHolder row = createAndBind(adapter, slots, 0);
        row.itemView.performClick(); // opens the picker for the background slot
        activity.getSupportFragmentManager().executePendingTransactions();

        AdvancedColorPickerDialog picker = (AdvancedColorPickerDialog)
                activity.getSupportFragmentManager().findFragmentByTag("colorPicker");
        assertNotNull(picker);
        Dialog dialog = picker.getDialog();
        assertNotNull(dialog);
        ((EditText) dialog.findViewById(R.id.color_hex_input)).setText("#FF123456");
        shadowOf(Looper.getMainLooper()).idle();
        ((androidx.appcompat.app.AlertDialog) dialog)
                .getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals("a custom colour switches to the custom palette", 0,
                cache.getInt("themePresetId", -1));
        assertEquals(0xFF123456,
                IgThemePalette.fromJson(cache.getString("themePaletteJson", "")).background);

        // Leaving and coming back reloads from the cache: the pick must not revert.
        controller.pause().resume();
        shadowOf(Looper.getMainLooper()).idle();
        RecyclerView.ViewHolder reloaded = createAndBind(slots.getAdapter(), slots, 0);
        TextView hex = reloaded.itemView.findViewById(R.id.theme_slot_hex);
        assertEquals("#123456", hex.getText().toString());
        controller.pause().stop().destroy();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static RecyclerView.ViewHolder createAndBind(RecyclerView.Adapter adapter, RecyclerView parent, int position) {
        RecyclerView.ViewHolder holder = adapter.createViewHolder(parent, adapter.getItemViewType(position));
        adapter.bindViewHolder(holder, position);
        return holder;
    }

    private static void clickBoundItem(RecyclerView list, int position) {
        createAndBind(list.getAdapter(), list, position).itemView.performClick();
    }
}
