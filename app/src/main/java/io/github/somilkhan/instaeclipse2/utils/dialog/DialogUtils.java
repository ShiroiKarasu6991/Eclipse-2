package io.github.somilkhan.instaeclipse2.utils.dialog;

import io.github.somilkhan.instaeclipse2.utils.feature.ExtrasFeatures;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.animation.ValueAnimator;
import android.os.Bundle;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.ViewGroup;
import android.view.Window;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.InputMethodManager;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.R;
import io.github.somilkhan.instaeclipse2.Xposed.Module;
import io.github.somilkhan.instaeclipse2.mods.devops.DevOptionsUnlockHook;
import io.github.somilkhan.instaeclipse2.mods.devops.config.ConfigManager;
import io.github.somilkhan.instaeclipse2.mods.ghost.ui.GhostEmojiManager;
import io.github.somilkhan.instaeclipse2.mods.location.LocationPickerActivity;
import io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager;
import io.github.somilkhan.instaeclipse2.ui.glass.GlassScenes;
import io.github.somilkhan.instaeclipse2.ui.glass.Motion;
import io.github.somilkhan.instaeclipse2.utils.core.ModuleActivityLauncher;
import io.github.somilkhan.instaeclipse2.utils.core.SettingsManager;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.ghost.GhostModeUtils;
import io.github.somilkhan.instaeclipse2.utils.i18n.I18n;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

public class DialogUtils {

    private static AlertDialog currentDialog;

    // ==== 0.7 DESIGN TOKENS ====
    // Dark-only is deliberate for 1.0.0: every in-Instagram surface uses this dark palette
    // regardless of the host app's night mode (a light token set would be a new feature).
    // One palette drives every dialog surface so the in-IG UI reads as a single, coherent sheet.
    // Colors are ARGB ints (used directly with setColor/setTextColor — no parseColor round-trip).
    // Palette = prototype dark tokens verbatim (--bg/--card/--tile/--muted/--ink): neutral
    // greys, so cards, tiles and borders separate from the sheet the way the HTML does.
    private static final int C_SHEET    = 0xFF0E0F0F; // prototype dark --bg
    private static final int C_CARD     = 0xFF1D1F1F; // prototype dark --card
    private static final int C_PRESSED  = 0xFF2A2D2D; // prototype dark --tile (icon tiles, pressed)
    private static final int C_HAIRLINE = 0xFF333536; // borders/dividers (card-border strength)
    private static final int C_TEXT     = 0xFFF4F4F2; // prototype dark --ink
    private static final int C_TEXT2    = 0xFF9BA19E; // prototype dark --muted
    private static final int C_DANGER   = 0xFFFF453A; // destructive accent (close, delete)
    private static final int C_GRAB     = 0xFF626664; // grab handle: opaque muted grey on C_SHEET
    // Primary/interactive accent (back, links, toggles): the custom theme's accent when one is on.
    private static int accent() { return io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeEngine.accentOr(C_PRIMARY); }

    /** Section accent palette — assigned per thematic group so each menu section has its own hue. */
    private static final String A_APPEARANCE = "#FF375F"; // vivid pink/red
    private static final String A_PRIVACY    = "#5E5CE6"; // indigo
    private static final String A_MEDIA      = "#FF9F0A"; // amber
    private static final String A_SOCIAL     = "#BF5AF2"; // purple
    private static final String A_TOOLS      = "#8E8E93"; // neutral gray

    // Semantic accent strings reused by the row builders below (parseColor'd there):
    // the section hues A_* above, plus the shared primary/danger/success/feed hues.
    private static final String A_PRIMARY  = "#0A84FF"; // primary blue (dev, misc, backup)
    private static final String A_DANGER   = "#FF453A"; // destructive red (string twin of C_DANGER)
    private static final String A_SUCCESS  = "#30D158"; // success green (string twin of C_SUCCESS)
    private static final String A_FEED     = "#64D2FF"; // clean-feed section
    private static final String A_LOCATION = "#FFD60A"; // location section
    private static final String A_THEME    = "#FF2D55"; // theme/font/emoji section
    private static final String A_TELEGRAM = "#29B6F6"; // About links

    // Opaque int twins where a site needs an int colour rather than a parseColor string.
    private static final int C_PRIMARY          = 0xFF0A84FF; // accent() fallback blue
    private static final int C_SUCCESS          = 0xFF30D158; // health chip "installed" green
    private static final int C_MEDIA            = 0xFFFF9F0A; // health chip warning amber
    private static final int C_PRIMARY_ALPHA_80 = 0xCC0A84FF; // cached-story save button bg
    private static final int C_SOCIAL_ALPHA_20  = 0x33BF5AF2; // About halo: social hue at 20% alpha
    // Alpha suffixes OR'd onto an RGB colour (masking the alpha byte off first); the mask stays raw at call sites.
    private static final int C_BLACK_ALPHA_14 = 0x24000000;
    private static final int C_BLACK_ALPHA_20 = 0x33000000;
    private static final int C_BLACK_ALPHA_25 = 0x40000000;
    private static final int C_BLACK_ALPHA_33 = 0x55000000;
    private static final int C_WHITE_ALPHA_20 = 0x33FFFFFF;

    // Disabled/dimmed view alphas (setAlpha sites).
    private static final float ALPHA_DISABLED = 0.4f;
    private static final float ALPHA_DIMMED   = 0.38f;

    // Text sizes (sp), mirroring the companion type scale steps; values are the exact
    // literals the call sites used. One step per distinct size the in-IG sheets use.
    private static final float SMALL_LABEL_SP    = 11f;   // tiny labels, status badges
    private static final float CAPTION_SP        = 12f;   // captions, meta lines, footers
    private static final float FOOTNOTE_SP       = 13f;   // footnotes, group labels, chips, hints
    private static final float DESCRIPTION_SP    = 13.5f; // row descriptions and subtitles
    private static final float LABEL_SP          = 14f;   // labels, empty-state and button text
    private static final float SUBTITLE_SP       = 14.5f; // sheet subtitle
    private static final float BODY_SP           = 15f;   // body text and row descriptions
    private static final float ROW_TITLE_SP      = 16f;   // row titles, search field, dialog messages
    private static final float ACTION_LABEL_SP   = 17f;   // close and action-row labels
    private static final float GLYPH_SP          = 18f;   // checkmark and row icon glyphs
    private static final float MESSAGE_SP        = 18f;   // standalone dialog message text
    private static final float LIST_ROW_TITLE_SP = 19f;   // list-row titles
    private static final float TILE_TITLE_SP     = 20f;   // grid tile titles
    private static final float GLYPH_LARGE_SP    = 20f;   // reorder arrow glyphs
    private static final float PIN_INPUT_SP      = 20f;   // centred PIN/number entry text
    private static final float SECTION_TITLE_SP  = 24f;   // section and About titles
    private static final float TITLE_SP          = 29f;   // main sheet title
    private static final float BACK_GLYPH_SP     = 30f;   // section back arrow glyph

    /** Remembers List vs Grid for the main menu (a UI choice only, not a feature flag). Also read by the companion's FeaturesFragment. */
    public static final String MENU_UI_PREFS = "eclipse2_menu_ui", MENU_GRID = "grid";

    private static boolean menuGrid(Context context) {
        try { return context.getSharedPreferences(MENU_UI_PREFS, Context.MODE_PRIVATE).getBoolean(MENU_GRID, false); }
        catch (Throwable t) { return false; }
    }

