package io.github.somilkhan.instaeclipse2.fragments;

import io.github.somilkhan.instaeclipse2.ui.glass.AppearanceActivity;
import io.github.somilkhan.instaeclipse2.ui.glass.GlassDashboardTheme;
import io.github.somilkhan.instaeclipse2.ui.glass.GlassDialogs;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import io.github.somilkhan.instaeclipse2.R;
import io.github.somilkhan.instaeclipse2.ui.glass.GlassCardView;
import io.github.somilkhan.instaeclipse2.ui.glass.GlassPress;
import io.github.somilkhan.instaeclipse2.utils.core.CommonUtils;
import io.github.somilkhan.instaeclipse2.utils.core.Contributor;

public class HomeFragment extends Fragment {

    // px/s scroll speed — feels like a gentle conveyor belt
    private static final float SCROLL_SPEED_DP_PER_SEC = 48f;
    /** Carousels rest on the content margin for a moment before drifting. */
    private static final long AUTO_SCROLL_DELAY_MS = 3000L;
    /** Screenshot tests turn the drift off so cards are captured at their resting position. */
    @androidx.annotation.VisibleForTesting
    public static boolean autoScrollEnabled = true;

    private static final String PREFS_NAME = "instaeclipse_cache";
    private static final String PREF_PINNED = "homePinnedShortcuts";
    /** Package the user explicitly picked in the detected-apps dialog; wins over the official-first default. */
    private static final String PREF_CHOSEN_PACKAGE = "homeChosenInstagramPackage";
    private static final String DEFAULT_PINNED = "isGhostSeen,isGhostTyping,isGhostStory,isAdBlockEnabled";
    private static final int MAX_PINNED = 8;

    /**
     * Boolean pref keys that represent user-facing features (mirrors the switches in
     * FeaturesFragment). Quick-toggle menu config (quickToggle*), Extreme Mode and derived flags
     * are deliberately excluded so the hero count reflects actual enabled features.
     */
    private static final String[] FEATURE_KEYS = {
            // Ghost mode
            "isGhostSeen", "isGhostTyping", "isGhostStory", "isGhostLive", "allowScreenshots",
            "isGhostScreenshot", "isGhostViewOnce", "permanentViewMode", "keepEphemeralMessages",
            "keepUnsentMessages", "keepEditHistory", "jumpToFirstMessage", "translateMessages", "bulkUnsend", "chatExport",
            // Ads & analytics
            "isAdBlockEnabled", "isAnalyticsBlocked", "disableTrackingLinks", "openLinksExternally",
            // Clean feed
            "hideSuggestionsInFeed", "hideThreadsSuggestions", "hideLikedPosts", "hideCommunityNotes", "followingOnlyFeed",
            "hidePlusUpsells", "expandCaptions",
            // Distraction-free
            "disableStories", "disableFeed", "disableReels", "disableReelsExceptDM", "disableExplore",
            "disableComments", "hideNotesTray", "hideDmBlend", "hideThreadsButton", "readReceiptChats",
            // Navigation bar
            "hideTabHome", "hideTabReels", "hideTabCreate", "hideTabMessages", "hideTabActivity", "hideTabProfile",
            // Misc
            "disableStoryFlipping", "disableVideoAutoPlay", "spoofLastSeen", "disableRepost", "showFollowerToast",
            "showFeatureToasts", "enableStoryMentions", "disableDiscoverPeople", "enableCopyComment",
            "disableDoubleTapLike", "enableCaptionCopy", "enablePhotoZoom", "removeMetaAI",
            "hideShareCreateGroup", "removeEmptyBottomSpace", "confirmCalls", "confirmLikes", "confirmFollows", "confirmFeedRefresh", "backLeavesHome", "disableSearchHistory", "hideInstants", "hideDmSuggestions",
            "externalDownloader", "enableStickerDownload", "profileSpoofer", "profileMenuTools", "postCountSpoof", "profileAnalyzer",
            "exactTimestamps", "likeUndo", "profileFollowsYouLabel", "fancyBioFont", "savedOnProfile",
            "storyViewerSearch", "storyLinks", "storyInfo", "commentSearch", "followListExport", "followersHistory",
            "hideReelsCommentBar",
            // Lock / hide chats
            "lockDirectMessages", "lockWholeApp", "lockSavedCollections", "lockUseFingerprint",
            "hideSpecificChats",
            // Location / theme
            "spoofLocation", "customThemeEnabled", "customFontEnabled", "customEmojiEnabled",
            // Downloader
            "enablePostDownload", "enableStoryDownload", "enableReelDownload", "enableProfileDownload",
            "downloaderUsernameFolder", "downloaderAddTimestamp", "copyMediaLink", "offerAudioDownload",
            "enableVoiceDownload", "enableDmMediaDownload", "offerCopyImage", "offerMediaInfo", "offerPlaybackSpeed",
            "forceReelScrubber", "holdLeftSlowMotion", "maxUploadQuality", "saveInstants", "keepViewedInstants", "uploadInstants", "cacheStories",
            // Developer
            "isDevEnabled", "removeBuildExpiredPopup"
    };


    /** Distraction keys FeaturesFragment locks while Extreme Mode is on. */
    private static final List<String> EXTREME_LOCKED = Arrays.asList(
            "disableStories", "disableFeed", "disableReels", "disableReelsExceptDM",
            "disableExplore", "disableComments");

    /** A pinnable toggle on the Home dashboard. */
    private static final class Shortcut {
        final String key;
        final int labelRes;
        final int iconRes;
        final int accent;

        Shortcut(String key, int labelRes, int iconRes, int accent) {
            this.key = key;
            this.labelRes = labelRes;
            this.iconRes = iconRes;
            this.accent = accent;
        }
    }

    // Same icons / accent colours FeaturesFragment uses for these rows.
    private static final List<Shortcut> CATALOG = Arrays.asList(
            new Shortcut("isGhostSeen", R.string.ig_dialog_ghost_hide_dm_seen, R.drawable.ic_ui_eye_off, 0xFF5E5CE6),
            new Shortcut("isGhostTyping", R.string.ig_dialog_ghost_hide_typing, R.drawable.ic_ui_chat, 0xFF5E5CE6),
            new Shortcut("isGhostStory", R.string.ig_dialog_ghost_hide_story_views, R.drawable.ic_ui_story_ring, 0xFF5E5CE6),
            new Shortcut("isGhostViewOnce", R.string.ig_dialog_ghost_hide_view_once, R.drawable.ic_ui_eye_off, 0xFF5E5CE6),
            new Shortcut("isGhostScreenshot", R.string.ig_dialog_ghost_bypass_screenshot, R.drawable.ic_ui_camera, 0xFF5E5CE6),
            new Shortcut("enablePostDownload", R.string.ig_dialog_downloader_posts, R.drawable.ic_ui_download, 0xFFFF9F0A),
            new Shortcut("enableReelDownload", R.string.ig_dialog_downloader_reels, R.drawable.ic_ui_download, 0xFFFF9F0A),
            new Shortcut("enableStoryDownload", R.string.ig_dialog_downloader_stories, R.drawable.ic_ui_download, 0xFFFF9F0A),
            new Shortcut("isAdBlockEnabled", R.string.ig_dialog_ad_block_ads, R.drawable.ic_ui_shield, 0xFFFF453A),
            new Shortcut("customThemeEnabled", R.string.theme_enable, R.drawable.ic_ui_palette, 0xFFFF375F),
            new Shortcut("disableReels", R.string.ig_dialog_distraction_disable_reels, R.drawable.ic_ui_movie, 0xFF30D158),
            new Shortcut("disableStories", R.string.ig_dialog_distraction_disable_stories, R.drawable.ic_ui_story_ring, 0xFF30D158),
            new Shortcut("disableExplore", R.string.ig_dialog_distraction_disable_explore, R.drawable.ic_ui_search, 0xFF30D158),
            new Shortcut("maxUploadQuality", R.string.ig_dialog_max_upload_quality, R.drawable.ic_ui_upload, 0xFFFF9F0A),
            new Shortcut("confirmCalls", R.string.ig_call_confirm, R.drawable.ic_ui_phone_check, 0xFF5E5CE6),
            new Shortcut("enableStickerDownload", R.string.ig_feat_sticker_download, R.drawable.ic_ui_sticker_face, 0xFFFF9F0A),
            new Shortcut("profileAnalyzer", R.string.ig_profile_analyzer, R.drawable.ic_ui_chart_analyzer, 0xFFBF5AF2),
            new Shortcut("confirmFeedRefresh", R.string.ig_confirm_refresh, R.drawable.ic_ui_sparkle, 0xFF64D2FF)
    );

    private SharedPreferences localCache;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private View launchInstagramButton;
    private View restartInstagramButton;
    private android.animation.ObjectAnimator launchBlobAnimator;
    private GlassCardView instagramStatusCard;
    private TextView instagramStatusText;
    private TextView versionText;
    private TextView instagramVariantText;
    private MaterialButton instagramMultiButton;
    private ImageView instagramLogo;
    private ImageButton instagramInfoIcon;
    private View logoContainer;
    private View statusPill;
    private ImageView statusDot;
    private TextView statusPillText;
    private View statusPillDivider;
    private TextView statusPillMulti;
    private TextView featuresCountText;

    // ---- v6 Glass dashboard (friend design) -------------------------------
    // The v4/v5 Glass dashboard (status card, Module pill, two-tiles panel,
    // Launch/Get APK row, moon-circle header) is replaced in Glass mode by
    // the friend-design dashboard: palette-gradient background, white
    // Instagram card, non-root patch + Updates cards, four toggles,
    // Backup/Restart pills. The old views stay inflated (hidden) so their
    // existing binds keep running without null checks.
    private View v6Root;
    private TextView v6IgLabel;
    private TextView v6VersionMajor;
    private TextView v6VersionFull;
    private TextView v6CheckedOn;
    private View v6ProgressFill;
    private View v6ProgressSpacer;
    private View v6OpenButton;
    private View v6RestartButton;
    private TextView v6ModuleStatus;
    /** Re-equalizes the paired patch/updates cards; re-run from onResume. */
    private Runnable v6EqualizeUpdatesCard;
    private ViewTreeObserver.OnGlobalLayoutListener v6EqualizeGlobalListener;
    private View v6EqualizeRow;
    private int v6UpdatesMinHeightPx;
    private int v6PatchMinHeightPx;
    private final ImageView[] v6ToggleCircles = new ImageView[4];
    private ActivityResultLauncher<String[]> v6RestoreFileLauncher;

    /** The four v6 toggles, in picture order: DM seen, Typing, Stories, Ads. */
    private static final String[] V6_TOGGLE_KEYS = {
            "isGhostSeen", "isGhostTyping", "isGhostStory", "isAdBlockEnabled"};
    private static final int[] V6_TOGGLE_ICONS = {
            R.drawable.ic_eye_off, R.drawable.ic_chat,
            R.drawable.ic_story_ring, R.drawable.ic_shield};
    private static final int[] V6_TOGGLE_COLUMNS = {
            R.id.glass_v6_toggle_0, R.id.glass_v6_toggle_1,
            R.id.glass_v6_toggle_2, R.id.glass_v6_toggle_3};
    private static final int[] V6_TOGGLE_CIRCLES = {
            R.id.glass_v6_toggle_circle_0, R.id.glass_v6_toggle_circle_1,
            R.id.glass_v6_toggle_circle_2, R.id.glass_v6_toggle_circle_3};
    private static final int[] V6_TOGGLE_LABELS = {
            R.id.glass_v6_toggle_label_0, R.id.glass_v6_toggle_label_1,
            R.id.glass_v6_toggle_label_2, R.id.glass_v6_toggle_label_3};
    private String installedInstagramVersion;
    private LinearLayout shortcutsContainer;
    private TextView shortcutsEmpty;
    private TextView shortcutsHint;

    private String activePackage;
    private List<String> installedPackages;
    private boolean moduleConfirmed;
    private boolean pingReceiverRegistered;

    private AutoScroller contributorsScroller;
    private View compatRow, compatDivider;
    private ImageView compatDot;
    private TextView compatText, compatValue;
    private AutoScroller specialThanksScroller;

    /**
     * Liveness ping: the module answers ACTION_REQUEST_PREFS with ACTION_SEND_PREFS from inside a
     * running Instagram process. A reply proves the module is loaded; no reply just means
     * Instagram isn't running, so we fall back to the plain install state. We only use the reply
     * as a signal — FeaturesFragment remains the one that syncs its contents into the cache.
     */
    private String pingNonce;
    private io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.Pending pingReply;

    /** True when the prefs reply carried framework=legacy-unsupported (C-18). */
    private boolean frameworkUnsupported;
    /** In-memory once-per-cold-start guard for the framework warning dialog. */
    private static boolean frameworkWarningShown;

