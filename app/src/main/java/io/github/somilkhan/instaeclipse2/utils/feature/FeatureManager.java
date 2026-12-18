package io.github.somilkhan.instaeclipse2.utils.feature;

import io.github.somilkhan.instaeclipse2.R;

public class FeatureManager {

    public static void refreshFeatureStatus() {
        // Developer Options
        if (FeatureFlags.isDevEnabled) {
            FeatureStatusTracker.setEnabled("DevOptions", R.string.ig_dialog_section_dev_options);
        } else {
            FeatureStatusTracker.setDisabled("DevOptions");
        }

        // Ghost Mode
        if (FeatureFlags.isGhostSeen) {
            FeatureStatusTracker.setEnabled("GhostSeen", R.string.ig_dialog_ghost_hide_dm_seen);
        } else {
            FeatureStatusTracker.setDisabled("GhostSeen");
        }

        if (FeatureFlags.isGhostTyping) {
            FeatureStatusTracker.setEnabled("GhostTyping", R.string.ig_dialog_ghost_hide_typing);
        } else {
            FeatureStatusTracker.setDisabled("GhostTyping");
        }

        if (FeatureFlags.isGhostScreenshot) {
            FeatureStatusTracker.setEnabled("GhostScreenshot", R.string.ig_dialog_ghost_bypass_screenshot);
        } else {
            FeatureStatusTracker.setDisabled("GhostScreenshot");
        }

        if (FeatureFlags.isGhostViewOnce) {
            FeatureStatusTracker.setEnabled("GhostViewOnce", R.string.ig_dialog_ghost_hide_view_once);
        } else {
            FeatureStatusTracker.setDisabled("GhostViewOnce");
        }


        if (FeatureFlags.isGhostStory) {
            FeatureStatusTracker.setEnabled("GhostStories", R.string.ig_dialog_ghost_hide_story_views);
        } else {
            FeatureStatusTracker.setDisabled("GhostStories");
        }

        if (FeatureFlags.isGhostLive) {
            FeatureStatusTracker.setEnabled("GhostLive", R.string.ig_dialog_ghost_hide_live_presence);
        } else {
            FeatureStatusTracker.setDisabled("GhostLive");
        }

        if (FeatureFlags.allowScreenshots) {
            FeatureStatusTracker.setEnabled("AllowScreenshots", R.string.ig_dialog_ghost_allow_screenshots_dms);
        } else {
            FeatureStatusTracker.setDisabled("AllowScreenshots");
        }

        if (FeatureFlags.keepEphemeralMessages) {
            FeatureStatusTracker.setEnabled("KeepEphemeralMessages", R.string.ig_dialog_ghost_keep_disappearing);
        } else {
            FeatureStatusTracker.setDisabled("KeepEphemeralMessages");
        }

        if (FeatureFlags.permanentViewMode) {
            FeatureStatusTracker.setEnabled("PermanentViewMode", R.string.ig_dialog_ghost_permanent_view_once);
        } else {
            FeatureStatusTracker.setDisabled("PermanentViewMode");
        }

        if (FeatureFlags.keepUnsentMessages) {
            FeatureStatusTracker.setEnabled("KeepUnsentMessages", R.string.ig_dialog_ghost_keep_unsent);
        } else {
            FeatureStatusTracker.setDisabled("KeepUnsentMessages");
        }

        // Auto-Clear Cache is a filesystem operation (clears IG's cache dirs on background),
        // not an Instagram-code hook, so it has no meaningful ✅/❌ "hooked" state — intentionally
        // omitted from the load toast (it was always showing a ❌ despite working).

        if (FeatureFlags.removeMetaAI) {
            FeatureStatusTracker.setEnabled("RemoveMetaAI", R.string.ig_dialog_misc_remove_meta_ai);
        } else {
            FeatureStatusTracker.setDisabled("RemoveMetaAI");
        }

        if (FeatureFlags.lockDirectMessages) {
            FeatureStatusTracker.setEnabled("LockDirectMessages", R.string.ig_dialog_misc_lock_dms);
        } else {
            FeatureStatusTracker.setDisabled("LockDirectMessages");
        }

        reg(FeatureFlags.lockWholeApp, "LockWholeApp", R.string.ig_dialog_misc_lock_whole_app);
        reg(FeatureFlags.disableStoryFlipping, "DisableStoryFlipping", R.string.ig_dialog_misc_disable_story_autoswipe);
        reg(FeatureFlags.disableVideoAutoPlay, "DisableVideoAutoPlay", R.string.ig_dialog_misc_disable_video_autoplay);

        if (FeatureFlags.hideSpecificChats) {
            FeatureStatusTracker.setEnabled("HideSpecificChats", R.string.ig_hide_chats_title);
        } else {
            FeatureStatusTracker.setDisabled("HideSpecificChats");
        }

        // Clean Feed
        if (FeatureFlags.hideSuggestionsInFeed) {
            FeatureStatusTracker.setEnabled("HideSuggestionsInFeed", R.string.ig_dialog_clean_feed_hide_suggested);
        } else {
            FeatureStatusTracker.setDisabled("HideSuggestionsInFeed");
        }

        if (FeatureFlags.hideThreadsSuggestions) {
            FeatureStatusTracker.setEnabled("HideThreadsSuggestions", R.string.ig_dialog_clean_feed_hide_threads);
        } else {
            FeatureStatusTracker.setDisabled("HideThreadsSuggestions");
        }

        if (FeatureFlags.expandCaptions) {
            FeatureStatusTracker.setEnabled("ExpandCaptions", R.string.ig_dialog_clean_feed_expand_captions);
        } else {
            FeatureStatusTracker.setDisabled("ExpandCaptions");
        }

        if (FeatureFlags.hideCommunityNotes) {
            FeatureStatusTracker.setEnabled("HideCommunityNotes", R.string.ig_dialog_clean_feed_hide_community_notes);
        } else {
            FeatureStatusTracker.setDisabled("HideCommunityNotes");
        }
        if (FeatureFlags.followingOnlyFeed) {
            FeatureStatusTracker.setEnabled("FollowingOnlyFeed", R.string.ig_dialog_clean_feed_following_only);
        } else {
            FeatureStatusTracker.setDisabled("FollowingOnlyFeed");
        }

        if (FeatureFlags.hideLikedPosts) {
            FeatureStatusTracker.setEnabled("HideLikedPosts", R.string.ig_dialog_clean_feed_hide_liked);
        } else {
            FeatureStatusTracker.setDisabled("HideLikedPosts");
        }


        // Miscellaneous
        if (FeatureFlags.disableTrackingLinks) {
            FeatureStatusTracker.setEnabled("DisableTrackingLinks", R.string.ig_dialog_ad_disable_tracking);
        } else {
            FeatureStatusTracker.setDisabled("DisableTrackingLinks");
        }

        if (FeatureFlags.profileFollowsYouLabel) {
            FeatureStatusTracker.setEnabled("ProfileFollowsYou", R.string.ig_dialog_misc_profile_follows_label);
        } else {
            FeatureStatusTracker.setDisabled("ProfileFollowsYou");
        }


        if (FeatureFlags.likeUndo) {
            FeatureStatusTracker.setEnabled("LikeUndo", R.string.ig_dialog_misc_like_undo);
        } else {
            FeatureStatusTracker.setDisabled("LikeUndo");
        }

        if (FeatureFlags.exactTimestamps) {
            FeatureStatusTracker.setEnabled("ExactTimestamps", R.string.ig_dialog_misc_exact_timestamps);
        } else {
            FeatureStatusTracker.setDisabled("ExactTimestamps");
        }

        if (FeatureFlags.hideShareCreateGroup) {
            FeatureStatusTracker.setEnabled("HideShareCreateGroup", R.string.ig_dialog_misc_hide_share_create_group);
        } else {
            FeatureStatusTracker.setDisabled("HideShareCreateGroup");
        }

        if (FeatureFlags.openLinksExternally) {
            FeatureStatusTracker.setEnabled("OpenLinksExternally", R.string.ig_dialog_open_links_externally);
        } else {
            FeatureStatusTracker.setDisabled("OpenLinksExternally");
        }

        if (FeatureFlags.showFollowerToast) {
            FeatureStatusTracker.setEnabled("FollowerToast", R.string.ig_dialog_misc_show_follower_toast);
        } else {
            FeatureStatusTracker.setDisabled("FollowerToast");
        }

        if (FeatureFlags.enableStoryMentions) {
            FeatureStatusTracker.setEnabled("StoryMentions", R.string.ig_dialog_misc_view_story_mentions);
        } else {
            FeatureStatusTracker.setDisabled("StoryMentions");
        }

        if (FeatureFlags.disableDiscoverPeople) {
            FeatureStatusTracker.setEnabled("DisableDiscoverPeople", R.string.ig_dialog_misc_disable_discover_people);
        } else {
            FeatureStatusTracker.setDisabled("DisableDiscoverPeople");
        }

        if (FeatureFlags.forceReelQuality > 0) {
            FeatureStatusTracker.setEnabled("ForceReelQuality", R.string.ig_dialog_quality_force_reels);
        } else {
            FeatureStatusTracker.setDisabled("ForceReelQuality");
        }

        if (FeatureFlags.spoofLocation) {
            FeatureStatusTracker.setEnabled("SpoofLocation", R.string.ig_dialog_location_spoof_enable);
        } else {
            FeatureStatusTracker.setDisabled("SpoofLocation");
        }

        if (FeatureFlags.spoofLastSeen) {
            FeatureStatusTracker.setEnabled("SpoofLastSeen", R.string.ig_dialog_misc_spoof_last_seen);
        } else {
            FeatureStatusTracker.setDisabled("SpoofLastSeen");
        }

        if (FeatureFlags.customThemeEnabled) {
            FeatureStatusTracker.setEnabled("CustomTheme", R.string.theme_title);
        } else {
            FeatureStatusTracker.setDisabled("CustomTheme");
        }

        if (FeatureFlags.removeBuildExpiredPopup) {
            FeatureStatusTracker.setEnabled("RemoveBuildExpiredPopup", R.string.ig_dialog_dev_remove_build_expired);
        } else {
            FeatureStatusTracker.setDisabled("RemoveBuildExpiredPopup");
        }

        if (FeatureFlags.enablePostDownload) {
            FeatureStatusTracker.setEnabled("PostDownload", R.string.ig_dialog_downloader_posts);
        } else {
            FeatureStatusTracker.setDisabled("PostDownload");
        }

        if (FeatureFlags.copyMediaLink) {
            FeatureStatusTracker.setEnabled("CopyMediaLink", R.string.ig_copy_link_title);
        } else {
            FeatureStatusTracker.setDisabled("CopyMediaLink");
        }

        if (FeatureFlags.saveInstants) {
            FeatureStatusTracker.setEnabled("SaveInstants", R.string.ig_instant_save_title);
        } else {
            FeatureStatusTracker.setDisabled("SaveInstants");
        }

        if (FeatureFlags.keepViewedInstants) {
            FeatureStatusTracker.setEnabled("KeepViewedInstants", R.string.ig_keep_viewed_instants_title);
        } else {
            FeatureStatusTracker.setDisabled("KeepViewedInstants");
        }

        if (FeatureFlags.uploadInstants) {
            FeatureStatusTracker.setEnabled("UploadInstants", R.string.ig_instant_upload_title);
        } else {
            FeatureStatusTracker.setDisabled("UploadInstants");
        }

        if (FeatureFlags.cacheStories) {
            FeatureStatusTracker.setEnabled("CacheStories", R.string.ig_story_cache_title);
        } else {
            FeatureStatusTracker.setDisabled("CacheStories");
        }

        if (FeatureFlags.customFontEnabled) {
            FeatureStatusTracker.setEnabled("CustomFont", R.string.ig_custom_font_title);
        } else {
            FeatureStatusTracker.setDisabled("CustomFont");
        }

        if (FeatureFlags.customEmojiEnabled) {
            FeatureStatusTracker.setEnabled("CustomEmoji", R.string.ig_custom_emoji_title);
        } else {
            FeatureStatusTracker.setDisabled("CustomEmoji");
        }

        if (FeatureFlags.enableStoryDownload) {
            FeatureStatusTracker.setEnabled("StoryDownload", R.string.ig_dialog_downloader_stories);
        } else {
            FeatureStatusTracker.setDisabled("StoryDownload");
        }

        if (FeatureFlags.enableReelDownload) {
            FeatureStatusTracker.setEnabled("ReelDownload", R.string.ig_dialog_downloader_reels);
        } else {
            FeatureStatusTracker.setDisabled("ReelDownload");
        }

        if (FeatureFlags.enableProfileDownload) {
            FeatureStatusTracker.setEnabled("ProfileDownload", R.string.ig_dialog_downloader_profiles);
        } else {
            FeatureStatusTracker.setDisabled("ProfileDownload");
        }

        if (FeatureFlags.disableDoubleTapLike) {
            FeatureStatusTracker.setEnabled("DisableDoubleTapLike", R.string.ig_dialog_misc_disable_double_tap_like);
        } else {
            FeatureStatusTracker.setDisabled("DisableDoubleTapLike");
        }

        // ── Newer features (concise labels for the load toast's dense grid) ───
        reg(FeatureFlags.isAdBlockEnabled,     "AdBlocker",            R.string.ig_dialog_ad_block_ads);
        reg(FeatureFlags.chatExport,           "ChatExport",           R.string.ig_chat_export);
        reg(FeatureFlags.fancyBioFont,         "FancyBioFont",         R.string.ig_dialog_fancy_bio_font);
        reg(FeatureFlags.keepEditHistory,      "EditHistory",          R.string.ig_feat_edit_history);
        reg(FeatureFlags.jumpToFirstMessage,   "JumpToFirstMessage",   R.string.ig_jump_first_message);
        reg(FeatureFlags.translateMessages,    "ChatTranslate",        R.string.ig_dialog_translate_messages);
        reg(FeatureFlags.bulkUnsend,           "BulkUnsend",           R.string.ig_dialog_bulk_unsend);
        reg(FeatureFlags.lockSavedCollections, "LockSavedCollections", R.string.ig_feat_lock_collections);
        reg(FeatureFlags.disableRepost,        "DisableRepost",        R.string.ig_dialog_misc_disable_repost);
        reg(FeatureFlags.commentSearch,        "CommentSearch",        R.string.ig_feat_comment_search);
        reg(FeatureFlags.storyViewerSearch,    "StoryViewerSearch",    R.string.ig_feat_viewer_search);
        reg(FeatureFlags.storyLinks,           "StoryLinks",           R.string.ig_feat_story_links);
        reg(FeatureFlags.storyInfo,            "StoryInfo",            R.string.ig_feat_story_info);
        reg(FeatureFlags.followListExport,     "FollowListExport",     R.string.ig_feat_follow_export);
        reg(FeatureFlags.followersHistory,     "FollowersHistory",     R.string.ig_feat_followers_history);
        reg(FeatureFlags.savedOnProfile,       "SavedOnProfile",       R.string.ig_feat_saved_on_profile);
        reg(FeatureFlags.hideNotesTray,        "HideNotesTray",        R.string.ig_feat_hide_notes);
        reg(FeatureFlags.hideDmBlend,          "HideDmBlend",          R.string.ig_feat_hide_blend);
        reg(FeatureFlags.readReceiptChats,     "ReadReceiptChats",     R.string.ig_feat_read_receipt_chats);
        reg(FeatureFlags.hideThreadsButton,    "HideThreadsButton",    R.string.ig_feat_hide_threads);
        reg(FeatureFlags.offerPlaybackSpeed,   "PlaybackSpeed",        R.string.ig_playback_speed_title);
        reg(FeatureFlags.holdLeftSlowMotion,   "HoldSlowMotion",       R.string.ig_dialog_reels_hold_left_slow);
        reg(FeatureFlags.enableVoiceDownload,  "VoiceDownload",        R.string.ig_feat_voice_download);
        reg(FeatureFlags.enableDmMediaDownload, "DmMediaDownload",     R.string.ig_dialog_downloader_dm_media);
        reg(FeatureFlags.maxUploadQuality,     "MaxUploadQuality",     R.string.ig_feat_max_upload_quality);
        reg(FeatureFlags.enableCaptionCopy,    "CaptionCopy",          R.string.ig_caption_copy_title);
        reg(FeatureFlags.enableCopyComment,    "CopyComment",          R.string.ig_dialog_misc_copy_comment);
        reg(FeatureFlags.enablePhotoZoom,      "PhotoZoom",            R.string.ig_feat_photo_zoom);
        // Batch 1 hooks
        reg(FeatureFlags.loopStories,            "LoopStories",        R.string.ig_feat_loop_stories);
        reg(FeatureFlags.stopTabSwipe,           "StopTabSwipe",       R.string.ig_feat_stop_tab_swipe);
        reg(FeatureFlags.enableCommentPhotoZoom, "CommentPhotoZoom",   R.string.ig_feat_comment_photo_zoom);
        reg(FeatureFlags.callBlocker,            "CallBlocker",        R.string.ig_feat_call_blocker);
        reg(FeatureFlags.keepHdrUploads,         "HdrUploads",         R.string.ig_feat_hdr_uploads);
        // Batch 2 hooks
        reg(FeatureFlags.enableCommentGifFavorites, "CommentGifFavorites",   R.string.ig_feat_comment_gif_favorites);
        reg(FeatureFlags.storyTrayOrder,            "StoryTrayOrder",        R.string.ig_feat_story_tray_order);
        reg(FeatureFlags.enableProfilePictureViewer, "ProfilePictureViewer",  R.string.ig_feat_profile_picture_viewer);
        reg(FeatureFlags.downloadHistory,           "DownloadHistory",       R.string.ig_feat_download_history);
        // Batch 3 hooks
        reg(FeatureFlags.highestRefreshRate,        "RefreshRate",           R.string.ig_feat_refresh_rate);
        reg(FeatureFlags.copyTextViaLens,           "CopyTextViaLens",      R.string.ig_copy_text_lens);
        reg(FeatureFlags.hideReelsCommentBar,       "HideReelsCommentBar",  R.string.ig_dialog_reels_hide_comment_bar);
        reg(FeatureFlags.sendKeyboardGifs,          "KeyboardGifs",         R.string.ig_feat_keyboard_gifs);
        reg(FeatureFlags.appProxy,                  "AppProxy",             R.string.ig_feat_app_proxy);
        // Ported legacy features (tracker ids set by their hooks)
        reg(FeatureFlags.confirmCalls,       "ConfirmCalls",       R.string.ig_call_confirm);
        reg(FeatureFlags.confirmLikes,       "ConfirmLikes",       R.string.ig_confirm_likes);
        reg(FeatureFlags.confirmFollows,     "ConfirmFollows",     R.string.ig_confirm_follows);
        reg(FeatureFlags.confirmFeedRefresh, "ConfirmFeedRefresh", R.string.ig_confirm_refresh);
        reg(FeatureFlags.backLeavesHome,     "BackLeavesHome",     R.string.ig_back_leaves_home);
        reg(FeatureFlags.disableSearchHistory, "DisableSearchHistory", R.string.ig_disable_search_history);
        reg(FeatureFlags.hideInstants,       "HideInstants",       R.string.ig_hide_instants);
        reg(FeatureFlags.hideDmSuggestions,  "HideDmSuggestions",  R.string.ig_hide_dm_suggestions);
        reg(FeatureFlags.enableStickerDownload, "StickerDownload", R.string.ig_feat_sticker_download);
        reg(FeatureFlags.profileMenuTools,   "ProfileMenuTools",   R.string.ig_profile_menu_tools);
        reg(FeatureFlags.postCountSpoof,     "PostCountSpoof",     R.string.ig_post_counts_feature);
        reg(FeatureFlags.profileSpoofer,     "ProfileSpoofer",     R.string.ig_profile_spoofer);
        reg(FeatureFlags.profileAnalyzer,    "ProfileAnalyzer",    R.string.ig_profile_analyzer);
        reg(!FeatureFlags.spoofDevice.isEmpty(), "SpoofDevice",    R.string.ig_spoof_device);
        reg(!FeatureFlags.storyRingColor.isEmpty(), "StoryRingColor", R.string.ig_story_ring_color);
        reg(FeatureFlags.storyTrayScale != 100, "StoryTraySize",   R.string.ig_story_tray_size);
        reg(FeatureFlags.feedCornerRadius > 0, "RoundedFeedPosts", R.string.ig_feed_corner_radius);

        if (!FeatureFlags.startupTab.isEmpty()) {
            FeatureStatusTracker.setEnabled("StartupTab", R.string.ig_dialog_extras_startup_tab);
        } else {
            FeatureStatusTracker.setDisabled("StartupTab");
        }

        for (ExtrasFeatures.Entry e : ExtrasFeatures.ALL) {
            if (ExtrasFeatures.get(e.flag)) FeatureStatusTracker.setEnabled(e.flag, e.label);
            else FeatureStatusTracker.setDisabled(e.flag);
        }

        // Catalog features: one status per hook (FeatureCatalog.Entry.status), on when any of its
        // top-level switches is on, labelled with the first switch that is on.
        java.util.Map<String, Integer> catalogOn = new java.util.LinkedHashMap<>();
        for (FeatureCatalog.Entry e : FeatureCatalog.ALL) {
            if (e.status == null || e.type != FeatureCatalog.Type.BOOL || e.parent != null) continue;
            if (!catalogOn.containsKey(e.status)) catalogOn.put(e.status, 0);
            if (catalogOn.get(e.status) == 0 && FeatureCatalog.on(e.key)) catalogOn.put(e.status, e.label);
        }
        for (java.util.Map.Entry<String, Integer> c : catalogOn.entrySet()) {
            if (c.getValue() != 0) FeatureStatusTracker.setEnabled(c.getKey(), c.getValue());
            else FeatureStatusTracker.setDisabled(c.getKey());
        }
    }

    /** Register a feature in the load toast when enabled, or drop it when off. */
    private static void reg(boolean enabled, String key, int labelResId) {
        if (enabled) FeatureStatusTracker.setEnabled(key, labelResId);
        else FeatureStatusTracker.setDisabled(key);
    }
}