    @SuppressLint("UseCompatLoadingForDrawables")
    public static void showEclipseOptionsDialog(Context context) {
        SettingsManager.init(context);
        clearSectionStack();
        currentMenu = null;
        boolean grid = menuGrid(context);

        LinearLayout outer = new LinearLayout(context);
        outer.setOrientation(LinearLayout.VERTICAL);
        // Prototype .ig-sheet: 30dp top corners and a grab handle.
        outer.setBackground(sheetTopBackground(context));
        outer.setFitsSystemWindows(true);
        outer.addView(grabHandle(context));

        // Prototype .ig-sheet-head: centered moon badge + name + hint, close at the
        // start and Support at the end. Centring target is the combined text+moon block
        // (DEV-3 measurement: the title text alone sits left of centre by the badge width,
        // the combined block is centred) — keep nameRow centred as one block, do not
        // centre the TextView on its own. Both side slots are 48dp targets.
        FrameLayout top = new FrameLayout(context);
        top.setPadding(dp(context, 20), dp(context, 8), dp(context, 20), 0);
        View close = glyph(context, R.drawable.ic_ui_arrow_back, "\u2190", C_TEXT, 24);
        close.setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10));
        close.setBackground(rowRipple(context, dp(context, 24)));
        close.setContentDescription(I18n.t(context, R.string.menu_close));
        close.setOnClickListener(v -> {
            if (currentDialog != null) { try { currentDialog.dismiss(); } catch (Exception ignored) {} currentDialog = null; }
        });
        FrameLayout.LayoutParams closeLp =
                new FrameLayout.LayoutParams(dp(context, 48), dp(context, 48));
        closeLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        top.addView(close, closeLp);

        LinearLayout center = new LinearLayout(context);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(context, 56), 0, dp(context, 56), 0);
        FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        top.addView(center, centerLp);

        LinearLayout nameRow = new LinearLayout(context);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout moon = new FrameLayout(context);
        GradientDrawable moonBg = new GradientDrawable();
        moonBg.setShape(GradientDrawable.OVAL);
        moonBg.setColor(C_TEXT);
        moon.setBackground(moonBg);
        // Prototype .ig-sheet-head h2: "Eclipse 2" then the 30dp moon badge after it.
        LinearLayout.LayoutParams moonLp =
                new LinearLayout.LayoutParams(dp(context, 30), dp(context, 30));
        moonLp.setMarginStart(dp(context, 9));
        View moonGlyph = glyph(context, R.drawable.ic_app_mark, "", C_SHEET, 20);
        FrameLayout.LayoutParams moonGlyphLp =
                new FrameLayout.LayoutParams(dp(context, 20), dp(context, 20));
        moonGlyphLp.gravity = Gravity.CENTER;
        moon.addView(moonGlyph, moonGlyphLp);

        TextView title = new TextView(context);
        title.setText(stripEdgeEmoji(I18n.t(context, R.string.ig_dialog_title)));
        title.setTextColor(C_TEXT);
        title.setTextSize(TITLE_SP);
        title.setLetterSpacing(-0.03f);
        title.setTypeface(null, Typeface.BOLD);
        title.setSingleLine(true);
        // No ellipsize: with TruncateAt.END set, auto-size never shrinks the
        // text and the name truncates at 29sp instead (df9477b3 regression).
        title.setEllipsize(null);
        // Autosize down (29sp -> 20sp) so long translations / large fonts
        // shrink to fit instead of clipping against the side slots.
        title.setAutoSizeTextTypeUniformWithConfiguration(20, 29, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        nameRow.addView(title);
        nameRow.addView(moon, moonLp);
        // Per-child gravity: the container gravity alone left the title block left-aligned
        // (measured on device), so center each header child explicitly.
        LinearLayout.LayoutParams nameRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nameRowLp.gravity = Gravity.CENTER_HORIZONTAL;
        center.addView(nameRow, nameRowLp);

        TextView hint = new TextView(context);
        hint.setText(I18n.t(context, R.string.ig_dialog_subtitle));
        hint.setTextColor(C_TEXT2);
        hint.setTextSize(SUBTITLE_SP);
        hint.setPadding(0, dp(context, 3), 0, dp(context, 13));
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.gravity = Gravity.CENTER_HORIZONTAL;
        center.addView(hint, hintLp);
        LinearLayout support = new LinearLayout(context);
        support.setOrientation(LinearLayout.HORIZONTAL);
        support.setGravity(Gravity.CENTER_VERTICAL);
        // Icon-only circular button (prototype .ig-theme position/size); the label stays
        // in the content description because the centered title owns the middle of the row.
        support.setMinimumHeight(dp(context, 48));
        support.setMinimumWidth(dp(context, 48));
        support.setPadding(0, 0, 0, 0);
        support.setGravity(Gravity.CENTER);
        GradientDrawable supportBg = roundedColor(C_CARD, dp(context, 24));
        supportBg.setStroke(dp(context, 1), C_HAIRLINE);
        support.setBackground(supportBg);
        support.setForeground(rowRipple(context, dp(context, 24)));
        View supportIcon = glyph(context, R.drawable.ic_ui_telegram, "", accent(), 20);
        supportIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)));
        support.addView(supportIcon);
        support.setContentDescription(I18n.t(context, R.string.menu_support));
        support.setClickable(true);
        support.setOnClickListener(v -> openLink(context, io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.TELEGRAM));
        FrameLayout.LayoutParams supportLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, dp(context, 48));
        supportLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        top.addView(support, supportLp);
        outer.addView(top);

        // Compact header: one row of chips (Instagram version, hook health) instead of tagline + two rows.
        outer.addView(buildStatusChips(context));

        // Scrollable middle: grouped sections as a list or as tiles.
        LinearLayout mainLayout = buildMainMenuLayout(context, grid);
        ScrollView scrollView = new ScrollView(context);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.addView(mainLayout);

        // Search across every switch in every section, with the List / Grid choice beside it.
        LinearLayout searchRow = new LinearLayout(context);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(0, 0, dp(context, 20), 0);
        final LinearLayout[] mainRef = {mainLayout};
        View search = buildSearchField(context, scrollView, () -> mainRef[0]);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        slp.setMargins(dp(context, 20), dp(context, 2), dp(context, 8), dp(context, 6));
        search.setLayoutParams(slp);
        searchRow.addView(search);
        // Back-rebuild restore: a query kept from a search-opened section comes back with
        // its results (not via rebuild-and-clear). Fresh opens have an empty saved query.
        if (menuSearchField != null && !menuSearchQuery.isEmpty()) {
            menuSearchField.setText(menuSearchQuery);
            menuSearchField.setSelection(menuSearchField.getText().length());
            if (pendingSearchRun != null) { SEARCH_HANDLER.removeCallbacks(pendingSearchRun); pendingSearchRun = null; }
            applyMenuSearch(context, scrollView, () -> mainRef[0]);
        }
        // List / Grid redraw the list in place: reopening the whole dialog made the screen flash.
        final java.util.function.Consumer<Boolean>[] choose = new java.util.function.Consumer[1];
        final Runnable[] toggles = new Runnable[1];
        toggles[0] = () -> {
            boolean g = menuGrid(context);
            while (searchRow.getChildCount() > 1) searchRow.removeViewAt(1);
            searchRow.addView(viewToggle(context, R.drawable.ic_ui_view_list, R.string.menu_view_list, !g, false, choose[0]));
            searchRow.addView(viewToggle(context, R.drawable.ic_ui_view_grid, R.string.menu_view_grid, g, true, choose[0]));
        };
        choose[0] = g -> {
            try {
                context.getSharedPreferences(MENU_UI_PREFS, Context.MODE_PRIVATE).edit().putBoolean(MENU_GRID, g).apply();
            } catch (Throwable ignored) {}
            mainRef[0] = buildMainMenuLayout(context, g);
            // The query survives the List/Grid switch: re-apply it over the rebuilt list
            // instead of clearing the field.
            String q = menuSearchField != null && menuSearchField.getText() != null
                    ? menuSearchField.getText().toString() : menuSearchQuery;
            scrollView.removeAllViews();
            scrollView.addView(q.trim().isEmpty() ? mainRef[0] : buildSearchResults(context, q));
            scrollView.scrollTo(0, 0);
            toggles[0].run();
        };
        toggles[0].run();
        outer.addView(searchRow);
        outer.addView(scrollView);

        // Pinned bottom bar: Backup, About, Advanced options.
        // Prototype .ig-bottombar: 28dp card, 12/8 padding, 1fr 1fr 1.3fr columns.
        LinearLayout bar = new LinearLayout(context);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable barBg = roundedColor(C_CARD, dp(context, 28));
        barBg.setStroke(dp(context, 1), C_HAIRLINE);
        bar.setBackground(barBg);
        bar.setPadding(dp(context, 8), dp(context, 12), dp(context, 8), dp(context, 12));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.setMargins(dp(context, 20), dp(context, 6), dp(context, 20), dp(context, 8));
        bar.setLayoutParams(blp);
        bar.addView(barButton(context, R.drawable.ic_save, I18n.t(context, R.string.ig_dialog_menu_backup_restore), A_TOOLS, () -> showBackupRestoreOptions(context)));
        bar.addView(barButton(context, R.drawable.ic_info, I18n.t(context, R.string.ig_dialog_menu_about), A_TOOLS, () -> showAboutDialog(context)));
        View advancedButton = barButton(context, R.drawable.ic_terminal, I18n.t(context, R.string.menu_advanced_options), A_TOOLS, () -> showDevOptions(context));
        LinearLayout.LayoutParams advLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f);
        advLp.setMargins(dp(context, 2), 0, dp(context, 2), 0);
        advancedButton.setLayoutParams(advLp);
        bar.addView(advancedButton);
        outer.addView(bar);

        SettingsManager.saveAllFlags();

        Activity activity = UIHookManager.getCurrentActivity();
        if (activity != null) {
            GhostEmojiManager.addGhostEmojiNextToInbox(activity, GhostModeUtils.isGhostModeActive());
        }

        // Show the new page first, then drop the old one: no blank frame between pages.
        AlertDialog previous = currentDialog;
        currentDialog = createFullScreenDialog(context, outer);
        attachMenuDismissCleanup(currentDialog);
        // First Back with the search field focused closes the IME only (and is consumed
        // only when the IME actually hid); the next Back closes the menu as usual.
        final boolean[] imeBackConsumed = {false};
        currentDialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode != android.view.KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                if (menuSearchField != null && menuSearchField.hasFocus()
                        && hideImeIfVisible(menuSearchField)) {
                    imeBackConsumed[0] = true;
                    return true;
                }
                return false;
            }
            if (event.getAction() == android.view.KeyEvent.ACTION_UP && imeBackConsumed[0]) {
                imeBackConsumed[0] = false;
                return true;
            }
            return false;
        });
        int sheetPx = Math.round(context.getResources().getDisplayMetrics().heightPixels * 0.925f);
        outer.setTranslationY(sheetPx);
        if (!showPage(currentDialog)) {
            currentDialog = previous;
            outer.setTranslationY(0f);
            return;
        }
        if (Motion.reduceMotion()) {
            outer.setTranslationY(0f); // instant swap, no animator at all
        } else {
            outer.animate().translationY(0f)
                    .setDuration(Motion.SHEET_ENTER_MS)
                    .setInterpolator(Motion.SPRING)
                    .start();
        }
        if (previous != null) { try { previous.dismiss(); } catch (Exception ignored) {} }
        mainScroll = new java.lang.ref.WeakReference<>(scrollView);
        final int restore = mainScrollY;
        mainScrollY = 0;
        if (restore > 0) scrollView.post(() -> scrollView.scrollTo(0, restore));
    }

    /** Main menu scroll position, kept while a section is open so Back lands in the same place. */
    private static int mainScrollY;
    private static java.lang.ref.WeakReference<ScrollView> mainScroll = new java.lang.ref.WeakReference<>(null);

    /** List / Grid switch next to the search field; the choice is kept and the menu redrawn. */
    private static View viewToggle(Context context, int iconRes, int labelRes, boolean active, boolean grid,
                                   java.util.function.Consumer<Boolean> onChoose) {
        int color = active ? accent() : C_TEXT2;
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setMinimumWidth(dp(context, 44));
        box.setMinimumHeight(dp(context, 44));
        box.setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2));
        box.setBackground(rowRipple(context, dp(context, 12)));
        View icon = glyph(context, iconRes, "", color, 22);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 22), dp(context, 22)));
        box.addView(icon);
        TextView label = new TextView(context);
        label.setText(I18n.t(context, labelRes));
        label.setTextColor(color);
        label.setTextSize(SMALL_LABEL_SP);
        label.setSingleLine(true); // label kept for accessibility only; the icon carries the meaning
        box.setContentDescription(I18n.t(context, labelRes));
        box.setSelected(active);
        box.setClickable(true);
        box.setOnClickListener(v -> { if (!active) onChoose.accept(grid); });
        return box;
    }

    /** One button of the pinned bottom bar: icon over a short label. */
    private static View barButton(Context context, int iconRes, String label, String accentHex, Runnable onClick) {
        LinearLayout b = new LinearLayout(context);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setMinimumHeight(dp(context, 56));
        // Prototype .ig-bottombar: 4px gap between buttons (2dp margins each side), 6/2 padding.
        b.setPadding(dp(context, 2), dp(context, 6), dp(context, 2), dp(context, 6));
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        blp2.setMargins(dp(context, 2), 0, dp(context, 2), 0);
        b.setLayoutParams(blp2);
        b.setBackground(rowRipple(context, dp(context, 18)));
        View icon = glyph(context, iconRes, "", accent(), 22);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 22), dp(context, 22)));
        b.addView(icon);
        TextView t = new TextView(context);
        t.setText(stripEdgeEmoji(label));
        t.setTextColor(C_TEXT);
        // Prototype .ig-bottombar button: 14.5sp / 550 on one line. Auto-shrink toward 11sp
        // to stay on one line on narrower columns / longer translations instead of wrapping
        // or clipping (the full label also stays in the content description).
        t.setTypeface(Typeface.create(Typeface.DEFAULT, 550, false));
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setAutoSizeTextTypeUniformWithConfiguration(11, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        t.setPadding(0, dp(context, 5), 0, 0);
        b.addView(t);
        b.setContentDescription(stripEdgeEmoji(label));
        b.setClickable(true);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }

    /** A tinted module icon, or {@code fallback} text when module drawables cannot be loaded. */
    private static View glyph(Context context, int iconRes, String fallback, int color, int sizeDp) {
        Drawable d = loadModuleIcon(iconRes, color);
        if (d != null || fallback.isEmpty()) {
            ImageView iv = new ImageView(context);
            if (d != null) iv.setImageDrawable(d);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            return iv;
        }
        TextView tv = new TextView(context);
        tv.setText(fallback);
        tv.setTextColor(color);
        tv.setTextSize(sizeDp * 0.8f);
        tv.setGravity(Gravity.CENTER);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    public static void showSimpleDialog(Context context, String title, String message) {
        try {
            IeDialog dlg = new IeDialog(context).title(title).message(message);
            dlg.primary(I18n.t(context, R.string.ig_dialog_ok), null);
            dlg.show();
        } catch (Throwable t) {
            ModuleLog.line("Eclipse 2: info dialog failed to show", t);
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                    I18n.t(context, R.string.ig_dialog_unable_open_ui), Toast.LENGTH_LONG).show();
        }
    }

    /** Debounce for menu search rebuilds (ms): typing fast must not rebuild the list per keystroke. */
    private static final long SEARCH_DEBOUNCE_MS = 120;

    /** The live search field / clear button of the showing main menu (null between menus). */
    private static android.widget.EditText menuSearchField;
    private static View menuSearchClear;
    /** Query kept across List/Grid switches and Back-rebuilds; cleared when the menu chain dismisses. */
    private static String menuSearchQuery = "";
    private static final Handler SEARCH_HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable pendingSearchRun;

    /** Label of the search result just tapped; its row is scrolled to + highlighted in the section. */
    private static String pendingHighlightLabel;
    private static String pendingHighlightSection;

    /** Cached localized search labels/rows, rebuilt only when the locale changes. */
    private static java.util.Locale searchCacheLocale;
    private static java.util.List<String> searchCacheLabels;
    private static java.util.List<String> searchCacheSecTitles;
    private static java.util.List<Object[]> searchCacheRows;
    /** Paused-work state the cache was built with: the reset screen appears and disappears with it. */
    private static boolean searchCachePausedWork;

    /** Search box above the category list; typing swaps the list for matching settings.
     *  Leading search icon + trailing clear (x) button, mirroring the companion search field. */
    private static View buildSearchField(Context context, ScrollView scroll, java.util.function.Supplier<? extends View> mainList) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setMinimumHeight(dp(context, 48));
        GradientDrawable searchBg = roundedColor(C_CARD, dp(context, 24));
        searchBg.setStroke(dp(context, 1), C_HAIRLINE);
        box.setBackground(searchBg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(context, 16), dp(context, 4), dp(context, 16), dp(context, 10));
        box.setLayoutParams(lp);

        View searchIcon = glyph(context, R.drawable.ic_ui_search, "", C_TEXT2, 20);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20));
        iconLp.leftMargin = dp(context, 14);
        iconLp.rightMargin = dp(context, 6);
        searchIcon.setLayoutParams(iconLp);
        box.addView(searchIcon);

        android.widget.EditText field = new android.widget.EditText(context);
        field.setSingleLine(true);
        field.setHint(I18n.t(context, R.string.ig_menu_search_hint));
        field.setHintTextColor(C_TEXT2);
        field.setTextColor(C_TEXT);
        field.setTextSize(ROW_TITLE_SP);
        field.setBackground(null);
        field.setPadding(0, dp(context, 10), 0, dp(context, 10));
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        field.setContentDescription(I18n.t(context, R.string.ig_menu_search_hint));
        LinearLayout.LayoutParams fieldLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        field.setLayoutParams(fieldLp);
        box.addView(field);

        View clear = glyph(context, R.drawable.ic_ui_close, "", C_TEXT2, 20);
        LinearLayout.LayoutParams clearLp = new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44));
        clear.setLayoutParams(clearLp);
        clear.setClickable(true);
        clear.setFocusable(true);
        clear.setContentDescription(I18n.t(context, R.string.clear_search));
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(v -> {
            field.setText("");
            field.requestFocus();
        });
        box.addView(clear);

        menuSearchField = field;
        menuSearchClear = clear;
        if (pendingSearchRun != null) { SEARCH_HANDLER.removeCallbacks(pendingSearchRun); pendingSearchRun = null; }
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                String q = e.toString();
                menuSearchQuery = q;
                clear.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                if (pendingSearchRun != null) SEARCH_HANDLER.removeCallbacks(pendingSearchRun);
                if (q.trim().isEmpty()) {
                    pendingSearchRun = null;
                    applyMenuSearch(context, scroll, mainList);
                } else {
                    pendingSearchRun = () -> applyMenuSearch(context, scroll, mainList);
                    SEARCH_HANDLER.postDelayed(pendingSearchRun, SEARCH_DEBOUNCE_MS);
                }
            }
        });
        return box;
    }

    /** Rebuilds the scroll content for the current query: main list when empty, results otherwise. */
    private static void applyMenuSearch(Context context, ScrollView scroll, java.util.function.Supplier<? extends View> mainList) {
        String q = menuSearchField != null && menuSearchField.getText() != null
                ? menuSearchField.getText().toString() : menuSearchQuery;
        menuSearchQuery = q;
        if (menuSearchClear != null) menuSearchClear.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        scroll.removeAllViews();
        scroll.addView(q.trim().isEmpty() ? mainList.get() : buildSearchResults(context, q));
        scroll.scrollTo(0, 0);
    }

    /** Localized labels/section titles/rows for search, cached per locale (built once, not per keystroke). */
    private static void ensureSearchCache(Context context) {
        java.util.Locale locale;
        try {
            locale = context.getResources().getConfiguration().getLocales().get(0);
        } catch (Throwable t) {
            locale = java.util.Locale.getDefault();
        }
        final boolean pausedWork = io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.hasPausedWork();
        if (searchCacheLabels != null && locale.equals(searchCacheLocale)
                && pausedWork == searchCachePausedWork) return;
        java.util.Map<String, Object[]> sections = new java.util.HashMap<>();
        for (Object[] sec : MenuSearchIndex.SECTIONS) {
            if (MenuSearch.sectionVisible((String) sec[0], pausedWork)) sections.put((String) sec[0], sec);
        }
        java.util.List<String> labels = new java.util.ArrayList<>(), secTitles = new java.util.ArrayList<>();
        java.util.List<Object[]> rows = new java.util.ArrayList<>();
        for (Object[] r : MenuSearchIndex.ROWS) {
            Object[] sec = sections.get((String) r[2]);
            if (sec == null) continue;
            int labelRes = (Integer) r[0];
            String label;
            try {
                label = labelRes != 0 ? I18n.t(context, labelRes) : I18n.t(context, ExtrasFeatures.entry((String) r[1]).label);
            } catch (Throwable t) { continue; }
            labels.add(stripEdgeEmoji(label));
            secTitles.add(I18n.t(context, (Integer) sec[2]));
            rows.add(new Object[]{r[1], r[2], sec[1]});
        }
        // catalog features: same shape as index rows; the screen comes from the entry's section
        for (io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e
                : io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.ALL) {
            String screen = catalogScreen(e.section);
            Object[] sec = screen == null ? null : sections.get(screen);
            if (sec == null) continue;
            labels.add(I18n.t(context, e.label));
            secTitles.add(I18n.t(context, (Integer) sec[2]));
            rows.add(new Object[]{e.key, screen, sec[1]});
        }
        // sections themselves are searchable too (same visibility rule as their menu row)
        for (Object[] sec : MenuSearchIndex.SECTIONS) {
            if (!MenuSearch.sectionVisible((String) sec[0], pausedWork)) continue;
            labels.add(I18n.t(context, (Integer) sec[2]));
            secTitles.add("");
            rows.add(new Object[]{null, sec[0], sec[1]});
        }
        searchCacheLocale = locale;
        searchCachePausedWork = pausedWork;
        searchCacheLabels = labels;
        searchCacheSecTitles = secTitles;
        searchCacheRows = rows;
    }

    /** Hides the IME from {@code v}'s window; true only when the IME was actually showing there. */
    private static boolean hideImeIfVisible(View v) {
        if (v == null) return false;
        try {
            InputMethodManager imm = (InputMethodManager) v.getContext()
                    .getSystemService(Context.INPUT_METHOD_SERVICE);
            return imm != null && v.getWindowToken() != null
                    && imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Scrolls the tapped search result's row into view in a freshly opened section and
     *  washes it with the accent briefly. Consumes the pending target either way. */
    private static void scrollAndHighlightPending(Context context, ScrollView scroll, View contentRoot) {
        String label = pendingHighlightLabel;
        pendingHighlightLabel = null;
        pendingHighlightSection = null;
        if (label == null || scroll == null || contentRoot == null) return;
        final View target = findRowByLabel(contentRoot, label);
        if (target == null) return;
        scroll.post(() -> {
            try {
                int[] loc = new int[2], sloc = new int[2];
                target.getLocationOnScreen(loc);
                scroll.getLocationOnScreen(sloc);
                scroll.scrollTo(0, Math.max(0, scroll.getScrollY() + (loc[1] - sloc[1]) - dp(context, 12)));
                android.graphics.drawable.Drawable prev = target.getForeground();
                target.setForeground(new ColorDrawable((accent() & 0x00FFFFFF) | C_BLACK_ALPHA_20));
                target.postDelayed(() -> { try { target.setForeground(prev); } catch (Throwable ignored) {} }, 1500);
            } catch (Throwable ignored) {}
        });
    }

    /** Deepest clickable ancestor (bounded walk up) of the TextView carrying {@code label}. */
    private static View findRowByLabel(View root, String label) {
        java.util.ArrayDeque<View> stack = new java.util.ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            View v = stack.pop();
            if (v instanceof TextView) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && stripEdgeEmoji(t.toString()).equals(label)) {
                    View cur = v;
                    for (int depth = 0; depth < 6 && cur != null && cur != root; depth++) {
                        if (cur.hasOnClickListeners() || cur instanceof ToggleRow) return cur;
                        if (cur.getParent() instanceof View) cur = (View) cur.getParent();
                        else break;
                    }
                    return v;
                }
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = g.getChildCount() - 1; i >= 0; i--) stack.push(g.getChildAt(i));
            }
        }
        return null;
    }

    private static LinearLayout buildSearchResults(Context context, String query) {
        ensureSearchCache(context);
        java.util.List<String> labels = searchCacheLabels;
        java.util.List<String> secTitles = searchCacheSecTitles;
        java.util.List<Object[]> rows = searchCacheRows;
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(context, 20), 0, dp(context, 20), 0);
        LinearLayout card = createGroupCard(context);
        java.util.List<Integer> hits = MenuSearch.search(query, labels, secTitles);
        for (int i : hits) {
            Object[] r = rows.get(i);
            String flag = (String) r[0];
            String section = (String) r[1];
            String label = labels.get(i);
            String sub = flag == null ? null : secTitles.get(i) + "  ·  "
                    + (searchValue(flag) ? I18n.t(context, R.string.feat_count_on, 1) : I18n.t(context, R.string.feat_count_off));
            // Section-opened rows keep their menu key (currentMenu -> sticker/subtitle, DEV-3(c)
            // regression guard); a setting row also arms scroll+highlight for its target row.
            card.addView(createPlainMenuRow(context, (Integer) r[2], label, A_PRIVACY, () -> {
                hideImeIfVisible(menuSearchField);
                if (flag != null) {
                    pendingHighlightLabel = label;
                    pendingHighlightSection = section;
                }
                openSection(context, section);
            }, sub, sectionMenuKey(section)));
        }
        if (hits.isEmpty()) {
            TextView none = new TextView(context);
            none.setText(I18n.t(context, R.string.ig_menu_search_empty));
            none.setTextColor(C_TEXT2);
            none.setTextSize(LABEL_SP);
            none.setGravity(Gravity.CENTER);
            none.setPadding(dp(context, 16), dp(context, 24), dp(context, 16), dp(context, 24));
            list.addView(none);
        } else {
            list.addView(card);
        }
        return list;
    }

    /** The screen (show* method) that renders a catalog section; null for sections not yet in the menu. */
    static String catalogScreen(String section) {
        switch (section) {
            case io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_MESSAGES: return "showMessagesOptions";
            case io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_PROFILES: return "showProfilesOptions";
            default: return null;
        }
    }

    private static boolean searchValue(String key) {
        return io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.entry(key) != null
                ? io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.raw(key) : flagValue(key);
    }

    /** Category key for a section builder, so search-opened sections get the same sticker and
     *  subtitle as main-menu-opened ones. Null when the section has no scene/description. */
    static String sectionMenuKey(String name) {
        if (name == null) return null;
        switch (name) {
            case "showGhostOptions": return "ghost";
            case "showHideChatsOptions": return "hidechats";
            case "showLockOptions": return "lock";
            case "showAdOptions": return "ads";
            case "showLocationOptions": return "location";
            case "showMessagesOptions": return "messages";
            case "showFeedOptions": return "feed";
            case "showNavigationOptions": return "navigation";
            case "showReelsOptions": return "reels";
            case "showStoriesOptions": return "stories";
            case "showProfilesOptions": return "profiles";
            case "showLikesCommentsOptions": return "interactions";
            case "showDownloaderOptions": return "downloader";
            case "showPostMenuOptions": return "postmenu";
            case "showThemeOptions": return "theme";
            case "showDistractionOptions": return "distract";
            case "showAppOptions": return "app";
            case "showRestartSection": return "restart";
            case "showClearCacheSection": return "clear_cache";
            case "showAutoClearCacheSection": return "auto_clear_cache";
            case "showSafetyPauseSection": return "safety_pause";
            case "showDevOptions": return "dev";
            default: return null;
        }
    }

    /** Opens a main-menu section by its builder name (names come from MenuSearchIndex). */
    static void openSection(Context context, String name) {
        switch (name) {
            case "showAboutDialog": showAboutDialog(context); break;
            case "showAdOptions": showAdOptions(context); break;
            case "showAppOptions": showAppOptions(context); break;
            case "showAutoClearCacheSection": showAutoClearCacheSection(context); break;
            case "showBackupRestoreOptions": showBackupRestoreOptions(context); break;
            case "showClearCacheSection": showClearCacheSection(context); break;
            case "showDevOptions": showDevOptions(context); break;
            case "showDistractionOptions": showDistractionOptions(context); break;
            case "showDownloaderOptions": showDownloaderOptions(context); break;
            case "showFeedOptions": showFeedOptions(context); break;
            case "showGhostOptions": showGhostOptions(context); break;
            case "showHideChatsOptions": showHideChatsOptions(context); break;
            case "showLikesCommentsOptions": showLikesCommentsOptions(context); break;
            case "showLocationOptions": showLocationOptions(context); break;
            case "showLockOptions": showLockOptions(context); break;
            case "showMessagesOptions": showMessagesOptions(context); break;
            case "showNavigationOptions": showNavigationOptions(context); break;
            case "showPostMenuOptions": showPostMenuOptions(context); break;
            case "showProfilesOptions": showProfilesOptions(context); break;
            case "showReelsOptions": showReelsOptions(context); break;
            case "showRestartSection": showRestartSection(context); break;
            case "showSafetyPauseSection": showSafetyPauseSection(context); break;
            case "showStoriesOptions": showStoriesOptions(context); break;
            case "showThemeOptions": showThemeOptions(context); break;
            default: ModuleLog.line("(Eclipse 2 | Menu): unknown section " + name);
        }
    }

    @SuppressLint("SetTextI18n")
    private static LinearLayout buildMainMenuLayout(Context context, boolean grid) {
        gridBuild = grid;
        try {
            return buildMainMenuRows(context);
        } finally {
            gridBuild = false;
        }
    }

    /** True only while the main menu is built in Grid view: rows become tiles, cards hold pairs. */
    private static boolean gridBuild;

    private static LinearLayout buildMainMenuRows(Context context) {
        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(dp(context, 20), 0, dp(context, 20), dp(context, 12));

        // Grouped like a phone's Settings app: Privacy, Messages, Browsing, Media, Personal, Eclipse.
        // Rows whose screen has a feature added in this release carry the "New" pill.
        mainLayout.addView(sectionHeader(context, I18n.t(context, R.string.feat_group_privacy)));
        LinearLayout privacy = createGroupCard(context, true);
        privacy.addView(createMenuRow(context, R.drawable.ic_eye, I18n.t(context, R.string.ig_dialog_menu_ghost_settings), A_PRIVACY, () -> showGhostOptions(context), sectionCount(context, "ghost", "isGhostSeen", "isGhostTyping", "isGhostStory", "isGhostLive", "isGhostScreenshot", "allowScreenshots", "isGhostViewOnce", "permanentViewMode", "readReceiptChats", "spoofLastSeen", "airplaneMode"), "ghost"));
        privacy.addView(createMenuRow(context, R.drawable.ic_eye_off, I18n.t(context, R.string.ig_hide_chats_title), A_PRIVACY, () -> showHideChatsOptions(context), sectionCount(context, "hidechats", "hideSpecificChats", "showHideChatButton"), "hidechats"));
        privacy.addView(createMenuRow(context, R.drawable.ic_shield, I18n.t(context, R.string.ig_dialog_misc_lock_section), A_PRIVACY, () -> showLockOptions(context), sectionCount(context, "lock", "lockDirectMessages", "lockWholeApp", "lockDirectAlways", "lockSavedCollections", "lockUseFingerprint"), "lock"));
        privacy.addView(withNew(context, createMenuRow(context, R.drawable.ic_block, I18n.t(context, R.string.menu_ads_tracking), A_PRIVACY, () -> showAdOptions(context), sectionCount(context, "ads", "isAdBlockEnabled", "isAnalyticsBlocked", "disableTrackingLinks", "openLinksExternally", "removeMetaAI", "hideOnboardingPrompts", "disableSearchHistory"), "ads"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_PRIVACY)));
        privacy.addView(createMenuRow(context, R.drawable.ic_pin, I18n.t(context, R.string.ig_dialog_menu_location), A_PRIVACY, () -> showLocationOptions(context), sectionCount(context, "location", "spoofLocation"), "location"));
        mainLayout.addView(privacy);

        mainLayout.addView(sectionHeader(context, I18n.t(context, R.string.cat_group_messages)));
        LinearLayout messages = createGroupCard(context, true);
        messages.addView(withNew(context, createMenuRow(context, R.drawable.ic_chat, I18n.t(context, R.string.menu_messages), A_PRIVACY, () -> showMessagesOptions(context), sectionCount(context, "messages", "keepEphemeralMessages", "keepUnsentMessages", "keepUnsentInChat", "showDeletedMessagesButton", "keepEditHistory", "jumpToFirstMessage", "translateMessages", "bulkUnsend", "chatExport", "hideNotesTray", "hideDmBlend", "hideShareCreateGroup", "confirmCalls", "hideDmSuggestions", "hideInstants"), "messages"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_MESSAGES)));
        mainLayout.addView(messages);

        mainLayout.addView(sectionHeader(context, I18n.t(context, R.string.cat_group_browsing)));
        LinearLayout browsing = createGroupCard(context, true);
        browsing.addView(withNew(context, createMenuRow(context, R.drawable.ic_sparkle, I18n.t(context, R.string.menu_feed), A_APPEARANCE, () -> showFeedOptions(context), sectionCount(context, "feed", "hideSuggestionsInFeed", "hideThreadsSuggestions", "hideLikedPosts", "hideCommunityNotes", "hidePlusUpsells", "followingOnlyFeed", "hideStoriesTray", "disableDiscoverPeople", "expandCaptions", "exactTimestamps", "highResolutionImages", "enablePhotoZoom", "disableVideoAutoPlay", "confirmFeedRefresh"), "feed"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_FEED)));;
        browsing.addView(createMenuRow(context, R.drawable.ic_tune, I18n.t(context, R.string.menu_navigation), A_APPEARANCE, () -> showNavigationOptions(context), navCount(context), "navigation"));
        browsing.addView(withNew(context, createMenuRow(context, R.drawable.ic_movie, I18n.t(context, R.string.menu_reels), A_APPEARANCE, () -> showReelsOptions(context), sectionCount(context, "reels", "reelsAutoScroll", "reelsLockScroll", "forceReelScrubber", "holdLeftSlowMotion", "hideReelsCommentBar", "disableRepost"), "reels"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_REELS)));
        browsing.addView(createMenuRow(context, R.drawable.ic_story_ring, I18n.t(context, R.string.menu_stories), A_APPEARANCE, () -> showStoriesOptions(context), sectionCount(context, "stories", "disableStoryFlipping", "enableStoryMentions", "storyLinks", "storyInfo", "storyViewerSearch"), "stories"));
        browsing.addView(withNew(context, createMenuRow(context, R.drawable.ic_ui_at, I18n.t(context, R.string.menu_profiles), A_APPEARANCE, () -> showProfilesOptions(context), sectionCount(context, "profiles", "profileFollowsYouLabel", "fancyBioFont", "confirmFollow", "confirmUnfollow", "showFollowerToast", "followListExport", "followersHistory", "savedOnProfile", "hideThreadsButton", "profileSpoofer", "profileMenuTools", "postCountSpoof", "profileAnalyzer"), "profiles"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_PROFILES)));
        browsing.addView(withNew(context, createMenuRow(context, R.drawable.ic_heart, I18n.t(context, R.string.menu_likes_comments), A_APPEARANCE, () -> showLikesCommentsOptions(context), sectionCount(context, "interactions", "disableDoubleTapLike", "likeUndo", "enableCopyComment", "commentSearch", "enableCaptionCopy", "confirmLikes", "confirmFollows"), "interactions"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_LIKES)));
        mainLayout.addView(browsing);

        mainLayout.addView(sectionHeader(context, I18n.t(context, R.string.feat_group_media)));
        LinearLayout media = createGroupCard(context, true);
        media.addView(withNew(context, createMenuRow(context, R.drawable.ic_download, I18n.t(context, R.string.ig_dialog_menu_downloader), A_MEDIA, () -> showDownloaderOptions(context), sectionCount(context, "downloader", "downloaderUseOriginal", "downloaderCompatibility", "downloaderAllowFallback", "enablePostDownload", "enableStoryDownload", "enableReelDownload", "enableProfileDownload", "enableVoiceDownload", "enableDmMediaDownload", "offerAudioDownload", "saveInstants", "keepViewedInstants", "cacheStories", "downloaderUsernameFolder", "downloaderAddTimestamp", "enableStickerDownload"), "downloader"), sectionHasNew(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_DOWNLOADS)));
        media.addView(createMenuRow(context, R.drawable.ic_ui_features, I18n.t(context, R.string.menu_post_menu), A_MEDIA, () -> showPostMenuOptions(context), sectionCount(context, "postmenu", "copyMediaLink", "offerCopyImage", "offerMediaInfo", "offerPlaybackSpeed", "maxUploadQuality", "uploadInstants"), "postmenu"));
        mainLayout.addView(media);

        mainLayout.addView(sectionHeader(context, I18n.t(context, R.string.cat_group_personal)));
        LinearLayout personal = createGroupCard(context, true);
        personal.addView(createMenuRow(context, R.drawable.ic_palette, I18n.t(context, R.string.ig_dialog_menu_theme), A_SOCIAL, () -> showThemeOptions(context), sectionCount(context, "theme", catalogOn(io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_PERSONAL), "customThemeEnabled", "customFontEnabled", "customEmojiEnabled"), "theme"));
        personal.addView(createMenuRow(context, R.drawable.ic_ui_moon, I18n.t(context, R.string.ig_dialog_menu_distraction_free), A_SOCIAL, () -> showDistractionOptions(context), sectionCount(context, "distract", "disableStories", "disableFeed", "disableReels", "disableReelsExceptDM", "disableExplore", "disableComments"), "distract"));
        mainLayout.addView(personal);

        mainLayout.addView(sectionHeader(context, I18n.t(context, R.string.cat_group_eclipse)));
        LinearLayout eclipse = createGroupCard(context, true);
        eclipse.addView(createMenuRow(context, R.drawable.ic_settings_gear, I18n.t(context, R.string.menu_app), A_TOOLS, () -> showAppOptions(context), sectionCount(context, "app", "unlimitedAccounts", "fixNotificationRegistration", "showFeatureToasts", "safePacing"), "app"));
        eclipse.addView(createMenuRow(context, R.drawable.ic_restart, I18n.t(context, R.string.ig_dialog_menu_restart), A_TOOLS, () -> showRestartSection(context), null, "restart"));
        eclipse.addView(createMenuRow(context, R.drawable.ic_delete, I18n.t(context, R.string.ig_dialog_clear_cache), A_TOOLS, () -> showClearCacheSection(context), null, "clear_cache"));
        eclipse.addView(createMenuRow(context, R.drawable.ic_timer, I18n.t(context, R.string.ig_dialog_section_auto_clear_cache), A_TOOLS, () -> showAutoClearCacheSection(context), null, "auto_clear_cache"));
        // Only while the startup guard has something paused: the row is the user's
        // way back (reset + retry), and it stays reachable in safe mode because the
        // menu itself is installed from the attach-time lifecycle hooks.
        if (io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.hasPausedWork()) {
            eclipse.addView(createMenuRow(context, R.drawable.ic_shield, I18n.t(context, R.string.ig_dialog_safety_pause), A_TOOLS, () -> showSafetyPauseSection(context), null, "safety_pause"));
        }
        mainLayout.addView(eclipse);

        // Footer: prototype .ig-foot credit line, then the centered .ig-close text button.
        TextView footer = new TextView(context);
        footer.setText(I18n.t(context, R.string.ig_dialog_about_created_by));
        footer.setTextColor(C_TEXT2);
        footer.setTextSize(FOOTNOTE_SP);
        footer.setPadding(dp(context, 16), dp(context, 24), dp(context, 16), 0);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        mainLayout.addView(footer);

        TextView closeText = new TextView(context);
        closeText.setText(I18n.t(context, R.string.menu_close));
        closeText.setTextColor(accent());
        closeText.setTextSize(ACTION_LABEL_SP);
        closeText.setTypeface(null, Typeface.BOLD);
        closeText.setGravity(Gravity.CENTER);
        closeText.setPadding(dp(context, 26), dp(context, 10), dp(context, 26), dp(context, 10));
        closeText.setMinHeight(dp(context, 48));
        closeText.setBackground(rowRipple(context, dp(context, 12)));
        closeText.setClickable(true);
        closeText.setFocusable(true);
        LinearLayout.LayoutParams closeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        closeLp.gravity = Gravity.CENTER_HORIZONTAL;
        closeLp.topMargin = dp(context, 26);
        closeText.setLayoutParams(closeLp);
        closeText.setOnClickListener(v -> {
            if (currentDialog != null) {
                try { currentDialog.dismiss(); } catch (Exception ignored) {}
                currentDialog = null;
            }
        });
        mainLayout.addView(closeText);

        return mainLayout;
    }

    /** Settings-app style group header: uppercase, letter-spaced, muted. */
    private static TextView sectionHeader(Context context, String text) {
        TextView header = new TextView(context);
        header.setText(text == null ? "" : text.toUpperCase(java.util.Locale.getDefault()));
        header.setTextColor(C_TEXT2);
        // Prototype .group-label: 13sp / 600 / .13em, 32/14 margins.
        header.setTextSize(FOOTNOTE_SP);
        header.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        header.setLetterSpacing(0.13f);
        header.setPadding(dp(context, 2), dp(context, 32), dp(context, 2), dp(context, 14));
        return header;
    }

    private static LinearLayout createGroupCard(Context context) {
        return createGroupCard(context, false);
    }

    /** @param featList main-menu list groups use the larger prototype .feat-list metrics
     *                  (30dp radius, divider inset 86dp/18dp past the 52dp icon column). */
    private static LinearLayout createGroupCard(Context context, boolean featList) {
        if (gridBuild) return new TileGroup(context);
        LinearLayout group = new LinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable groupBg = new GradientDrawable();
        groupBg.setColor(C_CARD);
        groupBg.setCornerRadius(featList ? dp(context, 30) : dp(context, 26));
        groupBg.setStroke(dp(context, 1), C_HAIRLINE);
        group.setBackground(groupBg);
        // Prototype .group: no inner padding; rows carry their own inset.
        group.setPadding(0, 0, 0, 0);
        // Prototype .row + .row::before: 1px hairline, inset past the icon column.
        GradientDrawable divider = new GradientDrawable();
        divider.setColor(C_HAIRLINE);
        divider.setSize(1, Math.max(1, dp(context, 1)));
        group.setDividerDrawable(featList
                ? new android.graphics.drawable.InsetDrawable(divider, dp(context, 86), 0, dp(context, 18), 0)
                : new android.graphics.drawable.InsetDrawable(divider, dp(context, 61), 0, 0, 0));
        group.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        return group;
    }

    /** Grid view: adds tiles two per line; an odd last tile keeps half width. */
    private static final class TileGroup extends LinearLayout {
        private LinearLayout line;
        private View filler;

        TileGroup(Context context) {
            super(context);
            setOrientation(VERTICAL);
        }

        @Override
        public void addView(View tile) {
            int gap = dp(getContext(), 7); // prototype .feat-grid gap 14px (7dp margins)
            LayoutParams lp = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(gap, gap, gap, gap);
            tile.setLayoutParams(lp);
            if (line == null || filler == null) {
                line = new LinearLayout(getContext());
                line.setOrientation(HORIZONTAL);
                super.addView(line);
                line.addView(tile);
                filler = new View(getContext());
                LayoutParams flp = new LayoutParams(0, 1, 1f);
                flp.setMargins(gap, gap, gap, gap);
                line.addView(filler, flp);
            } else {
                line.removeView(filler);
                filler = null;
                line.addView(tile);
            }
        }
    }

    /** labelWithEmoji carries an emoji since it's shared with the companion app's plain-text
     *  menu (which still wants it) — but here a real vector icon renders in the chip instead,
     *  so the emoji is stripped. Translators place it on either side of the text (leading in
     *  most locales, trailing in Arabic), so this strips from whichever end it's on rather than
     *  assuming a fixed position. */
    private static View createMenuRow(Context context, int iconRes, String labelWithEmoji, String accentHex, Runnable onClick) {
        return createMenuRow(context, iconRes, labelWithEmoji, accentHex, onClick, null);
    }

    /** "N on" / "Off" for a category, read live from FeatureFlags (counted every time the menu opens). */
    private static String onCount(Context context, String... flagNames) {
        return onCount(context, 0, flagNames);
    }

    /** Navigation: the switch count, plus "· Tab order changed" when the tab order isn't Instagram's. */
    private static String navCount(Context context) {
        String base = sectionCount(context, "navigation", "hideTabHome", "hideTabReels", "hideTabCreate", "hideTabMessages",
                "hideTabActivity", "hideTabProfile", "disableSwipeToCamera", "backLeavesHome");
        return io.github.somilkhan.instaeclipse2.mods.ui.DistractionFreeUIHook.isCustomTabOrder(FeatureFlags.navTabOrder)
                ? base + " · " + I18n.t(context, R.string.nav_tab_order_changed) : base;
    }

    private static String onCount(Context context, int extra, String... flagNames) {
        int on = extra;
        for (String name : flagNames) {
            try {
                java.lang.reflect.Field f = FeatureFlags.class.getField(name);
                if (f.getType() == boolean.class && f.getBoolean(null)) on++;
            } catch (Throwable ignored) {}
        }
        return on > 0 ? I18n.t(context, R.string.feat_count_on, on) : I18n.t(context, R.string.feat_count_off);
    }

    // ==== SECTION COUNTS FROM RENDERED ROWS ====
    // A section's "N on" is counted from the ToggleRows its builder actually rendered:
    // builders register their layout (registerSectionToggleRows) before showing, and the
    // count reads isChecked() on those same rows. Enable-all / mode masters are controls,
    // not features, and are excluded (mirrors the companion count definition). The flag
    // lists passed to sectionCount are the cold-start fallback before a section is first
    // built; they must list exactly the section's rendered feature toggles.

    private static final java.util.Map<String, java.util.List<ToggleRow>> SECTION_TOGGLE_ROWS =
            new java.util.HashMap<>();

    private static void registerSectionToggleRows(String sectionId, View root) {
        java.util.List<ToggleRow> rows = new java.util.ArrayList<>();
        collectToggleRows(root, rows);
        if (!rows.isEmpty()) SECTION_TOGGLE_ROWS.put(sectionId, rows);
    }

    private static void collectToggleRows(View v, java.util.List<ToggleRow> out) {
        if (v instanceof ToggleRow && !((ToggleRow) v).isCountExcluded()) out.add((ToggleRow) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectToggleRows(g.getChildAt(i), out);
        }
    }

    private static String sectionCount(Context context, String sectionId, String... flagNames) {
        return sectionCount(context, sectionId, 0, flagNames);
    }

    private static String sectionCount(Context context, String sectionId, int extra, String... flagNames) {
        java.util.List<ToggleRow> rows = SECTION_TOGGLE_ROWS.get(sectionId);
        if (rows != null && !rows.isEmpty()) {
            int on = extra;
            for (ToggleRow r : rows) if (r.isChecked()) on++;
            return on > 0 ? I18n.t(context, R.string.feat_count_on, on) : I18n.t(context, R.string.feat_count_off);
        }
        return onCount(context, extra, flagNames);
    }

    // ==== FLAG-BOUND ROWS ====
    // Rows bound to a FeatureFlags boolean by field name (read/written by reflection, like onCount),
    // so a menu is just a list of rows and no index→flag switch has to be kept in step with it.

    private static boolean flagValue(String flag) {
        try {
            return FeatureFlags.class.getField(flag).getBoolean(null);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void setFlagValue(String flag, boolean value) {
        try {
            FeatureFlags.class.getField(flag).setBoolean(null, value);
        } catch (Throwable ignored) {}
    }

    /** Switch for FeatureFlags.{flag}: toggling sets the flag, saves, then runs {@code after} (may be null). */
    private static ToggleRow flagSwitch(Context context, int iconRes, String accentHex, int labelRes, String flag, Runnable after) {
        ToggleRow row = createSwitch(context, iconRes, accentHex, restartLabel(context, I18n.t(context, labelRes), flag), flagValue(flag));
        if (NEW_FLAGS.contains(flag)) row.markNew();
        row.setOnCheckedChangeListener((b, checked) -> {
            setFlagValue(flag, checked);
            SettingsManager.saveAllFlags();
            if (after != null) after.run();
        });
        return row;
    }

    /** FeatureFlags switches added in this release (catalog entries carry their own "since"). */
    static final java.util.Set<String> NEW_FLAGS = java.util.Collections.unmodifiableSet(new java.util.HashSet<>(
            java.util.Arrays.asList("profileFollowsYouLabel", "confirmFollow", "confirmUnfollow")));

    /** Appends "Restart Instagram to apply" for features that only install at startup. */
    private static String restartLabel(Context context, String label, String flag) {
        return io.github.somilkhan.instaeclipse2.utils.feature.RestartRequired.withNote(
                label, flag, I18n.t(context, R.string.ig_feat_restart_needed));
    }

    private static ToggleRow flagSwitch(Context context, int iconRes, String accentHex, int labelRes, String flag) {
        return flagSwitch(context, iconRes, accentHex, labelRes, flag, null);
    }

    /** Switch for an Extras feature, with the label and icon from its ExtrasFeatures entry. */
    private static ToggleRow extraSwitch(Context context, String accentHex, String flag, Runnable after) {
        ExtrasFeatures.Entry e = ExtrasFeatures.entry(flag);
        return flagSwitch(context, e.icon, accentHex, e.label, flag, after);
    }

    private static ToggleRow extraSwitch(Context context, String accentHex, String flag) {
        return extraSwitch(context, accentHex, flag, null);
    }

    /**
     * Adds the "Enable/Disable all" master switch plus a card holding {@code rows} to layout. The
     * master flips every row (each row's own listener sets its flag); any row change re-syncs it.
     * Returns the card so a menu can append extra rows to it.
     */
    private static LinearLayout addMasterGroup(Context context, LinearLayout layout, ToggleRow... rows) {
        ToggleRow master = createSwitch(context, I18n.t(context, R.string.ig_dialog_enable_disable_all), areAllEnabled(rows));
        master.markCountExcluded();
        CompoundButton.OnCheckedChangeListener flipAll = (b, checked) -> {
            for (ToggleRow r : rows) r.setChecked(checked);
        };
        master.setOnCheckedChangeListener(flipAll);
        for (ToggleRow r : rows) {
            r.addOnCheckedChangeListener((b, checked) -> {
                master.setOnCheckedChangeListener(null);
                master.setChecked(areAllEnabled(rows));
                master.setOnCheckedChangeListener(flipAll);
            });
        }

        layout.addView(createDivider(context));
        layout.addView(createEnableAllSwitch(context, master));
        layout.addView(createDivider(context));
        LinearLayout group = cardOf(context, rows);
        layout.addView(group);
        return group;
    }

    /** A grouped card holding the given rows. */
    private static LinearLayout cardOf(Context context, View... rows) {
        LinearLayout group = card(context);
        for (View r : rows) group.addView(r);
        return group;
    }

    /** InstaEclipse's own version, read from the module APK (works inside Instagram's process). */
    private static String moduleVersion(Context context) {
        try {
            String apk = io.github.somilkhan.instaeclipse2.Xposed.Module.moduleSourceDir;
            if (apk != null) {
                android.content.pm.PackageInfo pi = context.getPackageManager().getPackageArchiveInfo(apk, 0);
                if (pi != null && pi.versionName != null) return "v" + pi.versionName;
            }
        } catch (Throwable ignored) {}
        return I18n.t(context, R.string.version);
    }

    private static String hostVersion(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    /**
     * Version + health line under the menu title: InstaEclipse version, Instagram version, and how
     * many enabled features actually hooked on this Instagram build. Tapping the health chip lists
     * the ones that did not, which is what to check after Instagram updates itself.
     */
    private static View buildStatusChips(Context context) {
        // Prototype .ig-pills: flex-wrap centered row, no horizontal scrolling/cut-off.
        FlowLayout box = new FlowLayout(context);
        box.setPadding(dp(context, 20), dp(context, 6), dp(context, 20), dp(context, 6));
        // Prototype status pills: Eclipse version, Instagram version, then health.
        box.addView(statusChip(context, I18n.t(context, R.string.menu_chip_eclipse, moduleVersion(context)), C_TEXT2, null));
        box.addView(statusChip(context, I18n.t(context, R.string.menu_chip_instagram, hostVersion(context)), C_TEXT2, null));

        java.util.Map<String, FeatureStatusTracker.HealthState> status = FeatureStatusTracker.getHealthStatus();
        java.util.List<String> runtime = new java.util.ArrayList<>();
        java.util.List<String> installed = new java.util.ArrayList<>();
        java.util.List<String> unverified = new java.util.ArrayList<>();
        java.util.List<String> failed = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, FeatureStatusTracker.HealthState> e : status.entrySet()) {
            String label = FeatureStatusTracker.getLabel(context, e.getKey());
            switch (e.getValue()) {
                case RUNTIME_OBSERVED: runtime.add(label); break;
                case INSTALLED: installed.add(label); break;
                case FAILED: failed.add(label + " — " + FeatureStatusTracker.getFailureReason(e.getKey())); break;
                case NOT_EXERCISED:
                default: unverified.add(label); break;
            }
        }
        java.util.Collections.sort(runtime);
        java.util.Collections.sort(installed);
        java.util.Collections.sort(unverified);
        java.util.Collections.sort(failed);
        int total = status.size();
        if (total > 0) {
            int color = !failed.isEmpty() ? C_DANGER
                    : (!installed.isEmpty() || !unverified.isEmpty()) ? C_MEDIA : C_SUCCESS;
            String summary = I18n.t(context, R.string.menu_health_summary,
                    runtime.size(), installed.size(), unverified.size(), failed.size());
            View health = statusChip(context, "●  " + summary, color, v -> {
                StringBuilder msg = new StringBuilder(I18n.t(context, R.string.menu_health_note));
                appendHealthGroup(msg, I18n.t(context, R.string.menu_health_runtime, runtime.size()), runtime);
                appendHealthGroup(msg, I18n.t(context, R.string.menu_health_installed, installed.size()), installed);
                appendHealthGroup(msg, I18n.t(context, R.string.menu_health_unverified, unverified.size()), unverified);
                appendHealthGroup(msg, I18n.t(context, R.string.menu_health_failed, failed.size()), failed);
                showSimpleDialog(context, I18n.t(context, R.string.menu_health_title), msg.toString());
            });
            box.addView(health);
        }
        return box;
    }

    private static void appendHealthGroup(StringBuilder out, String heading, java.util.List<String> rows) {
        if (rows.isEmpty()) return;
        out.append("\n\n").append(heading);
        for (String row : rows) out.append("\n•  ").append(row);
    }

    private static TextView statusChip(Context context, String text, int textColor, View.OnClickListener onClick) {
        TextView chip = new TextView(context);
        chip.setText(text);
        chip.setTextColor(textColor);
        // Prototype .ig-pill: 13sp / 550, 14/7 padding, full pill radius, hairline border.
        chip.setTextSize(FOOTNOTE_SP);
        chip.setTypeface(Typeface.create(Typeface.DEFAULT, 550, false));
        chip.setSingleLine(true);
        chip.setPadding(dp(context, 14), dp(context, 7), dp(context, 14), dp(context, 7));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_CARD);
        bg.setCornerRadius(dp(context, 20));
        bg.setStroke(dp(context, 1), C_HAIRLINE);
        chip.setBackground(bg);
        chip.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (onClick != null) {
            chip.setClickable(true);
            chip.setOnClickListener(onClick);
        }
        return chip;
    }

    /** Wrapping row layout for the status pills: children flow onto centered lines with an
     *  8dp gap (prototype .ig-pills flex-wrap), instead of one scrollable/clipped line. */
    private static final class FlowLayout extends ViewGroup {
        private final int gap;

        FlowLayout(Context context) {
            super(context);
            gap = dp(context, 8);
        }

        private static int avail(int spec) {
            return MeasureSpec.getMode(spec) == MeasureSpec.UNSPECIFIED
                    ? Integer.MAX_VALUE / 2 : MeasureSpec.getSize(spec);
        }

        private static int childW(View v) {
            MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
            return v.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
        }

        private static int childH(View v) {
            MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
            return v.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int maxW = Math.max(0, avail(widthSpec) - getPaddingLeft() - getPaddingRight());
            int totalH = getPaddingTop() + getPaddingBottom();
            int lineW = 0, lineH = 0, widest = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (v.getVisibility() == GONE) continue;
                v.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
                        MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int cw = childW(v), ch = childH(v);
                if (lineW > 0 && lineW + gap + cw > maxW) {
                    totalH += lineH + gap;
                    widest = Math.max(widest, lineW);
                    lineW = 0; lineH = 0;
                }
                if (lineW > 0) lineW += gap;
                lineW += cw;
                lineH = Math.max(lineH, ch);
            }
            widest = Math.max(widest, lineW);
            totalH += lineH;
            setMeasuredDimension(
                    resolveSize(widest + getPaddingLeft() + getPaddingRight(), widthSpec),
                    resolveSize(totalH, heightSpec));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight());
            int lineY = getPaddingTop();
            java.util.List<View> line = new java.util.ArrayList<>();
            int lineW = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                if (v.getVisibility() == GONE) continue;
                int cw = childW(v), ch = childH(v);
                if (lineW > 0 && lineW + gap + cw > maxW) {
                    layoutLine(line, lineW, lineY, maxW);
                    lineY += lineH + gap;
                    line.clear(); lineW = 0; lineH = 0;
                }
                if (lineW > 0) lineW += gap;
                line.add(v);
                lineW += cw;
                lineH = Math.max(lineH, ch);
            }
            layoutLine(line, lineW, lineY, maxW);
        }

        private void layoutLine(java.util.List<View> line, int lineW, int lineY, int maxW) {
            int x = getPaddingLeft() + Math.max(0, (maxW - lineW) / 2);
            for (View v : line) {
                MarginLayoutParams lp = (MarginLayoutParams) v.getLayoutParams();
                int cx = x + lp.leftMargin;
                int cy = lineY + lp.topMargin;
                v.layout(cx, cy, cx + v.getMeasuredWidth(), cy + v.getMeasuredHeight());
                x += childW(v) + gap;
            }
        }
    }

    private static View createMenuRow(Context context, int iconRes, String labelWithEmoji, String accentHex,
                                      Runnable onClick, String subtitleText) {
        return createMenuRow(context, iconRes, labelWithEmoji, accentHex, onClick, subtitleText, null);
    }

    /**
     * Main-menu entry: icon chip, title, one-line description (MenuDescriptions) and the live
     * "N on" count. In Grid view the same parts are stacked on a tile.
     */
    private static View createMenuRow(Context context, int iconRes, String labelWithEmoji, String accentHex,
                                      Runnable onClick, String subtitleText, String descKey) {
        int descRes = MenuDescriptions.of(descKey);
        if (descRes == 0 && !gridBuild) return createPlainMenuRow(context, iconRes, labelWithEmoji, accentHex, onClick, subtitleText, descKey);
        String desc = descRes == 0 ? null : I18n.t(context, descRes);
        boolean off = subtitleText == null || subtitleText.equals(I18n.t(context, R.string.feat_count_off));
        int countColor = off ? C_TEXT2 : io.github.somilkhan.instaeclipse2.utils.ui.Contrast.ensure(
                Color.parseColor(accentHex), C_CARD, 4.5);

        TextView title = new TextView(context);
        title.setText(stripEdgeEmoji(labelWithEmoji));
        title.setTextColor(C_TEXT);
        title.setTextSize(ROW_TITLE_SP);
        // Prototype .row-title: 16sp / 550 / -.01em.
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 550, false));
        title.setLetterSpacing(-0.01f);
        TextView descView = null;
        if (desc != null && !desc.isEmpty()) {
            descView = new TextView(context);
            descView.setText(desc);
            descView.setTextColor(C_TEXT2);
            descView.setTextSize(DESCRIPTION_SP);
        }
        TextView count = null;
        if (subtitleText != null) {
            count = new TextView(context);
            count.setText(subtitleText);
            count.setTextColor(countColor);
            count.setTextSize(CAPTION_SP);
            count.setSingleLine(true);
        }

        if (gridBuild) {
            // Prototype .feat-card: centered title, sticker artwork in the middle,
            // description below it. Artwork height is a fixed 45dp (same value as
            // the companion's glass_tile_scene_view_height token), not a weight
            // flex: with weight 1 the tile measured the artwork at its intrinsic
            // 106dp, so the 170dp floor alone never shrank the measured tile.
            // Fonts unchanged; artwork stays FIT_CENTER (no squash).
            LinearLayout tile = new LinearLayout(context);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 12));
            tile.setMinimumHeight(dp(context, 170));
            GradientDrawable bg = roundedColor(C_CARD, dp(context, 28));
            bg.setStroke(dp(context, 1), C_HAIRLINE);
            tile.setBackground(bg);
            tile.setForeground(rowRipple(context, dp(context, 28)));
            tile.setClickable(true);
            tile.setFocusable(true);
            title.setTextSize(TILE_TITLE_SP);
            title.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
            title.setLetterSpacing(-0.015f);
            title.setLineSpacing(0, 1.22f);
            title.setGravity(Gravity.CENTER);
            title.setMaxLines(2);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            tile.addView(title);
            ImageView artwork = sticker(context, descKey);
            if (artwork != null) {
                LinearLayout.LayoutParams artworkLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 45), 0f);
                artworkLp.topMargin = dp(context, 4);
                artworkLp.bottomMargin = dp(context, 4);
                artwork.setLayoutParams(artworkLp);
                tile.addView(artwork);
            } else {
                // No scene for this key (restart, cache, ...): the icon tile fills the middle.
                View chip = buildIconChip(context, iconRes, accentHex);
                LinearLayout.LayoutParams chipLp = (LinearLayout.LayoutParams) chip.getLayoutParams();
                chipLp.width = chipLp.height = dp(context, 36);
                chipLp.rightMargin = 0;
                chipLp.gravity = Gravity.CENTER_HORIZONTAL;
                chipLp.topMargin = dp(context, 4);
                chipLp.bottomMargin = dp(context, 4);
                chip.setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10));
                if (chip.getBackground() instanceof GradientDrawable) {
                    ((GradientDrawable) chip.getBackground()).setCornerRadius(dp(context, 16));
                }
                chip.setLayoutParams(chipLp);
                tile.addView(chip);
            }
            if (descView != null) {
                descView.setTextSize(BODY_SP);
                descView.setLineSpacing(0, 1.42f);
                descView.setGravity(Gravity.CENTER);
                descView.setMinHeight(dp(context, 40));
                descView.setMaxLines(2);
                descView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                descView.setPadding(0, dp(context, 4), 0, 0);
                tile.addView(descView);
            }
            if (count != null) {
                count.setGravity(Gravity.CENTER);
                count.setPadding(0, dp(context, 8), 0, 0);
                tile.addView(count);
            }
            tile.setContentDescription(stripEdgeEmoji(labelWithEmoji));
            tile.setOnClickListener(v -> { currentMenu = descKey; onClick.run(); });
            return tile;
        }

        // Prototype .feat-list .row: 21/18 padding, 52dp icon tile (16dp radius, 16dp gap),
        // 19sp/600 title, 15sp sub at 1.42 line height.
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 18), dp(context, 21), dp(context, 18), dp(context, 21));
        row.setClickable(true);
        row.setFocusable(true);
        row.setMinimumHeight(dp(context, 56));
        row.setBackground(rowRipple(context, dp(context, 16)));
        title.setTextSize(LIST_ROW_TITLE_SP);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        title.setLetterSpacing(-0.015f);

        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(title);
        if (descView != null) {
            descView.setTextSize(BODY_SP);
            descView.setLineSpacing(0, 1.42f);
            descView.setMaxLines(2);
            descView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            descView.setPadding(0, dp(context, 3), 0, 0);
            texts.addView(descView);
        }
        View chip = buildIconChip(context, iconRes, accentHex);
        LinearLayout.LayoutParams chipLp = (LinearLayout.LayoutParams) chip.getLayoutParams();
        chipLp.width = chipLp.height = dp(context, 52);
        chipLp.rightMargin = dp(context, 16);
        chip.setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14));
        if (chip.getBackground() instanceof GradientDrawable) {
            ((GradientDrawable) chip.getBackground()).setCornerRadius(dp(context, 16));
        }
        chip.setLayoutParams(chipLp);
        row.addView(chip);
        row.addView(texts);
        if (count != null) {
            count.setTextSize(FOOTNOTE_SP);
            count.setTypeface(Typeface.create(Typeface.DEFAULT, 650, false));
            count.setPadding(dp(context, 8), 0, dp(context, 2), 0);
            // The count is unbounded text ("9 on · Tab order changed", doubled at 2x font scale):
            // cap it so it can never squeeze the weighted title column down to zero width.
            count.setEllipsize(android.text.TextUtils.TruncateAt.END);
            count.setMaxWidth(dp(context, 96));
            row.addView(count);
        }
        View chevron = glyph(context, R.drawable.ic_chevron_right, "\u203A", C_TEXT2, 21);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(context, 21), dp(context, 21));
        chevLp.leftMargin = dp(context, 2);
        chevron.setLayoutParams(chevLp);
        row.addView(chevron);
        row.setOnClickListener(v -> { currentMenu = descKey; onClick.run(); });
        return row;
    }

    /** Row without a description (search results). */
    private static View createPlainMenuRow(Context context, int iconRes, String labelWithEmoji, String accentHex,
                                           Runnable onClick, String subtitleText, String menuKey) {
        String label = stripEdgeEmoji(labelWithEmoji);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        // Same prototype .row metrics as the main-menu rows (15/16 padding).
        row.setPadding(dp(context, 16), dp(context, 15), dp(context, 16), dp(context, 15));
        row.setClickable(true);
        row.setFocusable(true);
        row.setMinimumHeight(dp(context, 48)); // touch target (A10 / Phase 4)
        row.setBackground(rowRipple(context, dp(context, 16)));

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(ROW_TITLE_SP);
        labelView.setTextColor(C_TEXT);
        View labelBlock = labelView;
        if (subtitleText != null) {
            LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(labelView);
            TextView sub = new TextView(context);
            sub.setText(subtitleText);
            sub.setTextSize(DESCRIPTION_SP);
            boolean off = subtitleText.equals(I18n.t(context, R.string.feat_count_off));
            // accent text kept readable on the card (WCAG AA 4.5:1)
            sub.setTextColor(off ? C_TEXT2 : io.github.somilkhan.instaeclipse2.utils.ui.Contrast.ensure(
                    Color.parseColor(accentHex), C_CARD, 4.5));
            texts.addView(sub);
            labelBlock = texts;
        }
        labelBlock.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        View chevron = glyph(context, R.drawable.ic_chevron_right, "\u203A", C_TEXT2, 20);
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20));
        chevLp.rightMargin = dp(context, 4);
        chevron.setLayoutParams(chevLp);

        row.addView(buildIconChip(context, iconRes, accentHex));
        row.addView(labelBlock);
        row.addView(chevron);
        row.setOnClickListener(v -> { currentMenu = menuKey; onClick.run(); });
        return row;
    }

    private static GradientDrawable roundedColor(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp);
        return d;
    }

    // Matches a run of emoji-ish codepoints (Unicode "Symbol, Other"/"Symbol, Modifier" plus
    // variation selectors and ZWJ) anchored to either end of the string, with any adjoining
    // whitespace. \p{So} covers the vast majority of emoji; the rest are combining marks used
    // alongside them (skin tone modifiers, VS16, ZWJ for multi-part emoji).
    private static final java.util.regex.Pattern LEADING_EMOJI =
            java.util.regex.Pattern.compile("^[\\p{So}\\p{Sk}\\u200D\\uFE0F]+\\s*");
    private static final java.util.regex.Pattern TRAILING_EMOJI =
            java.util.regex.Pattern.compile("\\s*[\\p{So}\\p{Sk}\\u200D\\uFE0F]+$");

    private static String stripEdgeEmoji(String text) {
        String stripped = LEADING_EMOJI.matcher(text).replaceFirst("");
        stripped = TRAILING_EMOJI.matcher(stripped).replaceFirst("");
        return stripped.trim();
    }


    private static void showGhostQuickToggleOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        // Create switches for customizing what gets toggled
        ToggleRow[] toggleSwitches = new ToggleRow[]{
                createSwitch(context, R.drawable.ic_eye_off, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_hide_seen),           FeatureFlags.quickToggleSeen),
                createSwitch(context, R.drawable.ic_chat, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_hide_typing),         FeatureFlags.quickToggleTyping),
                createSwitch(context, R.drawable.ic_camera, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_disable_screenshot),  FeatureFlags.quickToggleScreenshot),
                createSwitch(context, R.drawable.ic_eye_off, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_hide_view_once),      FeatureFlags.quickToggleViewOnce),
                createSwitch(context, R.drawable.ic_story_ring, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_hide_story_seen),     FeatureFlags.quickToggleStory),
                createSwitch(context, R.drawable.ic_live, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_hide_live_seen),      FeatureFlags.quickToggleLive),
                createSwitch(context, R.drawable.ic_timer, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_keep_ephemeral),      FeatureFlags.quickToggleEphemeral),
                createSwitch(context, R.drawable.ic_eye, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_permanent_view),      FeatureFlags.quickTogglePermanentView),
                createSwitch(context, R.drawable.ic_camera, A_PRIVACY, I18n.t(context, R.string.ig_dialog_quick_allow_screenshots),   FeatureFlags.quickToggleAllowScreenshots)};

        // Create Enable/Disable All switch
        ToggleRow enableAllSwitch = createSwitch(context, I18n.t(context, R.string.ig_dialog_enable_disable_all), areAllEnabled(toggleSwitches));

        // Master listener
        enableAllSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            for (ToggleRow s :toggleSwitches) {
                s.setChecked(isChecked);
            }
        });

        // Individual switch listeners (update master switch automatically)
        for (int i = 0; i < toggleSwitches.length; i++) {
            final int index = i;
            toggleSwitches[i].setOnCheckedChangeListener((buttonView, isChecked) -> {
                enableAllSwitch.setOnCheckedChangeListener(null);
                enableAllSwitch.setChecked(areAllEnabled(toggleSwitches));
                enableAllSwitch.setOnCheckedChangeListener((buttonView2, isChecked2) -> {
                    for (ToggleRow s2 :toggleSwitches) {
                        s2.setChecked(isChecked2);
                    }
                });

                // Update corresponding FeatureFlag instantly
                switch (index) {
                    case 0:
                        FeatureFlags.quickToggleSeen = isChecked;
                        break;
                    case 1:
                        FeatureFlags.quickToggleTyping = isChecked;
                        break;
                    case 2:
                        FeatureFlags.quickToggleScreenshot = isChecked;
                        break;
                    case 3:
                        FeatureFlags.quickToggleViewOnce = isChecked;
                        break;
                    case 4:
                        FeatureFlags.quickToggleStory = isChecked;
                        break;
                    case 5:
                        FeatureFlags.quickToggleLive = isChecked;
                        break;
                    case 6:
                        FeatureFlags.quickToggleEphemeral = isChecked;
                        break;
                    case 7:
                        FeatureFlags.quickTogglePermanentView = isChecked;
                        break;
                    case 8:
                        FeatureFlags.quickToggleAllowScreenshots = isChecked;
                        break;
                }

                // Save immediately
                SettingsManager.saveAllFlags();

                // Update ghost emoji immediately
                Activity activity = UIHookManager.getCurrentActivity();
                if (activity != null) {
                    GhostEmojiManager.addGhostEmojiNextToInbox(activity, GhostModeUtils.isGhostModeActive());
                }
            });
        }


        // Add views to layout
        layout.addView(createDivider(context)); // Divider above
        layout.addView(createEnableAllSwitch(context, enableAllSwitch)); // Styled enable all switch
        layout.addView(createDivider(context)); // Divider below

        for (ToggleRow s :toggleSwitches) {
            layout.addView(s);
        }

        // Show dialog
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_quick_toggle), layout, () -> {
        });

    }


    private static View createDivider(Context context) {
        // Low-key spacer rather than a hard hairline — the grouped cards already delimit content,
        // so loose full-width rules between them looked dated. Kept as a small transparent gap.
        View divider = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 8));
        divider.setLayoutParams(params);
        divider.setBackgroundColor(Color.TRANSPARENT);
        return divider;
    }

    /** Thin inset hairline for separating rows *inside* a grouped card (e.g. radio lists). */
    private static View createHairline(Context context) {
        View line = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 1));
        params.setMargins(dp(context, 14), 0, dp(context, 14), 0);
        line.setLayoutParams(params);
        line.setBackgroundColor(C_HAIRLINE);
        return line;
    }

    /** Rounded ripple for any tappable row; falls back to a pressed-state drawable if unavailable. */
    private static Drawable rowRipple(Context ctx, int cornerPx) {
        try {
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(Color.WHITE);
            mask.setCornerRadius(cornerPx);
            return new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(C_PRESSED), null, mask);
        } catch (Throwable t) {
            StateListDrawable sld = new StateListDrawable();
            sld.addState(new int[]{android.R.attr.state_pressed}, roundedColor(C_PRESSED, cornerPx));
            sld.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
            return sld;
        }
    }

    /** One rounded "card" container idiom (matches the main menu) for grouping section rows. */
    private static LinearLayout card(Context ctx) {
        LinearLayout group = new LinearLayout(ctx);
        group.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_CARD);
        bg.setCornerRadius(dp(ctx, 26));
        bg.setStroke(dp(ctx, 1), C_HAIRLINE);
        group.setBackground(bg);
        group.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(ctx, 16);
        group.setLayoutParams(lp);
        return group;
    }

    /**
     * Clears the application's cache and restarts it.
     * Works for any package name this module is running in.
     *
     * @param context The application context.
     */
    private static void restartApp(Context context) {
        try {
            String packageName = context.getPackageName();
            Intent launchIntent = context.getPackageManager().getLaunchIntentForPackage(packageName);

            if (launchIntent != null) {
                clearAppCache(context);
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launchIntent);
                Runtime.getRuntime().exit(0);
            } else {
                io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_restart_not_found), Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            String packageName = context.getPackageName();
            ModuleLog.line("Eclipse 2: Restart failed for " + packageName + " - " + e.getMessage());
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_restart_failed, e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Clears the cache directory for the current application.
     *
     * @param context The application context.
     */
    private static void clearAppCache(Context context) {
        try {
            File cacheDir = context.getCacheDir();
            if (cacheDir != null && cacheDir.isDirectory()) {
                deleteRecursive(cacheDir);
                ModuleLog.line("Eclipse 2: Cache cleared for " + context.getPackageName());
            } else {
                ModuleLog.line("Eclipse 2: Cache directory not found for " + context.getPackageName());
            }
        } catch (Exception e) {
            ModuleLog.line("Eclipse 2: Failed to clear cache for " + context.getPackageName() + " - " + e.getMessage());
        }
    }

    /**
     * Recursively deletes a file or directory.
     *
     * @param fileOrDirectory The file or directory to delete.
     */
    private static void deleteRecursive(File fileOrDirectory) {
        if (fileOrDirectory.isDirectory()) {
            File[] children = fileOrDirectory.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        // A direct result for a file or an empty directory
        fileOrDirectory.delete();
    }


    // ==== SECTIONS ====

    @SuppressLint("SetTextI18n")
    /**
     * Launches Instagram's developer settings. Needs Developer mode on: the gate hook reads the
     * flag live and the toggle installs the MobileConfig override, so no restart is needed once
     * DexKit is ready (otherwise it applies on the next start).
     */
    private static void openInstagramDevOptions(Context context) {
        if (!FeatureFlags.isDevEnabled) {
            showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_dev_open_ig),
                    I18n.t(context, R.string.ig_dialog_dev_open_ig_needs_dev));
            return;
        }
        Activity activity = UIHookManager.getCurrentActivity();
        if (activity == null || activity.isFinishing()) {
            showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_instagram_not_ready));
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("instagram://settings_devoptions"));
            i.setPackage(activity.getPackageName());
            activity.startActivity(i);
        } catch (Throwable t) {
            ModuleLog.line("Eclipse 2 | ❌ Failed to open Instagram developer options: " + t);
            showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_unable_open_ui));
        }
    }

    private static void showDevOptions(Context context) {
        currentMenu = "dev";
        LinearLayout layout = createSwitchLayout(context);

        // Developer Mode Switch
        ToggleRow devModeSwitch = createSwitch(context, R.drawable.ic_terminal, A_PRIMARY, I18n.t(context, R.string.ig_dialog_dev_enable), FeatureFlags.isDevEnabled);
        devModeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            FeatureFlags.isDevEnabled = isChecked;
            SettingsManager.saveAllFlags();
            // The gate hook reads the flag live; this installs the part that only used to
            // run during the startup sweep, so the change applies without a restart.
            DevOptionsUnlockHook.onDevModeChanged(isChecked);
        });

        layout.addView(devModeSwitch);
        layout.addView(createDivider(context));

        // Opens Instagram's own internal developer settings (deep link settings_devoptions). The
        // screen is an on-demand module that Instagram may download the first time it opens.
        layout.addView(withNew(context, createActionRow(context, R.drawable.ic_ui_external,
                I18n.t(context, R.string.ig_dialog_dev_open_ig), A_PRIMARY, v -> openInstagramDevOptions(context)), true));

        layout.addView(createActionRow(context, R.drawable.ic_download, I18n.t(context, R.string.ig_dialog_dev_import), A_SUCCESS, v -> {
            Activity instagramActivity = UIHookManager.getCurrentActivity();
            if (instagramActivity != null && !instagramActivity.isFinishing()) {
                Intent importIntent = new Intent();
                importIntent.setComponent(new ComponentName("io.github.somilkhan.instaeclipse2", "io.github.somilkhan.instaeclipse2.mods.devops.config.JsonImportActivity"));
                importIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                importIntent.putExtra("target_package", context.getPackageName());
                try {
                    io.github.somilkhan.instaeclipse2.utils.ipc.CompanionBridge.launchActivity(instagramActivity, importIntent);
                } catch (Exception e) {
                    ModuleLog.line("Eclipse 2 | ❌ Failed to start JsonImportActivity: " + e.getMessage());
                    showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_unable_open_ui));
                }
            } else {
                showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_instagram_not_ready));
            }
        }));

        layout.addView(createActionRow(context, R.drawable.ic_upload, I18n.t(context, R.string.ig_dialog_dev_export), A_PRIMARY, v -> {
            Activity instagramActivity = UIHookManager.getCurrentActivity();
            if (instagramActivity != null && !instagramActivity.isFinishing()) {
                try {
                    File source = new File(context.getFilesDir(), "mobileconfig/mc_overrides.json");
                    if (!source.exists()) {
                        showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_mc_overrides_not_found));
                        return;
                    }
                    String json;
                    try (java.io.InputStream input = new java.io.FileInputStream(source)) {
                        json = io.github.somilkhan.instaeclipse2.utils.ipc.BrokerPayload.readConfig(input);
                    }
                    Intent exportIntent = new Intent();
                    exportIntent.setComponent(new ComponentName("io.github.somilkhan.instaeclipse2", "io.github.somilkhan.instaeclipse2.mods.devops.config.JsonExportActivity"));
                    exportIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    exportIntent.putExtra("json_content", json);
                    io.github.somilkhan.instaeclipse2.utils.ipc.CompanionBridge.launchActivity(instagramActivity, exportIntent);
                } catch (Exception e) {
                    showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_failed_read_config, e.getMessage()));
                }
            } else {
                showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_instagram_not_ready));
            }
        }));

        layout.addView(createActionRow(context, R.drawable.ic_restart, I18n.t(context, R.string.ig_dialog_dev_restore_default_config), A_MEDIA, v -> {
            IeDialog dlg = new IeDialog(context)
                    .title(I18n.t(context, R.string.ig_dialog_dev_restore_default_config))
                    .message(I18n.t(context, R.string.ig_dialog_dev_restore_default_config_confirm));
            dlg.secondary(I18n.t(context, R.string.ig_dialog_cancel), null);
            dlg.primary(I18n.t(context, R.string.ig_dialog_yes), () ->
                    ConfigManager.restoreDefaultConfig(context, Module.moduleSourceDir));
            dlg.show();
        }));

        layout.addView(createDivider(context));

        ToggleRow buildExpiredSwitch = createSwitch(context, R.drawable.ic_block, A_DANGER, I18n.t(context, R.string.ig_dialog_dev_remove_build_expired), FeatureFlags.removeBuildExpiredPopup);
        buildExpiredSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            FeatureFlags.removeBuildExpiredPopup = isChecked;
            SettingsManager.saveAllFlags();
        });
        layout.addView(buildExpiredSwitch);

        // Save current dev mode flag when dialog is closed
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_dev_options), layout, SettingsManager::saveAllFlags);
    }

    /** Viewer for the persistent Unsent Messages log (captured by KeepUnsentMessagesHook). */
    public static void showThreadUnsent(Context context, String threadId) { showThreadUnsent(context, threadId, null); }

    /** Port: {@code onBack} variant. Eclipse 2's section-dialog back stack handles Back,
     *  so this delegates to the 3-arg viewer (the callback is accepted for API compatibility). */
    public static void showThreadUnsent(Context context, String threadId, String chatName, Runnable onBack) {
        showThreadUnsent(context, threadId, chatName);
    }

    /** A typed count, or -1 (keep the real one) when empty or not a number. (Port) */
    public static int parseSpoofCount(String s) {
        try {
            long v = Long.parseLong(s.trim());
            return v < 0 ? -1 : (int) Math.min(v, Integer.MAX_VALUE);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Styled per-thread Unsent Messages viewer, opened from the in-thread bin button. */
    public static void showThreadUnsent(Context context, String threadId, String chatName) {
        LinearLayout layout = createSwitchLayout(context);

        // Never widen to every chat: an unknown thread (null) shows only the entries that were
        // logged without a chat, so one chat's unsent messages can't appear inside another.
        final java.util.List<io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry> entries =
                io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.getForThread(threadId != null ? threadId : "");

        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault());
        final String who = (chatName != null && !chatName.trim().isEmpty()) ? chatName.trim()
                : (threadId != null ? threadId : "unknown");

        if (!entries.isEmpty()) {
            layout.addView(createActionRow(context, R.drawable.ic_upload, I18n.t(context, R.string.ig_dialog_unsent_export), A_PRIMARY, v -> {
                String path = exportUnsentJson(context, who, entries);
                io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, path != null
                        ? I18n.t(context, R.string.ig_dialog_unsent_exported, path)
                        : I18n.t(context, R.string.ig_toast_download_failed, "export"), Toast.LENGTH_LONG).show();
            }));
            layout.addView(createActionRow(context, R.drawable.ic_delete, I18n.t(context, R.string.ig_dialog_unsent_clear), A_DANGER, v -> {
                try {
                    IeDialog dlg = new IeDialog(context)
                            .title(I18n.t(context, R.string.ig_dialog_unsent_clear))
                            .message(I18n.t(context, R.string.ig_dialog_unsent_clear_confirm));
                    dlg.secondary(context.getString(android.R.string.cancel), null);
                    dlg.primary(I18n.t(context, R.string.ig_dialog_unsent_clear_yes), () -> {
                        io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.clearThread(threadId != null ? threadId : "");
                        io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_unsent_cleared), Toast.LENGTH_SHORT).show();
                        showThreadUnsent(context, threadId, who);
                    });
                    dlg.show();
                } catch (Throwable ignored) {}
            }));
            layout.addView(createDivider(context));
        }

        if (entries.isEmpty()) {
            layout.addView(createInfoSection(context, I18n.t(context, R.string.ig_dialog_unsent_title),
                    I18n.t(context, R.string.ig_dialog_unsent_empty)));
        } else {
            // One bordered card per deleted message: sender (accent) and time on top, text below.
            for (int i = 0; i < entries.size(); i++) {
                io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry e = entries.get(i);
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.VERTICAL);
                int pad = dp(context, 14);
                row.setPadding(pad, dp(context, 11), pad, dp(context, 12));
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(C_CARD);
                bg.setCornerRadius(dp(context, 26));
                bg.setStroke(Math.max(1, dp(context, 1)), C_WHITE_ALPHA_20);
                row.setBackground(bg);

                LinearLayout meta = new LinearLayout(context);
                meta.setGravity(Gravity.CENTER_VERTICAL);
                TextView sender = new TextView(context);
                sender.setText(e.sender);
                if (e.sender.isEmpty()) sender.setVisibility(View.GONE);
                sender.setTextColor(accent());
                sender.setTextSize(FOOTNOTE_SP);
                sender.setTypeface(Typeface.DEFAULT_BOLD);
                sender.setSingleLine(true);
                sender.setEllipsize(android.text.TextUtils.TruncateAt.END);
                meta.addView(sender, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView when = new TextView(context);
                when.setText(fmt.format(new java.util.Date(e.time)));
                when.setTextColor(C_TEXT2);
                when.setTextSize(CAPTION_SP);
                when.setPadding(e.sender.isEmpty() ? 0 : dp(context, 8), 0, 0, 0);
                meta.addView(when);

                TextView body = new TextView(context);
                body.setText(e.text);
                body.setTextColor(C_TEXT);
                body.setTextSize(BODY_SP);
                body.setPadding(0, dp(context, 5), 0, 0);
                body.setTextIsSelectable(true);
                row.addView(meta);
                row.addView(body);

                row.addView(createActionRow(context, R.drawable.ic_delete,
                        I18n.t(context, R.string.ie_unsent_remove_copy), A_DANGER, v -> {
                    IeDialog confirmation = new IeDialog(context)
                            .title(I18n.t(context, R.string.ie_unsent_remove_copy))
                            .message(I18n.t(context, R.string.ie_unsent_remove_copy_confirm));
                    confirmation.secondary(context.getString(android.R.string.cancel), null);
                    confirmation.primary(I18n.t(context, R.string.ie_unsent_remove_copy), () -> {
                                io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.RemovalResult result =
                                        io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.removeEntry(e);
                                int notice = result == io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.RemovalResult.REMOVED
                                        ? R.string.ie_unsent_copy_removed
                                        : result == io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.RemovalResult.STALE
                                        ? R.string.ie_unsent_copy_stale : R.string.ie_unsent_copy_remove_failed;
                                if (result != io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.RemovalResult.FAILED)
                                    layout.removeView(row);
                                io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                                        I18n.t(context, notice), Toast.LENGTH_SHORT).show();
                            });
                    confirmation.show();
                }));

                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, i == 0 ? dp(context, 4) : dp(context, 8), 0, 0);
                layout.addView(row, lp);
            }
        }

        showSectionDialog(context, who != null && !who.isEmpty() ? who : I18n.t(context, R.string.ig_dialog_unsent_title), layout, () -> {});
    }

    /** Write the thread's unsent messages as JSON into Download/Eclipse2/<chat>/ ; returns a
     *  display path, or null on failure. Uses MediaStore on API 29+, direct file otherwise. */
    private static String exportUnsentJson(Context context, String chatName,
                                           java.util.List<io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry> entries) {
        try {
            String safe = chatName.replaceAll("[^A-Za-z0-9._-]", "_");
            if (safe.length() > 40) safe = safe.substring(0, 40);
            String fileName = "unsent_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",
                    java.util.Locale.US).format(new java.util.Date()) + ".json";

            org.json.JSONObject root = new org.json.JSONObject();
            root.put("chat", chatName);
            root.put("exported_at", System.currentTimeMillis());
            org.json.JSONArray arr = new org.json.JSONArray();
            java.text.SimpleDateFormat iso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            for (io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry e : entries) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("time", e.time);
                o.put("time_iso", iso.format(new java.util.Date(e.time)));
                if (e.sender != null && !e.sender.isEmpty()) o.put("sender", e.sender);
                o.put("text", e.text);
                arr.put(o);
            }
            root.put("messages", arr);
            byte[] data = root.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            String relDir = "Download/Eclipse2/" + safe;

            if (android.os.Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName);
                cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/json");
                cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, relDir);
                android.net.Uri uri = context.getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    try (java.io.OutputStream os = context.getContentResolver().openOutputStream(uri)) {
                        if (os != null) { os.write(data); os.flush(); }
                    }
                    return relDir + "/" + fileName;
                }
            }
            // Fallback: direct file into public Downloads.
            java.io.File dir = new java.io.File(
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                    "Eclipse2/" + safe);
            if (dir.exists() || dir.mkdirs()) {
                java.io.File out = new java.io.File(dir, fileName);
                try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) { fos.write(data); }
                return out.getAbsolutePath();
            }
            return null;
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse2|UnsentExport) ❌ " + t.getMessage());
            return null;
        }
    }

    private static void showUnsentMessages(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        java.util.List<io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry> entries =
                io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.getAll();

        if (entries.isEmpty()) {
            layout.addView(createInfoSection(context, I18n.t(context, R.string.ig_dialog_ghost_keep_unsent),
                    I18n.t(context, R.string.ig_dialog_unsent_empty)));
            showSectionDialog(context, I18n.t(context, R.string.ig_dialog_unsent_title), layout, () -> {});
            return;
        }

        // Folder drill-down (like the story cache): one folder per chat/thread. Entries come
        // newest-first, so the first non-empty sender seen for a thread is its most recent label.
        java.util.LinkedHashMap<String, java.util.List<io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry>> byThread =
                new java.util.LinkedHashMap<>();
        java.util.HashMap<String, String> nameFor = new java.util.HashMap<>();
        for (io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry e : entries) {
            String key = (e.thread == null || e.thread.isEmpty()) ? "" : e.thread;
            byThread.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(e);
            if (!nameFor.containsKey(key) && e.sender != null && !e.sender.trim().isEmpty()) {
                nameFor.put(key, e.sender.trim());
            }
        }

        LinearLayout foldersCard = card(context);
        for (java.util.Map.Entry<String, java.util.List<io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.Entry>> t : byThread.entrySet()) {
            final String threadId = t.getKey();
            final int count = t.getValue().size();
            // Prefer the live resolved thread name (updated from the header on every thread open) over
            // the per-entry sender captured at log time — the latter can be stale/wrong (e.g. a token
            // grabbed before the name resolved), and the live map is always the most current label.
            String name = io.github.somilkhan.instaeclipse2.utils.ghost.ThreadNames.resolve(threadId);
            if (name == null || name.isEmpty()) {
                name = nameFor.get(threadId); // stored per-entry sender fallback
            }
            if (name == null || name.isEmpty()) {
                name = threadId.isEmpty() ? I18n.t(context, R.string.ig_dialog_unsent_unknown_chat) : threadId;
            }
            final String display = name;
            foldersCard.addView(createActionRow(context, R.drawable.ic_folder,
                    display + "   (" + count + ")", A_PRIVACY,
                    v -> showThreadUnsent(context, threadId.isEmpty() ? null : threadId, display)));
        }
        layout.addView(foldersCard);

        layout.addView(createActionRow(context, R.drawable.ic_delete, I18n.t(context, R.string.ig_dialog_unsent_clear), A_DANGER, v -> {
            try {
                IeDialog dlg = new IeDialog(context)
                        .title(I18n.t(context, R.string.ig_dialog_unsent_clear))
                        .message(I18n.t(context, R.string.ig_dialog_unsent_clear_confirm));
                dlg.secondary(context.getString(android.R.string.cancel), null);
                dlg.primary(I18n.t(context, R.string.ig_dialog_unsent_clear_yes), () -> {
                    io.github.somilkhan.instaeclipse2.utils.ghost.UnsentLog.clear();
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_unsent_cleared), Toast.LENGTH_SHORT).show();
                    showUnsentMessages(context); // refresh
                });
                dlg.show();
            } catch (Throwable ignored) {}
        }));

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_unsent_title), layout, () -> {});
    }


    // ---- Ported value dialogs (device spoof, feed corners, story tray/ring, profile spoof) ----

    static String[] spoofDeviceNames(Context context) {
        String[] ids = io.github.somilkhan.instaeclipse2.mods.misc.DeviceSpoofHook.DEVICES;
        String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            String n = io.github.somilkhan.instaeclipse2.mods.misc.DeviceSpoofHook.deviceName(ids[i]);
            names[i] = n != null ? n : I18n.t(context, R.string.ig_dialog_extras_share_domain_off);
        }
        return names;
    }

    private static String spoofDeviceLabel(Context context) {
        int i = java.util.Arrays.asList(io.github.somilkhan.instaeclipse2.mods.misc.DeviceSpoofHook.DEVICES).indexOf(FeatureFlags.spoofDevice);
        return I18n.t(context, R.string.ig_spoof_device) + "  \u00b7  " + spoofDeviceNames(context)[Math.max(i, 0)];
    }

    /** Which device Instagram sees (FeatureFlags.spoofDevice); applies on the next start. */
    private static void showSpoofDeviceDialog(Context context, TextView label) {
        String[] ids = io.github.somilkhan.instaeclipse2.mods.misc.DeviceSpoofHook.DEVICES;
        int current = Math.max(java.util.Arrays.asList(ids).indexOf(FeatureFlags.spoofDevice), 0);
        new IeDialog(context)
                .title(I18n.t(context, R.string.ig_spoof_device))
                .message(I18n.t(context, R.string.ig_spoof_device_note))
                .choices(spoofDeviceNames(context), current, which -> {
                    FeatureFlags.spoofDevice = ids[which];
                    SettingsManager.saveAllFlags();
                    if (label != null) label.setText(spoofDeviceLabel(context));
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                            I18n.t(context, R.string.ig_toast_restart_manual), Toast.LENGTH_LONG).show();
                })
                .show();
    }

    public static final int[] FEED_CORNER_RADII = {0, 8, 12, 16, 20, 24};

    static String feedCornerName(Context context, int dp) {
        return dp <= 0 ? I18n.t(context, R.string.ig_dialog_extras_share_domain_off) : dp + " dp";
    }

    private static String feedCornerLabel(Context context) {
        return I18n.t(context, R.string.ig_feed_corner_radius) + "  \u00b7  " + feedCornerName(context, FeatureFlags.feedCornerRadius);
    }

    /** Rounded feed post corners: applies to posts as they are laid out. */
    private static void showFeedCornerDialog(Context context, TextView label) {
        CharSequence[] rows = new CharSequence[FEED_CORNER_RADII.length];
        int checked = 0;
        for (int i = 0; i < rows.length; i++) {
            rows[i] = feedCornerName(context, FEED_CORNER_RADII[i]);
            if (FEED_CORNER_RADII[i] == FeatureFlags.feedCornerRadius) checked = i;
        }
        new IeDialog(context)
                .title(I18n.t(context, R.string.ig_feed_corner_radius))
                .choices(rows, checked, which -> {
                    FeatureFlags.feedCornerRadius = FEED_CORNER_RADII[which];
                    SettingsManager.saveAllFlags();
                    if (label != null) label.setText(feedCornerLabel(context));
                })
                .show();
    }

    public static final int[] STORY_TRAY_SIZES = {100, 90, 80, 70, 60, 50};

    private static String storyTraySizeLabel(Context context) {
        return I18n.t(context, R.string.ig_story_tray_size) + "  \u00b7  " + FeatureFlags.storyTrayScale + "%";
    }

    /** Story tray size: applies at once, the tray resizes on its next layout. */
    private static void showStoryTraySizeDialog(Context context, TextView label) {
        CharSequence[] rows = new CharSequence[STORY_TRAY_SIZES.length];
        int checked = 0;
        for (int i = 0; i < rows.length; i++) {
            rows[i] = STORY_TRAY_SIZES[i] + "%";
            if (STORY_TRAY_SIZES[i] == FeatureFlags.storyTrayScale) checked = i;
        }
        new IeDialog(context)
                .title(I18n.t(context, R.string.ig_story_tray_size))
                .choices(rows, checked, which -> {
                    FeatureFlags.storyTrayScale = STORY_TRAY_SIZES[which];
                    SettingsManager.saveAllFlags();
                    if (label != null) label.setText(storyTraySizeLabel(context));
                })
                .show();
    }

    /** A color value shown as swatch(es) and its hex. */
    public static CharSequence storyRingSwatch(String value) {
        int[] colors = io.github.somilkhan.instaeclipse2.mods.ui.StoryTrayHook.parseColors(value);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        if (colors != null) for (int c : colors) {
            int start = sb.length();
            sb.append("\u25CF");
            sb.setSpan(new android.text.style.ForegroundColorSpan(c), start, sb.length(), 0);
        }
        return sb.append("  ").append(value.replace(",", " \u2192 "));
    }

    private static CharSequence storyRingColorLabel(Context context) {
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(
                I18n.t(context, R.string.ig_story_ring_color) + "  \u00b7  ");
        return FeatureFlags.storyRingColor.isEmpty()
                ? sb.append(I18n.t(context, R.string.ig_story_ring_default))
                : sb.append(storyRingSwatch(FeatureFlags.storyRingColor));
    }

    /** Unseen story ring color: Instagram's, one color, or a gradient of up to 4, with a live preview. */
    private static void showStoryRingColorDialog(Context context, TextView label) {
        try {
            IeDialog dlg = new IeDialog(context).title(I18n.t(context, R.string.ig_story_ring_color));
            String[] picked = {FeatureFlags.storyRingColor};
            dlg.view(RingColorPicker.build(context, FeatureFlags.storyRingColor,
                    new RingColorPicker.Palette(dlg.text, dlg.sub, dlg.field, dlg.accent), v -> picked[0] = v));
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> saveStoryRingColor(context, picked[0], label));
            dlg.show();
        } catch (Throwable t) {
            ModuleLog.line("Eclipse 2: story ring colour picker failed to open", t);
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                    I18n.t(context, R.string.ig_dialog_unable_open_ui), Toast.LENGTH_LONG).show();
        }
    }

    private static void saveStoryRingColor(Context context, String value, TextView label) {
        FeatureFlags.storyRingColor = value;
        SettingsManager.saveAllFlags();
        if (label != null) label.setText(storyRingColorLabel(context));
        io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                I18n.t(context, R.string.ig_toast_restart_manual), Toast.LENGTH_SHORT).show();
    }

    /**
     * Profile spoofer editor: live preview of your profile header, then name / username / bio,
     * counts (empty = real), the badge and the picture. The picture is chosen in the companion
     * app (Instagram's process can't open a picker for us): "Choose photo" saves what is typed,
     * closes this and opens the app's picker, which sends the picture back.
     */
    private static void showProfileSpoofDialog(Context context) {
        try {
            IeDialog dlg = new IeDialog(context).title(I18n.t(context, R.string.ig_profile_spoofer_editor_title));
            ProfileSpoofEditor.Values v = new ProfileSpoofEditor.Values();
            v.username = FeatureFlags.spoofUsername;
            v.name = FeatureFlags.spoofName;
            v.bio = FeatureFlags.spoofBio;
            v.avatar = FeatureFlags.spoofAvatar;
            v.posts = FeatureFlags.spoofPosts;
            v.followers = FeatureFlags.spoofFollowers;
            v.following = FeatureFlags.spoofFollowing;
            v.verified = FeatureFlags.spoofVerified;
            ProfileSpoofEditor[] editor = new ProfileSpoofEditor[1];
            editor[0] = new ProfileSpoofEditor(dlg.ctx, v,
                    new ProfileSpoofEditor.Palette(dlg.text, dlg.sub, dlg.field, dlg.accent, dlg.border),
                    () -> {
                        saveProfileSpoof(editor[0].values());
                        dlg.dismiss();
                        io.github.somilkhan.instaeclipse2.utils.core.ModuleActivityLauncher.launch(context, io.github.somilkhan.instaeclipse2.utils.ipc.BrokerPayload.PROFILE_PHOTO, null);
                    },
                    I18n.t(context, R.string.ig_profile_spoofer_photo_in_app),
                    io.github.somilkhan.instaeclipse2.mods.ui.ProfileSpoofHook.knownUsername());
            dlg.view(editor[0].view());
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(I18n.t(context, R.string.ig_profile_spoofer_save), () -> saveProfileSpoof(editor[0].values()));
            dlg.show();
        } catch (Throwable t) {
            ModuleLog.line("Eclipse 2: profile spoofer editor failed to open", t);
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                    I18n.t(context, R.string.ig_dialog_unable_open_ui), Toast.LENGTH_LONG).show();
        }
    }

    private static void saveProfileSpoof(ProfileSpoofEditor.Values v) {
        FeatureFlags.spoofUsername = v.username;
        FeatureFlags.spoofName = v.name;
        FeatureFlags.spoofBio = v.bio;
        FeatureFlags.spoofAvatar = v.avatar;
        FeatureFlags.spoofPosts = v.posts;
        FeatureFlags.spoofFollowers = v.followers;
        FeatureFlags.spoofFollowing = v.following;
        FeatureFlags.spoofVerified = v.verified;
        SettingsManager.saveAllFlags();
        io.github.somilkhan.instaeclipse2.mods.ui.ProfileSpoofHook.refreshNow();
    }

    private static void showGhostOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        layout.addView(createActionRow(context, R.drawable.ic_tune, I18n.t(context, R.string.ig_dialog_customize_quick_toggle), A_PRIVACY, v -> showGhostQuickToggleOptions(context)));

        // Each ghost toggle applies at once and refreshes the ghost emoji next to the inbox.
        Runnable refreshGhostEmoji = () -> {
            Activity activity = UIHookManager.getCurrentActivity();
            if (activity != null) {
                GhostEmojiManager.addGhostEmojiNextToInbox(activity, GhostModeUtils.isGhostModeActive());
            }
        };
        addMasterGroup(context, layout,
                flagSwitch(context, R.drawable.ic_eye_off, A_PRIVACY, R.string.ig_dialog_ghost_hide_dm_seen, "isGhostSeen", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_chat, A_PRIVACY, R.string.ig_dialog_ghost_hide_typing, "isGhostTyping", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_story_ring, A_PRIVACY, R.string.ig_dialog_ghost_hide_story_views, "isGhostStory", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_live, A_PRIVACY, R.string.ig_dialog_ghost_hide_live_presence, "isGhostLive", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_camera, A_PRIVACY, R.string.ig_dialog_ghost_bypass_screenshot, "isGhostScreenshot", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_camera, A_PRIVACY, R.string.ig_dialog_ghost_allow_screenshots_dms, "allowScreenshots", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_eye_off, A_PRIVACY, R.string.ig_dialog_ghost_hide_view_once, "isGhostViewOnce", refreshGhostEmoji),
                flagSwitch(context, R.drawable.ic_eye, A_PRIVACY, R.string.ig_dialog_ghost_permanent_view_once, "permanentViewMode", refreshGhostEmoji));

        // Outside the master switch: last-seen spoofing and airplane mode.
        layout.addView(createDivider(context));
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_eye, A_PRIVACY, R.string.ig_dialog_ghost_read_receipt_chats, "readReceiptChats"),
                flagSwitch(context, R.drawable.ic_timer, A_PRIVACY, R.string.ig_dialog_misc_spoof_last_seen, "spoofLastSeen"),
                // Airplane mode takes effect at once: stop / restart the live MQTT connection.
                extraSwitch(context, A_PRIVACY, "airplaneMode", io.github.somilkhan.instaeclipse2.mods.extras.AirplaneModeHook::apply)));

        registerSectionToggleRows("ghost", layout);
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_ghost_mode), layout, () -> {});
    }

    /** DM extras: keep disappearing/unsent messages, edit history, chat tools, inbox cleanup. */
    private static void showMessagesOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_timer, A_PRIVACY, R.string.ig_dialog_ghost_keep_disappearing, "keepEphemeralMessages"),
                flagSwitch(context, R.drawable.ic_chat, A_PRIVACY, R.string.ig_dialog_ghost_keep_unsent, "keepUnsentMessages", () -> {
                    io.github.somilkhan.instaeclipse2.mods.ghost.KeepUnsentMessagesHook.onSettingsChanged();
                    io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook.refreshAll();
                }),
                flagSwitch(context, R.drawable.ic_chat, A_PRIVACY, R.string.ie_keep_unsent_in_chat, "keepUnsentInChat",
                        io.github.somilkhan.instaeclipse2.mods.ghost.KeepUnsentMessagesHook::onSettingsChanged),
                flagSwitch(context, R.drawable.ic_delete, A_PRIVACY, R.string.ie_show_deleted_button, "showDeletedMessagesButton",
                        io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook::refreshAll),
                createActionRow(context, R.drawable.ic_chat, I18n.t(context, R.string.ie_chat_actions), A_PRIVACY,
                        v -> io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook.show(activityOf(context))),
                createActionRow(context, R.drawable.ic_chat, I18n.t(context, R.string.ig_dialog_unsent_title), A_PRIVACY, v -> showUnsentMessages(context)),
                flagSwitch(context, R.drawable.ic_chat, A_PRIVACY, R.string.ig_dialog_ghost_edit_history, "keepEditHistory"),
                flagSwitch(context, R.drawable.ic_jump_first, A_PRIVACY, R.string.ig_dialog_ghost_jump_first, "jumpToFirstMessage"),
                flagSwitch(context, R.drawable.ic_chat, A_PRIVACY, R.string.ig_dialog_translate_messages, "translateMessages"),
                flagSwitch(context, R.drawable.ic_chat, A_PRIVACY, R.string.ig_dialog_bulk_unsend, "bulkUnsend"),
                flagSwitch(context, R.drawable.ic_download, A_PRIVACY, R.string.ig_dialog_ghost_chat_export, "chatExport"),
                flagSwitch(context, R.drawable.ic_block, A_PRIVACY, R.string.ig_dialog_distraction_hide_notes_tray, "hideNotesTray"),
                flagSwitch(context, R.drawable.ic_block, A_PRIVACY, R.string.ig_dialog_hide_dm_blend, "hideDmBlend"),
                flagSwitch(context, R.drawable.ic_block, A_PRIVACY, R.string.ig_dialog_misc_hide_share_create_group, "hideShareCreateGroup"),
                flagSwitch(context, R.drawable.ic_ui_phone_check, A_PRIVACY, R.string.ig_call_confirm, "confirmCalls"),
                flagSwitch(context, R.drawable.ic_ui_phone_check, A_PRIVACY, R.string.ig_dialog_misc_call_blocker, "callBlocker"),
                flagSwitch(context, R.drawable.ic_block, A_PRIVACY, R.string.ig_hide_dm_suggestions, "hideDmSuggestions"),
                flagSwitch(context, R.drawable.ic_ui_bolt_off, A_PRIVACY, R.string.ig_hide_instants, "hideInstants")));
        layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ig_feat_mark_read_after_reply_hint)));
        layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_keep_unsent_in_chat_hint)));
        registerSectionToggleRows("messages", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_messages), layout, () -> {});
    }


    private static void showAdOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        LinearLayout adCard = addMasterGroup(context, layout,
                flagSwitch(context, R.drawable.ic_shield, A_DANGER, R.string.ig_dialog_ad_block_ads, "isAdBlockEnabled"),
                flagSwitch(context, R.drawable.ic_shield, A_DANGER, R.string.ig_dialog_ad_block_analytics, "isAnalyticsBlocked"),
                flagSwitch(context, R.drawable.ic_link, A_DANGER, R.string.ig_dialog_ad_disable_tracking, "disableTrackingLinks"),
                flagSwitch(context, R.drawable.ic_link, A_DANGER, R.string.ig_dialog_open_links_externally, "openLinksExternally"));
        // The master group's card ends with the custom share-domain row, as before.
        adCard.addView(createActionRow(context, R.drawable.ic_link, shareDomainLabel(context), A_DANGER,
                v -> showShareDomainDialog(context, (TextView) findFirstText(v))));

        // Outside the master switch.
        layout.addView(createDivider(context));
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_sparkle, A_DANGER, R.string.ig_dialog_misc_remove_meta_ai, "removeMetaAI"),
                flagSwitch(context, R.drawable.ic_ui_search_off, A_DANGER, R.string.ig_disable_search_history, "disableSearchHistory"),
                extraSwitch(context, A_DANGER, "hideOnboardingPrompts")));

        registerSectionToggleRows("ads", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_ads_tracking), layout, () -> {});
    }


    private static void showDistractionOptions(Context context) {
        SettingsManager.expireFocusLock(); // a finished Focus Lock unlocks the switches again
        LinearLayout layout = createSwitchLayout(context);

        // Child switches
        ToggleRow extremeModeSwitch = createSwitch(context, R.drawable.ic_block, A_DANGER, I18n.t(context, R.string.ig_dialog_distraction_extreme_mode), FeatureFlags.isExtremeMode);
        extremeModeSwitch.markCountExcluded(); // mode master, not a feature switch (see b4 count definition)
        ToggleRow disableStoriesSwitch = createSwitch(context, R.drawable.ic_story_ring, A_SUCCESS, I18n.t(context, R.string.ig_dialog_distraction_disable_stories), FeatureFlags.disableStories);
        ToggleRow disableFeedSwitch = createSwitch(context, R.drawable.ic_block, A_SUCCESS, I18n.t(context, R.string.ig_dialog_distraction_disable_feed), FeatureFlags.disableFeed);
        ToggleRow disableReelsSwitch = createSwitch(context, R.drawable.ic_movie, A_SUCCESS, I18n.t(context, R.string.ig_dialog_distraction_disable_reels), FeatureFlags.disableReels);
        ToggleRow onlyInDMSwitch = createSwitch(context, R.drawable.ic_movie, A_SUCCESS, I18n.t(context, R.string.ig_dialog_distraction_disable_reels_except_dm), FeatureFlags.disableReelsExceptDM);
        ToggleRow disableExploreSwitch = createSwitch(context, R.drawable.ic_search, A_SUCCESS, I18n.t(context, R.string.ig_dialog_distraction_disable_explore), FeatureFlags.disableExplore);
        ToggleRow disableCommentsSwitch = createSwitch(context, R.drawable.ic_chat, A_SUCCESS, I18n.t(context, R.string.ig_dialog_distraction_disable_comments), FeatureFlags.disableComments);

        ToggleRow[] switches = new ToggleRow[]{disableStoriesSwitch, disableFeedSwitch, disableReelsSwitch, onlyInDMSwitch, disableExploreSwitch, disableCommentsSwitch};


        // Enable/Disable All
        ToggleRow enableAllSwitch = createSwitch(context, I18n.t(context, R.string.ig_dialog_enable_disable_all), areAllEnabled(switches));
        enableAllSwitch.markCountExcluded();

        if (FeatureFlags.isExtremeMode) {
            disableAllSwitches(switches, enableAllSwitch, onlyInDMSwitch);
            extremeModeSwitch.setChecked(true);
            extremeModeSwitch.setEnabled(false);
        }

        // Helper: extreme mode is only available when at least one feature is selected
        Runnable updateExtremeSwitchEnabled = () -> {
            if (!FeatureFlags.isExtremeMode) {
                boolean anyEnabled = false;
                for (ToggleRow s : switches) {
                    if (s.isChecked()) { anyEnabled = true; break; }
                }
                extremeModeSwitch.setEnabled(anyEnabled);
            }
        };

        // Initial state: disable extreme mode toggle if nothing is selected yet
        updateExtremeSwitchEnabled.run();

        extremeModeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && !FeatureFlags.isExtremeMode) { // Focus Lock sets the flag before checking it
                IeDialog builder = new IeDialog(context)
                        .title(I18n.t(context, R.string.ig_dialog_distraction_extreme_title))
                        .message(I18n.t(context, R.string.ig_dialog_distraction_extreme_message));
                Runnable cancelExtreme = () -> extremeModeSwitch.setChecked(false);
                builder.secondary(I18n.t(context, R.string.ig_dialog_cancel), cancelExtreme);
                builder.onClose(cancelExtreme); // ✕ = Cancel
                builder.primary(I18n.t(context, R.string.ig_dialog_yes), () -> {
                    FeatureFlags.isExtremeMode = true;
                    FeatureFlags.isDistractionFree = true;
                    FeatureFlags.focusLockUntil = ""; // permanent: no Focus Lock end time

                    // Save user’s current selections before freezing them
                    FeatureFlags.disableStories = disableStoriesSwitch.isChecked();
                    FeatureFlags.disableFeed = disableFeedSwitch.isChecked();
                    FeatureFlags.disableReels = disableReelsSwitch.isChecked();
                    FeatureFlags.disableReelsExceptDM = onlyInDMSwitch.isChecked();
                    FeatureFlags.disableExplore = disableExploreSwitch.isChecked();
                    FeatureFlags.disableComments = disableCommentsSwitch.isChecked();
                    SettingsManager.saveAllFlags();

                    // Disable all UI switches to lock them
                    disableAllSwitches(switches, enableAllSwitch, onlyInDMSwitch);
                    extremeModeSwitch.setEnabled(false);
                });
                builder.show();
            }
        });

        // Master switch listener
        enableAllSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            for (ToggleRow s : switches) {
                s.setChecked(isChecked);
                s.setEnabled(!FeatureFlags.isExtremeMode);
            }
            if (!isChecked) {
                onlyInDMSwitch.setChecked(false);
                onlyInDMSwitch.setEnabled(false);
            }
            updateExtremeSwitchEnabled.run();
        });

        // Parent-child logic for Reels. Set the live FeatureFlag immediately (not only on dialog
        // dismiss) so the network interceptor picks up the change on the very next request — no
        // Instagram restart needed to switch the option.
        disableReelsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            FeatureFlags.disableReels = isChecked;
            onlyInDMSwitch.setEnabled(!FeatureFlags.isExtremeMode && isChecked);
            if (!isChecked) {
                onlyInDMSwitch.setChecked(false);
                onlyInDMSwitch.setEnabled(false);
                FeatureFlags.disableReelsExceptDM = false;
            }
            updateMasterSwitch(enableAllSwitch, switches, disableReelsSwitch, onlyInDMSwitch);
            updateExtremeSwitchEnabled.run();
            SettingsManager.saveAllFlags();
        });

        // Child logic for "Except in DMs"
        onlyInDMSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            FeatureFlags.disableReelsExceptDM = isChecked;
            if (isChecked && !disableReelsSwitch.isChecked()) {
                disableReelsSwitch.setChecked(true);
                FeatureFlags.disableReels = true;
            }
            updateMasterSwitch(enableAllSwitch, switches, disableReelsSwitch, onlyInDMSwitch);
            updateExtremeSwitchEnabled.run();
            SettingsManager.saveAllFlags();
        });

        // All other switches — set the matching live FeatureFlag immediately too.
        for (ToggleRow s : new ToggleRow[]{disableStoriesSwitch, disableFeedSwitch, disableExploreSwitch, disableCommentsSwitch}) {
            s.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (s == disableStoriesSwitch) FeatureFlags.disableStories = isChecked;
                else if (s == disableFeedSwitch) FeatureFlags.disableFeed = isChecked;
                else if (s == disableExploreSwitch) FeatureFlags.disableExplore = isChecked;
                else if (s == disableCommentsSwitch) FeatureFlags.disableComments = isChecked;
                updateMasterSwitch(enableAllSwitch, switches, disableReelsSwitch, onlyInDMSwitch);
                updateExtremeSwitchEnabled.run();
                SettingsManager.saveAllFlags();
            });
        }

        // Init "Except in DMs" state
        onlyInDMSwitch.setEnabled(!FeatureFlags.isExtremeMode && disableReelsSwitch.isChecked());

        // Focus Lock (Piko port): Extreme Mode with an end time.
        final View[] focusRow = new View[1];
        long lockLeft = io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.until(FeatureFlags.focusLockUntil) - System.currentTimeMillis();
        String focusLabel = FeatureFlags.isExtremeMode && lockLeft > 0
                ? I18n.t(context, R.string.ig_focus_lock) + " · " + I18n.t(context, R.string.ig_focus_lock_active,
                        io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.format(lockLeft))
                : I18n.t(context, R.string.ig_focus_lock);
        focusRow[0] = createActionRow(context, R.drawable.ic_timer, focusLabel, A_MEDIA, v -> {
            if (FeatureFlags.isExtremeMode) {
                long left = io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.until(FeatureFlags.focusLockUntil) - System.currentTimeMillis();
                if (left > 0) io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_focus_lock_locked_toast,
                        io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.format(left)), Toast.LENGTH_SHORT).show();
                return;
            }
            boolean any = false;
            for (ToggleRow s : switches) if (s.isChecked()) { any = true; break; }
            if (!any) {
                io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_focus_lock_none), Toast.LENGTH_SHORT).show();
                return;
            }
            long[] durations = io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.DURATIONS_MS;
            CharSequence[] labels = new CharSequence[durations.length];
            for (int i = 0; i < durations.length; i++)
                labels[i] = io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.format(durations[i]);
            new IeDialog(context).title(I18n.t(context, R.string.ig_focus_lock_pick))
                    .message(I18n.t(context, R.string.ig_focus_lock_desc))
                    .choices(labels, -1, idx -> {
                        IeDialog confirm = new IeDialog(context)
                                .title(I18n.t(context, R.string.ig_focus_lock))
                                .message(I18n.t(context, R.string.ig_focus_lock_confirm, labels[idx]));
                        confirm.secondary(I18n.t(context, R.string.ig_dialog_cancel), () -> {});
                        confirm.primary(I18n.t(context, R.string.ig_focus_lock_start), () -> {
                                FeatureFlags.disableStories = disableStoriesSwitch.isChecked();
                                FeatureFlags.disableFeed = disableFeedSwitch.isChecked();
                                FeatureFlags.disableReels = disableReelsSwitch.isChecked();
                                FeatureFlags.disableReelsExceptDM = onlyInDMSwitch.isChecked();
                                FeatureFlags.disableExplore = disableExploreSwitch.isChecked();
                                FeatureFlags.disableComments = disableCommentsSwitch.isChecked();
                                FeatureFlags.focusLockUntil = io.github.somilkhan.instaeclipse2.utils.feature.FocusLock.endFor(System.currentTimeMillis(), durations[idx]);
                                FeatureFlags.isDistractionFree = true;
                                FeatureFlags.isExtremeMode = true;
                                SettingsManager.saveAllFlags();
                                extremeModeSwitch.setChecked(true);
                                disableAllSwitches(switches, enableAllSwitch, onlyInDMSwitch);
                                extremeModeSwitch.setEnabled(false);
                                if (focusRow[0] != null) {
                                    View t = findFirstText(focusRow[0]);
                                    if (t instanceof TextView) ((TextView) t).setText(I18n.t(context, R.string.ig_focus_lock) + " · "
                                            + I18n.t(context, R.string.ig_focus_lock_active, labels[idx]));
                                }
                            });
                        confirm.show();
                    })
                    .show();
        });

        // Layout building
        layout.addView(extremeModeSwitch);
        layout.addView(focusRow[0]);
        layout.addView(createDivider(context));
        layout.addView(createEnableAllSwitch(context, enableAllSwitch));
        layout.addView(createDivider(context));

        LinearLayout groupCard = card(context);
        for (ToggleRow s :switches) {
            groupCard.addView(s);
        }
        layout.addView(groupCard);

        registerSectionToggleRows("distract", layout);
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_distraction_free), layout, () -> {
            FeatureFlags.disableStories = disableStoriesSwitch.isChecked();
            FeatureFlags.disableFeed = disableFeedSwitch.isChecked();
            FeatureFlags.disableReels = disableReelsSwitch.isChecked();
            FeatureFlags.disableReelsExceptDM = onlyInDMSwitch.isChecked();
            FeatureFlags.disableExplore = disableExploreSwitch.isChecked();
            FeatureFlags.disableComments = disableCommentsSwitch.isChecked();
        });

        SettingsManager.saveAllFlags();
    }

    /** Bottom navigation bar (#238): hide tabs, reorder them, pick the startup tab, gestures. */
    private static void showNavigationOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        layout.addView(sectionHeader(context, I18n.t(context, R.string.menu_nav_tabs)));
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_nav_tab_home, "hideTabHome"),
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_nav_tab_reels, "hideTabReels"),
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_nav_tab_create, "hideTabCreate"),
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_nav_tab_messages, "hideTabMessages"),
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_nav_tab_activity, "hideTabActivity"),
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_nav_tab_profile, "hideTabProfile")));

        layout.addView(sectionHeader(context, I18n.t(context, R.string.menu_nav_order)));
        layout.addView(cardOf(context,
                createActionRow(context, R.drawable.ic_tune, I18n.t(context, R.string.ig_nav_tab_order), A_SUCCESS,
                        v -> showTabOrderDialog(context)),
                createActionRow(context, R.drawable.ic_tune, startupTabLabel(context), A_SUCCESS,
                        v -> showStartupTabDialog(context, (TextView) findFirstText(v)))));

        layout.addView(sectionHeader(context, I18n.t(context, R.string.menu_nav_gestures)));
        layout.addView(cardOf(context, extraSwitch(context, A_SUCCESS, "disableSwipeToCamera"),
                flagSwitch(context, R.drawable.ic_tune, A_SUCCESS, R.string.ig_dialog_nav_stop_tab_swipe, "stopTabSwipe"),
                flagSwitch(context, R.drawable.ic_block, A_SUCCESS, R.string.ig_back_leaves_home, "backLeavesHome")));

        registerSectionToggleRows("navigation", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_navigation), layout, () -> {});
    }

    static String[] startupTabNames(Context context) {
        return new String[]{
                I18n.t(context, R.string.ig_dialog_extras_share_domain_off),
                I18n.t(context, R.string.ig_nav_name_home),
                I18n.t(context, R.string.ig_nav_name_reels),
                I18n.t(context, R.string.ig_nav_name_messages),
                I18n.t(context, R.string.ig_nav_name_search),
                I18n.t(context, R.string.ig_nav_name_profile),
                I18n.t(context, R.string.ig_nav_name_activity)};
    }

    private static String startupTabLabel(Context context) {
        int i = java.util.Arrays.asList(io.github.somilkhan.instaeclipse2.mods.ui.StartupTabHook.TABS).indexOf(FeatureFlags.startupTab);
        return I18n.t(context, R.string.ig_dialog_extras_startup_tab) + "  ·  " + startupTabNames(context)[Math.max(i, 0)];
    }

    /** Which tab Instagram opens on (FeatureFlags.startupTab). */
    private static void showStartupTabDialog(Context context, TextView label) {
        String[] tabs = io.github.somilkhan.instaeclipse2.mods.ui.StartupTabHook.TABS;
        int current = Math.max(java.util.Arrays.asList(tabs).indexOf(FeatureFlags.startupTab), 0);
        new IeDialog(context)
                .title(I18n.t(context, R.string.ig_dialog_extras_startup_tab))
                .choices(startupTabNames(context), current, which -> {
                    FeatureFlags.startupTab = tabs[which];
                    SettingsManager.saveAllFlags();
                    if (label != null) label.setText(startupTabLabel(context));
                })
                .show();
    }

    /** #238: reorder the bottom-nav tabs (FeatureFlags.navTabOrder). */
    private static void showTabOrderDialog(Context context) {
        final String[] ids = io.github.somilkhan.instaeclipse2.mods.ui.DistractionFreeUIHook.ORDERABLE_TABS;
        final java.util.Map<String, String> labels = new java.util.HashMap<>();
        labels.put("feed_tab", I18n.t(context, R.string.ig_nav_name_home));
        labels.put("clips_tab", I18n.t(context, R.string.ig_nav_name_reels));
        labels.put("search_tab", I18n.t(context, R.string.ig_nav_name_search));
        labels.put("creation_tab", I18n.t(context, R.string.ig_nav_name_create));
        labels.put("direct_tab", I18n.t(context, R.string.ig_nav_name_messages));
        labels.put("news_tab", I18n.t(context, R.string.ig_nav_name_activity));
        labels.put("profile_tab", I18n.t(context, R.string.ig_nav_name_profile));
        final java.util.List<String> order = new java.util.ArrayList<>();
        for (String n : FeatureFlags.navTabOrder.split(","))
            if (java.util.Arrays.asList(ids).contains(n.trim()) && !order.contains(n.trim())) order.add(n.trim());
        for (String n : ids) if (!order.contains(n)) order.add(n);
        final IeDialog dlg = new IeDialog(context).title(I18n.t(context, R.string.ig_nav_tab_order));
        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            list.removeAllViews();
            for (int i = 0; i < order.size(); i++) {
                final int idx = i;
                LinearLayout row = new LinearLayout(context);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dlg.dp(16), dlg.dp(2), dlg.dp(6), dlg.dp(2));
                row.setBackground(dlg.cardBg());
                TextView name = new TextView(context);
                name.setText((i + 1) + ".  " + labels.get(order.get(i)));
                name.setTextColor(dlg.text);
                name.setTextSize(BODY_SP);
                row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                for (final int dir : new int[]{-1, 1}) {
                    TextView b = new TextView(context);
                    b.setText(dir < 0 ? "↑" : "↓");
                    b.setTextSize(GLYPH_LARGE_SP);
                    b.setGravity(Gravity.CENTER);
                    boolean on = dir < 0 ? idx > 0 : idx < order.size() - 1;
                    b.setTextColor(on ? dlg.accent : (dlg.sub & 0x00FFFFFF) | C_BLACK_ALPHA_33);
                    if (on) b.setOnClickListener(v -> {
                        java.util.Collections.swap(order, idx, idx + dir);
                        render[0].run();
                    });
                    row.addView(b, new LinearLayout.LayoutParams(dlg.dp(44), dlg.dp(44)));
                }
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rlp.topMargin = dlg.dp(8);
                list.addView(row, rlp);
            }
        };
        render[0].run();
        dlg.view(list);
        TextView hint = new TextView(context);
        hint.setText(I18n.t(context, R.string.ig_nav_tab_order_hint));
        hint.setTextColor(dlg.sub);
        hint.setTextSize(FOOTNOTE_SP);
        dlg.view(hint);
        dlg.secondary(I18n.t(context, R.string.ig_nav_tab_order_reset), () -> { FeatureFlags.navTabOrder = ""; SettingsManager.saveAllFlags(); });
        dlg.secondary(context.getString(android.R.string.cancel), null);
        dlg.primary(context.getString(android.R.string.ok), () -> { FeatureFlags.navTabOrder = String.join(",", order); SettingsManager.saveAllFlags(); });
        dlg.show();
    }

    private static void disableAllSwitches(ToggleRow[] switches, ToggleRow master, ToggleRow onlyInDMSwitch) {
        // Extreme Mode / Focus Lock: every row is locked, checked or not, so a feature cannot be
        // turned on (or off) from the very screen that claims to be locked.
        for (ToggleRow s : switches) {
            s.setEnabled(false);
        }
        master.setEnabled(false);
    }

    private static void updateMasterSwitch(ToggleRow enableAllRow, ToggleRow[] switches, ToggleRow disableReelsSwitch, ToggleRow onlyInDMSwitch) {
        enableAllRow.setOnCheckedChangeListener(null);
        enableAllRow.setChecked(areAllEnabled(switches));
        enableAllRow.setOnCheckedChangeListener((buttonView, isChecked) -> {
            for (ToggleRow s : switches) {
                s.setChecked(isChecked);
            }
            onlyInDMSwitch.setEnabled(!FeatureFlags.isExtremeMode && disableReelsSwitch.isChecked());
        });
    }


    /** Feed: what shows up in it (clean-feed filters) and how posts render. */
    private static void showFeedOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        layout.addView(sectionHeader(context, I18n.t(context, R.string.ig_dialog_menu_clean_feed)));
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_hide_suggested, "hideSuggestionsInFeed"),
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_hide_threads, "hideThreadsSuggestions"),
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_hide_liked, "hideLikedPosts"),
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_hide_community_notes, "hideCommunityNotes"),
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_hide_plus, "hidePlusUpsells"),
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_following_only, "followingOnlyFeed"),
                extraSwitch(context, A_FEED, "hideStoriesTray"),
                flagSwitch(context, R.drawable.ic_block, A_FEED, R.string.ig_dialog_misc_disable_discover_people, "disableDiscoverPeople")));


        // feat_options reads "Options:" (written for the companion app), so drop the colon for a header.
        layout.addView(sectionHeader(context, I18n.t(context, R.string.feat_options).replaceAll("[:：]\\s*$", "")));
        // Date format: only used (and tappable) while "Show exact dates" is on (#265).
        View tsFormat = createActionRow(context, R.drawable.ic_timer, timestampFormatLabel(context), A_FEED,
                v -> showTimestampFormatDialog(context, (TextView) findFirstText(v)));
        setRowEnabled(tsFormat, FeatureFlags.exactTimestamps);
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_sparkle, A_FEED, R.string.ig_dialog_clean_feed_expand_captions, "expandCaptions"),
                flagSwitch(context, R.drawable.ic_timer, A_FEED, R.string.ig_dialog_misc_exact_timestamps, "exactTimestamps",
                        () -> setRowEnabled(tsFormat, FeatureFlags.exactTimestamps)),
                tsFormat,
                extraSwitch(context, A_FEED, "highResolutionImages"),
                flagSwitch(context, R.drawable.ic_search, A_FEED, R.string.ig_dialog_misc_photo_zoom, "enablePhotoZoom"),
                flagSwitch(context, R.drawable.ic_movie, A_FEED, R.string.ig_dialog_misc_disable_video_autoplay, "disableVideoAutoPlay"),
                flagSwitch(context, R.drawable.ic_restart, A_FEED, R.string.ig_confirm_refresh, "confirmFeedRefresh"),
                createActionRow(context, R.drawable.ic_ui_corner_radius, feedCornerLabel(context), A_FEED,
                        v -> showFeedCornerDialog(context, (TextView) findFirstText(v)))));

        registerSectionToggleRows("feed", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_feed), layout, () -> {});
    }

    /** Reels & Stories: forced reel quality, reel scrolling/scrubber, story behaviour. */
    private static void showReelsOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        // Force Reels Quality — inline single choice (FeatureFlags.forceReelQuality, 0 = auto).
        layout.addView(sectionHeader(context, I18n.t(context, R.string.ig_dialog_quality_force_reels)));
        String[] labels = {
                I18n.t(context, R.string.ig_dialog_quality_auto),
                I18n.t(context, R.string.ig_dialog_quality_360),
                I18n.t(context, R.string.ig_dialog_quality_480),
                I18n.t(context, R.string.ig_dialog_quality_720),
                I18n.t(context, R.string.ig_dialog_quality_1080),
                I18n.t(context, R.string.ig_dialog_quality_max)
        };
        int[] values = {0, 360, 480, 720, 1080, Integer.MAX_VALUE};
        int current = FeatureFlags.forceReelQuality;
        LinearLayout qualityCard = card(context);
        RadioRow[] rows = new RadioRow[labels.length];
        for (int i = 0; i < labels.length; i++) {
            int idx = i;
            rows[i] = new RadioRow(context, labels[i], values[i] == current);
            rows[i].setOnClickListener(v -> {
                FeatureFlags.forceReelQuality = values[idx];
                SettingsManager.saveAllFlags();
                for (RadioRow r : rows) r.setChecked(false);
                rows[idx].setChecked(true);
            });
            qualityCard.addView(rows[i]);
        }
        layout.addView(qualityCard);

        layout.addView(createDivider(context));
        layout.addView(cardOf(context,
                extraSwitch(context, A_APPEARANCE, "reelsAutoScroll"),
                extraSwitch(context, A_APPEARANCE, "reelsLockScroll"),
                flagSwitch(context, R.drawable.ic_movie, A_APPEARANCE, R.string.ig_dialog_downloader_reel_scrubber, "forceReelScrubber"),
                flagSwitch(context, R.drawable.ic_movie, A_APPEARANCE, R.string.ig_dialog_reels_hold_left_slow, "holdLeftSlowMotion"),
                flagSwitch(context, R.drawable.ic_block, A_APPEARANCE, R.string.ig_dialog_reels_hide_comment_bar, "hideReelsCommentBar"),
                flagSwitch(context, R.drawable.ic_block, A_APPEARANCE, R.string.ig_dialog_misc_disable_repost, "disableRepost")));

        registerSectionToggleRows("reels", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_reels), layout, () -> {});
    }

    private static void showStoriesOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_story_ring, A_APPEARANCE, R.string.ig_dialog_misc_disable_story_autoswipe, "disableStoryFlipping"),
                flagSwitch(context, R.drawable.ic_story_ring, A_APPEARANCE, R.string.ig_dialog_stories_loop, "loopStories"),
                flagSwitch(context, R.drawable.ic_story_ring, A_APPEARANCE, R.string.ig_feat_story_tray_order, "storyTrayOrder"),
                flagSwitch(context, R.drawable.ic_at, A_APPEARANCE, R.string.ig_dialog_misc_view_story_mentions, "enableStoryMentions"),
                flagSwitch(context, R.drawable.ic_link, A_APPEARANCE, R.string.ig_dialog_misc_story_links, "storyLinks"),
                flagSwitch(context, R.drawable.ic_info, A_APPEARANCE, R.string.ig_dialog_misc_story_info, "storyInfo"),
                flagSwitch(context, R.drawable.ic_search, A_APPEARANCE, R.string.ig_dialog_misc_viewer_search, "storyViewerSearch")));

        // Story tray filter and ring size (Piko ports)
        // Story tray size + ring color (Ports)
        View ringColorRow = createActionRow(context, R.drawable.ic_ui_droplet, storyRingColorLabel(context).toString(), A_APPEARANCE,
                v -> showStoryRingColorDialog(context, (TextView) findFirstText(v)));
        View ringSwatchText = findFirstText(ringColorRow);
        if (ringSwatchText instanceof TextView tv) tv.setText(storyRingColorLabel(context));
        layout.addView(cardOf(context,
                createActionRow(context, R.drawable.ic_ui_layers_tray, storyTraySizeLabel(context), A_APPEARANCE,
                        v -> showStoryTraySizeDialog(context, (TextView) findFirstText(v))),
                ringColorRow));

        registerSectionToggleRows("stories", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_stories), layout, () -> {});
    }


    /**
     * Builds the grouped "Lock" card: the two independent lock toggles (Lock DMs / Lock whole app —
     * enable either, or both), the "always ask" option, and the set/change-passcode row. Disabling
     * either lock requires the current passcode.
     */
    private static LinearLayout buildLockCard(Context context) {
        LinearLayout cardView = card(context);

        // 1. Set / change the passcode (shared by both locks; stored as a salted SHA-256 hash).
        cardView.addView(createActionRow(context, R.drawable.ic_shield,
                I18n.t(context, R.string.ig_dialog_misc_lock_dms_set), A_SOCIAL,
                v -> promptChangeDmPasscode(context)));

        // 2. Lock whole app — gate the ENTIRE app (independent of Lock DMs).
        ToggleRow lockApp = createSwitch(context, R.drawable.ic_shield, A_SOCIAL,
                I18n.t(context, R.string.ig_dialog_misc_lock_whole_app), FeatureFlags.lockWholeApp);
        lockApp.setOnCheckedChangeListener((b, checked) -> {
            if (suppressLockToggle) return;
            if (!checked && FeatureFlags.lockDirectPasscode != null && !FeatureFlags.lockDirectPasscode.isEmpty()) {
                suppressLockToggle = true;
                lockApp.setChecked(true);
                suppressLockToggle = false;
                promptDisableLock(context, lockApp, true);
            } else {
                FeatureFlags.lockWholeApp = checked;
                SettingsManager.saveAllFlags();
            }
        });
        cardView.addView(lockApp);

        // 3. Lock DMs — gate just the DM inbox.
        ToggleRow lockDms = createSwitch(context, R.drawable.ic_shield, A_SOCIAL,
                I18n.t(context, R.string.ig_dialog_misc_lock_dms), FeatureFlags.lockDirectMessages);
        lockDms.setOnCheckedChangeListener((b, checked) -> {
            if (suppressLockToggle) return;
            if (!checked && FeatureFlags.lockDirectPasscode != null && !FeatureFlags.lockDirectPasscode.isEmpty()) {
                suppressLockToggle = true;
                lockDms.setChecked(true);
                suppressLockToggle = false;
                promptDisableLock(context, lockDms, false);
            } else {
                FeatureFlags.lockDirectMessages = checked;
                SettingsManager.saveAllFlags();
            }
        });
        cardView.addView(lockDms);

        // 4. Re-lock every time — re-prompt whenever you leave the locked surface (not just on close).
        ToggleRow alwaysAsk = createSwitch(context, R.drawable.ic_shield, A_SOCIAL,
                I18n.t(context, R.string.ig_dialog_misc_lock_dms_always), FeatureFlags.lockDirectAlways);
        alwaysAsk.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.lockDirectAlways = checked;
            SettingsManager.saveAllFlags();
        });
        cardView.addView(alwaysAsk);

        // 5. Use fingerprint — prompt biometrics on unlock when the device has one enrolled.
        ToggleRow useFp = createSwitch(context, R.drawable.ic_shield, A_SOCIAL,
                I18n.t(context, R.string.ig_dialog_misc_lock_fingerprint), FeatureFlags.lockUseFingerprint);
        useFp.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.lockUseFingerprint = checked;
            SettingsManager.saveAllFlags();
        });
        cardView.addView(useFp);

        // 6. Lockable Saved collections (#219) — 🔒 button in a collection; uses the code above.
        ToggleRow lockColl = createSwitch(context, R.drawable.ic_shield, A_SOCIAL,
                I18n.t(context, R.string.ig_locked_coll_setting_short), FeatureFlags.lockSavedCollections);
        lockColl.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.lockSavedCollections = checked;
            SettingsManager.saveAllFlags();
        });
        cardView.addView(lockColl);

        return cardView;
    }

    /** Likes & Comments: like gestures, copy/search in comments and captions. */
    private static void showLikesCommentsOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_heart, A_SOCIAL, R.string.ig_dialog_misc_disable_double_tap_like, "disableDoubleTapLike"),
                flagSwitch(context, R.drawable.ic_heart, A_SOCIAL, R.string.ig_dialog_misc_like_undo, "likeUndo"),
                flagSwitch(context, R.drawable.ic_content_copy, A_SOCIAL, R.string.ig_dialog_misc_copy_comment, "enableCopyComment"),
                flagSwitch(context, R.drawable.ic_content_copy, A_SOCIAL, R.string.ig_feat_comment_gif_favorites, "enableCommentGifFavorites"),
                flagSwitch(context, R.drawable.ic_search, A_SOCIAL, R.string.ig_dialog_misc_comment_search, "commentSearch"),
                flagSwitch(context, R.drawable.ic_search, A_SOCIAL, R.string.ig_dialog_misc_comment_photo_zoom, "enableCommentPhotoZoom"),
                flagSwitch(context, R.drawable.ic_content_copy, A_SOCIAL, R.string.ig_dialog_misc_copy_caption, "enableCaptionCopy"),
                flagSwitch(context, R.drawable.ic_ui_heart_check, A_SOCIAL, R.string.ig_confirm_likes, "confirmLikes"),
                flagSwitch(context, R.drawable.ic_notification, A_SOCIAL, R.string.ig_confirm_follows, "confirmFollows")));
        registerSectionToggleRows("interactions", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_likes_comments), layout, () -> {});
    }

    /** Profiles: follows-you label, follower toast, follow-list export, Saved on profile. */
    private static void showProfilesOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_notification, A_SOCIAL, R.string.ig_dialog_misc_profile_follows_label, "profileFollowsYouLabel"),
                flagSwitch(context, R.drawable.ic_notification, A_SOCIAL, R.string.ig_dialog_fancy_bio_font, "fancyBioFont"),
                flagSwitch(context, R.drawable.ic_notification, A_SOCIAL, R.string.ig_dialog_confirm_follow, "confirmFollow"),
                flagSwitch(context, R.drawable.ic_notification, A_SOCIAL, R.string.ig_dialog_confirm_unfollow, "confirmUnfollow"),
                flagSwitch(context, R.drawable.ic_block, A_SOCIAL, R.string.ig_dialog_hide_threads_button, "hideThreadsButton"),
                flagSwitch(context, R.drawable.ic_notification, A_SOCIAL, R.string.ig_dialog_misc_show_follower_toast, "showFollowerToast"),
                flagSwitch(context, R.drawable.ic_download, A_SOCIAL, R.string.ig_dialog_misc_follow_export, "followListExport"),
                flagSwitch(context, R.drawable.ic_eye, A_SOCIAL, R.string.ig_feat_followers_history, "followersHistory"),
                flagSwitch(context, R.drawable.ic_save, A_SOCIAL, R.string.ig_saved_on_profile, "savedOnProfile"),
                flagSwitch(context, R.drawable.ic_content_copy, A_SOCIAL, R.string.ig_profile_menu_tools, "profileMenuTools"),
                flagSwitch(context, R.drawable.ic_heart, A_SOCIAL, R.string.ig_post_counts_feature, "postCountSpoof"),
                flagSwitch(context, R.drawable.ic_eye, A_SOCIAL, R.string.ig_profile_spoofer, "profileSpoofer"),
                createActionRow(context, R.drawable.ic_tune, I18n.t(context, R.string.ig_profile_spoofer_edit), A_SOCIAL,
                        v -> showProfileSpoofDialog(context)),
                flagSwitch(context, R.drawable.ic_search, A_SOCIAL, R.string.ig_profile_analyzer, "profileAnalyzer"),
                createActionRow(context, R.drawable.ic_eye, I18n.t(context, R.string.ig_pa_watchlist), A_SOCIAL,
                        v -> io.github.somilkhan.instaeclipse2.mods.misc.ProfileAnalyzer.showWatchlist(context))));
        registerSectionToggleRows("profiles", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_profiles), layout, () -> {});
    }

    // ==== CATALOG ROWS ====
    // Rows for FeatureCatalog entries (declarative features added in 0.10.0): one renderer for every
    // type, so a feature only needs its catalog line, strings and hook.

    /** {@code label} followed by the yellow "New" pill. */
    private static CharSequence newLabel(Context context, CharSequence label) {
        return io.github.somilkhan.instaeclipse2.utils.ui.NewBadge.append(label, I18n.t(context, R.string.badge_new),
                context.getResources().getDisplayMetrics().density);
    }

    /** Adds a card with every catalog entry of {@code section}; nothing when the section has none. */
    private static void addCatalogCard(Context context, LinearLayout layout, String section, String accentHex) {
        java.util.List<io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry> entries =
                io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.section(section);
        if (entries.isEmpty()) return;
        java.util.Map<String, View> rows = new java.util.LinkedHashMap<>();
        Runnable syncParents = () -> {
            for (io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e : entries) {
                if (e.parent != null && rows.get(e.key) != null) {
                    setRowEnabled(rows.get(e.key), io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.on(e.parent));
                }
            }
        };
        for (io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e : entries) {
            rows.put(e.key, catalogRow(context, e, accentHex, syncParents));
        }
        syncParents.run();
        layout.addView(cardOf(context, rows.values().toArray(new View[0])));
    }

    private static View catalogRow(Context context, io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e,
                                   String accentHex, Runnable afterChange) {
        String label = I18n.t(context, e.label);
        if (e.restart) label = label + " · " + I18n.t(context, R.string.ig_feat_restart_needed);
        String summary = e.summary == 0 ? null : I18n.t(context, e.summary);
        switch (e.type) {
            case BOOL: {
                ToggleRow row = createSwitch(context, e.icon, accentHex, label,
                        io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.raw(e.key));
                row.setSummary(summary);
                if (e.isNew()) row.markNew();
                row.setOnCheckedChangeListener((b, checked) -> {
                    io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.set(e.key, checked);
                    SettingsManager.saveAllFlags();
                    afterChange.run();
                });
                return row;
            }
            default: {
                CharSequence title = e.isNew() ? newLabel(context, label) : label;
                View row = createActionRow(context, e.icon, label, accentHex, v -> editCatalogValue(context, e, v, afterChange));
                TextView t = (TextView) findFirstText(row);
                if (t != null) t.setText(title);
                setCatalogSubtitle(context, row, e, summary);
                return row;
            }
        }
    }

    /** Summary line for value rows: the current value, then the description. */
    private static void setCatalogSubtitle(Context context, View row, io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e, String summary) {
        if (!(row instanceof LinearLayout)) return;
        String value = catalogValueText(context, e);
        String text = summary == null ? value : value + " · " + summary;
        Object tag = row.getTag(R.id.ie_catalog_subtitle);
        TextView sub;
        if (tag instanceof TextView) {
            sub = (TextView) tag;
        } else {
            TextView label = (TextView) findFirstText(row);
            if (label == null || !(label.getParent() instanceof LinearLayout)) return;
            LinearLayout parent = (LinearLayout) label.getParent();
            int i = parent.indexOfChild(label);
            LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(label.getLayoutParams());
            parent.removeViewAt(i);
            label.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            texts.addView(label);
            sub = new TextView(context);
            sub.setTextSize(CAPTION_SP);
            sub.setTextColor(C_TEXT2);
            texts.addView(sub);
            parent.addView(texts, i);
            row.setTag(R.id.ie_catalog_subtitle, sub);
        }
        sub.setText(text);
    }

    private static String catalogValueText(Context context, io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e) {
        Object v = io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.value(e);
        switch (e.type) {
            case CHOICE: {
                int i = v instanceof Integer ? (Integer) v : e.def;
                return e.choices != null && i >= 0 && i < e.choices.length ? I18n.t(context, e.choices[i]) : String.valueOf(i);
            }
            case NUMBER:
                return String.valueOf(v);
            case TEXT: {
                int n = io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.lines(e.key).size();
                return n == 0 ? I18n.t(context, R.string.feat_count_off) : I18n.t(context, R.string.cat_items_count, n);
            }
            default:
                return "";
        }
    }

    private static void editCatalogValue(Context context, io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e,
                                         View row, Runnable afterChange) {
        IeDialog dlg = new IeDialog(context).title(I18n.t(context, e.label));
        Runnable done = () -> {
            SettingsManager.saveAllFlags();
            setCatalogSubtitle(context, row, e, e.summary == 0 ? null : I18n.t(context, e.summary));
            afterChange.run();
        };
        if (e.type == io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Type.CHOICE) {
            String[] items = new String[e.choices.length];
            for (int i = 0; i < items.length; i++) items[i] = I18n.t(context, e.choices[i]);
            Object cur = io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.value(e);
            dlg.choices(items, cur instanceof Integer ? (Integer) cur : e.def, which -> {
                io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.set(e.key, which);
                done.run();
            });
        } else {
            android.widget.EditText input = new android.widget.EditText(context);
            Object cur = io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.value(e);
            if (e.type == io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Type.NUMBER) {
                input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
                input.setHint(e.range[0] + " – " + e.range[1]);
            } else {
                input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                input.setMinLines(4);
                input.setHint(R.string.cat_text_hint);
            }
            input.setText(cur == null ? "" : String.valueOf(cur));
            int pad = dp(context, 20);
            android.widget.FrameLayout wrap = new android.widget.FrameLayout(context);
            wrap.setPadding(pad, dp(context, 8), pad, 0);
            wrap.addView(input);
            dlg.view(wrap);
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> {
                String t = input.getText().toString();
                if (e.type == io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Type.NUMBER) {
                    int n;
                    try { n = Integer.parseInt(t.trim()); } catch (NumberFormatException ex) { n = e.def; }
                    io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.set(e.key,
                            io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.clamp(e, n));
                } else {
                    io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.set(e.key, t.length() > 20000 ? t.substring(0, 20000) : t);
                }
                done.run();
            });
        }
        dlg.show();
    }

    /** Appends the "New" pill to a menu row's label when {@code isNew}. */
    private static View withNew(Context context, View row, boolean isNew) {
        if (!isNew) return row;
        View t = findFirstText(row);
        if (t instanceof TextView) ((TextView) t).setText(newLabel(context, ((TextView) t).getText()));
        return row;
    }

    /** True when {@code section} has a feature added in this release (the menu row gets the pill). */
    private static boolean sectionHasNew(String... sections) {
        for (String sec : sections) {
            for (io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e
                    : io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.section(sec)) {
                if (e.isNew()) return true;
            }
        }
        return false;
    }

    /** Count of switched-on catalog features in the sections, for a menu row's subtitle. */
    private static int catalogOn(String... sections) {
        int n = 0;
        for (String sec : sections) {
            for (io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e
                    : io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.section(sec)) {
                if (e.type == io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Type.BOOL
                        && io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.raw(e.key)) n++;
            }
        }
        return n;
    }

    /** Action row (icon, label, tap). */
    public static View actionRow(Context context, int iconRes, String label, String accentHex, Runnable onTap) {
        return createActionRow(context, iconRes, label, accentHex, v -> onTap.run());
    }

    /** App & Account: account limit, notification fix, Eclipse 2's own toasts. */
    private static void showAppOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(cardOf(context,
                extraSwitch(context, A_PRIMARY, "unlimitedAccounts"),
                extraSwitch(context, A_PRIMARY, "fixNotificationRegistration"),
                extraSwitch(context, A_PRIMARY, "notificationGroups"),
                flagSwitch(context, R.drawable.ic_notification, A_PRIMARY, R.string.ig_dialog_misc_show_feature_toasts, "showFeatureToasts"),
                flagSwitch(context, R.drawable.ic_timer, A_PRIMARY, R.string.ie_safe_pacing, "safePacing")));
        layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_safe_pacing_hint)));
        layout.addView(createDivider(context));
        layout.addView(withNew(context, createActionRow(context, R.drawable.ic_ui_external,
                I18n.t(context, R.string.ig_open_links_here), A_PRIMARY, v -> openLinkHandlingSettings(context)), true));
        layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ig_open_links_here_hint)));
        registerSectionToggleRows("app", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_app), layout, () -> {});
    }

    /** Android's "Open by default" page for Instagram (API 31+), else its app info page. */
    private static void openLinkHandlingSettings(Context context) {
        String pkg = context.getPackageName();
        android.net.Uri data = android.net.Uri.parse("package:" + pkg);
        for (String action : linkSettingsActions(android.os.Build.VERSION.SDK_INT)) {
            try {
                context.startActivity(new android.content.Intent(action, data)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                return;
            } catch (Throwable ignored) { /* try the next page */ }
        }
        android.widget.Toast.makeText(context, I18n.t(context, R.string.ig_open_links_here_failed), android.widget.Toast.LENGTH_SHORT).show();
    }

    /** Pure, unit-tested: settings pages to try, best first. */
    static String[] linkSettingsActions(int sdk) {
        String details = "android.settings.APPLICATION_DETAILS_SETTINGS";
        return sdk >= 31 ? new String[]{"android.settings.APP_OPEN_BY_DEFAULT_SETTINGS", details} : new String[]{details};
    }

    /** Top-level "Lock" section (Privacy group) — the grouped passcode-lock card. */
    private static void showLockOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(buildLockCard(context));
        registerSectionToggleRows("lock", layout);
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_misc_lock_section), layout, () -> {});
    }

    /** Hide Specific Chats: account-scoped manager and an independent optional header shortcut. */
    private static void showHideChatsOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        LinearLayout hideCard = card(context);
        ToggleRow hideChats = createSwitch(context, R.drawable.ic_eye_off, A_PRIVACY,
                I18n.t(context, R.string.ig_dialog_misc_hide_chats), FeatureFlags.hideSpecificChats);
        hideChats.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.hideSpecificChats = checked;
            SettingsManager.saveAllFlags();
            io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook.refreshAll();
            io.github.somilkhan.instaeclipse2.mods.ghost.HideChatsHook.refreshKnownAccounts();
        });
        hideCard.addView(hideChats);
        hideCard.addView(flagSwitch(context, R.drawable.ic_eye_off, A_PRIVACY,
                R.string.ie_show_hide_button, "showHideChatButton",
                io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook::refreshAll));
        hideCard.addView(createActionRow(context, R.drawable.ic_chat,
                I18n.t(context, R.string.ie_chat_actions), A_PRIVACY,
                v -> io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook.show(activityOf(context))));
        hideCard.addView(createActionRow(context, R.drawable.ic_eye,
                I18n.t(context, R.string.ig_hide_chats_manage), A_PRIVACY, v -> showHiddenChats(context)));
        layout.addView(hideCard);

        layout.addView(createInfoSection(context, "",
                I18n.t(context, R.string.ig_hide_chats_hint)));

        registerSectionToggleRows("hidechats", layout);
        showSectionDialog(context, I18n.t(context, R.string.ig_hide_chats_title), layout, () -> {});
    }

    /** Unwraps an Activity from a Context (dialogs run inside IG's activity, possibly wrapped). */
    private static Activity activityOf(Context c) {
        while (c instanceof android.content.ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((android.content.ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    /** Manager listing hidden chats with per-row unhide buttons. */
    private static void showHiddenChats(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        Activity activity = activityOf(context);
        String account = io.github.somilkhan.instaeclipse2.utils.ghost.CurrentConversation.accountId(activity);
        if (account == null) {
            layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_chat_account_unresolved)));
            showSectionDialog(context, I18n.t(context, R.string.ig_hide_chats_manage), layout, () -> {});
            return;
        }
        java.util.Map<String, String> hidden = io.github.somilkhan.instaeclipse2.utils.ghost.HiddenThreads.all(account);
        if (io.github.somilkhan.instaeclipse2.utils.ghost.HiddenThreads.lastError() != null) {
            layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_hidden_state_unavailable)));
        }
        if (!io.github.somilkhan.instaeclipse2.utils.ghost.HiddenThreads.legacyEntries().isEmpty()) {
            layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_hidden_legacy)));
        }
        if (hidden.isEmpty()) {
            layout.addView(createInfoSection(context, I18n.t(context, R.string.ig_hide_chats_title),
                    I18n.t(context, R.string.ig_hide_chats_empty)));
            showSectionDialog(context, I18n.t(context, R.string.ig_hide_chats_manage), layout, () -> {});
            return;
        }
        LinearLayout cardView = card(context);
        for (java.util.Map.Entry<String, String> e : hidden.entrySet()) {
            final String id = e.getKey();
            String label = (e.getValue() == null || e.getValue().isEmpty()) ? id : e.getValue();
            cardView.addView(createActionRow(context, R.drawable.ic_eye, label + "  ·  "
                    + I18n.t(context, R.string.ig_hide_chats_unhide), A_SOCIAL, v -> {
                if (!account.equals(io.github.somilkhan.instaeclipse2.utils.ghost.CurrentConversation.accountId(activity))) {
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                            I18n.t(context, R.string.ie_chat_changed), Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!io.github.somilkhan.instaeclipse2.utils.ghost.HiddenThreads.unhide(account, id).success) {
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context,
                            I18n.t(context, R.string.ie_hidden_save_failed), Toast.LENGTH_SHORT).show();
                    return;
                }
                io.github.somilkhan.instaeclipse2.mods.ghost.HideChatsHook.refreshAccount(account);
                io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_hide_chat_unhidden), Toast.LENGTH_SHORT).show();
                ((View) v).setEnabled(false);
                ((View) v).setAlpha(ALPHA_DISABLED);
            }));
        }
        layout.addView(cardView);
        showSectionDialog(context, I18n.t(context, R.string.ig_hide_chats_manage), layout, () -> {});
    }

    private static boolean suppressLockToggle = false;

    /** A numeric passcode field for the lock dialogs: the dialog's rounded input, centered and large. */
    private static android.widget.EditText pinInput(IeDialog dlg, String hint) {
        android.widget.EditText e = dlg.input(hint);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setGravity(Gravity.CENTER);
        e.setTextSize(PIN_INPUT_SP);
        e.setLetterSpacing(0.2f);
        return e;
    }

    private static void toastWrongPass(Context context) {
        io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook.lockoutSecondsLeft() > 0
                ? io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook.failureText(context)
                : I18n.t(context, R.string.ig_dialog_misc_lock_dms_wrong), Toast.LENGTH_SHORT).show();
    }

    /** Turning the Lock-DMs toggle OFF requires the current passcode. */
    private static void promptDisableLock(Context context, ToggleRow lockSwitch) {
        promptDisableLock(context, lockSwitch, false);
    }

    /** Turning a lock toggle OFF requires the current passcode; on success disable + save, otherwise
     *  the toggle stays on. wholeApp=true disables the whole-app lock, else the DM lock.
     *  Cancel / ✕ leave the toggle on. */
    private static void promptDisableLock(Context context, ToggleRow lockSwitch, boolean wholeApp) {
        try {
            IeDialog dlg = new IeDialog(context).title(I18n.t(context, R.string.ig_dialog_misc_lock_dms_disable));
            final android.widget.EditText cur = pinInput(dlg, I18n.t(context, R.string.ig_dialog_misc_lock_dms_current));
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> {
                if (io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook.checkPass(cur.getText().toString())) {
                    if (wholeApp) FeatureFlags.lockWholeApp = false;
                    else          FeatureFlags.lockDirectMessages = false;
                    suppressLockToggle = true;
                    lockSwitch.setChecked(false);
                    suppressLockToggle = false;
                    SettingsManager.saveAllFlags();
                } else {
                    toastWrongPass(context);
                }
            });
            dlg.show();
        } catch (Throwable ignored) {}
    }

    /** If a DM passcode already exists, require the current one before changing it. */
    private static void promptChangeDmPasscode(Context context) {
        String existing = FeatureFlags.lockDirectPasscode;
        if (existing == null || existing.isEmpty()) { promptSetNewDmPasscode(context); return; }
        try {
            IeDialog dlg = new IeDialog(context).title(I18n.t(context, R.string.ig_dialog_misc_lock_dms_current));
            final android.widget.EditText cur = pinInput(dlg, I18n.t(context, R.string.ig_dialog_misc_lock_dms_current));
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> {
                if (io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook.checkPass(cur.getText().toString())) {
                    promptSetNewDmPasscode(context);
                } else {
                    toastWrongPass(context);
                }
            });
            dlg.show();
        } catch (Throwable ignored) {}
    }

    private static void setRowEnabled(View row, boolean on) {
        row.setEnabled(on);
        row.setAlpha(on ? 1f : ALPHA_DISABLED);
    }

    /** The format, or "Device default", with a sample of the current time. */
    private static String timestampFormatName(Context context, String pattern) {
        String sample = io.github.somilkhan.instaeclipse2.utils.text.TimestampFormat.format(pattern, new java.util.Date(), java.util.Locale.getDefault());
        return pattern.isEmpty() ? I18n.t(context, R.string.ig_timestamp_format_default) + "  ·  " + sample : sample;
    }

    private static String timestampFormatLabel(Context context) {
        return I18n.t(context, R.string.ig_timestamp_format) + "  ·  " + timestampFormatName(context, FeatureFlags.exactTimestampFormat);
    }

    /** Date format chooser: presets shown as today's date in that format, plus a custom pattern. */
    private static void showTimestampFormatDialog(Context context, TextView label) {
        try {
            String[] presets = io.github.somilkhan.instaeclipse2.utils.text.TimestampFormat.PRESETS;
            String current = FeatureFlags.exactTimestampFormat;
            CharSequence[] rows = new CharSequence[presets.length + 1];
            int checked = presets.length; // custom
            for (int i = 0; i < presets.length; i++) {
                rows[i] = timestampFormatName(context, presets[i]);
                if (presets[i].equals(current)) checked = i;
            }
            rows[presets.length] = checked == presets.length
                    ? I18n.t(context, R.string.ig_timestamp_format_custom) + "  ·  " + timestampFormatName(context, current)
                    : I18n.t(context, R.string.ig_timestamp_format_custom);
            new IeDialog(context)
                    .title(I18n.t(context, R.string.ig_timestamp_format))
                    .choices(rows, checked, i -> {
                        if (i == presets.length) { showCustomTimestampFormat(context, label); return; }
                        saveTimestampFormat(context, presets[i], label);
                    })
                    .show();
        } catch (Throwable ignored) {}
    }

    private static void showCustomTimestampFormat(Context context, TextView label) {
        try {
            IeDialog dlg = new IeDialog(context)
                    .title(I18n.t(context, R.string.ig_timestamp_format_custom))
                    .message(I18n.t(context, R.string.ig_timestamp_format_custom_hint));
            final android.widget.EditText input = dlg.input("yyyy-MM-dd HH:mm:ss");
            input.setText(FeatureFlags.exactTimestampFormat.isEmpty() ? "yyyy-MM-dd HH:mm:ss" : FeatureFlags.exactTimestampFormat);
            final TextView preview = dlg.quote("", 2);
            Runnable update = () -> {
                String p = input.getText().toString();
                preview.setText(io.github.somilkhan.instaeclipse2.utils.text.TimestampFormat.isValid(p) && !p.isEmpty()
                        ? io.github.somilkhan.instaeclipse2.utils.text.TimestampFormat.format(p, new java.util.Date(), java.util.Locale.getDefault())
                        : I18n.t(context, R.string.ig_timestamp_format_invalid));
            };
            input.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {}
                public void afterTextChanged(android.text.Editable s) { update.run(); }
            });
            update.run();
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> {
                String p = input.getText().toString().trim();
                if (!io.github.somilkhan.instaeclipse2.utils.text.TimestampFormat.isValid(p)) {
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_timestamp_format_invalid), Toast.LENGTH_SHORT).show();
                    return;
                }
                saveTimestampFormat(context, p, label);
            });
            dlg.show();
        } catch (Throwable ignored) {}
    }

    private static void saveTimestampFormat(Context context, String pattern, TextView label) {
        FeatureFlags.exactTimestampFormat = pattern;
        SettingsManager.saveAllFlags();
        if (label != null) label.setText(timestampFormatLabel(context));
    }

    private static String shareDomainLabel(Context context) {
        String d = FeatureFlags.customShareDomain;
        return I18n.t(context, R.string.ig_dialog_extras_share_domain) + "  ·  "
                + (d.isEmpty() ? I18n.t(context, R.string.ig_dialog_extras_share_domain_off) : d);
    }

    private static View findFirstText(View v) {
        if (v instanceof TextView) return v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                if (c instanceof TextView && ((TextView) c).getText().length() > 2) return c;
                View inner = findFirstText(c);
                if (inner != null && ((TextView) inner).getText().length() > 2) return inner;
            }
        }
        return null;
    }

    // ── Piko ports (batch 2): pickers ──────────────────────────────────────────







    /** Multi-select over {@code choices}, saved as CSV in storyFilterTypes or storyFilterUsers. */






    /** Custom share domain: replaces instagram.com in links Instagram copies or shares. */
    private static void showShareDomainDialog(Context context, TextView label) {
        try {
            IeDialog dlg = new IeDialog(context)
                    .title(I18n.t(context, R.string.ig_dialog_extras_share_domain))
                    .message(I18n.t(context, R.string.ig_dialog_extras_share_domain_hint));
            final android.widget.EditText input = dlg.input("ddinstagram.com");
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
            input.setText(FeatureFlags.customShareDomain);
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> {
                String raw = input.getText().toString();
                String domain = io.github.somilkhan.instaeclipse2.mods.ads.ShareDomain.normalize(raw);
                if (domain == null) {
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_extras_share_domain_invalid), Toast.LENGTH_SHORT).show();
                    return;
                }
                FeatureFlags.customShareDomain = domain;
                SettingsManager.saveAllFlags();
                if (label != null) label.setText(shareDomainLabel(context));
            });
            dlg.show();
        } catch (Throwable ignored) {}
    }

    /** Prompt for a new passcode (empty clears it). */
    private static void promptSetNewDmPasscode(Context context) {
        try {
            IeDialog dlg = new IeDialog(context).title(I18n.t(context, R.string.ig_dialog_misc_lock_dms_set));
            final android.widget.EditText input = pinInput(dlg, I18n.t(context, R.string.ig_dialog_misc_lock_dms_hint));
            dlg.secondary(context.getString(android.R.string.cancel), null);
            dlg.primary(context.getString(android.R.string.ok), () -> {
                String pass = input.getText().toString();
                if (pass.isEmpty()) {
                    FeatureFlags.lockDirectPasscode = "";
                    FeatureFlags.lockDirectSalt = "";
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_misc_lock_dms_cleared), Toast.LENGTH_SHORT).show();
                } else {
                    io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook.newSalt(); // fresh salt per set
                    FeatureFlags.lockDirectPasscode =
                            io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook.hashPass(pass);
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_misc_lock_dms_saved), Toast.LENGTH_SHORT).show();
                }
                SettingsManager.saveAllFlags();
            });
            dlg.show();
        } catch (Throwable ignored) {}
    }

    private static void showLocationOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        ToggleRow spoofSwitch = createSwitch(context, R.drawable.ic_pin, A_LOCATION,
                I18n.t(context, R.string.ig_dialog_location_spoof_enable), FeatureFlags.spoofLocation);
        spoofSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            FeatureFlags.spoofLocation = isChecked;
            SettingsManager.saveAllFlags();
        });

        LinearLayout toggleCard = card(context);
        toggleCard.addView(spoofSwitch);
        layout.addView(toggleCard);

        boolean set = io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.valid(FeatureFlags.spoofLat, FeatureFlags.spoofLng);
        String place = !set ? I18n.t(context, R.string.ig_dialog_location_unset)
                : !FeatureFlags.spoofLabel.isEmpty() ? FeatureFlags.spoofLabel
                : io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.coords(FeatureFlags.spoofLat, FeatureFlags.spoofLng);

        LinearLayout current = card(context);
        current.addView(createInfoSection(context, I18n.t(context, R.string.ig_dialog_location_current_title), place));
        current.addView(createActionRow(context, R.drawable.ic_search, I18n.t(context, R.string.ig_dialog_location_pick), A_LOCATION, v -> {
            Bundle extras = new Bundle();
            extras.putDouble(LocationPickerActivity.EXTRA_LAT, FeatureFlags.spoofLat);
            extras.putDouble(LocationPickerActivity.EXTRA_LNG, FeatureFlags.spoofLng);
            if (ModuleActivityLauncher.launch(context,
                    "io.github.somilkhan.instaeclipse2.mods.location.LocationPickerActivity", extras)) {
                if (currentDialog != null) {
                    try { currentDialog.dismiss(); } catch (Exception ignored) {}
                    currentDialog = null;
                }
            }
        }));
        layout.addView(current);

        java.util.List<io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.Preset> recent =
                io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.parse(FeatureFlags.spoofRecent);
        if (!recent.isEmpty()) {
            layout.addView(sectionHeader(context, I18n.t(context, R.string.ig_dialog_location_recent)));
            LinearLayout recentCard = card(context);
            for (io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.Preset p : recent) {
                boolean active = set && io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.distanceMeters(
                        p.lat, p.lng, FeatureFlags.spoofLat, FeatureFlags.spoofLng) < 5;
                RadioRow row = new RadioRow(context, p.title(), active);
                row.setOnClickListener(v -> {
                    FeatureFlags.spoofLat = p.lat;
                    FeatureFlags.spoofLng = p.lng;
                    FeatureFlags.spoofLabel = p.label;
                    FeatureFlags.spoofRecent = io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.serialize(
                            io.github.somilkhan.instaeclipse2.mods.location.LocationPresets.remember(recent, p));
                    SettingsManager.saveAllFlags();
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_location_applied), Toast.LENGTH_SHORT).show();
                    if (currentDialog != null) {
                        try { currentDialog.dismiss(); } catch (Exception ignored) {}
                        currentDialog = null;
                    }
                    showLocationOptions(context);
                });
                recentCard.addView(row);
            }
            layout.addView(recentCard);
        }

        registerSectionToggleRows("location", layout);
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_location), layout, () -> {
        });
    }

    private static void showThemeOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        // ---- Colors ----
        // Enable-custom-theme + open the full color customizer.
        ToggleRow themeSwitch = createSwitch(context, R.drawable.ic_palette, A_THEME,
                restartLabel(context, I18n.t(context, R.string.theme_enable), "customThemeEnabled"), FeatureFlags.customThemeEnabled);
        themeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            FeatureFlags.customThemeEnabled = isChecked;
            SettingsManager.saveAllFlags();
            io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeEngine.invalidate();
            // The hooks are not installed when the theme was off at startup. Install them now
            // instead of making the user restart Instagram.
            if (isChecked) io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook.ensureInstalled();
            io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook.refreshCurrentActivity();
        });

        LinearLayout colorsCard = card(context);
        colorsCard.addView(themeSwitch);
        colorsCard.addView(createActionRow(context, R.drawable.ic_palette,
                I18n.t(context, R.string.theme_customize), A_THEME, v -> {
                    if (ModuleActivityLauncher.launch(context,
                            "io.github.somilkhan.instaeclipse2.ui.theme.ThemeCustomizerActivity", null)) {
                        if (currentDialog != null) {
                            try { currentDialog.dismiss(); } catch (Exception ignored) {}
                            currentDialog = null;
                        }
                    }
                }));
        // Follow the phone's mode, like the customizer: in dark mode pick the dark theme, in light
        // mode the light-mode behaviour.
        if (io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeEngine.isNightNow()) {
            colorsCard.addView(createActionRow(context, R.drawable.ic_palette,
                    I18n.t(context, R.string.theme_dark_mode) + ": " + darkModeLabel(context, FeatureFlags.themePresetId),
                    A_THEME, v -> pickDarkModeTheme(context)));
        } else {
            colorsCard.addView(createActionRow(context, R.drawable.ic_palette,
                    I18n.t(context, R.string.theme_light_mode) + ": " + lightModeLabel(context, FeatureFlags.themeLightPresetId),
                    A_THEME, v -> pickLightModeTheme(context)));
        }
        layout.addView(sectionHeader(context, I18n.t(context, R.string.theme_section_colors)));
        layout.addView(colorsCard);

        // ---- Fonts & Emoji ----
        // Custom Font + Custom Emoji now live under Custom Theme (moved out of Misc). Both apply on
        // the next Instagram start (Typeface cache). Emoji uses the font-fallback method, so any
        // color emoji .ttf/.otf works.
        layout.addView(sectionHeader(context, I18n.t(context, R.string.theme_section_fonts)));
        layout.addView(buildFontsCard(context));

        addCatalogCard(context, layout, io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.S_PERSONAL, A_SOCIAL);
        registerSectionToggleRows("theme", layout);
        showSectionDialog(context, I18n.t(context, R.string.theme_title), layout, () -> {
        });
    }

    private static String lightModeLabel(Context context, int value) {
        if (value == 0) return I18n.t(context, R.string.theme_light_same);
        if (value == -1) return I18n.t(context, R.string.theme_light_stock);
        return io.github.somilkhan.instaeclipse2.mods.ui.theme.ThemePresets.getDisplayName(context, value);
    }

    private static String darkModeLabel(Context context, int value) {
        if (value == 0) return I18n.t(context, R.string.theme_section_custom);
        return io.github.somilkhan.instaeclipse2.mods.ui.theme.ThemePresets.getDisplayName(context, value);
    }

    /** Dark-mode theme: one of the dark presets, or the custom palette when that is in use. */
    private static void pickDarkModeTheme(Context context) {
        int[] presets = io.github.somilkhan.instaeclipse2.mods.ui.theme.ThemePresets.darkModeChoices();
        final int[] values;
        if (FeatureFlags.themePresetId == 0) {
            values = new int[presets.length + 1];
            System.arraycopy(presets, 0, values, 1, presets.length);
        } else {
            values = presets;
        }
        String[] labels = new String[values.length];
        int sel = 0;
        for (int i = 0; i < values.length; i++) {
            labels[i] = darkModeLabel(context, values[i]);
            if (values[i] == FeatureFlags.themePresetId) sel = i;
        }
        new IeDialog(context)
                .title(I18n.t(context, R.string.theme_dark_mode))
                .choices(labels, sel, which -> {
                    FeatureFlags.themePresetId = values[which];
                    SettingsManager.saveAllFlags();
                    if (currentDialog != null) {
                        try { currentDialog.dismiss(); } catch (Exception ignored) {}
                        currentDialog = null;
                    }
                    io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeEngine.invalidate();
                    io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook.ensureInstalled();
                    io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook.refreshCurrentActivity();
                })
                .show();
    }

    /** Light-mode behaviour of the custom theme (#251): same theme, stock Instagram, or a preset. */
    private static void pickLightModeTheme(Context context) {
        final int[] values = io.github.somilkhan.instaeclipse2.mods.ui.theme.ThemePresets.lightModeChoices();
        String[] labels = new String[values.length];
        int sel = 0;
        for (int i = 0; i < values.length; i++) {
            labels[i] = lightModeLabel(context, values[i]);
            if (values[i] == FeatureFlags.themeLightPresetId) sel = i;
        }
        new IeDialog(context)
                .title(I18n.t(context, R.string.theme_light_mode))
                .choices(labels, sel, which -> {
                    FeatureFlags.themeLightPresetId = values[which];
                    SettingsManager.saveAllFlags();
                    if (currentDialog != null) {
                        try { currentDialog.dismiss(); } catch (Exception ignored) {}
                        currentDialog = null;
                    }
                    io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeEngine.invalidate();
                    io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook.ensureInstalled();
                    io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook.refreshCurrentActivity();
                })
                .show();
    }

    /** Grouped card: Custom Font (toggle + picker) and Custom Emoji (toggle + picker). Shared by the
     *  Custom Theme section. Applies on next Instagram start. */
    private static LinearLayout buildFontsCard(Context context) {
        LinearLayout fontCard = card(context);

        ToggleRow fontSwitch = createSwitch(context, R.drawable.ic_palette, A_THEME,
                restartLabel(context, I18n.t(context, R.string.ig_dialog_misc_custom_font), "customFontEnabled"), FeatureFlags.customFontEnabled);
        fontSwitch.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.customFontEnabled = checked;
            SettingsManager.saveAllFlags();
        });
        fontCard.addView(fontSwitch);
        fontCard.addView(createActionRow(context, R.drawable.ic_palette,
                I18n.t(context, R.string.ig_custom_font_pick), A_THEME, v -> {
                    Activity act = activityOf(context);
                    if (act != null) io.github.somilkhan.instaeclipse2.mods.ui.CustomFontHook.launchPicker(act);
                    else io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_downloader_cannot_open_picker),
                            Toast.LENGTH_SHORT).show();
                }));

        ToggleRow emojiSwitch = createSwitch(context, R.drawable.ic_palette, A_THEME,
                restartLabel(context, I18n.t(context, R.string.ig_dialog_misc_custom_emoji), "customEmojiEnabled"), FeatureFlags.customEmojiEnabled);
        emojiSwitch.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.customEmojiEnabled = checked;
            SettingsManager.saveAllFlags();
        });
        fontCard.addView(emojiSwitch);
        fontCard.addView(createActionRow(context, R.drawable.ic_palette,
                I18n.t(context, R.string.ig_custom_emoji_pick), A_THEME, v -> {
                    Activity act = activityOf(context);
                    if (act != null) io.github.somilkhan.instaeclipse2.mods.ui.CustomFontHook.launchEmojiPicker(act);
                    else io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_dialog_downloader_cannot_open_picker),
                            Toast.LENGTH_SHORT).show();
                }));
        return fontCard;
    }

    private static class RadioRow extends LinearLayout {
        private final TextView checkmark;

        RadioRow(Context context, String label, boolean checked) {
            super(context);
            setOrientation(HORIZONTAL);
            setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4));
            setGravity(Gravity.CENTER_VERTICAL);
            setClickable(true);
            setFocusable(true);

            StateListDrawable bg = new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(C_PRESSED));
            bg.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
            setBackground(bg);

            TextView labelView = new TextView(context);
            labelView.setText(label);
            labelView.setTextColor(Color.WHITE);
            labelView.setTextSize(ROW_TITLE_SP);
            labelView.setPadding(0, dp(context, 20), dp(context, 16), dp(context, 20));
            LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            labelView.setLayoutParams(lp);

            checkmark = new TextView(context);
            checkmark.setText("✓");
            checkmark.setTextColor(accent());
            checkmark.setTextSize(GLYPH_SP);
            checkmark.setTypeface(null, Typeface.BOLD);
            checkmark.setVisibility(checked ? VISIBLE : INVISIBLE);

            addView(labelView);
            addView(checkmark);
        }

        void setChecked(boolean checked) {
            checkmark.setVisibility(checked ? VISIBLE : INVISIBLE);
        }
    }

    private static String downloadQualityLabel(Context context, int ceiling) {
        return ceiling <= 0 ? I18n.t(context, R.string.ie_download_best)
                : I18n.t(context, R.string.ie_download_ceiling, ceiling);
    }

    private static void showDownloadQuality(Context context) {
        int[] ceilings = {0, 2160, 1440, 1080, 720, 480};
        String[] labels = new String[ceilings.length];
        int selected = 0;
        for (int i = 0; i < ceilings.length; i++) {
            labels[i] = downloadQualityLabel(context, ceilings[i]);
            if (ceilings[i] == FeatureFlags.downloaderQualityMaxShortSide) selected = i;
        }
        new IeDialog(context)
                .title(I18n.t(context, R.string.ie_download_quality))
                .choices(labels, selected, which -> {
                    // An explicit ceiling only has meaning in custom mode.
                    FeatureFlags.downloaderUseOriginal = false;
                    FeatureFlags.downloaderQualityMaxShortSide = ceilings[which];
                    SettingsManager.saveAllFlags();
                })
                .show();
    }

    private static void showDownloaderOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        ToggleRow original = createSwitch(context, R.drawable.ic_download, A_MEDIA,
                I18n.t(context, R.string.ie_downloader_use_original), FeatureFlags.downloaderUseOriginal);
        layout.addView(original);
        layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_downloader_mode_hint)));
        View quality = createActionRow(context, R.drawable.ic_download,
                I18n.t(context, R.string.ie_download_quality) + " · "
                        + downloadQualityLabel(context, FeatureFlags.downloaderQualityMaxShortSide),
                A_MEDIA, v -> showDownloadQuality(context));
        layout.addView(quality);
        ToggleRow compatibility = createSwitch(context, R.drawable.ic_tune, A_MEDIA,
                I18n.t(context, R.string.ie_download_compatibility), FeatureFlags.downloaderCompatibility);
        compatibility.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.downloaderCompatibility = checked;
            SettingsManager.saveAllFlags();
        });
        ToggleRow lowerFallback = createSwitch(context, R.drawable.ic_download, A_MEDIA,
                I18n.t(context, R.string.ie_download_fallback), FeatureFlags.downloaderAllowFallback);
        lowerFallback.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.downloaderAllowFallback = checked;
            SettingsManager.saveAllFlags();
        });
        layout.addView(compatibility);
        layout.addView(lowerFallback);
        Runnable updateCustomControls = () -> {
            boolean custom = !FeatureFlags.downloaderUseOriginal;
            quality.setEnabled(custom);
            quality.setAlpha(custom ? 1f : ALPHA_DIMMED);
            compatibility.setEnabled(custom);
            lowerFallback.setEnabled(custom);
        };
        original.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.downloaderUseOriginal = checked;
            updateCustomControls.run();
            SettingsManager.saveAllFlags();
        });
        updateCustomControls.run();
        layout.addView(createInfoSection(context, "", I18n.t(context, R.string.ie_download_quality_hint)));


        addMasterGroup(context, layout,
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_posts, "enablePostDownload"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_stories, "enableStoryDownload"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_reels, "enableReelDownload"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_profiles, "enableProfileDownload"));
                flagSwitch(context, R.drawable.ic_ui_person, A_MEDIA, R.string.ig_feat_profile_picture_viewer, "enableProfilePictureViewer");
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_feat_download_history, "downloadHistory");

        layout.addView(createDivider(context));
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_voice, "enableVoiceDownload"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_dm_media, "enableDmMediaDownload"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_downloader_offer_audio, "offerAudioDownload"),
                // Save Instants (#184) — long-press a received Instant to save its media.
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_misc_save_instants, "saveInstants"),
                // Keep Viewed Instants (#62) — auto-save a received Instant locally when viewed (not reopenable in Instagram).
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_misc_keep_viewed_instants, "keepViewedInstants"),
                // Cache Stories (24h) — keep viewed stories locally so they survive expiry/deletion.
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_misc_cache_stories, "cacheStories"),
                flagSwitch(context, R.drawable.ic_ui_sticker_face, A_MEDIA, R.string.ig_feat_sticker_download, "enableStickerDownload"),
                createActionRow(context, R.drawable.ic_eye, I18n.t(context, R.string.ig_story_cache_view), A_MEDIA, v -> showCachedStories(context))));

        // Where and how files are saved.
        String folderRaw = FeatureFlags.downloaderCustomPath.isEmpty()
                ? android.os.Environment.getExternalStorageDirectory().getAbsolutePath()
                        + "/Download/Eclipse2"
                : FeatureFlags.downloaderCustomPath;
        // Strip everything up to and including the primary storage root ("…/0/")
        // so "/storage/emulated/0/Download/Eclipse2" → "Download/Eclipse2"
        String folderDisplay = folderRaw.replaceFirst("^.*/0/", "");
        layout.addView(sectionHeader(context, I18n.t(context, R.string.ig_dialog_section_downloader_settings)));
        // The folder is picked with the system folder picker, which only the companion app can run.
        TextView folderHint = new TextView(context);
        folderHint.setText(I18n.t(context, R.string.ig_downloader_folder_hint));
        folderHint.setTextSize(FOOTNOTE_SP);
        folderHint.setTextColor(C_TEXT2);
        folderHint.setPadding(dp(context, 40), 0, dp(context, 32), dp(context, 20));
        LinearLayout folderBlock = new LinearLayout(context);
        folderBlock.setOrientation(LinearLayout.VERTICAL);
        folderBlock.addView(createInfoSection(context, I18n.t(context, R.string.ig_dialog_downloader_folder), folderDisplay));
        folderBlock.addView(folderHint);
        layout.addView(cardOf(context,
                folderBlock,
                flagSwitch(context, R.drawable.ic_folder, A_MEDIA, R.string.ig_dialog_downloader_username_subfolder, "downloaderUsernameFolder"),
                flagSwitch(context, R.drawable.ic_timer, A_MEDIA, R.string.ig_dialog_downloader_add_timestamp, "downloaderAddTimestamp")));

        registerSectionToggleRows("downloader", layout);
        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_downloader), layout, () -> {});
    }

    /** Post ⋮ menu extras (copy link/image, media info, playback speed) and upload/Instants tweaks. */
    private static void showPostMenuOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        layout.addView(cardOf(context,
                // Copy Media Link (#117) — copies the current slide's direct CDN url to the clipboard.
                flagSwitch(context, R.drawable.ic_link, A_MEDIA, R.string.ig_dialog_downloader_copy_link, "copyMediaLink"),
                flagSwitch(context, R.drawable.ic_content_copy, A_MEDIA, R.string.ig_dialog_downloader_offer_copy_image, "offerCopyImage"),
                flagSwitch(context, R.drawable.ic_search, A_MEDIA, R.string.ig_dialog_downloader_offer_media_info, "offerMediaInfo"),
                flagSwitch(context, R.drawable.ic_movie, A_MEDIA, R.string.ig_dialog_downloader_offer_speed, "offerPlaybackSpeed")));
        layout.addView(createDivider(context));
        layout.addView(cardOf(context,
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_max_upload_quality, "maxUploadQuality"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_misc_hdr_uploads, "keepHdrUploads"),
                flagSwitch(context, R.drawable.ic_download, A_MEDIA, R.string.ig_dialog_misc_upload_instants, "uploadInstants"),
                createActionRow(context, R.drawable.ic_ui_phone_spoof, spoofDeviceLabel(context), A_MEDIA,
                        v -> showSpoofDeviceDialog(context, (TextView) findFirstText(v)))));
        registerSectionToggleRows("postmenu", layout);
        showSectionDialog(context, I18n.t(context, R.string.menu_post_menu), layout, () -> {});
    }

    /** Viewer for the 24h story cache — a list per author; tap to view; plus a clear action. */
    private static void showCachedStories(Context context) {
        LinearLayout layout = createSwitchLayout(context);
        java.util.List<io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry> entries =
                io.github.somilkhan.instaeclipse2.utils.media.StoryCache.entries();
        if (entries.isEmpty()) {
            layout.addView(createInfoSection(context, I18n.t(context, R.string.ig_story_cache_title),
                    I18n.t(context, R.string.ig_story_cache_empty)));
            showSectionDialog(context, I18n.t(context, R.string.ig_story_cache_view), layout, () -> {});
            return;
        }
        // Level 1: one "folder" row per username; tap opens that user's cached stories.
        java.util.LinkedHashMap<String, java.util.List<io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry>> byUser =
                new java.util.LinkedHashMap<>();
        for (io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry e : entries) {
            String author = (e.author == null || e.author.isEmpty()) ? "unknown" : e.author;
            byUser.computeIfAbsent(author, k -> new java.util.ArrayList<>()).add(e);
        }
        LinearLayout foldersCard = card(context);
        for (java.util.Map.Entry<String, java.util.List<io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry>> u : byUser.entrySet()) {
            final String author = u.getKey();
            final java.util.List<io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry> list = u.getValue();
            foldersCard.addView(createActionRow(context, R.drawable.ic_folder,
                    author + "   (" + list.size() + ")", A_MEDIA, v -> showUserStories(context, author, list)));
        }
        layout.addView(foldersCard);
        layout.addView(createActionRow(context, R.drawable.ic_delete, I18n.t(context, R.string.ig_story_cache_clear),
                A_DANGER, v -> {
                    // Confirm before permanently deleting every cached story, then refresh the view.
                    try {
                        IeDialog dlg = new IeDialog(context)
                                .title(I18n.t(context, R.string.ig_story_cache_clear))
                                .message(I18n.t(context, R.string.ig_story_cache_clear_confirm));
                        dlg.secondary(context.getString(android.R.string.cancel), null);
                        dlg.primary(I18n.t(context, R.string.ig_story_cache_clear), () -> {
                            io.github.somilkhan.instaeclipse2.utils.media.StoryCache.clearAll();
                            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_story_cache_cleared), Toast.LENGTH_SHORT).show();
                            showCachedStories(context); // refresh so the deleted rows disappear
                        });
                        dlg.show();
                    } catch (Throwable ignored) {}
                }));
        showSectionDialog(context, I18n.t(context, R.string.ig_story_cache_view), layout, () -> {});
    }

    /** Level 2: the cached stories for one username. */
    private static void showUserStories(Context context, String author,
                                        java.util.List<io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry> list) {
        LinearLayout layout = createSwitchLayout(context);
        LinearLayout cardView = card(context);
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault());
        for (io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry e : list) {
            String label = (e.video ? "🎬  " : "🖼  ") + fmt.format(new java.util.Date(e.at))
                    + (e.isExpired() ? "   ·  Expired" : "");
            cardView.addView(createActionRow(context, e.video ? R.drawable.ic_movie : R.drawable.ic_eye,
                    label, A_MEDIA, v -> openCachedStory(context, e)));
        }
        layout.addView(cardView);
        showSectionDialog(context, author, layout, () -> {});
    }

    /** Opens one cached story full-screen: ImageView for photos, VideoView for videos. */
    private static void openCachedStory(Context context, io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry e) {
        try {
            android.app.Dialog dialog = new android.app.Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            android.widget.FrameLayout root = new android.widget.FrameLayout(context);
            root.setBackgroundColor(Color.BLACK);
            root.setOnClickListener(v -> dialog.dismiss());
            if (e.video) {
                android.widget.VideoView vv = new android.widget.VideoView(context);
                android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-1, -1);
                lp.gravity = Gravity.CENTER;
                vv.setLayoutParams(lp);
                vv.setVideoPath(e.path);
                vv.setOnPreparedListener(mp -> { mp.setLooping(true); vv.start(); });
                root.addView(vv);
            } else {
                android.widget.ImageView iv = new android.widget.ImageView(context);
                iv.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, -1));
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                iv.setImageBitmap(android.graphics.BitmapFactory.decodeFile(e.path));
                root.addView(iv);
            }
            // Native-ish story chrome: a full progress segment at the very top, then a header row
            // (author + time) with a Saved/Expired badge — so it reads like IG's own story viewer.
            float d = context.getResources().getDisplayMetrics().density;
            int pad = Math.round(12 * d);

            View bar = new View(context);
            bar.setBackgroundColor(Color.WHITE);
            android.widget.FrameLayout.LayoutParams barLp = new android.widget.FrameLayout.LayoutParams(-1, Math.round(3 * d));
            barLp.leftMargin = pad; barLp.rightMargin = pad; barLp.topMargin = Math.round(8 * d);
            bar.setLayoutParams(barLp);
            root.addView(bar);

            LinearLayout header = new LinearLayout(context);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            android.widget.FrameLayout.LayoutParams hLp = new android.widget.FrameLayout.LayoutParams(-1, -2);
            hLp.topMargin = Math.round(16 * d); hLp.leftMargin = pad; hLp.rightMargin = pad;
            header.setLayoutParams(hLp);

            TextView name = new TextView(context);
            String who = (e.author == null || e.author.isEmpty()) ? "story" : e.author;
            java.text.SimpleDateFormat f2 = new java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault());
            name.setText(who + "   " + f2.format(new java.util.Date(e.at)));
            name.setTextColor(Color.WHITE);
            name.setTextSize(LABEL_SP);
            name.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, -2, 1f);
            name.setLayoutParams(nLp);
            header.addView(name);

            TextView badge = new TextView(context);
            boolean expired = e.isExpired();
            badge.setText(expired ? "Expired" : "Saved");
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(SMALL_LABEL_SP);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            badge.setPadding(Math.round(10 * d), Math.round(4 * d), Math.round(10 * d), Math.round(4 * d));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(expired ? C_DANGER : accent());
            bg.setCornerRadius(Math.round(10 * d));
            badge.setBackground(bg);
            header.addView(badge);
            root.addView(header);

            // Save-to-gallery button (bottom-right): copies the cached file to the gallery.
            TextView save = new TextView(context);
            save.setText("⤓ Save");
            save.setTextColor(Color.WHITE);
            save.setTextSize(LABEL_SP);
            save.setTypeface(null, android.graphics.Typeface.BOLD);
            save.setPadding(Math.round(18 * d), Math.round(10 * d), Math.round(18 * d), Math.round(10 * d));
            android.graphics.drawable.GradientDrawable sbg = new android.graphics.drawable.GradientDrawable();
            sbg.setColor(C_PRIMARY_ALPHA_80);
            sbg.setCornerRadius(Math.round(22 * d));
            save.setBackground(sbg);
            android.widget.FrameLayout.LayoutParams sLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
            sLp.gravity = Gravity.BOTTOM | Gravity.END;
            sLp.rightMargin = pad; sLp.bottomMargin = Math.round(28 * d);
            save.setLayoutParams(sLp);
            save.setOnClickListener(v -> saveCachedStoryToGallery(context, e));
            root.addView(save);

            dialog.setContentView(root);
            dialog.show();
        } catch (Throwable t) {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_story_open_failed), Toast.LENGTH_SHORT).show();
        }
    }

    /** Copies a cached story's local file into the gallery/download folder (off the UI thread). */
    private static void saveCachedStoryToGallery(Context context, io.github.somilkhan.instaeclipse2.utils.media.StoryCache.Entry e) {
        io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(context, I18n.t(context, R.string.ig_story_cache_saving), Toast.LENGTH_SHORT).show();
        io.github.somilkhan.instaeclipse2.mods.media.FeedVideoDownloadHook.saveLocalFileToGallery(
                context, e.path,
                (e.author == null || e.author.isEmpty()) ? "story" : e.author, e.id, e.video,
                I18n.t(context, R.string.ig_story_cache_saved), I18n.t(context, R.string.ig_story_cache_save_fail));
    }

    private static Activity unwrapActivity(Context context) {
        while (context instanceof android.content.ContextWrapper wrapper) {
            if (context instanceof Activity a) return a;
            context = wrapper.getBaseContext();
        }
        return null;
    }

    @SuppressLint("SetTextI18n")
    private static void showBackupRestoreOptions(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        layout.addView(createActionRow(context, R.drawable.ic_save, I18n.t(context, R.string.ig_dialog_backup_settings), A_SUCCESS, v -> {
            try {
                String json = io.github.somilkhan.instaeclipse2.utils.backup.SettingsBackupManager.toJson();
                Activity instagramActivity = UIHookManager.getCurrentActivity();
                if (instagramActivity != null && !instagramActivity.isFinishing()) {
                    Intent exportIntent = new Intent();
                    exportIntent.setComponent(new ComponentName("io.github.somilkhan.instaeclipse2",
                            "io.github.somilkhan.instaeclipse2.mods.devops.config.JsonExportActivity"));
                    exportIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    exportIntent.putExtra("json_content", json);
                    exportIntent.putExtra("file_name", "instaeclipse_settings.json");
                    io.github.somilkhan.instaeclipse2.utils.ipc.CompanionBridge.launchActivity(instagramActivity, exportIntent);
                }
            } catch (Exception e) {
                showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_backup_failed, e.getMessage()));
            }
        }));

        layout.addView(createActionRow(context, R.drawable.ic_folder, I18n.t(context, R.string.ig_dialog_restore_settings), A_PRIMARY, v -> {
            Activity instagramActivity = UIHookManager.getCurrentActivity();
            if (instagramActivity != null && !instagramActivity.isFinishing()) {
                Intent importIntent = new Intent();
                importIntent.setComponent(new ComponentName("io.github.somilkhan.instaeclipse2",
                        "io.github.somilkhan.instaeclipse2.mods.devops.config.JsonImportActivity"));
                importIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                importIntent.putExtra("target_package", context.getPackageName());
                importIntent.putExtra("broadcast_action", "io.github.somilkhan.instaeclipse2.ACTION_RESTORE_SETTINGS");
                io.github.somilkhan.instaeclipse2.utils.ipc.CompanionBridge.launchActivity(instagramActivity, importIntent);
            } else {
                showSimpleDialog(context, I18n.t(context, R.string.ig_dialog_error), I18n.t(context, R.string.ig_dialog_instagram_not_ready));
            }
        }));

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_backup_restore), layout, () -> {});
    }

    private static void showAboutDialog(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setPadding(dp(context, 8), dp(context, 12), dp(context, 8), dp(context, 8));

        // App icon on a soft accent halo (pops in when the page opens).
        android.widget.FrameLayout halo = new android.widget.FrameLayout(context);
        GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{(accent() & 0x00FFFFFF) | C_BLACK_ALPHA_33, C_SOCIAL_ALPHA_20});
        glow.setShape(GradientDrawable.OVAL);
        halo.setBackground(glow);
        ImageView icon = new ImageView(context);
        Drawable launcher = loadModuleDrawable(R.mipmap.ic_launcher_round);
        if (launcher != null) icon.setImageDrawable(launcher);
        android.widget.FrameLayout.LayoutParams ilp = new android.widget.FrameLayout.LayoutParams(dp(context, 76), dp(context, 76));
        ilp.gravity = Gravity.CENTER;
        halo.addView(icon, ilp);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(context, 104), dp(context, 104));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        layout.addView(halo, hlp);

        TextView title = new TextView(context);
        title.setText(I18n.t(context, R.string.ig_dialog_title));
        title.setTextColor(C_TEXT);
        title.setTextSize(SECTION_TITLE_SP);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(context, 12), 0, 0);
        layout.addView(title);

        TextView tagline = new TextView(context);
        tagline.setText(I18n.t(context, R.string.about_tagline));
        tagline.setTextColor(C_TEXT2);
        tagline.setTextSize(LABEL_SP);
        tagline.setGravity(Gravity.CENTER);
        tagline.setPadding(0, dp(context, 2), 0, dp(context, 10));
        layout.addView(tagline);

        // Version chips + feature health (same chips as the menu header).
        View chips = buildStatusChips(context);
        layout.addView(chips);

        LinearLayout links = card(context);
        links.addView(createActionRow(context, R.drawable.ic_github_logo, I18n.t(context, R.string.about_source), A_TOOLS,
                v -> openLink(context, io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.GITHUB)));
        links.addView(createActionRow(context, R.drawable.ic_telegram_logo, I18n.t(context, R.string.about_channel), A_TELEGRAM,
                v -> openLink(context, io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.TELEGRAM)));
        links.addView(createActionRow(context, R.drawable.ic_github_logo, I18n.t(context, R.string.about_contributors), A_SOCIAL,
                v -> openLink(context, io.github.somilkhan.instaeclipse2.utils.core.RepoLinks.CONTRIBUTORS_URL)));
        layout.addView(links);

        TextView footer = new TextView(context);
        footer.setText(I18n.t(context, R.string.about_footer));
        footer.setTextColor(C_TEXT2);
        footer.setTextSize(CAPTION_SP);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(context, 14), 0, 0);
        layout.addView(footer);

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_about), layout, () -> {
        });

        // Entrance: icon pops in, the rest rises in just after it.
        halo.setScaleX(0.6f);
        halo.setScaleY(0.6f);
        halo.setAlpha(0f);
        halo.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(420)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
        icon.setRotation(-25f);
        icon.animate().rotation(0f).setDuration(520)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        int i = 0;
        float d = context.getResources().getDisplayMetrics().density;
        for (View v : new View[]{title, tagline, chips, links, footer}) {
            v.setAlpha(0f);
            v.setTranslationY(12 * d);
            v.animate().alpha(1f).translationY(0f).setStartDelay(120 + 60L * i++).setDuration(260)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }

    private static void openLink(Context context, String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    /** A drawable from the module's own APK, in its own colours. */
    private static Drawable loadModuleDrawable(int res) {
        try {
            return io.github.somilkhan.instaeclipse2.compat.XModuleResources.createInstance(io.github.somilkhan.instaeclipse2.Xposed.Module.moduleSourceDir, null)
                    .getDrawable(res, null);
        } catch (Throwable t) {
            return null;
        }
    }

    @SuppressLint("SetTextI18n")
    private static void showRestartSection(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(context, 60), dp(context, 40), dp(context, 60), dp(context, 40));
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView message = new TextView(context);
        message.setText(I18n.t(context, R.string.ig_dialog_restart_message));
        message.setTextColor(Color.WHITE);
        message.setTextSize(MESSAGE_SP);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(context, 30));

        layout.addView(message);
        layout.addView(createActionRow(context, R.drawable.ic_restart, I18n.t(context, R.string.ig_dialog_restart_now), A_DANGER, v -> restartApp(context)));

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_restart), layout, () -> {
        });
    }


    private static void showClearCacheSection(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(context, 60), dp(context, 40), dp(context, 60), dp(context, 40));
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView message = new TextView(context);
        message.setText(I18n.t(context, R.string.ig_dialog_clear_cache_message));
        message.setTextColor(Color.WHITE);
        message.setTextSize(ROW_TITLE_SP);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(context, 30));

        layout.addView(message);
        layout.addView(createActionRow(context, R.drawable.ic_delete, I18n.t(context, R.string.ig_dialog_clear_cache_now), A_MEDIA, v -> {
            io.github.somilkhan.instaeclipse2.utils.core.DexKitCache.clearCache();
            restartApp(context);
        }));

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_clear_cache), layout, () -> {});
    }

    /**
     * Startup-guard pause — shown only while a segment is quarantined or safe mode is on.
     * Names what is paused and why (the same lines the diagnostics report carries), then
     * offers the one-tap way back: reset the guard for this build and restart, which
     * retries the paused sweep. An Instagram or module update resets it automatically
     * without this row ever appearing.
     */
    private static void showSafetyPauseSection(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(context, 60), dp(context, 40), dp(context, 60), dp(context, 40));
        layout.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView message = new TextView(context);
        StringBuilder text = new StringBuilder(I18n.t(context, R.string.ig_dialog_safety_pause_message));
        for (String line : io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.describe())
            text.append("\n\n").append(line);
        message.setText(text.toString());
        message.setTextColor(Color.WHITE);
        message.setTextSize(ROW_TITLE_SP);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, 0, 0, dp(context, 30));

        layout.addView(message);
        layout.addView(createActionRow(context, R.drawable.ic_shield, I18n.t(context, R.string.ig_dialog_safety_pause_now), A_MEDIA, v -> {
            io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.resetAll();
            restartApp(context);
        }));

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_safety_pause), layout, () -> {});
    }

    /**
     * Auto-Clear Cache — its own Tools section, separate from the hooks-cache clear above.
     * Clears Instagram's media cache automatically when the app is closed/backgrounded, if the
     * cache is over the chosen size. Cache only (IG regenerates it); never touches app data.
     */
    private static void showAutoClearCacheSection(Context context) {
        LinearLayout layout = createSwitchLayout(context);

        layout.addView(createInfoSection(context,
                I18n.t(context, R.string.ig_dialog_auto_clear_cache),
                I18n.t(context, R.string.ig_dialog_auto_clear_cache_desc)));

        ToggleRow autoClear = createSwitch(context, R.drawable.ic_timer, A_MEDIA,
                I18n.t(context, R.string.ig_dialog_auto_clear_cache), FeatureFlags.autoClearCache);
        autoClear.setOnCheckedChangeListener((b, checked) -> {
            FeatureFlags.autoClearCache = checked;
            SettingsManager.saveAllFlags();
        });

        // IG's real cache is small (self-trimmed, typically <150MB) — high thresholds never
        // fire, so the reachable options are low. The bulk of IG storage is *data*, not cache.
        final int[] presets = {50, 100, 200, 500};
        final View sizeRow = createActionRow(context, R.drawable.ic_folder,
                I18n.t(context, R.string.ig_dialog_auto_clear_cache_size, FeatureFlags.autoClearCacheSizeMb), A_MEDIA, v -> {});
        sizeRow.setOnClickListener(v -> {
            int cur = FeatureFlags.autoClearCacheSizeMb, idx = 0;
            for (int i = 0; i < presets.length; i++) if (presets[i] == cur) { idx = i; break; }
            FeatureFlags.autoClearCacheSizeMb = presets[(idx + 1) % presets.length];
            SettingsManager.saveAllFlags();
            if (v instanceof android.view.ViewGroup) {
                android.view.ViewGroup vg = (android.view.ViewGroup) v;
                for (int i = 0; i < vg.getChildCount(); i++) {
                    if (vg.getChildAt(i) instanceof TextView) {
                        ((TextView) vg.getChildAt(i)).setText(
                                I18n.t(context, R.string.ig_dialog_auto_clear_cache_size, FeatureFlags.autoClearCacheSizeMb));
                        break;
                    }
                }
            }
        });

        layout.addView(createDivider(context));
        LinearLayout card = card(context);
        card.addView(autoClear);
        card.addView(sizeRow);
        layout.addView(card);

        showSectionDialog(context, I18n.t(context, R.string.ig_dialog_section_auto_clear_cache), layout, () -> {});
    }

    // ==== HELPERS ====

    @SuppressLint("SetTextI18n")
    /** Section pages opened from another section (e.g. Ghost Mode -> Send read receipts to): the
     *  parent is hidden, not dismissed, so Back can bring it back as it was. {dialog, title, menuKey} */
    private static final java.util.ArrayDeque<Object[]> sectionStack = new java.util.ArrayDeque<>();
    private static String currentSectionTitle; // null while the main menu (or nothing) is showing
    // Category key of the section being shown, set by the main-menu row that opened it.
    // Drives the section header sticker and subtitle without threading a key through 40 callers.
    private static String currentMenu;

    private static void clearSectionStack() {
        for (Object[] e : sectionStack) {
            try { ((AlertDialog) e[0]).dismiss(); } catch (Exception ignored) {}
        }
        sectionStack.clear();
        currentSectionTitle = null;
        currentMenu = null;
    }

    /** Clears the static menu state once the last page of the chain is dismissed, so a dismissed
     *  dialog (and the Instagram Activity it holds) is not kept alive by these fields. A page that
     *  is merely swapped for another is dismissed after currentDialog already points at the new
     *  one, so it does not match here and the section stack stays intact. */
    private static void attachMenuDismissCleanup(AlertDialog dialog) {
        dialog.setOnDismissListener(d -> {
            if (currentDialog != d) return;
            currentDialog = null;
            currentSectionTitle = null;
            currentMenu = null;
            mainScrollY = 0;
            menuSearchQuery = "";
            menuSearchField = null;
            menuSearchClear = null;
            pendingHighlightLabel = null;
            pendingHighlightSection = null;
            if (pendingSearchRun != null) { SEARCH_HANDLER.removeCallbacks(pendingSearchRun); pendingSearchRun = null; }
            clearSectionStack();
        });
    }

    private static void showSectionDialog(Context context, String title, LinearLayout contentLayout, Runnable onSave) {
        AlertDialog toDismiss = null, toHide = null;
        String prevSectionTitle = currentSectionTitle;
        String prevMenu = currentMenu;
        boolean pushed = false;
        if (currentDialog != null) {
            if (currentSectionTitle != null && !currentSectionTitle.equals(title) && currentDialog.isShowing()) {
                toHide = currentDialog; // opened from another section: keep it to come back to
                sectionStack.push(new Object[]{currentDialog, currentSectionTitle, currentMenu});
                pushed = true;
            } else {
                if (currentSectionTitle == null) {
                    ScrollView sv = mainScroll.get();
                    if (sv != null) mainScrollY = sv.getScrollY();
                }
                toDismiss = currentDialog;
            }
            currentDialog = null;
        }

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(0, 0, 0, 0);
        // Same sheet top treatment as the main menu: top-corner gradient + grab handle.
        container.setBackground(sheetTopBackground(context));
        container.setFitsSystemWindows(true);
        container.addView(grabHandle(context));

        // Prototype .ig-sub-top: 48dp back hit area at the start (glyph stays small),
        // inline 24sp title, category sticker (84x60dp) at the end; description below.
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(context, 20), dp(context, 10), dp(context, 20), dp(context, 6));

        LinearLayout topRow = new LinearLayout(context);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView backBtn = new TextView(context);
        backBtn.setText("‹");
        backBtn.setTextColor(accent());
        backBtn.setTextSize(BACK_GLYPH_SP);
        backBtn.setIncludeFontPadding(false);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setMinWidth(0);
        backBtn.setMinimumWidth(0);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(context, 48), dp(context, 48));
        backLp.leftMargin = -dp(context, 8); // prototype .ig-back margin-left:-8px
        backBtn.setLayoutParams(backLp);
        backBtn.setBackground(rowRipple(context, dp(context, 24)));
        backBtn.setClickable(true);
        backBtn.setFocusable(true);
        backBtn.setContentDescription(I18n.t(context, R.string.back));
        backBtn.setOnClickListener(v -> {
            onSave.run();
            SettingsManager.saveAllFlags();
            Object[] parent = sectionStack.poll();
            if (parent != null) {
                AlertDialog leaving = currentDialog;
                String leavingSectionTitle = currentSectionTitle;
                String leavingMenu = currentMenu;
                currentDialog = (AlertDialog) parent[0];
                currentSectionTitle = (String) parent[1];
                currentMenu = parent.length > 2 ? (String) parent[2] : null;
                if (!showPage(currentDialog)) {
                    // Parent page is dead (showPage dismissed it and cleared currentDialog):
                    // drop its state as one triple, then restore the page we were leaving,
                    // which is still showing because it is dismissed only after a successful pop.
                    // The dead parent entry stays popped; it is never re-pushed.
                    currentDialog = null;
                    currentSectionTitle = null;
                    currentMenu = null;
                    if (leaving != null) {
                        currentDialog = leaving;
                        currentSectionTitle = leavingSectionTitle;
                        currentMenu = leavingMenu;
                        if (!leaving.isShowing() && !showPage(leaving)) {
                            currentDialog = null;
                            currentSectionTitle = null;
                            currentMenu = null;
                        }
                    }
                } else if (leaving != null) { try { leaving.dismiss(); } catch (Exception ignored) {} }
            } else {
                currentSectionTitle = null;
                showEclipseOptionsDialog(context);
            }
        });
        topRow.addView(backBtn);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextColor(C_TEXT);
        // Prototype .ig-sub-top h2: 24sp / 700 / -.025em, inline with the back button.
        titleView.setTextSize(SECTION_TITLE_SP);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setLetterSpacing(-0.025f);
        titleView.setLineSpacing(0, 1.02f);
        titleView.setMaxLines(2);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = dp(context, 6);
        titleView.setLayoutParams(titleLp);
        topRow.addView(titleView);

        ImageView stickerView = sticker(context, currentMenu);
        if (stickerView != null) {
            LinearLayout.LayoutParams stickerLp =
                    new LinearLayout.LayoutParams(dp(context, 84), dp(context, 60));
            stickerLp.leftMargin = dp(context, 6);
            stickerView.setLayoutParams(stickerLp);
            topRow.addView(stickerView);
        }
        header.addView(topRow);

        int subRes = MenuDescriptions.of(currentMenu);
        if (subRes != 0) {
            TextView subView = new TextView(context);
            subView.setText(I18n.t(context, subRes));
            subView.setTextColor(C_TEXT2);
            subView.setTextSize(BODY_SP);
            subView.setLineSpacing(0, 1.42f);
            subView.setPadding(dp(context, 2), dp(context, 6), dp(context, 2), dp(context, 4));
            header.addView(subView);
        }
        container.addView(header);

        // Content with horizontal padding
        LinearLayout contentWrapper = new LinearLayout(context);
        contentWrapper.setOrientation(LinearLayout.VERTICAL);
        contentWrapper.setPadding(dp(context, 20), 0, dp(context, 20), 0);
        contentWrapper.addView(contentLayout);
        // Bottom padding for nav bar
        View bottomPad = new View(context);
        bottomPad.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 48)));
        contentWrapper.addView(bottomPad);

        ScrollView scrollView = new ScrollView(context);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        scrollView.addView(contentWrapper);
        container.addView(scrollView);

        currentDialog = createFullScreenDialog(context, container);
        attachMenuDismissCleanup(currentDialog);
        currentSectionTitle = title;
        // Tapping outside closes the whole chain, including hidden parents.
        currentDialog.setOnCancelListener(d -> { clearSectionStack(); mainScrollY = 0; });
        // System Back on a section goes back to the main menu (same as the ‹ arrow); only the
        // main menu closes on Back. If an IME is up for a focused field in this section, the
        // first Back closes the IME only (consumed only when it actually hid).
        final boolean[] sectionImeConsumed = {false};
        currentDialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode != android.view.KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                View focused = null;
                try {
                    Window dw = ((AlertDialog) d).getWindow();
                    if (dw != null) focused = dw.getDecorView().findFocus();
                } catch (Throwable ignored) {}
                if (focused != null && hideImeIfVisible(focused)) {
                    sectionImeConsumed[0] = true;
                    return true;
                }
                return true; // sections consume Back (navigate on UP below), never fall through
            }
            if (event.getAction() == android.view.KeyEvent.ACTION_UP) {
                if (sectionImeConsumed[0]) {
                    sectionImeConsumed[0] = false;
                    return true;
                }
                if (!event.isCanceled()) backBtn.performClick();
                return true;
            }
            return true;
        });
        container.setTranslationY(Math.round(context.getResources().getDisplayMetrics().heightPixels * 0.925f));
        if (!showPage(currentDialog)) {
            // New section is dead (showPage dismissed it and cleared currentDialog): drop its
            // state as one triple, pop the entry just pushed for toHide, then restore the
            // previous page, which is still showing because hide()/dismiss() run only after
            // a successful show below.
            currentDialog = null;
            currentSectionTitle = null;
            currentMenu = null;
            if (pushed) {
                Object[] top = sectionStack.peek();
                if (top != null && top[0] == toHide) sectionStack.poll();
            }
            AlertDialog restore = toHide != null ? toHide : toDismiss;
            if (restore != null) {
                currentDialog = restore;
                currentSectionTitle = prevSectionTitle;
                currentMenu = prevMenu;
                if (!restore.isShowing() && !showPage(restore)) {
                    currentDialog = null;
                    currentSectionTitle = null;
                    currentMenu = null;
                }
            }
            return;
        }
        // Swap after the new page is up, so opening a section never flashes the app behind it.
        if (toHide != null) toHide.hide();
        if (toDismiss != null) { try { toDismiss.dismiss(); } catch (Exception ignored) {} }
        if (Motion.reduceMotion()) {
            container.setTranslationY(0f); // instant swap, no animator at all
        } else {
            container.animate().translationY(0f)
                    .setDuration(Motion.SECTION_ENTER_MS)
                    .setInterpolator(Motion.SPRING)
                    .start();
        }
        // Search-opened settings: bring their row into view (after the enter settles).
        if (pendingHighlightLabel != null) scrollAndHighlightPending(context, scrollView, contentLayout);
    }


    private static class ToggleRow extends LinearLayout {
        private final PillSwitch toggle;
        private final TextView labelView;
        // The row's own listener (replaceable / clearable) plus extra observers that always run
        // after it, e.g. a master switch keeping itself in sync (see addMasterGroup).
        private CompoundButton.OnCheckedChangeListener primary;
        private final java.util.List<CompoundButton.OnCheckedChangeListener> observers = new java.util.ArrayList<>();

        ToggleRow(Context context, String label, boolean checked) {
            this(context, 0, null, label, checked);
        }

        ToggleRow(Context context, int iconRes, String accentHex, String label, boolean checked) {
            super(context);
            setOrientation(HORIZONTAL);
            setPadding(dp(context, 8), dp(context, 4), dp(context, 8), dp(context, 4));
            setMinimumHeight((int) (48 * context.getResources().getDisplayMetrics().density)); // touch target
            setGravity(Gravity.CENTER_VERTICAL);
            setClickable(true);
            setFocusable(true);

            StateListDrawable bg = new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(C_PRESSED));
            bg.addState(new int[]{}, new ColorDrawable(Color.TRANSPARENT));
            setBackground(bg);

            if (iconRes != 0) {
                View chip = buildIconChip(context, iconRes, accentHex);
                chip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                addView(chip);
            }

            labelView = new TextView(context);
            labelView.setText(label);
            labelView.setTextColor(Color.WHITE);
            labelView.setTextSize(ROW_TITLE_SP);
            labelView.setPadding(0, dp(context, 20), dp(context, 16), dp(context, 20));
            LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            labelView.setLayoutParams(lp);

            toggle = new PillSwitch(context, checked);
            toggle.setClickable(false);
            toggle.setFocusable(false);
            // The row is the single TalkBack stop (see onInitializeAccessibilityNodeInfo): the
            // visual pill, icon and label texts stay out of the accessibility tree.
            toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            toggle.setOnCheckedChangeListener((b, c) -> {
                if (primary != null) primary.onCheckedChanged(b, c);
                for (CompoundButton.OnCheckedChangeListener o : observers) o.onCheckedChanged(b, c);
                sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            });

            texts = new LinearLayout(context);
            texts.setOrientation(VERTICAL);
            texts.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            texts.setLayoutParams(lp);
            labelView.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            texts.addView(labelView);
            addView(texts);
            addView(toggle);
            setOnClickListener(v -> { if (isEnabled()) toggle.setChecked(!toggle.isChecked()); });
            updateRowAccessibility();
        }

        private TextView summaryView;
        private boolean countExcluded;

        /** Marks this row a control, not a feature (enable-all masters): section counts skip it. */
        void markCountExcluded() { countExcluded = true; }
        boolean isCountExcluded() { return countExcluded; }

        /** The row's TalkBack name: label (plus summary line when present), refreshed on change. */
        private void updateRowAccessibility() {
            CharSequence name = labelView.getText();
            if (summaryView != null && summaryView.getText().length() > 0) {
                name = name + " · " + summaryView.getText();
            }
            setContentDescription(name);
        }

        @Override public CharSequence getAccessibilityClassName() {
            return "android.widget.Switch"; // TalkBack: "switch, on/off"
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.Switch");
            info.setCheckable(true);
            info.setChecked(isChecked());
            info.setClickable(isEnabled());
        }

        private final LinearLayout texts;

        /** A muted second line under the label (catalog rows). */
        void setSummary(CharSequence summary) {
            if (summary == null || summary.length() == 0) return;
            labelView.setPadding(0, dp(getContext(), 16), dp(getContext(), 16), dp(getContext(), 2));
            TextView sub = new TextView(getContext());
            sub.setText(summary);
            sub.setTextSize(CAPTION_SP);
            sub.setTextColor(C_TEXT2);
            sub.setPadding(0, 0, dp(getContext(), 16), dp(getContext(), 16));
            texts.addView(sub);
            summaryView = sub;
            updateRowAccessibility();
        }

        /** Shows the "New" pill after the label. */
        void markNew() {
            labelView.setText(newLabel(getContext(), labelView.getText()));
            updateRowAccessibility();
        }

        boolean isChecked() { return toggle.isChecked(); }
        void setChecked(boolean checked) {
            toggle.setChecked(checked);
            sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            toggle.setEnabled(enabled);
            setAlpha(enabled ? 1f : ALPHA_DIMMED);
        }

        void setOnCheckedChangeListener(CompoundButton.OnCheckedChangeListener l) {
            primary = l;
        }

        void addOnCheckedChangeListener(CompoundButton.OnCheckedChangeListener l) {
            observers.add(l);
        }

        void makeBold() {
            labelView.setTypeface(null, Typeface.BOLD);
            labelView.setTextSize(ACTION_LABEL_SP);
        }
    }

    /**
     * Prototype .switch: 52x32dp pill, 27dp knob (33dp while pressed), 19dp checked travel.
     * Extends {@link CompoundButton} on purpose: checked state, change listeners, master-group
     * sync and TalkBack's checked semantics stay the platform control's, only the drawing differs.
     */
    private static final class PillSwitch extends CompoundButton {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float knobT; // 0 = off, 1 = on
        private ValueAnimator animator;

        PillSwitch(Context context, boolean checked) {
            super(context);
            setBackground(null);
            setPadding(0, 0, 0, 0);
            setMinWidth(0);
            setMinHeight(0);
            super.setChecked(checked);
            knobT = checked ? 1f : 0f;
        }

        @Override public CharSequence getAccessibilityClassName() {
            return "android.widget.Switch"; // TalkBack: "switch, on/off"
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(resolveSize(dp(getContext(), 52), widthSpec),
                    resolveSize(dp(getContext(), 32), heightSpec));
        }

        @Override public void setChecked(boolean checked) {
            boolean changed = isChecked() != checked;
            super.setChecked(checked);
            if (changed) animateKnob(checked ? 1f : 0f);
        }

        private void animateKnob(float target) {
            if (animator != null) animator.cancel();
            if (Motion.reduceMotion()) {
                knobT = target;
                invalidate();
                return;
            }
            animator = ValueAnimator.ofFloat(knobT, target);
            animator.setDuration(Motion.KNOB_MS);
            animator.setInterpolator(Motion.SPRING);
            animator.addUpdateListener(a -> { knobT = (float) a.getAnimatedValue(); invalidate(); });
            animator.start();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), r = h / 2f;
            trackPaint.setColor(!isEnabled() ? C_HAIRLINE : isChecked() ? accent() : C_PRESSED);
            canvas.drawRoundRect(0, 0, w, h, r, r, trackPaint);

            float knobH = dp(getContext(), 27);
            float knobW = isPressed() ? dp(getContext(), 33) : knobH;
            float top = (h - knobH) / 2f;
            float travel = w - dp(getContext(), 3) * 2 - knobW;
            float left = dp(getContext(), 3) + travel * knobT;
            knobPaint.setColor(isEnabled() ? C_TEXT : C_TEXT2);
            canvas.drawRoundRect(left, top, left + knobW, top + knobH, knobH / 2f, knobH / 2f, knobPaint);
        }

        @Override protected void drawableStateChanged() {
            super.drawableStateChanged();
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            if (animator != null) { animator.cancel(); animator = null; }
            super.onDetachedFromWindow();
        }
    }

    private static ToggleRow createSwitch(Context context, String label, boolean defaultState) {
        return new ToggleRow(context, label, defaultState);
    }

    private static ToggleRow createSwitch(Context context, int iconRes, String accentHex, String label, boolean defaultState) {
        return new ToggleRow(context, iconRes, accentHex, label, defaultState);
    }

    /** The same 36dp rounded, tinted icon chip used by the main menu's nav rows. */
    private static View buildIconChip(Context context, int iconRes, String accentHex) {
        android.widget.ImageView iconView = new android.widget.ImageView(context);
        int accent = Color.parseColor(accentHex);
        Drawable icon = loadModuleIcon(iconRes, accent);
        if (icon == null) {
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(accent);
            dot.setSize(dp(context, 10), dp(context, 10));
            icon = dot;
        }
        iconView.setImageDrawable(icon);
        iconView.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        int iconPad = dp(context, 8);
        iconView.setPadding(iconPad, iconPad, iconPad, iconPad);
        GradientDrawable chipBg = new GradientDrawable();
        // Prototype .row-icon: neutral tile (the icon keeps the section accent as identity).
        chipBg.setColor(C_PRESSED);
        chipBg.setCornerRadius(dp(context, 11));
        chipBg.setStroke(dp(context, 1), C_HAIRLINE);
        iconView.setBackground(chipBg);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(context, 36), dp(context, 36));
        iconLp.rightMargin = dp(context, 13);
        iconView.setLayoutParams(iconLp);
        return iconView;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static LinearLayout createSwitchLayout(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8));
        return layout;
    }

    private static View createInfoSection(Context context, String label, String value) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(context, 40), dp(context, 24), dp(context, 32), dp(context, 24));
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(ACTION_LABEL_SP);
        labelView.setTextColor(Color.WHITE);
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(FOOTNOTE_SP);
        valueView.setTextColor(C_TEXT2);
        valueView.setPadding(dp(context, 16), 0, 0, 0);
        // Long or multi-line values (hook health, unsent-message hints) must stay readable: wrap
        // instead of clipping to one line with a start ellipsis that hides the beginning.
        valueView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(labelView);
        row.addView(valueView);
        return row;
    }

    private static View createActionRow(Context context, String emoji, String label, String accentHex, View.OnClickListener onClick) {
        TextView iconView = new TextView(context);
        iconView.setText(emoji);
        iconView.setTextSize(GLYPH_SP);
        return createActionRow(context, iconView, label, accentHex, onClick);
    }

    /** Same visual chip as the emoji variant, but with a real vector logo (tinted to match). */
    private static View createActionRow(Context context, int iconRes, String label, String accentHex, View.OnClickListener onClick) {
        android.widget.ImageView iconView = new android.widget.ImageView(context);
        Drawable icon = loadModuleIcon(iconRes, Color.parseColor(accentHex));
        if (icon != null) iconView.setImageDrawable(icon);
        return createActionRow(context, iconView, label, accentHex, onClick);
    }

    /** This dialog runs inside Instagram's own process, so a drawable resource ID must be
     *  resolved against our OWN module's resource table (via XModuleResources), not Instagram's
     *  — ContextCompat.getDrawable(context, iconRes) would resolve against whatever Instagram's
     *  own resource table happens to have at that numeric ID, since IDs aren't portable across
     *  APKs. Same pattern already used by GhostDMMarkAsReadHook for its icon. */
    @SuppressLint("UseCompatLoadingForDrawables")
    /** Public wrapper so hooks (e.g. the DM thread button) can load a tinted module vector. */
    public static Drawable moduleIcon(int iconRes, int tintColor) {
        return loadModuleIcon(iconRes, tintColor);
    }

    private static boolean iconFailureLogged;

    /**
     * Root cause of the blank icon chips: XModuleResources needs the host Application, which
     * Module never captured (its Application.attach hook reads the base context, whose
     * getApplicationContext() is still null there), so every icon load threw and was swallowed.
     * AndroidAppHelper now falls back to ActivityThread.currentApplication(); as a second route
     * icons use the same resource path as the menu's strings (I18n.moduleResources with a live
     * host context), which is known to work because the labels render.
     */
    private static Drawable loadModuleIcon(int iconRes, int tintColor) {
        Drawable icon = null;
        try {
            icon = io.github.somilkhan.instaeclipse2.compat.XModuleResources.createInstance(Module.moduleSourceDir, null)
                    .getDrawable(iconRes, null);
        } catch (Throwable first) {
            try {
                Context host = io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper.currentApplication();
                if (host == null) host = UIHookManager.getCurrentActivity();
                if (host == null) throw new IllegalStateException("no host context");
                icon = I18n.moduleResources(host).getDrawable(iconRes, null);
            } catch (Throwable second) {
                if (!iconFailureLogged) {
                    iconFailureLogged = true;
                    ModuleLog.line("(Eclipse 2 | Menu): module icons unavailable: " + first
                            + " / " + second);
                }
            }
        }
        if (icon == null) return null;
        try {
            icon = icon.mutate();
            icon.setColorFilter(new android.graphics.PorterDuffColorFilter(tintColor, android.graphics.PorterDuff.Mode.SRC_IN));
            return icon;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Category sticker artwork (Glass scene) for the section header and grid tiles.
     * The scenes color themselves through theme attrs, which Instagram's theme does not
     * define, so they are inflated against the module's own theme. Returns null when the
     * key has no scene or the drawable cannot be loaded.
     */
    private static ImageView sticker(Context context, String categoryKey) {
        int res = GlassScenes.forCategory(categoryKey);
        if (res == 0) return null;
        Drawable artwork = null;
        try {
            android.content.res.Resources resources = I18n.moduleResources(context);
            android.content.res.Resources.Theme theme = resources.newTheme();
            theme.applyStyle(R.style.Theme_InstaEclipse, true);
            artwork = resources.getDrawable(res, theme);
        } catch (Throwable t) {
            artwork = null;
        }
        if (artwork == null) return null;
        ImageView view = new ImageView(context);
        view.setImageDrawable(artwork);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return view;
    }

    private static View createActionRow(Context context, View iconView, String label, String accentHex, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // Aligned with the menu-row metrics so action rows sit flush inside the same grouped cards.
        row.setPadding(dp(context, 8), dp(context, 11), dp(context, 10), dp(context, 11));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(rowRipple(context, dp(context, 16)));

        GradientDrawable iconBg = new GradientDrawable();
        // Color.parseColor's 8-digit form is #AARRGGBB (alpha FIRST) — appending alpha as a
        // suffix would misparse it as an opaque color instead of a translucent tint.
        int accentColor = Color.parseColor(accentHex);
        iconBg.setColor((accentColor & 0x00FFFFFF) | C_BLACK_ALPHA_20); // 20% opacity tint
        iconBg.setCornerRadius(dp(context, 12));
        iconView.setBackground(iconBg);
        int ip = dp(context, 8);
        iconView.setPadding(ip, ip, ip, ip);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(context, 36), dp(context, 36));
        iconLp.rightMargin = dp(context, 14);
        iconView.setLayoutParams(iconLp);
        if (iconView instanceof android.widget.ImageView) {
            ((android.widget.ImageView) iconView).setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        }

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(ROW_TITLE_SP);
        labelView.setTextColor(Color.parseColor(accentHex));
        labelView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        row.addView(iconView);
        row.addView(labelView);
        row.setOnClickListener(onClick);
        return row;
    }

    /** Full-page window (main menu and section pages): fills the screen, content below the status bar. */
    /** Shows a menu page; a failure must never leave the static menu state on a dead dialog. */
    private static boolean showPage(AlertDialog dialog) {
        if (dialog == null) return false;
        if (isHostGone(dialog)) {
            try { dialog.dismiss(); } catch (Throwable ignored) { }
            android.util.Log.e("Eclipse2", "menu page not shown: host activity finishing/destroyed");
            if (currentDialog == dialog) currentDialog = null;
            return false;
        }
        try {
            dialog.show();
            return true;
        } catch (Throwable t) {
            try { dialog.dismiss(); } catch (Throwable ignored) { }
            android.util.Log.e("Eclipse2", "menu page failed to show", t);
            if (currentDialog == dialog) currentDialog = null;
            return false;
        }
    }

    /** True when the Activity hosting {@code dialog} is finishing/destroyed, so show() would throw. */
    private static boolean isHostGone(AlertDialog dialog) {
        try {
            Activity host = dialog.getOwnerActivity();
            Context ctx = host == null ? dialog.getContext() : null;
            while (host == null && ctx instanceof android.content.ContextWrapper) {
                if (ctx instanceof Activity) { host = (Activity) ctx; break; }
                ctx = ((android.content.ContextWrapper) ctx).getBaseContext();
            }
            return host != null && (host.isFinishing() || host.isDestroyed());
        } catch (Throwable t) {
            return false;
        }
    }

    /** Sheet background shared by the main menu and section pages: C_SHEET, rounded top corners only. */
    private static GradientDrawable sheetTopBackground(Context context) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(C_SHEET);
        float r = dp(context, 30);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return bg;
    }

    /** The muted grab handle at the top of every sheet (main menu and sections alike). */
    private static View grabHandle(Context context) {
        View grab = new View(context);
        grab.setBackground(roundedColor(C_GRAB, dp(context, 3)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(context, 42), dp(context, 5));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = dp(context, 10);
        grab.setLayoutParams(lp);
        return grab;
    }

    private static AlertDialog createFullScreenDialog(Context context, View contentView) {
        AlertDialog dialog = new AlertDialog(context, android.R.style.Theme_DeviceDefault_NoActionBar) {
            @Override
            protected void onCreate(Bundle savedInstanceState) {
                super.onCreate(savedInstanceState);
                setContentView(contentView); // replaces the alert frame with our page
                // AlertDialog marks its window "alt focusable IM", which keeps the keyboard from ever
                // opening for the search field in our page. Clear it so typing works.
                Window w = getWindow();
                if (w != null) {
                    w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
                            | android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                    w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                    // Prototype .ig-sheet: rises from the bottom, 92.5% tall, 30dp top corners.
                    w.setGravity(android.view.Gravity.BOTTOM);
                    final int fullH = context.getResources().getDisplayMetrics().heightPixels;
                    final int sheetH = Math.round(fullH * 0.925f);
                    w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, sheetH);
                    w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                    w.setDimAmount(0.45f);
                    // Keep the sheet capped above the IME: recompute its height from the
                    // window insets so the search field stays reachable with the keyboard up.
                    View decor = w.getDecorView();
                    if (decor != null) {
                        decor.setOnApplyWindowInsetsListener((v, insets) -> {
                            int imeBottom = 0;
                            try {
                                if (android.os.Build.VERSION.SDK_INT >= 30) {
                                    imeBottom = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                                } else if (android.os.Build.VERSION.SDK_INT >= 29) {
                                    // getSystemWindowInsets needs API 29.
                                    imeBottom = insets.getSystemWindowInsets().bottom;
                                } else {
                                    // API 28 fallback via the pre-29 WindowInsets getter.
                                    imeBottom = insets.getSystemWindowInsetBottom();
                                }
                            } catch (Throwable ignored) {}
                            int h = imeBottom > 0 ? Math.min(sheetH, Math.max(fullH - imeBottom, Math.round(fullH * 0.4f))) : sheetH;
                            try { w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, h); } catch (Throwable ignored) {}
                            return insets;
                        });
                    }
                }
            }
        };
        dialog.setCancelable(true);
        // In-IG pages stay opaque like the prototype sheet. A translucent glass material
        // once applied here for the companion app's own sheets; it was removed for 1.0.0
        // (dead inside Instagram), and pages draw their own C_SHEET background.
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.getAttributes().windowAnimations = 0; // pages swap in place; see showSectionDialog
        }
        return dialog;
    }

    private static LinearLayout createEnableAllSwitch(Context context, ToggleRow enableAllRow) {
        enableAllRow.makeBold();

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2));

        // Faint accent tint so the master control reads as distinct from the toggle card below it.
        GradientDrawable background = new GradientDrawable();
        background.setColor((accent() & 0x00FFFFFF) | C_BLACK_ALPHA_14);
        background.setCornerRadius(dp(context, 26));
        background.setStroke(dp(context, 1), (accent() & 0x00FFFFFF) | C_BLACK_ALPHA_25);
        container.setBackground(background);

        container.addView(enableAllRow);
        return container;
    }

    private static boolean areAllEnabled(ToggleRow[] rows) {
        for (ToggleRow r : rows) {
            if (!r.isChecked()) return false;
        }
        return true;
    }

}