    private final BroadcastReceiver pingReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if ("io.github.somilkhan.instaeclipse2.ACTION_SEND_PREFS".equals(intent.getAction())
                    && io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.nonceMatches(pingNonce, intent)) {
                String framework = intent.getStringExtra(
                        io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.EXTRA_FRAMEWORK);
                if (io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.FRAMEWORK_LEGACY_UNSUPPORTED.equals(framework)) {
                    // Module answered but installed nothing: never show "active".
                    frameworkUnsupported = true;
                    moduleConfirmed = false;
                    showFrameworkWarningOnce();
                } else {
                    if (io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.FRAMEWORK_MODERN.equals(framework)) {
                        frameworkUnsupported = false;
                    }
                    moduleConfirmed = true;
                }
                if (isAdded() && getView() != null) updateStatusPill();
            }
        }
    };

    /** C-18: one framework-unsupported warning per cold start (in-memory only). */
    private void showFrameworkWarningOnce() {
        if (frameworkWarningShown || !isAdded()) return;
        frameworkWarningShown = true;
        try {
            io.github.somilkhan.instaeclipse2.ui.glass.GlassDialogs.builder(requireContext())
                    .setTitle(R.string.home_framework_unsupported_title)
                    .setMessage(R.string.home_framework_unsupported_message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        } catch (Throwable ignored) {
            // Activity finishing/destroyed: the status label still carries the state.
        }
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // v6: restore-settings picker for the "Backup & restore" pill — the
        // same bounded read + parse + broadcast as FeaturesFragment's restore.
        v6RestoreFileLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), uri -> {
                    if (uri == null || !isAdded()) return;
                    onV6RestorePicked(uri);
                });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        localCache = io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.companionCache(requireContext());

        launchInstagramButton = view.findViewById(R.id.launch_instagram_button);
        restartInstagramButton = view.findViewById(R.id.restart_instagram_button);
        View downloadButton = view.findViewById(R.id.download_instagram_button);
        startLaunchBlobRotation(view);
        styleHomeActions(view);
        monochromeGlassAccents(view);

        instagramStatusCard = view.findViewById(R.id.instagram_status_card);
        if (io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
            // Filled-card tone (repo filled variant) so the status card
            // separates from the page background in Material mode.
            instagramStatusCard.setCardBackgroundColor(
                    io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(requireContext(),
                            com.google.android.material.R.attr.colorSurfaceContainerHighest));
        }
        instagramStatusText = view.findViewById(R.id.instagram_status_text);
        versionText = view.findViewById(R.id.home_version_text);
        instagramVariantText = view.findViewById(R.id.instagram_variant_text);
        instagramMultiButton = view.findViewById(R.id.instagram_multi_button);
        instagramLogo = view.findViewById(R.id.instagram_logo);
        instagramInfoIcon = view.findViewById(R.id.instagram_info_icon);
        logoContainer = view.findViewById(R.id.home_logo_container);
        statusPill = view.findViewById(R.id.home_status_pill);
        statusDot = view.findViewById(R.id.home_status_dot);
        statusPillText = view.findViewById(R.id.home_status_pill_text);
        statusPillDivider = view.findViewById(R.id.home_status_pill_divider);
        statusPillMulti = view.findViewById(R.id.home_status_pill_multi);
        compatRow = view.findViewById(R.id.home_compat_row);
        compatDivider = view.findViewById(R.id.home_compat_divider);
        compatDot = view.findViewById(R.id.home_compat_dot);
        compatText = view.findViewById(R.id.home_compat_text);
        compatValue = view.findViewById(R.id.home_compat_value);
        featuresCountText = view.findViewById(R.id.home_features_count);
        if (!io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
            // v6: the friend-design dashboard replaces the v4/v5 Glass
            // dashboard (status card, Module pill, two-tiles panel,
            // Launch/Get APK row, moon-circle header, v1.0 pill). The old
            // sections stay inflated but hidden, so their binds keep running.
            setupGlassV6Dashboard(view);
        }
        shortcutsContainer = view.findViewById(R.id.home_shortcuts_container);
        shortcutsEmpty = view.findViewById(R.id.home_shortcuts_empty);
        shortcutsHint = view.findViewById(R.id.home_shortcuts_hint);
        bindGlassKpis(view);
        // v5: the top-right "Official Version v1.0" chip is gone in Glass
        // (Material keeps its "v1.0" chip). The header keeps the moon
        // circle, "Eclipse 2" title and "Version 0.10.0" subtitle.
        String appVersion = "v" + io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME.split(" ")[0];
        TextView appVersionView = view.findViewById(R.id.home_app_version);
        if (appVersionView != null) {
            if (io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
                appVersionView.setText(appVersion);
            } else {
                appVersionView.setVisibility(View.GONE);
            }
        }

        int primary = primary();
        applyTonalSquare(view.findViewById(R.id.home_features_icon_container),
                view.findViewById(R.id.home_features_icon), primary);
        applyTonalSquare(view.findViewById(R.id.home_howto_icon_container),
                view.findViewById(R.id.search_icon), primary);

        View logsRow = view.findViewById(R.id.home_logs_row);
        if (logsRow != null) logsRow.setOnClickListener(v -> {
            if (getActivity() instanceof io.github.somilkhan.instaeclipse2.MainActivity) {
                ((io.github.somilkhan.instaeclipse2.MainActivity) getActivity()).selectTab(R.id.nav_logs);
            }
        });
        View updateRow = view.findViewById(R.id.home_update_row);
        if (updateRow != null) updateRow.setOnClickListener(v -> {
            try {
                startActivity(new Intent(requireContext(), io.github.somilkhan.instaeclipse2.utils.update.UpdateManagerActivity.class));
            } catch (Throwable ignored) {}
        });

        View patchRow = view.findViewById(R.id.home_patch_row);
        if (patchRow != null) {
            markAsButton(patchRow);
            patchRow.setOnClickListener(v -> openPatcher());
        }

        View backupRow = view.findViewById(R.id.home_backup_row);
        if (backupRow != null) backupRow.setOnClickListener(v -> {
            if (getActivity() instanceof io.github.somilkhan.instaeclipse2.MainActivity) {
                ((io.github.somilkhan.instaeclipse2.MainActivity) getActivity()).selectTab(R.id.nav_features);
            }
        });

        checkInstagramStatus();

        restartInstagramButton.setOnClickListener(v -> restartInstagram());
        downloadButton.setOnClickListener(v -> {
            String url = io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.apkMirrorUrl(
                    io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.STABLE_INSTAGRAM);
            safeStart(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        });
        view.findViewById(R.id.home_shortcuts_edit).setOnClickListener(v -> showEditShortcutsDialog());

        // Inflating ~70 contributor cards synchronously here stalls the
        // first frame; the strips are far below the fold, so fill them (and
        // the backdrop blobs) after the first layout instead.
        view.post(() -> {
            if (!isAdded() || getView() != view) return;
            // Glass: the v6 dashboard replaced the old sections — skip the
            // hidden contributors carousels entirely (no inflating ~680
            // invisible views or avatar fetches on every Home creation).
            if (v6Root == null) setupContributorsAndSpecialThanks(view);
            addDashboardDecor(view);
        });

        return view;
    }

    /** Non-root patcher: the same destination as Help's LSPatch row. */
    private void openPatcher() {
        try {
            startActivity(new Intent(requireContext(),
                    io.github.somilkhan.instaeclipse2.utils.patcher.PatcherActivity.class));
        } catch (Throwable ignored) {}
    }

    @Override
    public void onResume() {
        super.onResume();
        if (contributorsScroller != null) contributorsScroller.start();
        if (specialThanksScroller != null) specialThanksScroller.start();
        // The launch blob only rotates while Home is actually resumed;
        // an infinite animator left running on a hidden tab just burns frames.
        if (launchBlobAnimator != null) {
            if (!launchBlobAnimator.isRunning()) launchBlobAnimator.start();
        } else if (getView() != null) {
            startLaunchBlobRotation(getView());
        }
        // Prefs may have changed in the Features tab or from inside Instagram.
        updateFeatureCount();
        renderShortcuts();
        pingModule();
        // Navigate-back re-equalize: the Updates card can come back at its
        // wrap-content height (see setupGlassV6Dashboard); re-run equalize
        // once on resume. The row's global-layout listener covers the case
        // where this posted run still precedes the layout pass.
        if (v6EqualizeUpdatesCard != null && v6Root != null) {
            v6Root.post(v6EqualizeUpdatesCard);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (contributorsScroller != null) contributorsScroller.stop();
        if (specialThanksScroller != null) specialThanksScroller.stop();
        if (launchBlobAnimator != null) launchBlobAnimator.pause();
        if (pingReceiverRegistered) {
            if (pingReply != null) { pingReply.cancel(); pingReply = null; }
            pingReceiverRegistered = false;
        }
    }

    @Override
    public void onDestroyView() {
        // Drop the equalize global-layout listener with the view tree so a
        // recreated Home never accumulates listeners on a kept tree.
        if (v6EqualizeRow != null && v6EqualizeGlobalListener != null
                && v6EqualizeRow.getViewTreeObserver().isAlive()) {
            v6EqualizeRow.getViewTreeObserver()
                    .removeOnGlobalLayoutListener(v6EqualizeGlobalListener);
        }
        v6EqualizeGlobalListener = null;
        v6EqualizeRow = null;
        v6EqualizeUpdatesCard = null;
        v6UpdatesMinHeightPx = 0;
        v6PatchMinHeightPx = 0;
        // Glass KPI panel lives in the destroyed view; drop the references so
        // the next bind rebuilds it instead of updating the old panel.
        v6Root = null;
        v6IgLabel = null;
        v6VersionMajor = null;
        v6VersionFull = null;
        v6CheckedOn = null;
        v6ProgressFill = null;
        v6ProgressSpacer = null;
        v6OpenButton = null;
        v6RestartButton = null;
        v6ModuleStatus = null;
        Arrays.fill(v6ToggleCircles, null);
        removeDashboardDecor();
        if (launchBlobAnimator != null) {
            launchBlobAnimator.cancel();
            launchBlobAnimator = null;
        }
        super.onDestroyView();
        if (contributorsScroller != null) contributorsScroller.stop();
        if (specialThanksScroller != null) specialThanksScroller.stop();
        mainHandler.removeCallbacksAndMessages(null);
    }

    // =========================================================
    // STATUS HERO
    // =========================================================

    private void checkInstagramStatus() {
        // ~20 PackageManager binder queries on the inflation path stall the
        // first frame. Query off the main thread (the layout already shows
        // "checking" placeholders) and bind the results back on main.
        // Robustness: any failure still binds partial results, and a 3s
        // main-thread fallback guarantees the card can never sit on
        // "Checking Instagram" forever (the old view-identity guard could
        // silently drop the bind after a view recreation).
        final Context appContext = requireContext().getApplicationContext();
        // Read the persisted choice up front: the query runs off-thread.
        final String chosenPackage = localCache != null
                ? localCache.getString(PREF_CHOSEN_PACKAGE, null) : null;
        final java.util.concurrent.atomic.AtomicBoolean bound =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        final Runnable fallback = () -> {
            if (bound.get() || !isAdded() || getView() == null) return;
            PackageManager pm = appContext.getPackageManager();
            List<String> installed = queryInstalledPackages(pm);
            String active = pickActivePackage(installed, chosenPackage);
            bound.set(true);
            bindInstagramStatus(pm, installed, active, queryVersionName(pm, active));
            if (isResumed()) pingModule();
        };
        mainHandler.postDelayed(fallback, 3000);
        new Thread(() -> {
            PackageManager pm = appContext.getPackageManager();
            List<String> installed = new ArrayList<>();
            String active = null;
            String versionName = null;
            try {
                installed = queryInstalledPackages(pm);
                active = pickActivePackage(installed, chosenPackage);
                versionName = queryVersionName(pm, active);
            } catch (Throwable ignored) {
                // Bind whatever was collected (possibly nothing) below.
            }
            final List<String> installedFinal = installed;
            final String activeFinal = active;
            final String activeVersion = versionName;
            mainHandler.post(() -> {
                if (bound.getAndSet(true)) return;
                mainHandler.removeCallbacks(fallback);
                if (!isAdded() || getView() == null) return;
                bindInstagramStatus(pm, installedFinal, activeFinal, activeVersion);
                if (isResumed()) pingModule();
            });
        }, "ie-home-status").start();
    }

    private static List<String> queryInstalledPackages(PackageManager pm) {
        List<String> installed = new ArrayList<>();
        for (String pkg : CommonUtils.SUPPORTED_PACKAGES) {
            try {
                pm.getPackageInfo(pkg, 0);
                installed.add(pkg);
            } catch (Throwable ignored) {
            }
        }
        return installed;
    }

    private static String pickActivePackage(List<String> installed, @Nullable String chosen) {
        if (installed.isEmpty()) return null;
        // A previously picked package (still installed) beats the official-first default.
        if (chosen != null && installed.contains(chosen)) return chosen;
        return installed.contains(CommonUtils.IG_PACKAGE_NAME)
                ? CommonUtils.IG_PACKAGE_NAME : installed.get(0);
    }

    /** Remembers an explicit pick so relaunch/rotation keeps it instead of reverting. */
    private void persistChosenPackage(String pkg) {
        if (localCache == null || pkg == null) return;
        localCache.edit().putString(PREF_CHOSEN_PACKAGE, pkg).commit();
    }

    private static String queryVersionName(PackageManager pm, String active) {
        if (active == null) return null;
        try {
            return pm.getPackageInfo(active, 0).versionName;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void bindInstagramStatus(PackageManager pm, List<String> installed,
                                     @Nullable String active, @Nullable String versionName) {
        installedPackages = installed;
        if (installedPackages.isEmpty()) {
            activePackage = null;
            installedInstagramVersion = null;
            instagramStatusText.setText(getString(R.string.not_installed_instagram));
            versionText.setText(getString(R.string.home_status_no_version));
            instagramLogo.setImageResource(R.drawable.ic_ui_cancel);
            applyTonalSquare(logoContainer, instagramLogo, colorAttr(R.attr.ieError));
            instagramVariantText.setVisibility(View.GONE);
            instagramMultiButton.setVisibility(View.GONE);
            instagramInfoIcon.setVisibility(View.GONE);
            setActionEnabled(launchInstagramButton, false);
            setActionEnabled(restartInstagramButton, false);
            bindCompat(null, false);
            updateStatusPill();
            bindGlassKpis();
            return;
        }

        // The user's persisted pick wins; otherwise prefer the official package,
        // falling back to the first found mod (chosen off-thread).
        activePackage = active;

        // Hero identity is just the app name; the install/module state lives in the status row below.
        instagramStatusText.setText(getString(R.string.installed_instagram_version));
        instagramStatusText.setContentDescription(getString(R.string.installed_instagram_version));
        instagramLogo.setImageResource(R.drawable.ic_ui_instagram);
        applyTonalSquare(logoContainer, instagramLogo, primary());
        instagramVariantText.setVisibility(View.VISIBLE);
        instagramInfoIcon.setVisibility(View.VISIBLE);

        if (installedPackages.size() > 1) {
            instagramMultiButton.setVisibility(View.VISIBLE);
            instagramMultiButton.setOnClickListener(v -> showDetectedVersionsDialog(pm));
        } else {
            instagramMultiButton.setVisibility(View.GONE);
        }

        bindPackageActions(activePackage, versionName);
        updateStatusPill();
        bindGlassKpis();
        if (!io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
            // v4 de-dup: the status pill already carries the variant ("Official")
            // and the multi-install state, so the separate variant chip and the
            // "Multiple versions detected" button do not repeat them.
            instagramVariantText.setVisibility(View.GONE);
            instagramMultiButton.setVisibility(View.GONE);
        }
    }

    private void bindPackageActions(String pkg, @Nullable String versionName) {
        activePackage = pkg;
        installedInstagramVersion = versionName;

        if (versionName != null) {
            versionText.setText(getString(R.string.home_status_version, versionName));
            bindCompat(versionName, true);
        } else {
            versionText.setText("");
            bindCompat(null, false);
        }
        setActionEnabled(launchInstagramButton, true);

        instagramVariantText.setText(CommonUtils.getVariantLabel(pkg));

        instagramInfoIcon.setOnClickListener(v -> {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            safeStart(intent);
        });

        launchInstagramButton.setOnClickListener(v -> launchPackage(pkg));
        bindGlassKpis();
    }

    /** No browser / restricted Settings (work profile, kiosk ROMs) must not crash the app. */
    private void safeStart(Intent intent) {
        if (!isAdded()) return;
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException | SecurityException e) {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(),
                    getString(R.string.ig_toast_no_app_to_open), Toast.LENGTH_SHORT).show();
        }
    }

    private void launchPackage(String pkg) {
        if (!isAdded()) return;
        Intent launchIntent = requireContext().getPackageManager().getLaunchIntentForPackage(pkg);
        if (launchIntent != null) {
            safeStart(launchIntent);
        } else {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(), getString(R.string.not_installed_instagram), Toast.LENGTH_SHORT).show();
        }
    }

    /** Compatibility row: tested / untested / alpha / older, with a dialog that explains it. */
    private void bindCompat(@Nullable String versionName, boolean installed) {
        if (compatRow == null) return;
        compatRow.setVisibility(installed ? View.VISIBLE : View.GONE);
        compatDivider.setVisibility(installed ? View.VISIBLE : View.GONE);
        if (!installed) return;

        io.github.somilkhan.instaeclipse2.utils.core.IgCompat.Status st =
                io.github.somilkhan.instaeclipse2.utils.core.IgCompat.classify(versionName);
        // The checked build to offer: alpha users get the checked alpha, others the checked stable build.
        String tested = io.github.somilkhan.instaeclipse2.utils.core.IgCompat.recommendedFor(versionName);
        int label, msg, color;
        switch (st) {
            case TESTED:         label = R.string.home_compat_tested;         msg = R.string.home_compat_msg_tested;         color = colorAttr(R.attr.ieOk); break;
            case CHECKED_OFFLINE: label = R.string.home_compat_checked_offline; msg = R.string.home_compat_msg_checked_offline; color = colorAttr(R.attr.ieOk); break;
            case UNTESTED_BUILD: label = R.string.home_compat_untested_build; msg = R.string.home_compat_msg_untested_build; color = colorAttr(R.attr.ieWarn); break;
            case NEWER:          label = R.string.home_compat_newer;          msg = R.string.home_compat_msg_newer;          color = colorAttr(R.attr.ieWarn); break;
            case NEWER_ALPHA:    label = R.string.home_compat_newer_alpha;    msg = R.string.home_compat_msg_newer_alpha;    color = colorAttr(R.attr.ieWarn); break;
            case OLDER:          label = R.string.home_compat_older;          msg = R.string.home_compat_msg_older;          color = colorAttr(R.attr.ieWarn); break;
            default:             label = R.string.home_compat_unknown;        msg = R.string.home_compat_msg_unknown;        color = colorAttr(R.attr.ieWarn); break;
        }
        compatDot.setImageTintList(ColorStateList.valueOf(
                // Monochrome Glass: the compat dot is ink; the label text
                // ("Tested", "Untested build", …) already states the status.
                // Material keeps the green/amber semantic dot.
                io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())
                        ? color : colorAttr(R.attr.ieOnSurface)));
        compatText.setText(label);
        boolean ok = io.github.somilkhan.instaeclipse2.utils.core.IgCompat.isVerified(st);
        // Tested: the version is already in the hero, so no trailing value. Otherwise show the target.
        compatValue.setText(ok ? "" : getString(R.string.home_compat_value_short, tested));
        compatValue.setVisibility(ok ? View.GONE : View.VISIBLE);
        String shown = versionName == null ? "?" : versionName;
        compatRow.setContentDescription(getString(label) + ". " + (ok ? "" : getString(R.string.home_compat_value, tested)));
        if (!io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
            // v4 Glass: ONE clean row — clock icon + label ("Older than
            // checked"), no version number, no chevron, no trailing value,
            // no dialog. The version lives only in the Instagram KPI card.
            compatValue.setVisibility(View.GONE);
            View chevron = getView() == null ? null : getView().findViewById(R.id.home_compat_chevron);
            if (chevron != null) chevron.setVisibility(View.GONE);
            View dotBox = (View) compatDot.getParent();
            if (dotBox != null) {
                ViewGroup.LayoutParams boxLp = dotBox.getLayoutParams();
                boxLp.width = dp(20);
                boxLp.height = dp(20);
                dotBox.setLayoutParams(boxLp);
            }
            ViewGroup.LayoutParams dotLp = compatDot.getLayoutParams();
            dotLp.width = dp(20);
            dotLp.height = dp(20);
            compatDot.setLayoutParams(dotLp);
            compatDot.setImageResource(R.drawable.ic_ui_timer);
            compatDot.setImageTintList(ColorStateList.valueOf(colorAttr(R.attr.ieOnSurface)));
            compatRow.setOnClickListener(null);
            compatRow.setClickable(false);
            compatRow.setContentDescription(getString(label));
            return;
        }
        compatRow.setOnClickListener(v -> {
            if (!isAdded()) return;
            com.google.android.material.dialog.MaterialAlertDialogBuilder b =
                    GlassDialogs.builder(requireContext())
                            .setTitle(getString(R.string.home_compat_dialog_title, shown))
                            .setMessage(getString(msg, shown, tested, io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME))
                            .setPositiveButton(android.R.string.ok, null);
            if (!ok) b.setNeutralButton(getString(R.string.home_compat_get_tested, tested), (d, w) ->
                    safeStart(new Intent(Intent.ACTION_VIEW,
                            Uri.parse(io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.apkMirrorUrl(tested)))));
            b.show();
        });
    }

    private void updateStatusPill() {
        int color;
        String label;
        boolean installed = installedPackages != null && !installedPackages.isEmpty();
        if (!io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
            // v4 Glass: the pill carries the install variant, not the module
            // state — module state lives in the Module dialog. One pill:
            // "Official" (+ "| Multiple versions detected" when several
            // builds are installed; tapping it opens the version picker).
            // De-dup: the variant chip and the multi-install button are gone
            // in Glass, so the pill is the only place this reads.
            if (statusPill != null) statusPill.setBackgroundResource(R.drawable.bg_chip_glass);
            int ink = colorAttr(R.attr.ieOnSurface);
            if (!installed) {
                statusDot.setImageResource(R.drawable.ic_blob);
                statusDot.setImageTintList(ColorStateList.valueOf(ink));
                statusPillText.setText(R.string.home_status_not_installed_short);
                if (statusPillDivider != null) statusPillDivider.setVisibility(View.GONE);
                if (statusPillMulti != null) statusPillMulti.setVisibility(View.GONE);
                if (statusPill != null) {
                    statusPill.setOnClickListener(null);
                    statusPill.setClickable(false);
                }
            } else {
                statusDot.setImageResource(R.drawable.ic_ui_shield);
                statusDot.setImageTintList(ColorStateList.valueOf(ink));
                statusPillText.setText(io.github.somilkhan.instaeclipse2.utils.core.CommonUtils
                        .getVariantLabel(activePackage));
                boolean multi = installedPackages != null && installedPackages.size() > 1;
                if (statusPillDivider != null) {
                    statusPillDivider.setVisibility(multi ? View.VISIBLE : View.GONE);
                }
                if (statusPillMulti != null) {
                    statusPillMulti.setVisibility(multi ? View.VISIBLE : View.GONE);
                }
                if (statusPill != null) {
                    if (multi) {
                        statusPill.setOnClickListener(v -> showDetectedVersionsDialog(
                                requireContext().getPackageManager()));
                    } else {
                        statusPill.setOnClickListener(null);
                        statusPill.setClickable(false);
                    }
                }
            }
            statusPillText.setTextColor(MaterialColors.getColor(statusPillText,
                    com.google.android.material.R.attr.colorOnSurface));
            return;
        }
        if (!installed) {
            color = colorAttr(R.attr.ieError);
            label = getString(R.string.home_status_not_installed_short);
        } else if (frameworkUnsupported) {
            color = colorAttr(R.attr.ieWarn);
            label = getString(R.string.home_status_framework_unsupported_short);
        } else if (moduleConfirmed) {
            color = colorAttr(R.attr.ieOk);
            label = getString(R.string.home_status_module_active_short);
        } else {
            color = colorAttr(R.attr.ieWarn);
            label = getString(R.string.home_status_module_unconfirmed_short);
        }
        if (statusPill != null) {
            android.content.Context ctx = requireContext();
            if (io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(ctx)) {
                // Material: tonal container pill (semantic blend over surface).
                int container;
                if (!installed) {
                    container = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(
                            ctx, com.google.android.material.R.attr.colorErrorContainer);
                } else {
                    int surface = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(
                            ctx, com.google.android.material.R.attr.colorSurfaceContainer);
                    container = androidx.core.graphics.ColorUtils.blendARGB(surface, color, 0.30f);
                }
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(container);
                bg.setCornerRadius(dp(20));
                statusPill.setBackground(bg);
            } else {
                // Glass: translucent pill, semantic color only on the dot.
                statusPill.setBackgroundResource(R.drawable.bg_chip_glass);
            }
        }
        // Grouped-row style: semantic colour only on the status dot, label stays primary text.
        // Monochrome Glass: the dot is ink; the label text ("Not installed",
        // "Module active", "Module unconfirmed") already states the status.
        // Material keeps the red/green/amber dot.
        statusDot.setImageTintList(ColorStateList.valueOf(
                io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())
                        ? color : colorAttr(R.attr.ieOnSurface)));
        statusPillText.setTextColor(MaterialColors.getColor(statusPillText, com.google.android.material.R.attr.colorOnSurface));
        statusPillText.setText(label);
    }

    private void updateFeatureCount() {
        if (featuresCountText == null) return;
        int count = countEnabledFeatures();
        featuresCountText.setText(getResources().getQuantityString(R.plurals.home_features_enabled, count, count));
        bindGlassKpis();
        // Keep the dock's Features badge in sync (MainActivity.updateNavBadge).
        if (getActivity() instanceof io.github.somilkhan.instaeclipse2.MainActivity) {
            ((io.github.somilkhan.instaeclipse2.MainActivity) getActivity()).updateNavBadge();
        }
    }

    /** Public accessor for the dock badge: 0 when the prefs cache is not loaded yet. */
    public int getEnabledFeatureCount() {
        if (localCache == null) return 0;
        return countEnabledFeatures();
    }

    /** Shared hero count (same defaults as the old inline loop): enabled FEATURE_KEYS
     * + ExtrasFeatures flags + top-level BOOL catalog entries. This counts switches
     * that are on in settings — not hooks installed inside Instagram (see
     * docs/audit/b4-count-definition.md). */
    private int countEnabledFeatures() {
        int count = 0;
        for (String key : FEATURE_KEYS) {
            // Unset keys are at their default, and a few default to on (e.g. lockUseFingerprint).
            if (localCache.getBoolean(key, io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.defaultOn(key))) count++;
        }
        for (String key : io.github.somilkhan.instaeclipse2.utils.feature.ExtrasFeatures.flags()) {
            if (localCache.getBoolean(key, false)) count++;
        }
        for (io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Entry e
                : io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.ALL) {
            if (e.type == io.github.somilkhan.instaeclipse2.utils.feature.FeatureCatalog.Type.BOOL && e.parent == null
                    && localCache.getBoolean(e.key, e.def == 1)) count++;
        }
        return count;
    }

    private boolean isFeatureEnabled(String key) {
        return localCache.getBoolean(key,
                io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.defaultOn(key));
    }

    // ---- Glass KPI panel refresh (v6 dashboard values) -----------------------
    // Glass only: Material mode keeps the segment + panel GONE, so the layout
    // is identical there. The segment switches the same two panel tiles
    // between Overview / Ghost / Media (prototype renderKpis, first two items
    // of each segment's old four-item binding).

    private void bindGlassKpis() {
        if (!isAdded() || getView() == null) return;
        bindGlassKpis(getView());
    }

    private void bindGlassKpis(View root) {
        if (localCache == null) return;
        if (io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) {
            return;
        }
        if (v6Root != null) refreshGlassV6Dashboard();
    }

    /**

    // ---- v6 Glass dashboard (friend design) -------------------------------
    // Every control is wired to a real existing backend — no dead buttons.
    // Colours come from the active palette's dark variant (see
    // GlassDashboardTheme); nothing here is a hardcoded hex.

    /**
     * Builds the v6 dashboard once: hides every v4/v5 section (they stay
     * inflated so their binds keep running), paints the palette gradient on
     * the scroller, inflates the v6 layout with the dark palette variant,
     * and wires every control.
     */
    private void setupGlassV6Dashboard(View root) {
        if (!(root instanceof ViewGroup)) return;
        ViewGroup content = null;
        for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View child = ((ViewGroup) root).getChildAt(i);
            if (child instanceof LinearLayout) { content = (ViewGroup) child; break; }
        }
        if (content == null) return;
        for (int i = 0; i < content.getChildCount(); i++) {
            content.getChildAt(i).setVisibility(View.GONE);
        }
        // The old "Dashboard" title still carries the ie_large_title tag;
        // the v6 "Eclipse" title takes that role so the compact bar shows
        // Eclipse on scroll.
        View oldTitle = root.findViewById(R.id.home_large_title);
        if (oldTitle != null) oldTitle.setTag(null);
        // Palette gradient on the scroller: it runs to the bottom of the
        // screen, behind the dock area too.
        root.setBackground(GlassDashboardTheme.backgroundGradient(requireContext()));
        // Inflate with the active palette variant (dark or light per the
        // selected theme mode) so every ?attr/ie* colour in the layout and
        // its drawables matches the rest of the app.
        Context paletteCtx = GlassDashboardTheme.paletteContext(requireContext());
        LayoutInflater darkInflater = LayoutInflater.from(requireContext()).cloneInContext(paletteCtx);
        v6Root = darkInflater.inflate(R.layout.fragment_home_glass_v6, content, false);
        content.addView(v6Root);
        View v6Title = v6Root.findViewById(R.id.glass_v6_title);
        if (v6Title != null) v6Title.setTag("ie_large_title");

        v6IgLabel = v6Root.findViewById(R.id.glass_v6_ig_label);
        v6VersionMajor = v6Root.findViewById(R.id.glass_v6_version_major);
        v6VersionFull = v6Root.findViewById(R.id.glass_v6_version_full);
        v6CheckedOn = v6Root.findViewById(R.id.glass_v6_checked_on);
        v6ProgressFill = v6Root.findViewById(R.id.glass_v6_progress_fill);
        v6ProgressSpacer = v6Root.findViewById(R.id.glass_v6_progress_spacer);
        v6OpenButton = v6Root.findViewById(R.id.glass_v6_open);
        v6RestartButton = v6Root.findViewById(R.id.glass_v6_restart);
        v6ModuleStatus = v6Root.findViewById(R.id.glass_v6_module_status);
        // Info icon -> the install's App details page (same as the shared
        // dashboard's info button).
        View infoIcon = v6Root.findViewById(R.id.glass_v6_info);
        if (infoIcon != null) infoIcon.setOnClickListener(v -> {
            if (activePackage == null) return;
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + activePackage));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            safeStart(intent);
        });
        // "Checked on …" -> the compat dialog (classification + tested build).
        if (v6CheckedOn != null) v6CheckedOn.setOnClickListener(v -> showV6CompatDialog());
        // Contributors credit card -> maintainer's GitHub profile.
        View contributors = v6Root.findViewById(R.id.glass_v6_contributors);
        if (contributors != null) contributors.setOnClickListener(v ->
                safeStart(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/somilkhan"))));

        // Progress bar: palette-accent fill on a light-grey track (built
        // here because the track needs an alpha the XML drawables can't
        // express).
        int progressRadius = getResources().getDimensionPixelSize(R.dimen.glass_v6_progress_radius);
        GradientDrawable track = new GradientDrawable();
        track.setColor(GlassDashboardTheme.trackOnLight(requireContext()));
        track.setCornerRadius(progressRadius);
        View progressTrack = v6Root.findViewById(R.id.glass_v6_progress_track);
        if (progressTrack != null) progressTrack.setBackground(track);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(GlassDashboardTheme.color(requireContext(), R.attr.iePrimary));
        fill.setCornerRadius(progressRadius);
        if (v6ProgressFill != null) v6ProgressFill.setBackground(fill);

        // "Eclipse v1.0" — the app version, not a hardcoded string.
        TextView updatesVersion = v6Root.findViewById(R.id.glass_v6_updates_version);
        if (updatesVersion != null) {
            updatesVersion.setText(getString(R.string.glass_v6_updates_version,
                    io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME.split(" ")[0]));
        }

        // Equal-height row: inside the wrap_content row, fill_vertical
        // alone does not stretch either card to the other's measured
        // height (the accent card ended higher, gradient showing below
        // the patch card). So both cards share one minimum height: the
        // taller card's measured height (never below either card's own
        // intrinsic height, so a wrapped version line cannot clip),
        // set as the exact height of both cards — their weighted
        // spacers then push the patch texts and the Check pill to the
        // shared bottom. The XML pair min-height token is the floor
        // before the first equalize pass runs.
        //
        // The patch card's layout-change listener alone lost the flush on
        // navigate-back (Features -> Home): the kept/recreated view can
        // pass through a layout where the patch card bounds do not change
        // (so OnLayoutChangeListener never fires) while the Updates
        // height is back at its wrap-content value. So equalize is also
        // driven by a global-layout listener on the row container (it
        // fires on every layout pass, including reattach, not only on
        // bounds changes) and re-run once from onResume. Loop guard:
        // setLayoutParams is called only when the target actually
        // changes, so the extra layout pass the change itself causes
        // re-runs equalize as a no-op instead of looping.
        View patchCard = v6Root.findViewById(R.id.glass_v6_patch_card);
        View updatesCard = v6Root.findViewById(R.id.glass_v6_updates_card);
        if (patchCard != null) {
            markAsButton(patchCard);
            patchCard.setOnClickListener(v -> openPatcher());
        }
        if (patchCard != null && updatesCard != null) {
            v6UpdatesMinHeightPx = 0;
            v6PatchMinHeightPx = 0;
            Runnable equalize = () -> {
                if (!updatesCard.isAttachedToWindow()) return;
                if (v6PatchMinHeightPx == 0) {
                    // First run happens before we set either exact height
                    // (both layout heights are still wrap_content then),
                    // so the measured heights are the intrinsic floors.
                    // Captured once into the fields, so later runs never
                    // re-read a raised height as the floor.
                    int intrinsic = patchCard.getMeasuredHeight();
                    if (intrinsic > 0) v6PatchMinHeightPx = intrinsic;
                }
                if (v6UpdatesMinHeightPx == 0) {
                    int intrinsic = updatesCard.getMeasuredHeight();
                    if (intrinsic > 0) v6UpdatesMinHeightPx = intrinsic;
                }
                int target = Math.max(Math.max(v6PatchMinHeightPx, v6UpdatesMinHeightPx),
                        Math.max(patchCard.getMeasuredHeight(), updatesCard.getMeasuredHeight()));
                if (target <= 0) return;
                // Exact height, not setMinimumHeight: a vertical
                // LinearLayout measured under AT_MOST does not raise its
                // measured height to its minimum, so only an exact
                // layout height makes the pair measure alike.
                ViewGroup.LayoutParams patchLp = patchCard.getLayoutParams();
                if (patchLp != null && patchLp.height != target) {
                    patchLp.height = target;
                    patchCard.setLayoutParams(patchLp);
                }
                ViewGroup.LayoutParams updatesLp = updatesCard.getLayoutParams();
                if (updatesLp != null && updatesLp.height != target) {
                    updatesLp.height = target;
                    updatesCard.setLayoutParams(updatesLp);
                }
            };
            v6EqualizeUpdatesCard = equalize;
            patchCard.addOnLayoutChangeListener(
                    (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                            equalize.run());
            updatesCard.addOnLayoutChangeListener(
                    (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                            equalize.run());
            View row = patchCard.getParent() instanceof View
                    ? (View) patchCard.getParent() : v6Root;
            v6EqualizeRow = row;
            v6EqualizeGlobalListener = () -> equalize.run();
            row.getViewTreeObserver().addOnGlobalLayoutListener(v6EqualizeGlobalListener);
        }

        // The four toggles: whole column (circle + label) is the tap target.
        for (int i = 0; i < V6_TOGGLE_KEYS.length; i++) {
            final int index = i;
            v6ToggleCircles[i] = v6Root.findViewById(V6_TOGGLE_CIRCLES[i]);
            View column = v6Root.findViewById(V6_TOGGLE_COLUMNS[i]);
            if (column != null) {
                TextView label = v6Root.findViewById(V6_TOGGLE_LABELS[i]);
                if (label != null) column.setContentDescription(label.getText());
                bindToggleState(column, isFeatureEnabled(V6_TOGGLE_KEYS[index]));
                column.setOnClickListener(v -> {
                    if (localCache == null) return;
                    putV6BoolPref(V6_TOGGLE_KEYS[index], !isFeatureEnabled(V6_TOGGLE_KEYS[index]));
                });
            }
        }

        // The dashboard's TextViews act as buttons: give TalkBack the right role.
        for (int id : new int[]{R.id.glass_v6_avatar, R.id.glass_v6_open, R.id.glass_v6_checked_on,
                R.id.glass_v6_check_now, R.id.glass_v6_backup,
                R.id.glass_v6_restart, R.id.glass_v6_get_apk}) {
            markAsButton(v6Root.findViewById(id));
        }

        // Open -> launch the active Instagram install (same as Launch).
        if (v6OpenButton != null) {
            v6OpenButton.setOnClickListener(v -> {
                if (activePackage != null) launchPackage(activePackage);
            });
        }
        // App version under the brand name, from the build (never hard-coded).
        TextView appVersion = v6Root.findViewById(R.id.glass_v6_app_version);
        if (appVersion != null) {
            appVersion.setText(getString(R.string.home_app_version_format,
                    io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME));
        }
        // Avatar chip -> the two things the old Edit pill reached plus About.
        View avatar = v6Root.findViewById(R.id.glass_v6_avatar);
        if (avatar != null) {
            avatar.setOnClickListener(v -> {
                android.widget.PopupMenu menu = new android.widget.PopupMenu(requireContext(), v);
                menu.getMenu().add(0, 1, 0, getString(R.string.appearance_title));
                menu.getMenu().add(0, 2, 1, getString(R.string.ig_dialog_menu_about));
                menu.setOnMenuItemClickListener(item -> {
                    if (item.getItemId() == 1) {
                        try {
                            startActivity(new Intent(requireContext(), AppearanceActivity.class));
                        } catch (Throwable ignored) { }
                    } else {
                        io.github.somilkhan.instaeclipse2.fragments.FeaturesFragment
                                .showAboutDialog(HomeFragment.this);
                    }
                    return true;
                });
                menu.show();
            });
        }
        // Check now -> the Eclipse update check (same as the update row).
        View checkNow = v6Root.findViewById(R.id.glass_v6_check_now);
        if (checkNow != null) {
            checkNow.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(requireContext(),
                            io.github.somilkhan.instaeclipse2.utils.update.UpdateManagerActivity.class));
                } catch (Throwable ignored) {}
            });
        }
        // Backup & restore -> chooser over the existing backup/restore flows.
        View backup = v6Root.findViewById(R.id.glass_v6_backup);
        if (backup != null) backup.setOnClickListener(v -> showV6BackupRestoreDialog());
        // Restart Instagram -> the existing restartInstagram().
        if (v6RestartButton != null) v6RestartButton.setOnClickListener(v -> restartInstagram());
        // Get APK -> the checked Instagram build on APKMirror (same intent
        // as the shared dashboard's download button).
        View getApk = v6Root.findViewById(R.id.glass_v6_get_apk);
        if (getApk != null) getApk.setOnClickListener(v -> safeStart(new Intent(Intent.ACTION_VIEW,
                Uri.parse(io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.apkMirrorUrl(
                        io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.STABLE_INSTAGRAM)))));
        // v7: tapping the Instagram card lists every detected Instagram
        // install + version and lets him pick the active one. The card is
        // the single touch target for this (its content description is the
        // "Detected Instagram apps" label); the matching text line inside
        // is static text, so taps on it reach the card. The Open pill is a
        // clickable child, so its tap still launches instead of opening
        // this list.
        View igCard = v6Root.findViewById(R.id.glass_v6_ig_card);
        if (igCard != null) igCard.setOnClickListener(v -> showGlassDetectedAppsDialog());

        refreshGlassV6Dashboard();
    }

    /** Compat dialog for the v6 card's "Checked on …" line: same IgCompat
     * classification and tested-build offer as the shared dashboard's
     * compat row (which is hidden under the v6 dashboard in Glass). */
    private void showV6CompatDialog() {
        if (!isAdded() || installedInstagramVersion == null) return;
        io.github.somilkhan.instaeclipse2.utils.core.IgCompat.Status st =
                io.github.somilkhan.instaeclipse2.utils.core.IgCompat.classify(installedInstagramVersion);
        String tested = io.github.somilkhan.instaeclipse2.utils.core.IgCompat.recommendedFor(installedInstagramVersion);
        int msg;
        switch (st) {
            case TESTED: msg = R.string.home_compat_msg_tested; break;
            case CHECKED_OFFLINE: msg = R.string.home_compat_msg_checked_offline; break;
            case UNTESTED_BUILD: msg = R.string.home_compat_msg_untested_build; break;
            case NEWER: msg = R.string.home_compat_msg_newer; break;
            case NEWER_ALPHA: msg = R.string.home_compat_msg_newer_alpha; break;
            case OLDER: msg = R.string.home_compat_msg_older; break;
            default: msg = R.string.home_compat_msg_unknown; break;
        }
        boolean ok = io.github.somilkhan.instaeclipse2.utils.core.IgCompat.isVerified(st);
        com.google.android.material.dialog.MaterialAlertDialogBuilder b =
                GlassDialogs.builder(requireContext())
                        .setTitle(getString(R.string.home_compat_dialog_title, installedInstagramVersion))
                        .setMessage(getString(msg, installedInstagramVersion, tested,
                                io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME))
                        .setPositiveButton(android.R.string.ok, null);
        if (!ok) b.setNeutralButton(getString(R.string.home_compat_get_tested, tested), (d, w) ->
                safeStart(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.apkMirrorUrl(tested)))));
        b.show();
    }

    /** Re-reads install state + prefs into the v6 views. Called from
     * bindGlassKpis on every status/count refresh. */
    private void refreshGlassV6Dashboard() {
        if (v6Root == null || localCache == null || !isAdded()) return;
        // Instagram card.
        boolean installed = activePackage != null;
        String version = installedInstagramVersion;
        String major = majorOf(version);
        if (v6VersionMajor != null) v6VersionMajor.setText(major != null ? major
                : getString(R.string.glass_kpi_no_value));
        if (v6VersionFull != null) {
            v6VersionFull.setText(version != null ? version : getString(R.string.home_status_no_version));
        }
        if (v6IgLabel != null) {
            String label = activePackage != null
                    ? io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.getVariantLabel(activePackage) : "";
            v6IgLabel.setText(label.isEmpty()
                    ? getString(R.string.glass_v6_ig_plain)
                    : getString(R.string.glass_v6_ig_label, label));
        }
        // "Checked on 457": the latest checked STABLE build (IgCompat's
        // reference). The progress fill is installed-major / latest-major,
        // clamped to [0,1] — how current the install is vs the checked build.
        String latestMajor = majorOf(
                io.github.somilkhan.instaeclipse2.utils.core.ExportBrand.STABLE_INSTAGRAM);
        if (v6CheckedOn != null) {
            v6CheckedOn.setText(getString(R.string.glass_v6_checked_on,
                    latestMajor != null ? latestMajor : "?"));
        }
        if (v6ModuleStatus != null) {
            String state = !installed ? getString(R.string.home_status_not_installed_short)
                    : frameworkUnsupported ? getString(R.string.home_status_framework_unsupported_short)
                    : moduleConfirmed ? getString(R.string.home_status_module_active_short)
                    : getString(R.string.home_status_module_unconfirmed_short);
            int enabled = countEnabledFeatures();
            v6ModuleStatus.setText(state + " · " + getResources().getQuantityString(
                    R.plurals.home_features_enabled, enabled, enabled));
        }
        if (v6ProgressFill != null && v6ProgressSpacer != null) {
            float fill = 0f;
            try {
                int inst = major != null ? Integer.parseInt(major) : 0;
                int lat = latestMajor != null ? Integer.parseInt(latestMajor) : 0;
                if (inst > 0 && lat > 0) fill = Math.max(0f, Math.min(1f, (float) inst / lat));
            } catch (NumberFormatException ignored) {}
            LinearLayout.LayoutParams fillLp =
                    (LinearLayout.LayoutParams) v6ProgressFill.getLayoutParams();
            LinearLayout.LayoutParams spacerLp =
                    (LinearLayout.LayoutParams) v6ProgressSpacer.getLayoutParams();
            fillLp.weight = fill;
            spacerLp.weight = 1f - fill;
            v6ProgressFill.setLayoutParams(fillLp);
            v6ProgressSpacer.setLayoutParams(spacerLp);
        }
        // The four toggles: rebind each circle/state from its pref.
        for (int i = 0; i < V6_TOGGLE_KEYS.length; i++) {
            bindV6Toggle(i);
        }
        // Open / Restart are only usable with an install.
        setActionEnabled(v6OpenButton, installed);
        setActionEnabled(v6RestartButton, installed);
    }

    /** One toggle's circle: ON = inverse circle + palette-accent icon,
     * OFF = surface circle + ink icon (both from the active palette). */
    private void bindV6Toggle(int index) {
        ImageView circle = v6ToggleCircles[index];
        if (circle == null) return;
        boolean on = isFeatureEnabled(V6_TOGGLE_KEYS[index]);
        View column = v6Root != null ? v6Root.findViewById(V6_TOGGLE_COLUMNS[index]) : null;
        if (column != null) bindToggleState(column, on);
        Context paletteCtx = GlassDashboardTheme.paletteContext(requireContext());
        int circleColor = on
                ? GlassDashboardTheme.colorOnPalette(paletteCtx, R.attr.ieOnSurface)
                : GlassDashboardTheme.colorOnPalette(paletteCtx, R.attr.ieSurfaceHighest);
        int iconColor = on
                ? GlassDashboardTheme.colorOnPalette(paletteCtx, R.attr.iePrimary)
                : GlassDashboardTheme.colorOnPalette(paletteCtx, R.attr.ieOnSurface);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(circleColor);
        circle.setBackground(bg);
        circle.setImageResource(V6_TOGGLE_ICONS[index]);
        circle.setImageTintList(ColorStateList.valueOf(iconColor));
    }

    /** On/off state for TalkBack on the four dashboard toggles. */
    private void bindToggleState(View column, boolean on) {
        androidx.core.view.ViewCompat.setStateDescription(column,
                getString(on ? R.string.feat_status_on : R.string.feat_status_off));
    }

    /** Exposes a clickable TextView as a Button to accessibility services. */
    private static void markAsButton(View v) {
        if (v == null) return;
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
    }

    /** Writes a v6 toggle straight to the cache and pushes it to Instagram —
     * the same path as FeaturesFragment.putBoolPref (outside the staged Save
     * flow), plus the cached Ghost Mode master update when a ghost key moves. */
    private void putV6BoolPref(String key, boolean value) {
        if (localCache == null || !isAdded()) return;
        localCache.edit().putBoolean(key, value).commit();
        makeLocalCacheWorldReadable();
        Intent b = new Intent("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF");
        b.putExtra("key", key);
        b.putExtra("value", value);
        io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.broadcastToInstagram(requireContext(), b);
        if (io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags.GHOST_MASTER_KEYS.contains(key)) {
            boolean master = io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags
                    .ghostMasterState(this::isFeatureEnabled);
            localCache.edit().putBoolean("isGhostModeEnabled", master).commit();
            makeLocalCacheWorldReadable();
        }
        refreshGlassV6Dashboard();
        updateFeatureCount();
    }

    /** "Backup & restore" pill: a chooser over the existing backup flow
     * (export settings JSON) and restore flow (pick a JSON backup). Both are
     * the same implementations FeaturesFragment's backup rows run. */
    private void showV6BackupRestoreDialog() {
        if (!isAdded()) return;
        GlassDialogs.builder(requireContext())
                .setTitle(getString(R.string.home_backup_row))
                .setItems(new CharSequence[]{
                        getString(R.string.glass_v6_backup_choice),
                        getString(R.string.glass_v6_restore_choice)}, (d, which) -> {
                    if (which == 0) backupV6Settings();
                    else if (v6RestoreFileLauncher != null) {
                        v6RestoreFileLauncher.launch(new String[]{"application/json"});
                    }
                })
                .show();
    }

    private void backupV6Settings() {
        if (localCache == null || !isAdded()) return;
        try {
            JSONObject settings = new JSONObject();
            for (Map.Entry<String, Object> entry : io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore
                    .backupEntries(localCache.getAll()).entrySet()) {
                settings.put(entry.getKey(), entry.getValue());
            }
            JSONObject root = new JSONObject();
            root.put("version", 1);
            root.put("settings", settings);
            Intent exportIntent = new Intent();
            exportIntent.setComponent(new android.content.ComponentName(requireContext(),
                    "io.github.somilkhan.instaeclipse2.mods.devops.config.JsonExportActivity"));
            exportIntent.putExtra("json_content", root.toString(2));
            exportIntent.putExtra("file_name", "instaeclipse_settings.json");
            startActivity(exportIntent);
        } catch (JSONException e) {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(),
                    e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Restore result: same bounded read + parse as FeaturesFragment, then a
     *  confirm-with-count dialog. Nothing is written or broadcast until the user
     *  confirms; cancelling the dialog changes nothing. */
    private void onV6RestorePicked(Uri uri) {
        if (localCache == null || !isAdded()) return;
        try (InputStream is = requireContext().getContentResolver().openInputStream(uri)) {
            String json = io.github.somilkhan.instaeclipse2.utils.ipc.BrokerPayload.readConfig(is);
            Map<String, Object> parsed = io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore.parse(json);
            Map<String, Object> local = io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore.parseCompanionLocal(json);
            if (parsed.isEmpty() && local.isEmpty()) {
                throw new IllegalArgumentException(getString(R.string.json_not_valid));
            }
            boolean locked = io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore.isLocked(
                    localCache.getBoolean("isExtremeMode", false),
                    localCache.getString("focusLockUntil", ""), System.currentTimeMillis());
            Map<String, Object> restored = io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore.filterLocked(parsed, locked);
            // Keys Extreme Mode / Focus Lock kept out of the restore are reported
            // in the confirm dialog, before anything is applied.
            int lockedSkipped = parsed.size() - restored.size();
            String message = getString(R.string.restore_confirm_message, restored.size() + local.size());
            if (lockedSkipped > 0) {
                message += " " + getString(R.string.restore_locked_skipped, lockedSkipped);
            }
            io.github.somilkhan.instaeclipse2.ui.glass.GlassDialogs.builder(requireContext())
                    .setTitle(R.string.restore_confirm_title)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> applyV6Restore(local, restored))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        } catch (Exception e) {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(),
                    e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Applies a confirmed restore: writes first, then tells Instagram. The
     *  broadcasts are queued while editing and only sent after commit()
     *  succeeds, so Instagram is never told about values the cache rejected. */
    private void applyV6Restore(Map<String, Object> local, Map<String, Object> restored) {
        try {
            if (!isAdded() || localCache == null) return;
            SharedPreferences.Editor editor = localCache.edit();
            for (Map.Entry<String, Object> entry : local.entrySet()) {
                if (entry.getValue() instanceof Boolean) editor.putBoolean(entry.getKey(), (Boolean) entry.getValue());
                else editor.putString(entry.getKey(), (String) entry.getValue());
            }
            java.util.List<Intent> toBroadcast = new java.util.ArrayList<>();
            for (Map.Entry<String, Object> entry : restored.entrySet()) {
                String key = entry.getKey();
                Object val = entry.getValue();
                Intent intent = new Intent(io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore.actionFor(val));
                intent.putExtra("key", key);
                if (val instanceof Boolean) {
                    editor.putBoolean(key, (Boolean) val);
                    intent.putExtra("value", (boolean) (Boolean) val);
                } else if (val instanceof Integer) {
                    editor.putInt(key, (Integer) val);
                    intent.putExtra("value", (int) (Integer) val);
                } else {
                    editor.putString(key, (String) val);
                    intent.putExtra("value", (String) val);
                }
                toBroadcast.add(intent);
            }
            if (!editor.commit()) {
                io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(),
                        getString(R.string.restore_save_failed), Toast.LENGTH_SHORT).show();
                return;
            }
            makeLocalCacheWorldReadable();
            for (Intent intent : toBroadcast) {
                io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.broadcastToInstagram(requireContext(), intent);
            }
            refreshGlassV6Dashboard();
            updateFeatureCount();
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(),
                    getString(R.string.ig_toast_settings_restored), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(),
                    e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Leading numeric segment of a dotted version ("457" from
     * "457.0.0.55.73"); null when the version has no numeric major. */
    private static String majorOf(@Nullable String version) {
        if (version == null) return null;
        String trimmed = version.trim();
        if (trimmed.isEmpty()) return null;
        int dot = trimmed.indexOf('.');
        String major = (dot < 0 ? trimmed : trimmed.substring(0, dot)).trim();
        if (major.isEmpty()) return null;
        for (int i = 0; i < major.length(); i++) {
            if (!Character.isDigit(major.charAt(i))) return null;
        }
        return major;
    }

    private void openFeaturesTab() {
        if (getActivity() instanceof io.github.somilkhan.instaeclipse2.MainActivity) {
            ((io.github.somilkhan.instaeclipse2.MainActivity) getActivity())
                    .selectTab(R.id.nav_features);
        }
    }


    private void pingModule() {
        if (installedPackages == null || installedPackages.isEmpty() || pingReceiverRegistered) return;
        IntentFilter filter = new IntentFilter("io.github.somilkhan.instaeclipse2.ACTION_SEND_PREFS");
        try {
            // Same registration as FeaturesFragment: the reply comes from the Instagram process.
            if (pingReply != null) pingReply.cancel();
            pingNonce = io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.newNonce();
            pingReply = io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.requestReply(requireContext(),
                    new Intent("io.github.somilkhan.instaeclipse2.ACTION_REQUEST_PREFS").setPackage(activePackage)
                            .putExtra(io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.EXTRA_NONCE, pingNonce),
                    "io.github.somilkhan.instaeclipse2.ACTION_SEND_PREFS", pingReceiver);
            pingReceiverRegistered = true;
        } catch (Throwable ignored) {
            // A failed registration must not latch the guard forever.
            pingReply = null;
            pingReceiverRegistered = false;
        }
    }

    // =========================================================
    // QUICK ACTIONS
    // =========================================================

    /**
     * Force stop + reopen with root when "Use root" is on and granted; otherwise Instagram's App
     * info page, where the Force stop button lives (RootUi). su is never started unless the user
     * opted in.
     */
    private void restartInstagram() {
        final String pkg = activePackage;
        if (pkg == null) {
            io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(requireContext(), getString(R.string.not_installed_instagram), Toast.LENGTH_SHORT).show();
            return;
        }
        // Restarting kills the running app: confirm instead of doing it on one tap.
        io.github.somilkhan.instaeclipse2.ui.glass.GlassDialogs.builder(requireContext())
                .setTitle(R.string.home_action_restart)
                .setMessage(R.string.home_restart_confirm)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> doRestartInstagram(pkg))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void doRestartInstagram(String pkg) {
        setActionEnabled(restartInstagramButton, false);
        setActionEnabled(v6RestartButton, false);
        // The module is not confirmed in the new process until it answers the next ping.
        moduleConfirmed = false;
        updateStatusPill();
        io.github.somilkhan.instaeclipse2.utils.root.RootUi.restartInstagram(this, pkg, () -> {
            if (isAdded() && getView() != null) {
                setActionEnabled(restartInstagramButton, true);
                setActionEnabled(v6RestartButton, true);
            }
        });
    }

    // =========================================================
    // QUICK SHORTCUTS
    // =========================================================

    private List<String> getPinnedKeys() {
        String raw = localCache.getString(PREF_PINNED, null);
        if (raw == null) raw = DEFAULT_PINNED;
        List<String> out = new ArrayList<>();
        for (String k : raw.split(",")) {
            String key = k.trim();
            if (!key.isEmpty() && findShortcut(key) != null && !out.contains(key)) out.add(key);
            if (out.size() >= MAX_PINNED) break;
        }
        return out;
    }

    @Nullable
    private static Shortcut findShortcut(String key) {
        for (Shortcut s : CATALOG) if (s.key.equals(key)) return s;
        return null;
    }

    private void renderShortcuts() {
        if (shortcutsContainer == null) return;
        // Glass: shortcuts live in the hidden shared layout; the v6 toggles
        // read prefs directly. Skip rebuilding invisible rows every resume.
        if (v6Root != null) return;
        shortcutsContainer.removeAllViews();
        List<String> pinned = getPinnedKeys();
        // Same rule as restore and the Features tab: a Focus Lock whose time is up no longer locks.
        boolean extreme = io.github.somilkhan.instaeclipse2.utils.backup.SettingsRestore.isLocked(
                localCache.getBoolean("isExtremeMode", false),
                localCache.getString("focusLockUntil", ""), System.currentTimeMillis());
        for (String key : pinned) {
            Shortcut s = findShortcut(key);
            if (s == null) continue;
            if (shortcutsContainer.getChildCount() > 0) {
                // Inset hairline aligned with the row titles (grouped-list rhythm).
                View sep = new View(requireContext());
                sep.setBackgroundColor(colorAttr(R.attr.ieSeparator));
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Math.round(dp(1) / 2f)));
                slp.setMarginStart(dp(60));
                shortcutsContainer.addView(sep, slp);
            }
            shortcutsContainer.addView(buildShortcutRow(s, extreme && EXTREME_LOCKED.contains(s.key)));
        }
        boolean empty = shortcutsContainer.getChildCount() == 0;
        shortcutsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        shortcutsHint.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private View buildShortcutRow(Shortcut s, boolean locked) {
        Context ctx = requireContext();

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(16), dp(6), dp(16), dp(6));
        TypedValue ripple = new TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        row.setBackgroundResource(ripple.resourceId);

        boolean glassRow = !io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(ctx);
        FrameLayout iconBox = new FrameLayout(ctx);
        ImageView icon = new ImageView(ctx);
        icon.setImageResource(s.iconRes);
        icon.setContentDescription(null);
        int glyphSize = glassRow
                ? ctx.getResources().getDimensionPixelSize(R.dimen.glass_row_icon_glyph_size)
                : dp(18);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER);
        iconBox.addView(icon, iconLp);
        applyTonalSquare(iconBox, icon, s.accent);
        int boxSize = glassRow
                ? ctx.getResources().getDimensionPixelSize(R.dimen.glass_row_icon_size)
                : dp(30);
        row.addView(iconBox, new LinearLayout.LayoutParams(boxSize, boxSize));

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ctx);
        title.setText(s.labelRes);
        title.setTextAppearance(R.style.TextAppearance_IE_Body);
        title.setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurface));
        // The row is the single accessibility node for this control (see the
        // delegate below); its label comes from the row's content
        // description, so the child texts stay out of the a11y tree.
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        texts.addView(title);
        if (locked) {
            TextView sub = new TextView(ctx);
            sub.setText(R.string.home_shortcuts_locked_extreme);
            sub.setTextAppearance(R.style.TextAppearance_IE_Footnote);
            sub.setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurfaceVariant));
            sub.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            texts.addView(sub);
        }
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMarginStart(dp(14));
        row.setMinimumHeight(dp(52));
        textLp.setMarginEnd(dp(12));
        row.addView(texts, textLp);

        MaterialSwitch sw = new io.github.somilkhan.instaeclipse2.ui.glass.IosSwitch(ctx);
        sw.setChecked(localCache.getBoolean(s.key, false));
        sw.setContentDescription(getString(s.labelRes));
        row.addView(sw, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (locked) {
            sw.setEnabled(false);
            row.setEnabled(false);
            row.setAlpha(0.4f);
        } else {
            sw.setOnCheckedChangeListener((btn, checked) -> {
                setFeature(s.key, checked);
                updateFeatureCount();
            });
            row.setOnClickListener(v -> sw.toggle());
        }
        row.setContentDescription(locked
                ? getString(s.labelRes) + ", " + getString(R.string.home_shortcuts_locked_extreme)
                : getString(s.labelRes));
        // A10: the whole >=52dp row is the touch target; the 31dp switch is visual only, and
        // the row is announced as a switch with its checked state (one accessibility node).
        sw.setClickable(false);
        sw.setFocusable(false);
        sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(sw.isChecked());
            }
        });
        return row;
    }

    /**
     * Writes a boolean feature pref exactly like FeaturesFragment does: commit() to the
     * companion's cache, make the file world-readable for XSharedPreferences on a cold IG start,
     * and broadcast ACTION_UPDATE_PREF so a running Instagram applies it live.
     */
    private void setFeature(String key, boolean value) {
        SharedPreferences.Editor editor = localCache.edit();
        editor.putBoolean(key, value);
        // Mirror FeaturesFragment's cascade: turning Reels back on also clears "except in DMs".
        boolean cascade = !value && "disableReels".equals(key)
                && localCache.getBoolean("disableReelsExceptDM", false);
        if (cascade) editor.putBoolean("disableReelsExceptDM", false);
        editor.commit();
        makeLocalCacheWorldReadable();

        sendPrefBroadcast(key, value);
        if (cascade) sendPrefBroadcast("disableReelsExceptDM", false);
    }

    private void sendPrefBroadcast(String key, boolean value) {
        Intent intent = new Intent("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF");
        intent.putExtra("key", key);
        intent.putExtra("value", value);
        io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.broadcastToInstagram(requireContext(), intent);
    }

    private void makeLocalCacheWorldReadable() {
        try {
            java.io.File prefsFile = new java.io.File(
                    requireContext().getApplicationInfo().dataDir + "/shared_prefs/" + PREFS_NAME + ".xml");
            prefsFile.setReadable(true, false);
        } catch (Throwable ignored) { }
    }

    private void showEditShortcutsDialog() {
        final List<String> current = getPinnedKeys();
        final boolean[] checked = new boolean[CATALOG.size()];
        for (int i = 0; i < CATALOG.size(); i++) checked[i] = current.contains(CATALOG.get(i).key);

        final android.content.Context ctx = requireContext();
        final io.github.somilkhan.instaeclipse2.ui.glass.IosSwitch[] switches =
                new io.github.somilkhan.instaeclipse2.ui.glass.IosSwitch[CATALOG.size()];
        LinearLayout rows = new LinearLayout(ctx);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < CATALOG.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(52));
            row.setPadding(dp(20), 0, dp(20), 0);

            TextView label = new TextView(ctx);
            label.setText(CATALOG.get(i).labelRes);
            label.setTextAppearance(R.style.TextAppearance_IE_Body);
            label.setTextColor(MaterialColors.getColor(row, com.google.android.material.R.attr.colorOnSurface));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(dp(12));
            label.setLayoutParams(lp);

            final io.github.somilkhan.instaeclipse2.ui.glass.IosSwitch sw =
                    new io.github.somilkhan.instaeclipse2.ui.glass.IosSwitch(ctx);
            sw.setChecked(checked[i]);
            sw.setContentDescription(ctx.getString(CATALOG.get(i).labelRes));
            sw.setOnCheckedChangeListener((btn, on) -> {
                int count = 0;
                for (boolean b : checked) if (b) count++;
                if (on && count >= MAX_PINNED) {
                    sw.setChecked(false);
                    io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(ctx,
                            ctx.getString(R.string.home_shortcuts_limit, MAX_PINNED), Toast.LENGTH_SHORT).show();
                    return;
                }
                checked[idx] = on;
            });
            switches[i] = sw;

            row.addView(label);
            row.addView(sw);
            rows.addView(row);
        }

        androidx.core.widget.NestedScrollView scroll = new androidx.core.widget.NestedScrollView(ctx);
        scroll.addView(rows);
        // Fixed-height holder: the dialog keeps its title, buttons and footer on screen and
        // only the row list scrolls.
        int maxList = (int) Math.min(dp(360), getResources().getDisplayMetrics().heightPixels * 0.45f);
        android.widget.FrameLayout holder = new android.widget.FrameLayout(ctx);
        holder.addView(scroll, new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, maxList));

        GlassDialogs.builder(ctx)
                .setTitle(R.string.home_shortcuts_dialog_title)
                .setMessage(getString(R.string.home_shortcuts_limit, MAX_PINNED))
                .setView(holder)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    // Keep the existing order for shortcuts that stay pinned, append new ones.
                    List<String> result = new ArrayList<>();
                    for (String key : current) {
                        int idx = indexOfShortcut(key);
                        if (idx >= 0 && checked[idx]) result.add(key);
                    }
                    for (int i = 0; i < CATALOG.size(); i++) {
                        String key = CATALOG.get(i).key;
                        if (checked[i] && !result.contains(key) && result.size() < MAX_PINNED) result.add(key);
                    }
                    localCache.edit().putString(PREF_PINNED, String.join(",", result)).commit();
                    makeLocalCacheWorldReadable();
                    renderShortcuts();
                })
                .setNegativeButton(R.string.ig_dialog_cancel, null)
                .show();
    }

    private static int indexOfShortcut(String key) {
        for (int i = 0; i < CATALOG.size(); i++) if (CATALOG.get(i).key.equals(key)) return i;
        return -1;
    }

    // =========================================================
    // STYLE HELPERS
    // =========================================================

    /** Pill action rows are plain layouts: dim visually when disabled. */
    private static void setActionEnabled(View row, boolean enabled) {
        if (row == null) return;
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1f : 0.38f);
    }

    /** Running icon animation: the Launch badge blob slowly rotates (M3E shape motion). */
    private void startLaunchBlobRotation(View root) {
        View blob = root.findViewById(R.id.home_launch_blob);
        if (blob == null || launchBlobAnimator != null) return;
        // Glass action pills are plain (prototype .action): no badge blob to rotate.
        if (!io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) return;
        if (!io.github.somilkhan.instaeclipse2.ui.glass.Appearance.screenAnimations(requireContext())
                || io.github.somilkhan.instaeclipse2.ui.glass.Motion.reduceMotion()) return;
        if (blob.getWidth() > 0) {
            blob.setPivotX(blob.getWidth() / 2f);
            blob.setPivotY(blob.getHeight() / 2f);
        } else {
            blob.post(() -> {
                blob.setPivotX(blob.getWidth() / 2f);
                blob.setPivotY(blob.getHeight() / 2f);
            });
        }
        launchBlobAnimator = android.animation.ObjectAnimator.ofFloat(blob, View.ROTATION, 0f, 360f);
        launchBlobAnimator.setDuration(
                io.github.somilkhan.instaeclipse2.ui.glass.Motion.scaledDuration(14000));
        launchBlobAnimator.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        launchBlobAnimator.setRepeatMode(android.animation.ValueAnimator.RESTART);
        launchBlobAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
        launchBlobAnimator.start();
    }

    /**
     * Dashboard background decor: two soft expressive blobs fixed behind the
     * scrolling content (repo preview backdrop pattern), palette-tinted.
     */
    private final java.util.List<View> dashboardBlobs = new java.util.ArrayList<>();

    private void removeDashboardDecor() {
        for (View blob : dashboardBlobs) {
            if (blob.getParent() instanceof ViewGroup) {
                ((ViewGroup) blob.getParent()).removeView(blob);
            }
        }
        dashboardBlobs.clear();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        // Decor lives on the shared content stage: hide (not remove) it with
        // Home so other tabs never see it and stage child counts stay stable.
        if (hidden) {
            for (View blob : dashboardBlobs) blob.setVisibility(View.INVISIBLE);
        } else if (!dashboardBlobs.isEmpty()) {
            for (View blob : dashboardBlobs) blob.setVisibility(View.VISIBLE);
        } else if (getView() != null) {
            addDashboardDecor(getView());
        }
    }

    private void addDashboardDecor(View root) {
        // v5: the two decorative background blobs (260dp top-right behind
        // the version pill, 200dp bottom-left corner) are removed — the
        // dashboard background stays flat in both themes. Kept as a no-op
        // so the existing remove/hide calls stay valid; dashboardBlobs
        // stays empty and removeDashboardDecor() is a harmless no-op.
    }

    /**
     * Quick-action pills differ by interface style (shared layout): Glass gets
     * translucent glass pills with saturated badges (layout defaults),
     * Material keeps tonal pills with container-tone badges.
     */
    private void styleHomeActions(View root) {
        android.content.Context ctx = requireContext();
        boolean material = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(ctx);
        int[] rowIds = {R.id.launch_instagram_button, R.id.restart_instagram_button,
                R.id.download_instagram_button};
        if (!material) {
            for (int id : rowIds) {
                View row = root.findViewById(id);
                if (row != null) {
                    row.setBackgroundResource(R.drawable.bg_pill_glass);
                    GlassPress.attach(row, GlassPress.SCALE);
                }
            }
            // Prototype .action pills: plain glyph + label, centered; Get APK solid.
            styleGlassActionPill(root, R.id.home_launch_blob, R.id.home_launch_glyph,
                    R.id.home_launch_eyebrow, R.id.home_launch_chevron, R.id.home_launch_label,
                    R.id.home_launch_text_container, false);
            styleGlassActionPill(root, R.id.home_restart_blob, R.id.home_restart_glyph,
                    R.id.home_restart_eyebrow, 0, R.id.home_restart_label,
                    R.id.home_restart_text_container, false);
            styleGlassActionPill(root, R.id.home_download_blob, R.id.home_download_glyph,
                    R.id.home_download_eyebrow, 0, R.id.home_download_label,
                    R.id.home_download_text_container, true);
        } else {
            tintActionBadge(root, R.id.home_launch_blob, R.id.home_launch_glyph,
                    com.google.android.material.R.attr.colorPrimaryContainer,
                    com.google.android.material.R.attr.colorOnPrimaryContainer);
            tintActionBadge(root, R.id.home_restart_blob, R.id.home_restart_glyph,
                    com.google.android.material.R.attr.colorSecondaryContainer,
                    com.google.android.material.R.attr.colorOnSecondaryContainer);
            tintActionBadge(root, R.id.home_download_blob, R.id.home_download_glyph,
                    com.google.android.material.R.attr.colorTertiaryContainer,
                    com.google.android.material.R.attr.colorOnTertiaryContainer);
        }
    }

    /** Glass-only plain action pill: hide badge blob / eyebrow / chevron, center glyph + label. */
    private void styleGlassActionPill(View root, int blobId, int glyphId, int eyebrowId,
                                      int chevronId, int labelId, int textContainerId, boolean solid) {
        android.content.Context ctx = requireContext();
        int fgAttr = solid ? R.attr.ieSurface : R.attr.ieOnSurface;
        View blob = root.findViewById(blobId);
        if (blob != null) blob.setVisibility(View.GONE);
        View glyph = root.findViewById(glyphId);
        if (glyph instanceof ImageView) {
            ((ImageView) glyph).setImageTintList(ColorStateList.valueOf(
                    io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, fgAttr)));
            // Collapse the (now blob-less) badge wrapper to the glyph size so
            // the glyph-to-label gap matches the other pills.
            ViewGroup.LayoutParams glyphLp = glyph.getLayoutParams();
            if (glyphLp != null && glyph.getParent() instanceof ViewGroup) {
                ViewGroup parent = (ViewGroup) glyph.getParent();
                ViewGroup.LayoutParams wrapperLp = parent.getLayoutParams();
                if (wrapperLp != null) {
                    wrapperLp.width = glyphLp.width;
                    wrapperLp.height = glyphLp.height;
                    parent.setLayoutParams(wrapperLp);
                }
            }
        }
        View eyebrow = root.findViewById(eyebrowId);
        if (eyebrow != null) eyebrow.setVisibility(View.GONE);
        if (chevronId != 0) {
            View chevron = root.findViewById(chevronId);
            if (chevron != null) chevron.setVisibility(View.GONE);
        }
        View label = root.findViewById(labelId);
        if (label instanceof TextView) {
            ((TextView) label).setTextColor(
                    io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, fgAttr));
        }
        View textBox = root.findViewById(textContainerId);
        if (textBox instanceof LinearLayout) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) textBox.getLayoutParams();
            if (lp != null) {
                lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                lp.weight = 0f;
                lp.setMarginStart(getResources().getDimensionPixelSize(R.dimen.glass_kpi_gap));
                textBox.setLayoutParams(lp);
            }
        }
        LinearLayout row = textBox != null && textBox.getParent() instanceof LinearLayout
                ? (LinearLayout) textBox.getParent() : null;
        if (row != null) {
            row.setGravity(Gravity.CENTER);
            row.setBackground(glassPillBackground(ctx, solid));
        }
    }

    /** Pill fill built from code-resolved palette colors, so fill and glyph/label
     *  foreground always come from the same resolver (dynamic color included). */
    private android.graphics.drawable.Drawable glassPillBackground(android.content.Context ctx, boolean solid) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(getResources().getDimension(R.dimen.glass_card_radius));
        if (solid) {
            shape.setColor(io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieOnSurface));
        } else {
            shape.setColor(io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieGlassFillRaised));
            float d = getResources().getDisplayMetrics().density;
            shape.setStroke(Math.max(1, Math.round(0.75f * d)),
                    io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieGlassOutline));
        }
        TypedValue ripple = new TypedValue();
        ctx.getTheme().resolveAttribute(android.R.attr.colorControlHighlight, ripple, true);
        int rippleColor = ripple.resourceId != 0
                ? ContextCompat.getColor(ctx, ripple.resourceId)
                : io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieOnSurface);
        return new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(rippleColor), shape, null);
    }

    private void tintActionBadge(View root, int blobId, int glyphId, int badgeAttr, int glyphAttr) {
        android.content.Context ctx = requireContext();
        View blob = root.findViewById(blobId);
        if (blob instanceof ImageView) {
            ((ImageView) blob).setImageTintList(ColorStateList.valueOf(
                    io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, badgeAttr)));
        }
        View glyph = root.findViewById(glyphId);
        if (glyph instanceof ImageView) {
            ((ImageView) glyph).setImageTintList(ColorStateList.valueOf(
                    io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, glyphAttr)));
        }
    }

    /**
     * Monochrome Glass: the static XML accent tints this layout ships with
     * (header tile, shortcuts-edit pencil, manage-row glyphs) are coral in
     * the XML; in Glass mode they are re-tinted to ink here, on every view
     * creation (the view is re-inflated on rotation/tab switch). Material
     * keeps the XML tints untouched. The launch/restart/download action blobs
     * are already hidden by styleGlassActionPill in Glass; the info-icon and
     * edit blobs are muted container tones and stay palette-driven.
     */
    private void monochromeGlassAccents(View root) {
        if (io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(requireContext())) return;
        android.content.Context ctx = requireContext();
        int ink = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieOnSurface);
        int inverse = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieSurface);
        // Header tile: solid ink blob (the splash glyph flies into this tile,
        // so MainActivity's morph target tint matches — see there).
        View headerTile = root.findViewById(R.id.home_header_tile);
        if (headerTile != null) {
            // v4: the moon sits in a PLAIN CIRCLE, not the ic_blob flower/gear
            // badge (Glass only; Material keeps the blob tile).
            headerTile.setBackgroundResource(R.drawable.bg_home_logo_circle);
            headerTile.setBackgroundTintList(ColorStateList.valueOf(ink));
            if (headerTile instanceof ViewGroup && ((ViewGroup) headerTile).getChildCount() > 0) {
                View glyph = ((ViewGroup) headerTile).getChildAt(0);
                if (glyph instanceof ImageView) {
                    ((ImageView) glyph).setImageTintList(ColorStateList.valueOf(inverse));
                }
            }
        }
        // Plain glyphs with no tile: ink.
        for (int id : new int[]{R.id.home_shortcuts_edit_icon, R.id.home_logs_row_icon,
                R.id.home_backup_row_icon}) {
            View v = root.findViewById(id);
            if (v instanceof ImageView) {
                ((ImageView) v).setImageTintList(ColorStateList.valueOf(ink));
            }
        }
    }

    /** Settings-style icon tile: soft tint of one accent (or a semantic colour) with a glyph in that colour. */
    private void applyTonalSquare(View container, ImageView icon, int accent) {
        if (container == null) return;
        GradientDrawable bg = new GradientDrawable();
        android.content.Context ctx = container.getContext();
        if (io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isMaterial3(ctx)) {
            // Material 3 media tile: saturated blob badge. Primary accent gets
            // primary fill + onPrimary glyph; semantics keep a tonal blend.
            android.graphics.drawable.Drawable blob =
                    androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.ic_blob);
            if (blob != null) {
                blob = blob.mutate();
                if (accent == primary()) {
                    blob.setTint(io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(
                            ctx, com.google.android.material.R.attr.colorPrimary));
                    accent = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(
                            ctx, com.google.android.material.R.attr.colorOnPrimary);
                } else {
                    int surface = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(
                            ctx, com.google.android.material.R.attr.colorSurfaceContainer);
                    blob.setTint(androidx.core.graphics.ColorUtils.blendARGB(surface, accent, 0.18f));
                }
                container.setBackground(blob);
                if (icon != null) icon.setImageTintList(ColorStateList.valueOf(accent));
                return;
            }
        } else {
            // Monochrome Glass: every tonal square is an ink tint (translucent
            // ieOnSurface) with an ink glyph — the coral primary, green/blue
            // shortcut accents and red not-installed tile all become ink. The
            // text next to the tile already states the state (installed /
            // not installed / tested / untested), so no meaning is lost.
            // Material keeps its blob badge above and never reaches this branch.
            accent = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(ctx, R.attr.ieOnSurface);
            boolean night = io.github.somilkhan.instaeclipse2.ui.glass.Appearance.isNight(ctx);
            bg.setColor((accent & 0x00FFFFFF) | (night ? 0x29000000 : 0x1A000000));
        }
        int w = container.getLayoutParams() != null ? container.getLayoutParams().width : dp(30);
        bg.setCornerRadius(w > 0 ? w * 0.27f : dp(10));
        container.setBackground(bg);
        if (icon != null) icon.setImageTintList(ColorStateList.valueOf(accent));
    }

    private int primary() {
        // Fallback only fires when colorPrimary is undefined; the companion
        // theme always defines it (?attr/iePrimary), so this token is the
        // brand primary rather than the stray indigo literal it replaces.
        return MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary,
                ContextCompat.getColor(requireContext(), R.color.ie_primary));
    }

    private int colorAttr(int attr) {
        return io.github.somilkhan.instaeclipse2.ui.glass.Appearance.color(requireContext(), attr);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    // =========================================================
    // CONTRIBUTORS
    // =========================================================

    private void setupContributorsAndSpecialThanks(View rootView) {
        HorizontalScrollView contributorsScroll = rootView.findViewById(R.id.contributors_scroll);
        HorizontalScrollView specialThanksScroll = rootView.findViewById(R.id.special_thanks_scroll);
        LinearLayout contributorsContainer = rootView.findViewById(R.id.contributors_container);
        LinearLayout specialThanksContainer = rootView.findViewById(R.id.special_thanks_container);

        List<Contributor> contributors = Arrays.asList(
                // Eclipse 2 maintainer, then the original InstaEclipse author.
                new Contributor("somilkhan", "https://github.com/somilkhan", null, null),
                new Contributor("ReSo7200", "https://github.com/ReSo7200", "https://linkedin.com/in/abdalhaleem-altamimi", null),
                new Contributor("swakwork", "https://github.com/swakwork", null, null),
                new Contributor("isma3iloiso", "https://github.com/isma3iloiso", null, null),
                new Contributor("Placeholder6", "https://github.com/Placeholder6", null, null),
                new Contributor("frknkrc44", "https://github.com/frknkrc44", null, null),
                new Contributor("BrianML", "https://github.com/brianml31", null, "https://t.me/instamoon_channel"),
                new Contributor("silvzr", "https://github.com/silvzr", null, null),
                new Contributor("oct", "https://github.com/oct888", null, null),
                new Contributor("HalfManBear", "https://github.com/halfmanbear", null, null),
                new Contributor("ar5to", "https://github.com/ar5to", null, "https://t.me/ar5to"),
                new Contributor("particle-box", "https://github.com/particle-box", null, null),
                new Contributor("rsr", null, null, "https://t.me/rsr1337"),
                // Merged-PR authors that were missing from this list.
                new Contributor("akifakif32", "https://github.com/akifakif32", null, null),
                new Contributor("HackZy01", "https://github.com/HackZy01", null, null),
                new Contributor("Xiddoc", "https://github.com/Xiddoc", null, null),
                new Contributor("GlitchDaBest", "https://github.com/GlitchDaBest", null, null),
                new Contributor("NicKz101", "https://github.com/NicKz101", null, null),
                new Contributor("HcNguyen111", "https://github.com/HcNguyen111", null, null),
                new Contributor("Lxchoooo", "https://github.com/Lxchoooo", null, null),
                new Contributor("EscapeA", "https://github.com/EscapeA", null, null),
                new Contributor("Figim", "https://github.com/Figim", null, null),
                new Contributor("oka1da", "https://github.com/oka1da", null, null),
                new Contributor("uurcan7", "https://github.com/uurcan7", null, null),
                new Contributor("zarzet", "https://github.com/zarzet", null, null),
                new Contributor("xxOrdulu52xx", "https://github.com/xxOrdulu52xx", null, null),
                new Contributor("dpwbusr", "https://github.com/dpwbusr", null, null),
                new Contributor("d9k6s", "https://github.com/d9k6s", null, null),
                new Contributor("izadiegizabal", "https://github.com/izadiegizabal", null, null),
                new Contributor("b4lol", "https://github.com/b4lol", null, null)
        );

        List<Contributor> specialThanks = Arrays.asList(
                new Contributor("xHookman", "https://github.com/xHookman", null, null),
                new Contributor("Bluepapilte", null, null, "https://t.me/instasmashrepo"),
                new Contributor("BdrcnAYYDIN", null, null, "https://t.me/BdrcnAYYDIN"),
                new Contributor("Amàzing World", null, null, null)
        );

        // Inflate each list twice so the loop restarts seamlessly
        inflateCards(contributors, contributorsContainer);
        inflateCards(contributors, contributorsContainer);
        inflateCards(specialThanks, specialThanksContainer);
        inflateCards(specialThanks, specialThanksContainer);

        // Start infinite scroll once layout is complete
        contributorsContainer.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        contributorsContainer.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        if (!isAdded()) return;
                        int halfWidth = contributorsContainer.getWidth() / 2;
                        contributorsScroller = new AutoScroller(contributorsScroll, halfWidth);
                        contributorsScroller.attachTouchPause();
                        if (isResumed()) contributorsScroller.start();
                    }
                });

        specialThanksContainer.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        specialThanksContainer.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        if (!isAdded()) return;
                        int halfWidth = specialThanksContainer.getWidth() / 2;
                        specialThanksScroller = new AutoScroller(specialThanksScroll, halfWidth);
                        specialThanksScroller.attachTouchPause();
                        if (isResumed()) specialThanksScroller.start();
                    }
                });
    }

    /**
     * Continuous, seamless loop scroller for a duplicated-content HorizontalScrollView. It advances
     * the scroll by a fixed speed every animation frame, reading the LIVE scroll position and
     * wrapping it modulo one copy's width — so after a user drag it simply continues from wherever
     * the finger left off (the content is duplicated, so the wrap is invisible). Momentum fling is
     * disabled on the view (LoopScrollView), which is what removes the old snap-back / random jump.
     */
    private final class AutoScroller implements android.view.Choreographer.FrameCallback {
        /** Off-screen (scrolled away, other tab, screen off): check again at this low rate. */
        private static final long OFFSCREEN_POLL_MS = 300L;
        private final HorizontalScrollView sv;
        private final int halfWidth;
        private final float stepPxPerNs;
        private final android.graphics.Rect visible = new android.graphics.Rect();
        private boolean running;
        private boolean paused;
        private long lastFrameNs;
        /** Exact (sub-pixel) loop position; scrollX is its integer part. */
        private float pos = -1f;

        AutoScroller(HorizontalScrollView sv, int halfWidth) {
            this.sv = sv;
            this.halfWidth = halfWidth;
            // Density from the view's context, never the fragment: this runs
            // from a layout callback that can fire after detach (recreate).
            this.stepPxPerNs = SCROLL_SPEED_DP_PER_SEC
                    * sv.getContext().getResources().getDisplayMetrics().density / 1e9f;
        }

        void start() {
            if (running || halfWidth <= 0 || !autoScrollEnabled) return;
            // Reduce motion / TalkBack: the strip stays still and scrolls only by hand.
            if (io.github.somilkhan.instaeclipse2.ui.glass.Motion.reduceMotion() || touchExploring()) return;
            running = true;
            lastFrameNs = 0;
            pos = -1f;
            android.view.Choreographer.getInstance().postFrameCallbackDelayed(this,
                    sv.getScrollX() == 0 ? AUTO_SCROLL_DELAY_MS : 0L);
        }

        private boolean touchExploring() {
            android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager)
                    sv.getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
            return am != null && am.isTouchExplorationEnabled();
        }

        void stop() {
            running = false;
            android.view.Choreographer.getInstance().removeFrameCallback(this);
            setFraction(0f);
        }

        private void setFraction(float f) {
            View child = sv.getChildCount() > 0 ? sv.getChildAt(0) : null;
            if (child != null && child.getTranslationX() != -f) child.setTranslationX(-f);
        }

        @Override
        public void doFrame(long now) {
            if (!running) return;
            android.view.Choreographer ch = android.view.Choreographer.getInstance();
            // Nothing to animate while the strip is off screen: don't keep the app drawing at the
            // display's full refresh rate (120 Hz on most phones) for an invisible carousel.
            if (!sv.isShown() || !sv.getGlobalVisibleRect(visible)) {
                lastFrameNs = 0;
                ch.postFrameCallbackDelayed(this, OFFSCREEN_POLL_MS);
                return;
            }
            if (lastFrameNs == 0) lastFrameNs = now;
            // Clamp so a long pause (GC, background) doesn't make the strip jump.
            long dt = Math.min(now - lastFrameNs, 50_000_000L);
            lastFrameNs = now;
            if (!paused && halfWidth > 0) {
                if (pos < 0f || Math.abs(pos - sv.getScrollX()) >= 1f) pos = sv.getScrollX();
                pos = (pos + stepPxPerNs * dt) % halfWidth;
                int x = (int) pos;
                if (sv.getScrollX() != x) sv.scrollTo(x, 0);
                // Sub-pixel remainder as a translation: a constant-speed glide instead of the
                // 0/1/2 px steps integer scrolling produces at high refresh rates.
                setFraction(pos - x);
            }
            ch.postFrameCallback(this);
        }

        @SuppressLint("ClickableViewAccessibility")
        void attachTouchPause() {
            sv.setOnTouchListener((v, event) -> {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                    case MotionEvent.ACTION_MOVE:
                        paused = true;      // let the user drag freely
                        setFraction(0f);
                        pos = -1f;
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        paused = false;     // resume from the live position (no fling to fight)
                        lastFrameNs = 0;
                        pos = -1f;
                        break;
                }
                return false; // keep normal drag handling
            });
        }
    }

    private void inflateCards(List<Contributor> list, LinearLayout container) {
        for (Contributor c : list) {
            View v = LayoutInflater.from(getContext()).inflate(R.layout.contributor_card, container, false);
            setupContributorCard(v, c);
            container.addView(v);
        }
    }

    private void setupContributorCard(View view, Contributor contributor) {
        TextView nameTextView = view.findViewById(R.id.contributor_name);
        nameTextView.setText(contributor.name());

        // Monogram avatar: first letter on a per-name coloured circle.
        TextView avatar = view.findViewById(R.id.contributor_avatar);
        if (avatar != null) {
            String name = contributor.name() == null ? "" : contributor.name().trim();
            String initial = "?";
            for (int i = 0; i < name.length(); i++) {
                char ch = name.charAt(i);
                if (Character.isLetterOrDigit(ch)) { initial = String.valueOf(Character.toUpperCase(ch)); break; }
            }
            // Neutral monogram (one-accent palette): tertiary fill + secondary-label initial.
            int color = colorAttr(R.attr.ieFillTertiary);
            avatar.setTextColor(colorAttr(R.attr.ieOnSurfaceVariant));
            android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(color);
            avatar.setText(initial);
            avatar.setBackground(circle);
        }

        // Overlay the GitHub profile photo when the contributor has a GitHub link — github.com/<user>.png
        // resolves to their avatar. On no-link/failure the monogram above stays visible.
        ImageView avatarImg = view.findViewById(R.id.contributor_avatar_img);
        if (avatarImg != null) {
            avatarImg.setVisibility(View.GONE); // reset (fresh inflate, but be safe)
            String gh = contributor.githubUrl();
            if (gh != null && !gh.trim().isEmpty()) {
                String u = gh.trim();
                if (u.endsWith("/")) u = u.substring(0, u.length() - 1);
                io.github.somilkhan.instaeclipse2.utils.ui.AvatarLoader.loadCircular(u + ".png?size=144", avatarImg);
            }
        }

        ImageButton githubButton = view.findViewById(R.id.github_button);
        if (contributor.githubUrl() != null) {
            githubButton.setVisibility(View.VISIBLE);
            githubButton.setOnClickListener(v -> openLink(contributor.githubUrl()));
        } else {
            githubButton.setVisibility(View.GONE);
        }

        ImageButton linkedinButton = view.findViewById(R.id.linkedin_button);
        if (contributor.linkedinUrl() != null) {
            linkedinButton.setVisibility(View.VISIBLE);
            linkedinButton.setOnClickListener(v -> openLink(contributor.linkedinUrl()));
        } else {
            linkedinButton.setVisibility(View.GONE);
        }

        ImageButton telegramButton = view.findViewById(R.id.telegram_button);
        if (contributor.telegramUrl() != null) {
            telegramButton.setVisibility(View.VISIBLE);
            telegramButton.setOnClickListener(v -> openLink(contributor.telegramUrl()));
        } else {
            telegramButton.setVisibility(View.GONE);
        }
    }

    /**
     * v7 Glass: detected Instagram apps + versions, opened from the white
     * Instagram card. Re-queries the existing detection
     * ({@link #queryInstalledPackages}: every
     * {@code CommonUtils.SUPPORTED_PACKAGES} entry PackageManager can see —
     * official + clones) so the list is never stale, shows variant label,
     * package name and version per install, and picking one makes it the
     * active package through the same {@link #bindPackageActions} path the
     * Material "Multiple versions detected" dialog uses (Open / Restart /
     * version card all follow). With no install it says so instead of
     * showing an empty list. Glass-only; the Material dialog below is
     * untouched.
     */
    private void showGlassDetectedAppsDialog() {
        if (!isAdded()) return;
        PackageManager pm = requireContext().getPackageManager();
        List<String> detected = queryInstalledPackages(pm);
        installedPackages = detected;
        if (detected.isEmpty()) {
            GlassDialogs.builder(requireContext())
                    .setTitle(R.string.glass_v7_detected_title)
                    .setMessage(R.string.glass_v7_detected_none)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        String[] labels = new String[detected.size()];
        for (int i = 0; i < detected.size(); i++) {
            String pkg = detected.get(i);
            String version = queryVersionName(pm, pkg);
            labels[i] = getString(R.string.glass_v7_detected_entry,
                    CommonUtils.getVariantLabel(pkg), pkg,
                    version != null ? version : "?");
        }
        int currentIndex = detected.indexOf(activePackage);
        final int[] selectedIndex = {currentIndex};
        GlassDialogs.builder(requireContext())
                .setTitle(R.string.glass_v7_detected_title)
                .setSingleChoiceItems(labels, currentIndex,
                        (dialog, which) -> selectedIndex[0] = which)
                .setPositiveButton(R.string.glass_v7_detected_use, (dialog, which) -> {
                    int chosenIndex = selectedIndex[0];
                    if (chosenIndex < 0 || chosenIndex >= detected.size()) return;
                    String chosen = detected.get(chosenIndex);
                    persistChosenPackage(chosen);
                    if (!chosen.equals(activePackage)) {
                        bindPackageActions(chosen, queryVersionName(pm, chosen));
                        updateStatusPill();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showDetectedVersionsDialog(PackageManager pm) {
        String[] labels = new String[installedPackages.size()];
        for (int i = 0; i < installedPackages.size(); i++) {
            String pkg = installedPackages.get(i);
            String version = "?";
            try { version = pm.getPackageInfo(pkg, 0).versionName; }
            catch (PackageManager.NameNotFoundException ignored) { }
            labels[i] = CommonUtils.getVariantLabel(pkg) + "  —  v" + version;
        }

        int currentIndex = installedPackages.indexOf(activePackage);
        final int[] selectedIndex = {currentIndex};

        GlassDialogs.builder(requireContext())
                .setTitle(R.string.glass_v7_detected_title)
                .setSingleChoiceItems(labels, currentIndex, (dialog, which) -> selectedIndex[0] = which)
                .setPositiveButton(R.string.glass_v7_detected_use, (dialog, which) -> {
                    int chosenIndex = selectedIndex[0];
                    if (chosenIndex < 0 || chosenIndex >= installedPackages.size()) return;
                    String chosen = installedPackages.get(chosenIndex);
                    persistChosenPackage(chosen);
                    if (!chosen.equals(activePackage)) {
                        String chosenVersion = null;
                        try { chosenVersion = pm.getPackageInfo(chosen, 0).versionName; }
                        catch (PackageManager.NameNotFoundException ignored) { }
                        bindPackageActions(chosen, chosenVersion);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openLink(String url) {
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }
}
