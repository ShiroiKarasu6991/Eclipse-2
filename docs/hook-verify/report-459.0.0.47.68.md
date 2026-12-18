# hook-verify report

APK: `ig459-base.apk` — Instagram 459.0.0.47.68

Results hold for this exact build only; a device running another build of the same major version can resolve different classes.

Status legend: **OK** = hooks installed and no failure lines; **PARTIAL** = some hooks installed but at least one sub-lookup logged a failure; **FAIL** = failure logged and nothing hooked; **NO-HOOK** = nothing hooked and nothing logged (usually a hook that installs lazily at runtime, or one that only hooks framework classes once an Activity exists); **ERROR** = install threw. **(harness)** = every failure line comes from the offline harness (stubbed Instagram code or mockable android.jar), not from a lookup; confirm on a device.

```
OK       instagramUI                      hooks=5      402 ms
OK       instagramUI                      hooks=1      490 ms
OK       FollowingOnlyFeedHook            hooks=5      300 ms
OK       DevOptionsUnlockHook             hooks=7     1284 ms
OK       GhostDMSeenHook                  hooks=1      184 ms
OK       GhostDMMarkAsReadHook            hooks=1       67 ms
OK       GhostChannelMarkAsReadHook       hooks=1       68 ms
OK       GhostTypingIndicatorHook         hooks=1      173 ms
OK       GhostScreenshotDetectionHook     hooks=1      218 ms
OK       ScreenshotPermissionHook         hooks=4      113 ms
OK       GhostViewOnceHook                hooks=1      167 ms
OK       GhostStorySeenHook               hooks=6      159 ms
OK       KeepUnsentMessagesHook           hooks=9     1148 ms
OK       UnsentThreadButtonHook           hooks=5       87 ms
OK       HideChatsHook                    hooks=3      777 ms
OK       CustomFontHook                   hooks=9      159 ms
OK       metaAi                           hooks=2       91 ms
OK       metaAi                           hooks=8     3277 ms
OK       DisableRepostHook                hooks=2      456 ms
OK       LockDirectMessagesHook           hooks=1       65 ms
OK       HideSuggestedFeedItemsHook       hooks=2      704 ms
OK       AdBlocker                        hooks=1      163 ms
OK       TrackingLinkDisable              hooks=5       98 ms
OK       ExactTimestampHook               hooks=1      129 ms
OK       ExpandCaptionsHook               hooks=2      317 ms
OK       HideCommunityNotesHook           hooks=2      101 ms
OK       ReelsControlsHook                hooks=3     1092 ms
OK       AccountLimitHook                 hooks=1     1115 ms
OK       AirplaneModeHook                 hooks=3       78 ms
OK       HighResolutionImageHook          hooks=1      151 ms
OK       OnboardingPromptHook             hooks=1      231 ms
NO-HOOK  NotificationRegistrationHook     hooks=0       69 ms
OK       NotificationGroupsHook           hooks=3       87 ms
OK       StartupTabHook                   hooks=4       82 ms
OK       BackLeavesHomeHook               hooks=2       74 ms
OK       SwipeToCameraHook                hooks=1       90 ms
OK       ProfileFollowsYouHook            hooks=2      202 ms
OK       PlaybackSpeedHook                hooks=25    1023 ms
OK       HideNotesTrayHook                hooks=1      214 ms
PARTIAL  VoiceMessageDownloadHook         hooks=6      783 ms
OK       EditHistoryHook                  hooks=2      174 ms
NO-HOOK  JumpToFirstMessageHook           hooks=0       68 ms
NO-HOOK  ReadReceiptChatHook              hooks=0       58 ms
OK       StoryViewerSearchHook            hooks=1      306 ms
OK       CommentSearchHook                hooks=2      667 ms
OK       ChatExportHook                   hooks=1      765 ms
OK       FollowListExportHook             hooks=1      447 ms
OK       LikeUndoHook                     hooks=3      299 ms
OK       FollowConfirmHook                hooks=3      935 ms
OK       ProfileMenuHook                  hooks=3      210 ms
OK       PostCountSpoof                   hooks=7     2278 ms
OK       ProfileSpoofHook                 hooks=9     1117 ms
OK       ShareSheetCleanupHook            hooks=2       96 ms
NO-HOOK  ExternalBrowserHook              hooks=0       65 ms
OK       DisableStoryFlippingHook         hooks=1      217 ms
OK       StoryMentionHook                 hooks=11     601 ms
OK       StoryLinksHook                   hooks=11     159 ms
OK       StoryInfoHook                    hooks=11    1360 ms
OK       CommentCopyHook                  hooks=10     246 ms
OK       CommentGifFavoritesHook          hooks=2       62 ms
OK       CommentPhotoZoomHook             hooks=1      625 ms
OK       CaptionCopyContextMenuHook       hooks=10    1067 ms
OK       DisableDoubleTapLikeHook         hooks=45    1154 ms
OK       DoubleTapExtrasHook              hooks=6      290 ms
OK       FeedPhotoZoomHook                hooks=1       68 ms
FAIL     LocationSpoofHook                hooks=0       67 ms  (harness)
OK       IgThemeHook                      hooks=21     129 ms
OK       ForceReelQualityHook             hooks=11     122 ms
OK       MaxUploadQualityHook             hooks=1      357 ms
PARTIAL  HdrUploadsHook                   hooks=1      163 ms
OK       DisableVideoAutoPlayHook         hooks=8      489 ms
OK       BuildExpiredPopupHook            hooks=2      265 ms
NO-HOOK  FeedVideoDownloadHook            hooks=0       99 ms
OK       FeedVideoDownloadHook            hooks=2     1972 ms
NO-HOOK  MediaInfo                        hooks=0       90 ms
OK       PostDownloadContextMenuHook      hooks=4      164 ms
OK       InstantSaveHook                  hooks=2      120 ms
OK       InstantUploadHook                hooks=10      87 ms
OK       GhostEphemeralKeepHook           hooks=7      364 ms
OK       GhostPermanentViewHook           hooks=1      186 ms
OK       ViewOnceBadgeHook                hooks=1       92 ms
OK       LockedCollectionsHook            hooks=1       76 ms
OK       SavedOnProfileHook               hooks=1       78 ms
OK       HideHeaderButtonsHook            hooks=1       57 ms
OK       ShareLinkDownloadHook            hooks=3       92 ms
OK       CallConfirmHook                  hooks=1       61 ms
OK       CallBlockerHook                  hooks=1      200 ms
OK       SearchHistoryHook                hooks=1      173 ms
OK       FeedRefreshConfirmHook           hooks=1       73 ms
OK       RoundedFeedPostsHook             hooks=4       76 ms
OK       StoryTrayHook                    hooks=6      177 ms
NO-HOOK  DownloadHistoryHook              hooks=0       61 ms
OK       StoryTrayOrderHook               hooks=2      171 ms
OK       LoopStoryHook                    hooks=2      234 ms
OK       StoryDownloadHook                hooks=16     576 ms
OK       ReelDownloadHook                 hooks=6      384 ms
OK       ProfilePicDownloadHook           hooks=2       85 ms
OK       ProfilePictureViewerHook         hooks=1       70 ms
OK       interceptor                      hooks=2      101 ms
OK       TerminatedExecutorGuard          hooks=1       63 ms
TOTAL: 100 steps  OK=90 PARTIAL=2 FAIL=1 NO-HOOK=7 ERROR=0
```

## Feature status (FeatureStatusTracker)

Every feature registered by `FeatureManager.refreshFeatureStatus()` with all flags on, after all steps. **HOOKED** = the feature reported its hook; **BROKEN** = it reported a failed lookup (shown red in the load toast); **SILENT** = it reported neither, so on a device the load toast cannot say whether it works. SILENT is not proof of a failure: runtime-only hooks report later.

HOOKED=95 BROKEN=1 SILENT=12

| Feature key | State |
|---|---|
| `AdBlocker` | HOOKED |
| `AllowScreenshots` | HOOKED |
| `BackLeavesHome` | HOOKED |
| `BulkUnsend` | HOOKED |
| `CacheStories` | HOOKED |
| `CallBlocker` | HOOKED |
| `CaptionCopy` | HOOKED |
| `ChatExport` | HOOKED |
| `ChatTranslate` | BROKEN |
| `CommentGifFavorites` | HOOKED |
| `CommentPhotoZoom` | HOOKED |
| `CommentSearch` | HOOKED |
| `ConfirmCalls` | HOOKED |
| `ConfirmFeedRefresh` | HOOKED |
| `ConfirmFollows` | HOOKED |
| `ConfirmLikes` | HOOKED |
| `CopyComment` | HOOKED |
| `CopyMediaLink` | HOOKED |
| `CustomEmoji` | HOOKED |
| `CustomFont` | HOOKED |
| `CustomTheme` | HOOKED |
| `DevOptions` | HOOKED |
| `DisableDiscoverPeople` | HOOKED |
| `DisableDoubleTapLike` | HOOKED |
| `DisableRepost` | HOOKED |
| `DisableSearchHistory` | HOOKED |
| `DisableStoryFlipping` | HOOKED |
| `DisableTrackingLinks` | HOOKED |
| `DisableVideoAutoPlay` | SILENT |
| `DmMediaDownload` | HOOKED |
| `DownloadHistory` | HOOKED |
| `EditHistory` | HOOKED |
| `ExactTimestamps` | HOOKED |
| `ExpandCaptions` | HOOKED |
| `FancyBioFont` | SILENT |
| `FollowListExport` | HOOKED |
| `FollowerToast` | HOOKED |
| `FollowersHistory` | HOOKED |
| `FollowingOnlyFeed` | HOOKED |
| `GhostLive` | HOOKED |
| `GhostScreenshot` | HOOKED |
| `GhostSeen` | HOOKED |
| `GhostStories` | HOOKED |
| `GhostTyping` | HOOKED |
| `GhostViewOnce` | HOOKED |
| `HdrUploads` | HOOKED |
| `HideCommunityNotes` | HOOKED |
| `HideDmBlend` | SILENT |
| `HideDmSuggestions` | HOOKED |
| `HideInstants` | SILENT |
| `HideLikedPosts` | HOOKED |
| `HideNotesTray` | HOOKED |
| `HideShareCreateGroup` | HOOKED |
| `HideSpecificChats` | HOOKED |
| `HideSuggestionsInFeed` | HOOKED |
| `HideThreadsButton` | SILENT |
| `HideThreadsSuggestions` | HOOKED |
| `HoldSlowMotion` | HOOKED |
| `JumpToFirstMessage` | SILENT |
| `KeepEphemeralMessages` | HOOKED |
| `KeepUnsentMessages` | HOOKED |
| `KeepViewedInstants` | HOOKED |
| `LikeUndo` | HOOKED |
| `LockDirectMessages` | HOOKED |
| `LockSavedCollections` | HOOKED |
| `LockWholeApp` | SILENT |
| `LoopStories` | HOOKED |
| `MaxUploadQuality` | HOOKED |
| `OpenLinksExternally` | HOOKED |
| `PermanentViewMode` | HOOKED |
| `PhotoZoom` | HOOKED |
| `PlaybackSpeed` | HOOKED |
| `PostCountSpoof` | HOOKED |
| `PostDownload` | HOOKED |
| `ProfileAnalyzer` | SILENT |
| `ProfileDownload` | HOOKED |
| `ProfileFollowsYou` | HOOKED |
| `ProfileMenuTools` | HOOKED |
| `ProfilePictureViewer` | HOOKED |
| `ProfileSpoofer` | HOOKED |
| `ReadReceiptChats` | HOOKED |
| `ReelDownload` | HOOKED |
| `RemoveBuildExpiredPopup` | HOOKED |
| `RemoveMetaAI` | HOOKED |
| `SaveInstants` | HOOKED |
| `SavedOnProfile` | HOOKED |
| `SpoofLastSeen` | HOOKED |
| `SpoofLocation` | SILENT |
| `StickerDownload` | HOOKED |
| `StopTabSwipe` | SILENT |
| `StoryDownload` | HOOKED |
| `StoryInfo` | HOOKED |
| `StoryLinks` | HOOKED |
| `StoryMentions` | HOOKED |
| `StoryTrayOrder` | HOOKED |
| `StoryViewerSearch` | HOOKED |
| `UploadInstants` | HOOKED |
| `VoiceDownload` | HOOKED |
| `airplaneMode` | HOOKED |
| `disableSwipeToCamera` | HOOKED |
| `fixNotificationRegistration` | SILENT |
| `hideOnboardingPrompts` | HOOKED |
| `hideStoriesTray` | SILENT |
| `highResolutionImages` | HOOKED |
| `notificationGroups` | HOOKED |
| `reelsAutoScroll` | HOOKED |
| `reelsLockScroll` | HOOKED |
| `unlimitedAccounts` | HOOKED |

## OK — instagramUI

`new UIHookManager().installLifecycleHooks(lpparam.classLoader)` (402 ms)

Hooked (5):
- `com.instagram.base.activity.BaseFragmentActivity#onCreate(android.os.Bundle)void`
- `com.instagram.base.activity.IgFragmentActivity#onResume()void`
- `com.instagram.base.activity.IgFragmentActivity#onDestroy()void`
- `android.view.View#performLongClick()boolean`
- `com.instagram.modal.ModalActivity#onResume()void`

Log:
```
   [UIHookManager.installLifecycleHooks:213] (Eclipse 2): ✅ main onCreate hooked via com.instagram.base.activity.BaseFragmentActivity#onCreate
   [UIHookManager.installLifecycleHooks:230] (Eclipse 2): ✅ main onResume hooked via com.instagram.base.activity.IgFragmentActivity#onResume
```

## OK — instagramUI

`instagramUI.mainActivity(hostClassLoader)` (490 ms)

Hooked (1):
- `com.instagram.mainactivity.InstagramMainActivity#BCO()X.05qC`

Log:
```
   [BottomSheetHookUtil.hookMethod:82] (Eclipse 2 | BottomSheet): ✅ Hooked: com.instagram.mainactivity.InstagramMainActivity.BCO
```

## OK — FollowingOnlyFeedHook

`new io.github.somilkhan.instaeclipse2.mods.feed.FollowingOnlyFeedHook().install(dexKitBridge, hostClassLoader)` (300 ms)

Hooked (5):
- `X.03cb#A02(android.content.Context,X.08d6,X.0PhV,com.instagram.common.session.UserSession,X.03bp,X.02xd)void`
- `X.08d6#A0K(java.lang.String,java.lang.String)void`
- `X.08d6#ABQ(java.lang.String,java.lang.String)void`
- `X.08d6#ACm(java.lang.String,java.lang.String)void`
- `X.08d6#AD4(java.lang.String,java.lang.String)void`

Log:
```
   [FollowingOnlyFeedHook.install:230] (Eclipse 2 | FollowingFeed): ✅ hooked X.03cb.A02 + 4 adders
```

## OK — DevOptionsUnlockHook

`new DevOptionsUnlockHook().handleDevOptions(dexKitBridge)` (1284 ms)

Hooked (7):
- `X.01V8#BBf(long)boolean`
- `X.02ha#BBf(long)boolean`
- `X.02lp#BBf(long)boolean`
- `X.02mu#BBf(long)boolean`
- `X.04UP#BBf(long)boolean`
- `X.0Isw#BBf(long)boolean`
- `X.06jw#A00(com.instagram.common.session.UserSession)boolean`

Log:
```
   [EmployeeConfigOverride.install:121] (Eclipse 2 | DevOptionsConfig): ✅ hooked 6 MobileConfig getter(s); id learned on first gate call
   [DevOptionsUnlockHook.findAndHookDynamicMethod:112] (Eclipse 2 | DevOptionsEnable): 🔍 Discovery Tier 1 (string/table)...
   [DevOptionsUnlockHook.hookExactMethod:280] (Eclipse 2 | DevOptionsEnable): hook installed; waiting for enabled gate call: X.06jw.A00
   [DevOptionsUnlockHook.findAndHookDynamicMethod:123] (Eclipse 2 | DevOptionsEnable): 🎯 Exact employee gate from X.0Amq.A00 → X.06jw.A00
```

## OK — GhostDMSeenHook

`new GhostDMSeenHook().handleSeenBlock(dexKitBridge)` (184 ms)

Hooked (1):
- `X.0AtE#A0A(com.instagram.common.session.UserSession,X.04qF,java.lang.String,java.lang.String,java.lang.String)void`

Log:
```
   [GhostDMSeenHook.handleSeenBlock:87] (Eclipse 2 | GhostModeSeen): ✅ Hooked: X.0AtE.A0A
```

## OK — GhostDMMarkAsReadHook

`new GhostDMMarkAsReadHook(moduleSourceDir).install(lpparam.classLoader)` (67 ms)

Hooked (1):
- `android.view.View#onAttachedToWindow()void`

## OK — GhostChannelMarkAsReadHook

`new GhostChannelMarkAsReadHook().install(lpparam.classLoader)` (68 ms)

Hooked (1):
- `android.view.View#onAttachedToWindow()void`

## OK — GhostTypingIndicatorHook

`new GhostTypingIndicatorHook().handleTypingBlock(dexKitBridge)` (173 ms)

Hooked (1):
- `X.03ZC#A0Q(boolean)void`

Log:
```
   [GhostTypingIndicatorHook.handleTypingBlock:87] (Eclipse 2 | TypingBlock): ✅ Hooked (dynamic check): X.03ZC.A0Q
```

## OK — GhostScreenshotDetectionHook

`new GhostScreenshotDetectionHook().handleScreenshotBlock(dexKitBridge)` (218 ms)

Hooked (1):
- `X.04Rw#GAc(long)void`

Log:
```
   [GhostScreenshotDetectionHook.handleScreenshotBlock:75] (Eclipse 2 | ScreenshotBlock): ✅ Hooked (dynamic check): X.04Rw.GAc
```

## OK — ScreenshotPermissionHook

`new ScreenshotPermissionHook().install(lpparam.classLoader)` (113 ms)

Hooked (4):
- `android.view.Window#setFlags(int,int)void`
- `android.view.Window#addFlags(int)void`
- `android.app.Activity#onPostCreate(android.os.Bundle)void`
- `android.app.Dialog#onCreate(android.os.Bundle)void`

Log:
```
   [ScreenshotPermissionHook.install:94] (Eclipse 2 | ScreenshotPermission): ✅ Hooked Window.setFlags + addFlags
```

## OK — GhostViewOnceHook

`new GhostViewOnceHook().handleViewOnceBlock(dexKitBridge)` (167 ms)

Hooked (1):
- `X.05uf#H5E(X.02vv,X.0Vwl,X.02Y8)void`

Log:
```
   [GhostViewOnceHook.tryHookViewOnce:78] (Eclipse 2 | ViewOnce): ✅ Hooked (endpoint+raven_media): X.05uf.H5E
```

## OK — GhostStorySeenHook

`new GhostStorySeenHook().handleStorySeenBlock(dexKitBridge)` (159 ms)

Hooked (6):
- `X.01Bg#A0F(java.lang.String,java.lang.Object)void`
- `X.01Bg#A0G(java.util.Map)void`
- `X.01Bg#A0U(java.lang.String,java.lang.Object)void`
- `X.01gW#A0T(java.lang.Object)void`
- `X.01gW#A0V(X.01gX)void`
- `X.01gW#A0W(X.01gX)void`

Log:
```
   [GhostStorySeenHook.tryModernBatchBlock:104] (Eclipse 2 | StoryBlock): ✅ Hooked 6 sender(s) on store X.01gW (item builder: X.01gX.A06)
```

## OK — KeepUnsentMessagesHook

`new KeepUnsentMessagesHook().install(dexKitBridge, lpparam.classLoader)` (1148 ms)

Hooked (9):
- `androidx.fragment.app.Fragment#performResume()void`
- `androidx.fragment.app.Fragment#performPause()void`
- `androidx.fragment.app.Fragment#performDestroyView()void`
- `X.03Ov#A0z(com.instagram.model.direct.DirectThreadKey,boolean)void`
- `com.instagram.direct.store.impl.DirectThreadStoreImpl#Gto(com.instagram.model.direct.DirectThreadKey,java.lang.String,java.lang.String)void`
- `com.instagram.direct.store.impl.DirectThreadStoreImpl#Gtp(com.instagram.model.direct.DirectThreadKey,java.lang.String,java.lang.String,boolean)void`
- `androidx.fragment.app.Fragment#onResume()void`
- `androidx.fragment.app.Fragment#onPause()void`
- `X.03Ov#A0z(com.instagram.model.direct.DirectThreadKey,boolean)void`

Log:
```
   [CurrentConversation.install:82] (Eclipse2|Conversation) lifecycle dispatchers resolved=3
   [UnsentMessageResolver.diagnostic:176] (Eclipse2|UnsentBinding-v1) stage=anchors candidates=1 matches=1
   [UnsentMessageResolver.diagnostic:176] (Eclipse2|UnsentBinding-v1) stage=remove-shape candidates=5 matches=1
   [UnsentMessageResolver.diagnostic:176] (Eclipse2|UnsentBinding-v1) stage=remove-invokes candidates=31 matches=25
   [UnsentMessageResolver.diagnostic:176] (Eclipse2|UnsentBinding-v1) stage=entry-call candidates=25 matches=1
   [UnsentMessageResolver.diagnostic:176] (Eclipse2|UnsentBinding-v1) stage=ownership-call candidates=25 matches=0
   [UnsentMessageResolver.diagnostic:176] (Eclipse2|UnsentBinding-v1) stage=resolved candidates=1 matches=0
   [KeepUnsentMessagesHook.install:94] (Eclipse2|KeepUnsent) sender binding=false; optional in-chat binding=false
   [KeepUnsentMessagesHook.resolveEntryClass:396] (Eclipse2|KeepUnsent) ✅ thread entry → X.02If
   [KeepUnsentMessagesHook.hookRemovePrimitive:297] (Eclipse2|KeepUnsent) ✅ remove hook → com.instagram.direct.store.impl.DirectThreadStoreImpl.Gto (3-arg)
   [KeepUnsentMessagesHook.hookRemovePrimitive:297] (Eclipse2|KeepUnsent) ✅ remove hook → com.instagram.direct.store.impl.DirectThreadStoreImpl.Gtp (4-arg)
   [CurrentThreadTracker.install:95] (Eclipse2|ThreadTracker) ✅ Fragment onResume/onPause hooked
   [KeepUnsentMessagesHook.hookCurrentThread:136] (Eclipse2|KeepUnsent) current-thread tracker hooked 1 method(s)
```

## OK — UnsentThreadButtonHook

`new io.github.somilkhan.instaeclipse2.mods.ghost.UnsentThreadButtonHook().install(lpparam.classLoader)` (87 ms)

Hooked (5):
- `android.app.Activity#onPostResume()void`
- `android.app.Activity#onPause()void`
- `android.app.Activity#onDestroy()void`
- `android.view.View#performLongClick(float,float)boolean`
- `android.view.View#performLongClick()boolean`

Log:
```
   [UnsentThreadButtonHook.install:65] (Eclipse2|UnsentBtn) ✅ installed
```

## OK — HideChatsHook

`new io.github.somilkhan.instaeclipse2.mods.ghost.HideChatsHook().install(dexKitBridge, lpparam.classLoader)` (777 ms)

Hooked (3):
- `X.00GS#<init>(android.content.Context,X.04sp,com.instagram.common.session.UserSession,com.instagram.direct.store.impl.DirectThreadStoreImpl,com.instagram.direct.store.impl.sqlite.DirectSQLiteDiskIO,X.00EM,java.lang.Object)`
- `com.instagram.direct.store.impl.DirectThreadStoreImpl#A0g(X.00JQ,X.0KxP,java.util.Comparator,java.util.List,boolean)java.util.ArrayList`
- `com.instagram.direct.store.impl.DirectThreadStoreImpl#A0h(java.util.List)java.util.ArrayList`

Log:
```
   [HiddenInboxFilter.installRefresh:122] (Eclipse2|HideChats) local inbox refresh method resolved
   [HiddenInboxFilter.install:94] (Eclipse2|HideChats) inbox methods resolved=2; execution requires a real inbox
```

## OK — CustomFontHook

`new io.github.somilkhan.instaeclipse2.mods.ui.CustomFontHook().install(lpparam.classLoader)` (159 ms)

Hooked (9):
- `android.graphics.Typeface#createFromAsset(android.content.res.AssetManager,java.lang.String)android.graphics.Typeface`
- `android.graphics.Typeface#createFromFile(java.io.File)android.graphics.Typeface`
- `android.graphics.Typeface#createFromFile(java.lang.String)android.graphics.Typeface`
- `android.widget.TextView#setTypeface(android.graphics.Typeface)void`
- `android.widget.TextView#setTypeface(android.graphics.Typeface,int)void`
- `android.graphics.Typeface$Builder#build()android.graphics.Typeface`
- `android.graphics.Typeface$CustomFallbackBuilder#build()android.graphics.Typeface`
- `android.app.Activity#onActivityResult(int,int,android.content.Intent)void`
- `X.00ax#run()void`

Log:
```
   [CustomFontHook.installFontHooks:57] (Eclipse2|Font) ✅ installed
   [CustomFontHook.installEmojiWorkerHook:399] (Eclipse2|Emoji) ✅ hook installed (emoji2 loader worker x1)
```

## OK — metaAi

`metaAi.install(lpparam.classLoader)` (91 ms)

Hooked (2):
- `android.view.LayoutInflater#inflate(int,android.view.ViewGroup,boolean)android.view.View`
- `android.view.LayoutInflater#inflate(int,android.view.ViewGroup)android.view.View`

Log:
```
   [RemoveMetaAIHook.install:129] (Eclipse2|RemoveMetaAI) ✅ installed
```

## OK — metaAi

`metaAi.installReels(dexKitBridge, lpparam.classLoader)` (3277 ms)

Hooked (8):
- `X.0kEN#A01(boolean)java.util.List`
- `X.0BqL#A07(X.05t1,X.0Nip)java.util.ArrayList`
- `X.0BsQ#A0b(android.content.Context,com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBB,X.0Nzh)void`
- `X.0BqL#A0L(com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBC)void`
- `X.0BsQ#A0g(com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBB,X.0Nzi)void`
- `X.0BqL#A0K(com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBC)void`
- `X.0BsQ#A0c(android.content.Context,com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBB,X.0Nzh,java.lang.Integer,java.lang.String)void`
- `X.0BsQ#A0h(com.instagram.feed.media.mediaoption.MediaOption$Option,X.0krE,X.0aod)void`

Log:
```
   [RemoveMetaAIHook.installReelsCardEligibility:370] (Eclipse2|RemoveMetaAI) reels-card eligibility: 0 method(s)
   [RemoveMetaAIHook.installVideoAttribution:412] (Eclipse2|RemoveMetaAI) video-attribution: 0 method(s)
   [RemoveMetaAIHook.installReelsOverflowGate:442] (Eclipse2|RemoveMetaAI) reels-overflow gate: 0 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) list-GEN_AI_INFO filter: 1 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) arraylist-GEN_AI_INFO filter: 0 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) list-GEN_AI filter: 0 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) arraylist-GEN_AI filter: 0 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) list-CONTENT_DEEP_DIVE filter: 0 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) arraylist-CONTENT_DEEP_DIVE filter: 0 method(s)
   [RemoveMetaAIHook.hookBuilder:541] (Eclipse2|RemoveMetaAI) reel-options filter: 1 method(s)
   [RemoveMetaAIHook.installSearchSerpMetaAiHcm:328] (Eclipse2|RemoveMetaAI) search-serp-hcm: 0 method(s)
   [RemoveMetaAIHook.hookByMarker:288] (Eclipse2|RemoveMetaAI) cdd-should-show: 0 method(s)
   [RemoveMetaAIHook.hookByMarker:288] (Eclipse2|RemoveMetaAI) cdd-uistate: 0 method(s)
   [RemoveMetaAIHook.hookByMarker:288] (Eclipse2|RemoveMetaAI) cdd-fetch: 0 method(s)
   [RemoveMetaAIHook.hookByMarker:288] (Eclipse2|RemoveMetaAI) reel-menu-genai-row: 0 method(s)
   [RemoveMetaAIHook.installSheetRowFilter:195] (Eclipse2|RemoveMetaAI) sheet-row filter: 6 method(s)
```

## OK — DisableRepostHook

`new io.github.somilkhan.instaeclipse2.mods.ui.DisableRepostHook().install(dexKitBridge, lpparam.classLoader)` (456 ms)

Hooked (2):
- `X.0nMo#E2B(android.view.View,X.05uZ,X.0FoQ,java.lang.String,java.lang.String,java.lang.String,kotlin.jvm.functions.Function0,int)void`
- `X.0AFZ#A0c(X.0Oyv,kotlin.jvm.functions.Function1)void`

Log:
```
   [DisableRepostHook.installFeedCommit:157] (Eclipse2|Repost) feed postRepost launcher: 1 method(s)
   [DisableRepostHook.install:74] (Eclipse2|Repost) ✅ installed: 2 method(s)
```

## OK — LockDirectMessagesHook

`new io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook().install(lpparam.classLoader)` (65 ms)

Hooked (1):
- `com.instagram.modal.ModalActivity#onResume()void`

Log:
```
   [LockDirectMessagesHook.install:61] (Eclipse2|LockDMs) ✅ installed
```

## OK — HideSuggestedFeedItemsHook

`new HideSuggestedFeedItemsHook().install(dexKitBridge, hostClassLoader)` (704 ms)

Hooked (2):
- `X.08rm#unsafeParseFromJson(X.02X8)java.lang.Object`
- `X.08rm#parseFromJsonParser(X.02X8)java.lang.Object`

Log:
```
   [IgModels.ensure:160] (Eclipse2|Models) ✅ User model = X.02gr
   [IgModels.ensure:170] (Eclipse2|Models) ✅ Media model = X.06ym
   [HideSuggestedFeedItemsHook.resolveHasLikedGetter:779] (Eclipse 2 | HideLiked): ✅ has_liked via BuA(hash)
   [HideSuggestedFeedItemsHook.install:687] (Eclipse 2 | HideSuggested): ✅ Hooked: X.08rm
```

## OK — AdBlocker

`new AdBlocker().disableSponsoredContent(dexKitBridge, hostClassLoader)` (163 ms)

Hooked (1):
- `X.03eI#A02(X.03eI,X.07Iq,X.05fg)boolean`

Log:
```
   [AdBlocker.disableSponsoredContent:68] (Eclipse 2 | AdBlocker): ✅ Hooked (dynamic check, marker='Is ad pod'): X.03eI.A02
```

## OK — TrackingLinkDisable

`new TrackingLinkDisable().disableTrackingLinks(hostClassLoader)` (98 ms)

Hooked (5):
- `android.content.ClipboardManager#setPrimaryClip(android.content.ClipData)void`
- `android.content.Intent#putExtra(java.lang.String,java.lang.String)android.content.Intent`
- `android.content.Intent#putExtra(java.lang.String,java.lang.CharSequence)android.content.Intent`
- `android.content.Intent#createChooser(android.content.Intent,java.lang.CharSequence)android.content.Intent`
- `android.content.Intent#createChooser(android.content.Intent,java.lang.CharSequence,android.content.IntentSender)android.content.Intent`

## OK — ExactTimestampHook

`new io.github.somilkhan.instaeclipse2.mods.misc.ExactTimestampHook().install(dexKitBridge)` (129 ms)

Hooked (1):
- `X.03ea#A09(android.content.res.Resources,X.07kK,X.03ea,java.lang.Integer,double,double,boolean,boolean,boolean,boolean)java.lang.String`

Log:
```
   [ExactTimestampHook.install:89] (Eclipse 2 | ExactTime): ✅ Hooked X.03ea.A09
```

## OK — ExpandCaptionsHook

`new io.github.somilkhan.instaeclipse2.mods.feed.ExpandCaptionsHook().install(dexKitBridge)` (317 ms)

Hooked (2):
- `X.01fH#A03(android.content.Context,X.06w5,com.instagram.search.common.analytics.SearchContext,X.01fH,java.lang.String,java.lang.String,boolean)android.text.SpannableStringBuilder`
- `X.06y7#A00(X.01fV,java.lang.CharSequence,java.lang.CharSequence,java.lang.CharSequence,int,boolean)java.lang.CharSequence`

Log:
```
   [ExpandCaptionsHook.install:70] (Eclipse 2 | ExpandCaptions): ✅ Hooked X.01fH.A03 → X.06y7.A00
```

## OK — HideCommunityNotesHook

`new io.github.somilkhan.instaeclipse2.mods.feed.HideCommunityNotesHook().install(dexKitBridge, hostClassLoader)` (101 ms)

Hooked (2):
- `com.instagram.api.schemas.ImmutablePandoMediaOverlayPayloadSchema#CeX()X.02MW`
- `com.instagram.api.schemas.MediaOverlayPayloadSchema#CeX()X.02MW`

Log:
```
   [HideCommunityNotesHook.install:72] (Eclipse 2 | CommunityNotes): ✅ notes getter CeX hooked on 2 class(es)
```

## OK — ReelsControlsHook

`new io.github.somilkhan.instaeclipse2.mods.extras.ReelsControlsHook().install(dexKitBridge, hostClassLoader)` (1092 ms)

Hooked (3):
- `X.09OX#A08(com.instagram.common.session.UserSession,boolean)boolean`
- `X.0BJo#Ds7(int)android.view.View`
- `instagram.features.clips.viewer.ui.ClipsSwipeRefreshLayout#onInterceptTouchEvent(android.view.MotionEvent)boolean`

Log:
```
   [ReelsControlsHook.installAutoScroll:67] (Eclipse 2 | Reels): ✅ auto-scroll gate X.09OX.A08
   [ReelsControlsHook.installScrollLock:104] (Eclipse 2 | Reels): ✅ pager X.0BJo.A0H
```

## OK — AccountLimitHook

`new io.github.somilkhan.instaeclipse2.mods.extras.AccountLimitHook().install(dexKitBridge, hostClassLoader)` (1115 ms)

Hooked (1):
- `X.0BZI#A01(X.08kR,int)boolean`

Log:
```
   [AccountLimitHook.install:38] (Eclipse 2 | UnlimitedAccounts): ✅ hooked X.0BZI.A01
```

## OK — AirplaneModeHook

`new io.github.somilkhan.instaeclipse2.mods.extras.AirplaneModeHook().install(hostClassLoader)` (78 ms)

Hooked (3):
- `com.instagram.realtimeclient.RealtimeClientManager#<init>(android.content.Context,com.instagram.common.session.UserSession,com.instagram.realtimeclient.clientconfig.RealtimeClientConfig,com.instagram.realtimeclient.MainRealtimeEventHandler,X.0Kg5)`
- `com.instagram.realtimeclient.RealtimeClientManager#startMqttClient()void`
- `com.instagram.realtimeclient.MainRealtimeEventHandler#onRealtimeEvent(java.lang.String,com.instagram.realtimeclient.RealtimeEvent)void`

Log:
```
   [AirplaneModeHook.install:95] (Eclipse 2 | Airplane): ✅ hooked
```

## OK — HighResolutionImageHook

`new io.github.somilkhan.instaeclipse2.mods.extras.HighResolutionImageHook().install(dexKitBridge, hostClassLoader)` (151 ms)

Hooked (1):
- `X.00mU#A02(java.lang.Integer,java.util.List,int)com.instagram.common.typedurl.ImageUrl`

Log:
```
   [HighResolutionImageHook.install:94] (Eclipse 2 | HighResImages): ✅ hooked 1 picker(s)
```

## OK — OnboardingPromptHook

`new io.github.somilkhan.instaeclipse2.mods.extras.OnboardingPromptHook().install(dexKitBridge, hostClassLoader)` (231 ms)

Hooked (1):
- `X.0gb9#A07(android.content.Context,com.instagram.bloks.hosting.IgBloksScreenConfig)void`

Log:
```
   [OnboardingPromptHook.install:78] (Eclipse 2 | Onboarding): ✅ hooked 1 launcher(s)
```

## NO-HOOK — NotificationRegistrationHook

`new io.github.somilkhan.instaeclipse2.mods.extras.NotificationRegistrationHook().install()` (69 ms)

## OK — NotificationGroupsHook

`new io.github.somilkhan.instaeclipse2.mods.extras.NotificationGroupsHook().install()` (87 ms)

Hooked (3):
- `android.app.NotificationManager#notify(java.lang.String,int,android.app.Notification)void`
- `android.app.NotificationManager#cancel(java.lang.String,int)void`
- `android.app.NotificationManager#cancelAll()void`

Log:
```
   [NotificationGroupsHook.install:300] (Eclipse2 | NotificationGroups): ✅ hooked NotificationManager
```

## OK — StartupTabHook

`new io.github.somilkhan.instaeclipse2.mods.ui.StartupTabHook().install(hostClassLoader)` (82 ms)

Hooked (4):
- `android.app.Instrumentation#callActivityOnCreate(android.app.Activity,android.os.Bundle,android.os.PersistableBundle)void`
- `android.app.Instrumentation#callActivityOnCreate(android.app.Activity,android.os.Bundle)void`
- `android.content.Intent#getBooleanExtra(java.lang.String,boolean)boolean`
- `android.app.Instrumentation#callActivityOnResume(android.app.Activity)void`

Log:
```
   [StartupTabHook.install:113] (Eclipse 2 | StartupTab): ✅ hooked Instrumentation.callActivityOnCreate x2
```

## OK — BackLeavesHomeHook

`new io.github.somilkhan.instaeclipse2.mods.ui.BackLeavesHomeHook().install(hostClassLoader)` (74 ms)

Hooked (2):
- `com.instagram.base.activity.IgFragmentActivity#onBackPressed()void`
- `android.app.Activity#dispatchKeyEvent(android.view.KeyEvent)boolean`

Log:
```
   [BackLeavesHomeHook.install:85] (Eclipse2|BackLeavesHome) ✅ com.instagram.base.activity.IgFragmentActivity.onBackPressed
```

## OK — SwipeToCameraHook

`new io.github.somilkhan.instaeclipse2.mods.extras.SwipeToCameraHook().install(hostClassLoader)` (90 ms)

Hooked (1):
- `com.instagram.ui.swipenavigation.container.SwipeNavigationContainer#setInternalPosition(com.instagram.ui.swipenavigation.container.PositionConfig)void`

Log:
```
   [SwipeToCameraHook.install:69] (Eclipse 2 | SwipeCamera): ✅ hooked
```

## OK — ProfileFollowsYouHook

`new io.github.somilkhan.instaeclipse2.mods.ui.ProfileFollowsYouHook().install(dexKitBridge, hostClassLoader)` (202 ms)

Hooked (2):
- `com.instagram.profile.fragment.UserDetailFragment#A0l(com.instagram.profile.fragment.UserDetailFragment,boolean)void`
- `androidx.fragment.app.Fragment#onResume()void`

Log:
```
   [ProfileFollowsYouHook.install:103] (Eclipse 2 | FollowsYou): ✅ Hooked A0l / followed_by via hashed accessor
```

## OK — PlaybackSpeedHook

`new io.github.somilkhan.instaeclipse2.mods.media.PlaybackSpeedHook().install(dexKitBridge, hostClassLoader)` (1023 ms)

Hooked (25):
- `X.03jF#A0Q(X.06ym,X.0Kpg,X.0Knn,X.05uZ,X.0LsA,int,boolean)boolean`
- `X.05k3#GZz(long,long)void`
- `X.07L7#HQt(float)void`
- `X.07L7#<init>(android.content.Context,com.instagram.common.session.UserSession,X.04xJ,X.01Cv,X.0WAO)`
- `X.0J5m#HQt(float)void`
- `X.0J5m#<init>(android.content.Context,com.instagram.common.session.UserSession,X.04xJ,X.01Cv,X.0WAO)`
- `X.0JwB#HQt(float)void`
- `X.0JwB#<init>(android.content.Context,com.instagram.common.session.UserSession,X.0Kpg,X.0Ull,X.0JxH,kotlin.jvm.functions.Function1,boolean,boolean)`
- `X.0T0t#HQt(float)void`
- `X.0TUS#HQt(float)void`
- `X.0TUS#<init>(X.08h3,com.instagram.common.session.UserSession,X.01Cv,X.0NB0,java.lang.String)`
- `X.0U4H#HQt(float)void`
- `X.0U4H#<init>(android.content.Context,com.instagram.common.session.UserSession,X.0Kpg,java.lang.String)`
- `X.05o5#A08(X.05o5,float,float)void`
- `X.05o5#A02(X.05o5)void`
- `X.0HNo#A00(X.0AZh,long,boolean)boolean`
- `android.app.Activity#dispatchTouchEvent(android.view.MotionEvent)boolean`
- `android.widget.TextView#setText(java.lang.CharSequence,android.widget.TextView$BufferType)void`
- `android.text.StaticLayout$Builder#obtain(java.lang.CharSequence,int,int,android.text.TextPaint,int)android.text.StaticLayout$Builder`
- `android.text.BoringLayout#make(java.lang.CharSequence,android.text.TextPaint,int,android.text.Layout$Alignment,float,float,android.text.BoringLayout$Metrics,boolean)android.text.BoringLayout`
- `android.text.BoringLayout#make(java.lang.CharSequence,android.text.TextPaint,int,android.text.Layout$Alignment,float,float,android.text.BoringLayout$Metrics,boolean,android.text.TextUtils$TruncateAt,int)android.text.BoringLayout`
- `android.text.BoringLayout#make(java.lang.CharSequence,android.text.TextPaint,int,android.text.Layout$Alignment,android.text.BoringLayout$Metrics,boolean,android.text.TextUtils$TruncateAt,int,boolean)android.text.BoringLayout`
- `android.text.BoringLayout#replaceOrMake(java.lang.CharSequence,android.text.TextPaint,int,android.text.Layout$Alignment,float,float,android.text.BoringLayout$Metrics,boolean,android.text.TextUtils$TruncateAt,int)android.text.BoringLayout`
- `android.text.BoringLayout#replaceOrMake(java.lang.CharSequence,android.text.TextPaint,int,android.text.Layout$Alignment,android.text.BoringLayout$Metrics,boolean,android.text.TextUtils$TruncateAt,int,boolean)android.text.BoringLayout`
- `android.text.BoringLayout#replaceOrMake(java.lang.CharSequence,android.text.TextPaint,int,android.text.Layout$Alignment,float,float,android.text.BoringLayout$Metrics,boolean)android.text.BoringLayout`

Log:
```
   [PlaybackSpeedHook.installFeed:517] (Eclipse 2 | PlaybackSpeed): story/reel speed methods: 6
   [PlaybackSpeedHook.installFeed:518] (Eclipse 2 | PlaybackSpeed): ✅ feed player X.03jF.A0Q, started-cb X.05k3.GZz, setters 1
   [PlaybackSpeedHook.installHero:273] (Eclipse 2 | PlaybackSpeed): ✅ hero X.05o5.A08, prepare A02
   [PlaybackSpeedHook.installReelScrubber:777] (Eclipse 2 | PlaybackSpeed): ✅ reel scrubber gate X.0HNo.A00
   [PlaybackSpeedHook.installHoldSide:158] (Eclipse 2 | PlaybackSpeed): ✅ hold side tracking
```

## OK — HideNotesTrayHook

`new io.github.somilkhan.instaeclipse2.mods.ui.HideNotesTrayHook().install(dexKitBridge)` (214 ms)

Hooked (1):
- `X.0OL2#invoke(java.lang.Object,java.lang.Object,java.lang.Object)java.lang.Object`

Log:
```
   [HideNotesTrayHook.installTaggedTray:137] (Eclipse 2 | NotesTray): ℹ️ tagged tray: kotlin.Unit instance unavailable, returning null
   [HideNotesTrayHook.installTaggedTray:148] (Eclipse 2 | NotesTray): ✅ tagged tray X.0OL2.invoke
```

## PARTIAL — VoiceMessageDownloadHook

`new io.github.somilkhan.instaeclipse2.mods.media.VoiceMessageDownloadHook().install(dexKitBridge, hostClassLoader)` (783 ms)

Hooked (6):
- `X.02gm#<init>(com.instagram.common.session.UserSession)`
- `com.instagram.direct.messagethread.messageactions.model.MessageActionsViewModel#A01(android.content.Context,android.graphics.PointF,android.graphics.Rect,com.instagram.aistudio.logging.AiStudioLoggingData,com.instagram.common.session.UserSession,X.02Py,com.instagram.model.direct.messageid.MessageIdentifier,java.lang.Integer,java.lang.Integer,java.lang.Long,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.util.List,java.util.List,java.util.List,int,int,long,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean,boolean)com.instagram.direct.messagethread.messageactions.model.MessageActionsViewModel`
- `X.0GDm#A07(android.app.Activity,android.view.View,com.instagram.common.session.UserSession,X.0KyD,X.0Kh0,X.0Kh3,X.0KuC,X.0Kh4,X.0KvD,X.0KrU,X.0KvZ,X.0eaa,X.0KhD,X.0KhI,X.0Ki6,X.0KuD,X.0Kj5,X.0KjV,X.0Kk0,X.0KuF,X.0Kk1,X.0Kk5,X.0Kk6,X.0Kk8,X.0KSl,X.0KuG,X.0KkU,X.0KvF,X.0KuJ,X.0Kl3,X.0KsH,X.0Kl4,X.0KuL,X.0CXl,X.0BBk,X.02Pk,com.instagram.model.direct.DirectThreadKey,X.02Py,com.instagram.model.direct.messageid.MessageIdentifier,X.0Br0,X.03CE,X.03CE,X.03CE,X.03CE,X.03CE,X.0Bv1,X.0IJm,X.0IJm,X.0IJm,X.0IJm,X.0IJm,X.0IJm,X.0CBZ,X.03Bv,X.03Bv,X.0CJl,java.lang.String,java.lang.String,java.lang.String,java.util.List,kotlin.jvm.functions.Function0,int,long)void`
- `X.0puQ#A06(com.instagram.direct.messagethread.interaction.longpressaction.LongPressActionData,X.0puQ,java.lang.String)void`
- `X.0IPm#Dxd(X.0BBk,java.lang.String)void`
- `X.0jcf#Dxd(X.0BBk,java.lang.String)void`

Log:
```
   [IgModels.ensureUserCache:217] (Eclipse2|Models) ✅ UserCache = X.02gm
!! [VoiceMessageDownloadHook.install:421] (Eclipse2|VoiceDL) ⚠️ compose rows: java.lang.reflect.InvocationTargetException / java.lang.UnsupportedOperationException: hook-verify stub: Instagram code does not run on the host JVM
!! [VoiceMessageDownloadHook.install:423] (Eclipse2|VoiceDL) compose row hooks=0 (label field not found)
   [VoiceMessageDownloadHook.install:425] (Eclipse2|VoiceDL) ✅ lookups=0 factories=1 dispatchers=4 mapper=true message=X.02Pk
!! [VoiceMessageDownloadHook.install:436] (Eclipse2|VoiceDL) ⚠️ translate row unavailable: factories=1 labelField=false
   [BulkUnsend.install:143] (Eclipse2|BulkUnsend) ✅ unsend=X.03Rv.A0I ref=X.0J3p
```

## OK — EditHistoryHook

`new io.github.somilkhan.instaeclipse2.mods.ghost.EditHistoryHook().install(dexKitBridge, hostClassLoader)` (174 ms)

Hooked (2):
- `X.02Pk#A1C(com.instagram.common.session.UserSession,X.02Pk,X.02Id)void`
- `X.02Pk#A14()java.util.List`

Log:
```
   [EditHistoryHook.install:150] (Eclipse2|EditHistory) ✅ merge A1C, history getter A14
```

## NO-HOOK — JumpToFirstMessageHook

`new io.github.somilkhan.instaeclipse2.mods.ghost.JumpToFirstMessageHook().install()` (68 ms)

Log:
```
   [JumpToFirstMessageHook.install:166] (Eclipse2|JumpFirst) ✅ installed
```

## NO-HOOK — ReadReceiptChatHook

`new io.github.somilkhan.instaeclipse2.mods.ghost.ReadReceiptChatHook().install(hostClassLoader)` (58 ms)

Log:
```
   [ReadReceiptChatHook.install:51] (Eclipse2|ReadReceiptChat) ✅ installed
```

## OK — StoryViewerSearchHook

`new io.github.somilkhan.instaeclipse2.mods.ui.StoryViewerSearchHook().install(dexKitBridge, hostClassLoader)` (306 ms)

Hooked (1):
- `X.0Ss4#A08(java.util.List,boolean,boolean,boolean)void`

Log:
```
   [StoryViewerSearchHook.install:106] (Eclipse2|ViewerSearch) ✅ adapter X.0Ss4.A08 rebuild=none
```

## OK — CommentSearchHook

`new io.github.somilkhan.instaeclipse2.mods.misc.CommentSearchHook().install(dexKitBridge, hostClassLoader)` (667 ms)

Hooked (2):
- `com.instagram.comments.mvvm.viewmodel.CommentListViewModel#A07(X.0DBr,X.0DBp,X.0DBp,X.0DBt,X.0DFy,X.0DIy,X.0DJ1,X.0D4N,X.0DBe,X.0DHP,com.instagram.comments.mvvm.viewmodel.CommentListViewModel,X.0QNc,X.0DJL,X.0QNf,X.0QgY,boolean,boolean,boolean)X.1Oiu`
- `X.0W3c#onViewCreated(android.view.View,android.os.Bundle)void`

Log:
```
   [CommentSearchHook.install:176] (Eclipse2|CommentSearch) comment json: serializer=true factory=true
   [CommentSearchHook.install:209] (Eclipse2|CommentSearch) ✅ vm com.instagram.comments.mvvm.viewmodel.CommentListViewModel builders=1 fragments=1
```

## OK — ChatExportHook

`new io.github.somilkhan.instaeclipse2.mods.ghost.ChatExportHook().install(dexKitBridge, hostClassLoader)` (765 ms)

Hooked (1):
- `X.02If#<init>(com.instagram.common.session.UserSession,X.04rT,java.util.List)`

Log:
```
   [ChatExportHook.install:130] (Eclipse2|ChatExport) ✅ store X.02If messages=true serializer=true factory=X.02cl
```

## OK — FollowListExportHook

`new io.github.somilkhan.instaeclipse2.mods.misc.FollowListExportHook().install(dexKitBridge, hostClassLoader)` (447 ms)

Hooked (1):
- `X.0TvC#onViewCreated(android.view.View,android.os.Bundle)void`

Log:
```
   [FollowListExportHook.findPager:234] (Eclipse2|FollowExport) pager=X.0Ss9 loadMore=AJk
   [FollowListExportHook.install:108] (Eclipse2|FollowExport) ✅ X.0TvC fullName=false
```

## OK — LikeUndoHook

`new io.github.somilkhan.instaeclipse2.mods.misc.LikeUndoHook().install(dexKitBridge)` (299 ms)

Hooked (3):
- `X.0X1z#A03(android.content.Context,X.0LLy,com.instagram.common.session.UserSession,X.0Zbe,X.06ym,X.06wH,com.instagram.search.common.analytics.SearchContext,java.lang.Double,java.lang.Integer,java.lang.Integer,java.lang.Integer,java.lang.Integer,java.lang.Integer,java.lang.Long,java.lang.Long,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.util.Map,boolean)void`
- `android.view.View#performClick()boolean`
- `X.0X1z#A02(android.app.Activity,android.content.Context,X.01Xx,com.instagram.common.session.UserSession,X.0Zbe,X.06ym,X.06wH,X.09Ka,X.0Kpg,X.0nbm,com.instagram.search.common.analytics.SearchContext,X.0pA8,java.lang.Double,java.lang.Integer,java.lang.Long,java.lang.Long,java.lang.String,java.lang.String,java.lang.String,java.lang.String,int,int,int,int,boolean)void`

Log:
```
   [LikeUndoHook.install:145] (Eclipse 2 | LikeUndo): ✅ Hooked X.0X1z.A03
   [LikeUndoHook.hookLikeEntry:226] (Eclipse 2 | LikeUndo): like entry hooks=1
```

## OK — FollowConfirmHook

`new io.github.somilkhan.instaeclipse2.mods.misc.FollowConfirmHook().install(dexKitBridge)` (935 ms)

Hooked (3):
- `X.02Ku#A02(android.content.Context,X.04Z3,X.05uZ,com.instagram.search.common.analytics.SearchContext,X.0edT,X.02Ku,X.02gr,X.0AW4,java.lang.Boolean,java.lang.Boolean,java.lang.Integer,java.lang.Long,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,java.lang.String,org.json.JSONObject)void`
- `com.instagram.user.follow.mvvm.data.FollowUserDataSourceImpl#Ela(X.02fl,X.0PQy,X.0YPV,X.0AW4,X.0KtQ,kotlin.jvm.functions.Function0)java.lang.Object`
- `android.view.View#performClick()boolean`

Log:
```
   [FollowConfirmHook.hookDataSource:257] (Eclipse 2 | FollowConfirm): ✅ profile follow: Ela
   [FollowConfirmHook.resolveStatusEvent:452] (Eclipse 2 | FollowConfirm): status event X.05fu on X.04sp
   [FollowConfirmHook.install:173] (Eclipse 2 | FollowConfirm): ✅ Hooked X.02Ku.A02, undo A0L, no reset, no status
```

## OK — ProfileMenuHook

`new io.github.somilkhan.instaeclipse2.mods.ui.ProfileMenuHook().install(dexKitBridge, hostClassLoader)` (210 ms)

Hooked (3):
- `com.instagram.profile.actionbar.ProfileActionBar#A00(com.instagram.common.session.UserSession,android.app.Activity,X.0Btj,X.0Bza,android.content.Context,kotlin.jvm.functions.Function1)void`
- `X.0MHs#emit(java.lang.Object,X.0KtQ)java.lang.Object`
- `com.instagram.profile.fragment.UserDetailFragment#A0g(com.instagram.profile.fragment.UserDetailFragment,java.lang.Integer,java.lang.Integer)void`

Log:
```
   [ProfileMenuHook.hookProfileBar:199] (Eclipse2|ProfileMenu) ✅ bar binder=A00 callers=2
   [ProfileMenuHook.install:85] (Eclipse2|ProfileMenu) ✅ installed, bio getter=none, flags tools=true analyzer=true, barHooked=true
```

## OK — PostCountSpoof

`io.github.somilkhan.instaeclipse2.mods.feed.PostCountSpoof.install(dexKitBridge, hostClassLoader)` (2278 ms)

Hooked (7):
- `X.06ym#BuA(int)java.lang.Object`
- `android.view.View#setContentDescription(java.lang.CharSequence)void`
- `android.widget.TextView#setText(int,android.widget.TextView$BufferType)void`
- `android.widget.TextView#setText(int)void`
- `android.widget.TextView#setText(java.lang.CharSequence,android.widget.TextView$BufferType)void`
- `android.widget.TextView#setText(java.lang.CharSequence)void`
- `android.widget.TextView#setText(char[],int,int)void`

Log:
```
   [PostCountSpoof.install:172] (Eclipse2|PostCounts) ✅ getters=4 likes=none comments=none reposts=none shares=none accessor=BuA covers=4
```

## OK — ProfileSpoofHook

`new io.github.somilkhan.instaeclipse2.mods.ui.ProfileSpoofHook().install(dexKitBridge, hostClassLoader)` (1117 ms)

Hooked (9):
- `androidx.fragment.app.Fragment#performResume()void`
- `android.widget.TextView#setText(int,android.widget.TextView$BufferType)void`
- `android.widget.TextView#setText(int)void`
- `android.widget.TextView#setText(java.lang.CharSequence,android.widget.TextView$BufferType)void`
- `android.widget.TextView#setText(java.lang.CharSequence)void`
- `android.widget.TextView#setText(char[],int,int)void`
- `android.widget.ImageView#setImageDrawable(android.graphics.drawable.Drawable)void`
- `android.widget.ImageView#setImageBitmap(android.graphics.Bitmap)void`
- `X.02gr#BuA(int)java.lang.Object`

Log:
```
   [ProfileSpoofHook.install:99] (Eclipse2|ProfileSpoof) ✅ getters hooked=4, hashed accessor=BuA covers=4, account tracking=true
```

## OK — ShareSheetCleanupHook

`new io.github.somilkhan.instaeclipse2.mods.ui.ShareSheetCleanupHook().install(hostClassLoader)` (96 ms)

Hooked (2):
- `instagram.features.direct.fragment.sharesheet.DirectShareSheetFragment#onViewCreated(android.view.View,android.os.Bundle)void`
- `android.view.LayoutInflater#inflate(int,android.view.ViewGroup,boolean)android.view.View`

Log:
```
   [ShareSheetCleanupHook.install:99] (Eclipse2|ShareSheet) ✅ installed (2 hooks)
```

## NO-HOOK — ExternalBrowserHook

`new io.github.somilkhan.instaeclipse2.mods.misc.ExternalBrowserHook().install()` (65 ms)

Log:
```
   [ExternalBrowserHook.install:44] (Eclipse2|ExtBrowser) ✅ hooked execStartActivity x0
```

## OK — DisableStoryFlippingHook

`new DisableStoryFlippingHook().handleStoryFlippingDisable(dexKitBridge)` (217 ms)

Hooked (1):
- `instagram.features.stories.fragment.ReelViewerFragment#A1c(com.instagram.model.reels.ReelItem)void`

Log:
```
   [DisableStoryFlippingHook.findAndHookMethod:105] (Eclipse 2 | StoryFlipping): ✅ Hooked (dynamic check): instagram.features.stories.fragment.ReelViewerFragment.A1c
```

## OK — StoryMentionHook

`new StoryMentionHook().install(dexKitBridge, lpparam.classLoader)` (601 ms)

Hooked (11):
- `X.0lw7#A12(X.04xJ,X.0lw7,X.0CfH,boolean)java.lang.CharSequence[]`
- `X.0lw7#A13(X.0lw7)java.lang.CharSequence[]`
- `X.0lw7#A14(X.0lw7,boolean)java.lang.CharSequence[]`
- `X.0kyT#A01(android.content.Context,X.0kyT)void`
- `X.0kyT#A03(X.0kyT,java.lang.CharSequence)void`
- `X.0lw7#A0D(android.content.Context,X.0fBB,com.instagram.model.reels.ReelItem,X.0lw7,X.04W9)void`
- `X.0lw7#A0F(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0paW,X.0paX,X.0Qid,X.0paa,X.0pag,X.0lw7,X.04WX,X.04W7,X.0504,X.04WQ,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0H(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0Qid,X.0pag,X.0lw7,X.04Z0,X.04W7,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0I(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0Qid,X.0pha,X.0pab,X.0lw7,X.0504,X.04Z4,X.04W9,X.0503,java.lang.CharSequence)void`
- `X.0lw7#A0h(java.util.List)void`
- `X.0lw7#A15(android.content.Context,android.content.DialogInterface$OnDismissListener,android.view.View,X.0LLy,X.0nbu,X.0Qid,X.0pha,X.0pab,X.0pac,X.0504,X.04Z4,X.04W9,X.0503,X.0502)void`

Log:
```
   [StoryMentionHook.resolveMentionPipeline:118] (Eclipse2|Mention) ✅ reel_mentions via hashed accessor
   [StoryMentionHook.resolveMentionPipeline:164] (Eclipse2|Mention) ✅ pipeline resolved: hash(reel_mentions) -> A0G
   [StoryMentionHook.installButtonHook:244] (Eclipse2|Mention) ✅ button hook installed on 3 builder(s)
   [StoryMentionHook.installClickHook:299] (Eclipse2|Mention) ✅ click hook installed
```

## OK — StoryLinksHook

`new io.github.somilkhan.instaeclipse2.mods.misc.StoryLinksHook().install(dexKitBridge, lpparam.classLoader)` (159 ms)

Hooked (11):
- `X.0lw7#A12(X.04xJ,X.0lw7,X.0CfH,boolean)java.lang.CharSequence[]`
- `X.0lw7#A13(X.0lw7)java.lang.CharSequence[]`
- `X.0lw7#A14(X.0lw7,boolean)java.lang.CharSequence[]`
- `X.0kyT#A01(android.content.Context,X.0kyT)void`
- `X.0kyT#A03(X.0kyT,java.lang.CharSequence)void`
- `X.0lw7#A0D(android.content.Context,X.0fBB,com.instagram.model.reels.ReelItem,X.0lw7,X.04W9)void`
- `X.0lw7#A0F(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0paW,X.0paX,X.0Qid,X.0paa,X.0pag,X.0lw7,X.04WX,X.04W7,X.0504,X.04WQ,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0H(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0Qid,X.0pag,X.0lw7,X.04Z0,X.04W7,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0I(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0Qid,X.0pha,X.0pab,X.0lw7,X.0504,X.04Z4,X.04W9,X.0503,java.lang.CharSequence)void`
- `X.0lw7#A0h(java.util.List)void`
- `X.0lw7#A15(android.content.Context,android.content.DialogInterface$OnDismissListener,android.view.View,X.0LLy,X.0nbu,X.0Qid,X.0pha,X.0pab,X.0pac,X.0504,X.04Z4,X.04W9,X.0503,X.0502)void`

Log:
```
   [StoryLinksHook.install:71] (Eclipse2|StoryLinks) ✅ link stickers via hashed accessor
   [StoryLinksHook.installButtonHook:156] (Eclipse2|StoryLinks) ✅ button hook on 3 builder(s)
   [StoryLinksHook.installClickHook:202] (Eclipse2|StoryLinks) ✅ click hook installed
```

## OK — StoryInfoHook

`new io.github.somilkhan.instaeclipse2.mods.misc.StoryInfoHook().install(dexKitBridge, lpparam.classLoader)` (1360 ms)

Hooked (11):
- `X.0lw7#A12(X.04xJ,X.0lw7,X.0CfH,boolean)java.lang.CharSequence[]`
- `X.0lw7#A13(X.0lw7)java.lang.CharSequence[]`
- `X.0lw7#A14(X.0lw7,boolean)java.lang.CharSequence[]`
- `X.0kyT#A01(android.content.Context,X.0kyT)void`
- `X.0kyT#A03(X.0kyT,java.lang.CharSequence)void`
- `X.0lw7#A0D(android.content.Context,X.0fBB,com.instagram.model.reels.ReelItem,X.0lw7,X.04W9)void`
- `X.0lw7#A0F(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0paW,X.0paX,X.0Qid,X.0paa,X.0pag,X.0lw7,X.04WX,X.04W7,X.0504,X.04WQ,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0H(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0Qid,X.0pag,X.0lw7,X.04Z0,X.04W7,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0I(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0Qid,X.0pha,X.0pab,X.0lw7,X.0504,X.04Z4,X.04W9,X.0503,java.lang.CharSequence)void`
- `X.0lw7#A0h(java.util.List)void`
- `X.0lw7#A15(android.content.Context,android.content.DialogInterface$OnDismissListener,android.view.View,X.0LLy,X.0nbu,X.0Qid,X.0pha,X.0pab,X.0pac,X.0504,X.04Z4,X.04W9,X.0503,X.0502)void`

Log:
```
   [StoryInfoHook.install:89] (Eclipse2|StoryInfo) ✅ Media fields via hashed accessor
   [StoryInfoHook.installButtonHook:189] (Eclipse2|StoryInfo) ✅ button hook on 3 builder(s)
   [StoryInfoHook.installClickHook:242] (Eclipse2|StoryInfo) ✅ click hook installed
```

## OK — CommentCopyHook

`new CommentCopyHook().install(dexKitBridge, lpparam.classLoader)` (246 ms)

Hooked (10):
- `X.0W3c#onViewCreated(android.view.View,android.os.Bundle)void`
- `X.09A4#C1F()com.instagram.api.schemas.CommentGiphyMediaInfoIntf`
- `X.09O2#C1F()com.instagram.api.schemas.CommentGiphyMediaInfoIntf`
- `com.instagram.api.schemas.GIFNoteResponseInfoImpl#C0t()com.instagram.api.schemas.CommentGiphyMediaInfoIntf`
- `com.instagram.api.schemas.ImmutablePandoGIFNoteResponseInfo#C0t()com.instagram.api.schemas.CommentGiphyMediaInfoIntf`
- `com.instagram.api.schemas.ImmutablePandoMediaNoteResponseInfo#C0v()com.instagram.api.schemas.CommentGiphyMediaInfoIntf`
- `com.instagram.api.schemas.MediaNoteResponseInfoImpl#C0v()com.instagram.api.schemas.CommentGiphyMediaInfoIntf`
- `android.app.Activity#onResume()void`
- `android.app.Activity#onDestroy()void`
- `com.instagram.comments.mvvm.viewmodel.CommentListViewModel#GFO(java.lang.String,java.lang.String,float,boolean)void`

Log:
```
   [CommentMedia.trackGiphyAccessors:309] (Eclipse2|CommentMedia) GIF accessors: 9 found, 6 hooked
   [CommentCopyHook.findAndHookNew:236] (Eclipse 2 | CopyComment): ✅ Hooked com.instagram.comments.mvvm.viewmodel.CommentListViewModel.GFO (resolver=X.0DNQ.A01)
```

## OK — CommentGifFavoritesHook

`new io.github.somilkhan.instaeclipse2.mods.misc.CommentGifFavoritesHook().install(dexKitBridge, lpparam.classLoader)` (62 ms)

Hooked (2):
- `io.github.somilkhan.instaeclipse2.mods.misc.CommentCopyHook#showCopyPopup(android.content.Context,java.lang.String,java.util.List,java.lang.String,java.lang.String[])void`
- `io.github.somilkhan.instaeclipse2.utils.dialog.IeDialog#choices(java.lang.CharSequence[],int,java.util.function.IntConsumer)io.github.somilkhan.instaeclipse2.utils.dialog.IeDialog`

## OK — CommentPhotoZoomHook

`new io.github.somilkhan.instaeclipse2.mods.misc.CommentPhotoZoomHook().install(dexKitBridge, hostClassLoader)` (625 ms)

Hooked (1):
- `X.0cmX#A01(android.app.Activity,X.0VL1,X.0LLy,com.instagram.common.session.UserSession,com.instagram.common.typedurl.ImageUrl,kotlin.jvm.functions.Function0,kotlin.jvm.functions.Function0,kotlin.jvm.functions.Function0,kotlin.jvm.functions.Function0,boolean)void`

Log:
```
   [CommentPhotoZoomHook.install:97] (Eclipse2|CommentZoom) ✅ hook installed on X.0cmX.A01 (image arg 4)
```

## OK — CaptionCopyContextMenuHook

`new CaptionCopyContextMenuHook().install(dexKitBridge, lpparam.classLoader)` (1067 ms)

Hooked (10):
- `android.app.Activity#onResume()void`
- `android.app.Activity#onDestroy()void`
- `X.0kzD#A00(X.001J,com.instagram.feed.media.mediaoption.MediaOption$Option,X.0kzD,X.0cJW,java.lang.CharSequence,java.util.ArrayList,boolean)void`
- `X.0BsQ#A0f(com.instagram.feed.media.mediaoption.MediaOption$Option)void`
- `X.0lKn#A0A(com.instagram.feed.media.mediaoption.MediaOption$Option)void`
- `X.0kEN#A01(boolean)java.util.List`
- `X.0BqL#A07(X.05t1,X.0Nip)java.util.ArrayList`
- `X.0Bsk#A01(com.instagram.common.session.UserSession,com.instagram.feed.media.mediaoption.MediaOption$Option,boolean)int`
- `X.0fBB#A00(android.content.Context,android.view.View$OnClickListener,android.view.View$OnClickListener,X.0cex,X.0cfq,java.lang.Integer,java.lang.String,java.lang.String,java.lang.String,float,boolean)void`
- `X.0fBB#A01(android.content.Context,android.view.View$OnClickListener,android.view.View$OnClickListener,java.lang.String,java.lang.String,float,int,int,boolean,boolean,boolean,boolean,boolean)void`

Log:
```
   [CaptionCopyContextMenuHook.resolveCaptionGetter:234] (Eclipse2|Caption) ✅ caption via hashed accessor
   [CaptionCopyContextMenuHook.installAddButtonHook:526] (Eclipse2|Caption) ✅ Caption copy menu hook installed
   [CaptionCopyContextMenuHook.installReelLabelOverrideHook:794] (Eclipse2|Caption) ✅ reel label override on X.0fBB.A00
   [CaptionCopyContextMenuHook.installReelLabelOverrideHook:794] (Eclipse2|Caption) ✅ reel label override on X.0fBB.A01
```

## OK — DisableDoubleTapLikeHook

`new DisableDoubleTapLikeHook().install(dexKitBridge, lpparam.classLoader)` (1154 ms)

Hooked (45):
- `X.0Jho#A01(android.app.Activity,X.01Xx,com.instagram.common.session.UserSession,X.06ym,X.06wH,X.0Kpg,com.instagram.search.common.analytics.SearchContext,X.0pA8,java.lang.Double,java.lang.Integer,java.lang.Long,java.lang.String,java.lang.String,int,int,int,boolean)void`
- `X.0X1z#A02(android.app.Activity,android.content.Context,X.01Xx,com.instagram.common.session.UserSession,X.0Zbe,X.06ym,X.06wH,X.09Ka,X.0Kpg,X.0nbm,com.instagram.search.common.analytics.SearchContext,X.0pA8,java.lang.Double,java.lang.Integer,java.lang.Long,java.lang.Long,java.lang.String,java.lang.String,java.lang.String,java.lang.String,int,int,int,int,boolean)void`
- `X.0LXl#invoke(java.lang.Object,java.lang.Object,java.lang.Object,java.lang.Object)java.lang.Object`
- `X.01Kf#onDoubleTap(android.view.MotionEvent)boolean`
- `X.01kC#onDoubleTap(android.view.MotionEvent)boolean`
- `X.01rC#onDoubleTap(android.view.MotionEvent)boolean`
- `X.03Eu#onDoubleTap(android.view.MotionEvent)boolean`
- `X.07Pq#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0DOM#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0F9c#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0Gk6#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0H8H#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0J8f#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0J95#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0KDL#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0KDN#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0KDi#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0LNI#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0LO1#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0LWu#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0OCH#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0QGO#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0QGo#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0QH3#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0QHL#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0QHO#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0TQ5#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0Tv6#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0UFY#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0UG3#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0Ur8#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0VsE#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0W2t#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0Y5v#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0Y7v#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0Z4s#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0c5w#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0c63#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0c65#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0dR3#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0dR4#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0dR5#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0hdg#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0l0u#onDoubleTap(android.view.MotionEvent)boolean`
- `com.instagram.ui.widget.interactive.InteractiveDrawableContainer#onDoubleTap(android.view.MotionEvent)boolean`

Log:
```
   [DisableDoubleTapLikeHook.findAndHook:196] (Eclipse 2 | DoubleTapLike): Feed hooked on X.0Jho.A01
   [DisableDoubleTapLikeHook.findAndHook:196] (Eclipse 2 | DoubleTapLike): Feed hooked on X.0X1z.A02
   [DisableDoubleTapLikeHook.findAndHook:218] (Eclipse 2 | DoubleTapLike): Reels like action hooked on X.0LXl.invoke
   [DisableDoubleTapLikeHook.findAndHook:240] (Eclipse 2 | DoubleTapLike): Feed gesture callbacks hooked: 42
```

## OK — DoubleTapExtrasHook

`new io.github.somilkhan.instaeclipse2.mods.misc.DoubleTapExtrasHook().install(dexKitBridge, lpparam.classLoader)` (290 ms)

Hooked (6):
- `X.0QH3#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0QHL#onDoubleTap(android.view.MotionEvent)boolean`
- `X.0IBF#Fm9(X.02Py,com.instagram.model.direct.messageid.MessageIdentifier,java.lang.String,java.lang.String,java.util.List,boolean)void`
- `X.0Qob#Fm9(X.02Py,com.instagram.model.direct.messageid.MessageIdentifier,java.lang.String,java.lang.String,java.util.List,boolean)void`
- `X.0iux#FKe()void`
- `X.09VJ#A00(X.0KhI,X.02Py,X.02od,java.lang.String,java.lang.String,java.util.List,boolean)void`

Log:
```
   [DoubleTapExtrasHook.install:102] (Eclipse 2 | DoubleTapLike): ✅ comments 2, DM senders 3, DM double-tap 1
```

## OK — FeedPhotoZoomHook

`new FeedPhotoZoomHook().install(lpparam.classLoader)` (68 ms)

Hooked (1):
- `com.instagram.common.ui.widget.imageview.IgProgressImageView#onAttachedToWindow()void`

Log:
```
   [FeedPhotoZoomHook.install:100] (Eclipse2|PhotoZoom) ✅ hook installed on com.instagram.common.ui.widget.imageview.IgProgressImageView
```

## FAIL — LocationSpoofHook

`new LocationSpoofHook().install(lpparam.classLoader)` (67 ms)

Log:
```
!! [LocationSpoofHook.install:56] (Eclipse 2 | SpoofLocation): ❌ Install failed: Cannot invoke "android.os.Parcelable$Creator.getClass()" because "android.location.Location.CREATOR" is null
```

## OK — IgThemeHook

`new IgThemeHook().install(hostClassLoader)` (129 ms)

Hooked (21):
- `android.content.res.Resources$Theme#resolveAttribute(int,android.util.TypedValue,boolean)boolean`
- `android.content.res.Resources#getColor(int,android.content.res.Resources$Theme)int`
- `android.content.res.Resources#getColor(int)int`
- `android.content.Context#getColor(int)int`
- `android.content.res.TypedArray#getColor(int,int)int`
- `androidx.compose.ui.platform.AndroidComposeView#dispatchDraw(android.graphics.Canvas)void`
- `android.graphics.Paint#setColor(int)void`
- `android.content.res.TypedArray#getColorStateList(int)android.content.res.ColorStateList`
- `android.content.res.Resources#getColorStateList(int,android.content.res.Resources$Theme)android.content.res.ColorStateList`
- `android.content.res.Resources#getColorStateList(int)android.content.res.ColorStateList`
- `android.content.res.ColorStateList#valueOf(int)android.content.res.ColorStateList`
- `android.graphics.drawable.ColorDrawable#setColor(int)void`
- `android.graphics.drawable.ColorDrawable#<init>(int)`
- `android.graphics.drawable.ColorDrawable#<init>()`
- `android.graphics.drawable.ColorDrawable#<init>(int)`
- `android.graphics.drawable.ColorDrawable#draw(android.graphics.Canvas)void`
- `android.graphics.drawable.GradientDrawable#setColor(int)void`
- `android.graphics.drawable.GradientDrawable#setColor(android.content.res.ColorStateList)void`
- `android.graphics.PorterDuffColorFilter#<init>(int,android.graphics.PorterDuff$Mode)`
- `android.app.Activity#onResume()void`
- `android.app.Activity#onCreate(android.os.Bundle)void`

Log:
```
   [IgThemeColorSourceHooks.install:57] (Eclipse 2 | Theme): color-source hooks installed=12
   [IgThemeHook.installLocked:83] (Eclipse 2 | Theme): hooks installed enabled=true
```

## OK — ForceReelQualityHook

`new ForceReelQualityHook().install(dexKitBridge, lpparam.classLoader)` (122 ms)

Hooked (11):
- `X.06ym#BOA(int)com.google.common.collect.ImmutableList`
- `X.06ym#Ci1(int)com.google.common.collect.ImmutableList`
- `X.06ym#Ci3(int)com.google.common.collect.ImmutableList`
- `X.06ym#Ci4(int)com.google.common.collect.ImmutableList`
- `X.06ym#Ci5(int)com.google.common.collect.ImmutableList`
- `X.06ym#Ci6(int)com.google.common.collect.ImmutableList`
- `X.06ym#D6Z(int)com.google.common.collect.ImmutableList`
- `X.06ym#D6a(int)com.google.common.collect.ImmutableList`
- `X.06ym#D6c(int)com.google.common.collect.ImmutableList`
- `X.06ym#D6e(int)com.google.common.collect.ImmutableList`
- `X.06ym#D6f(int)com.google.common.collect.ImmutableList`

Log:
```
   [ForceReelQualityHook.installHashed:205] (Eclipse 2 | ForceReelQuality): ✅ Hooked X.06ym list accessors x11 [video_versions hash] (height=C60)
```

## OK — MaxUploadQualityHook

`new io.github.somilkhan.instaeclipse2.mods.media.MaxUploadQualityHook().install(dexKitBridge, lpparam.classLoader)` (357 ms)

Hooked (1):
- `X.037W#A00(X.02od)boolean`

Log:
```
   [MaxUploadQualityHook.install:84] (Eclipse2|MaxUploadQuality) ✅ hooked 1 method(s)
```

## PARTIAL — HdrUploadsHook

`new io.github.somilkhan.instaeclipse2.mods.media.HdrUploadsHook().install(dexKitBridge, lpparam.classLoader)` (163 ms)

Hooked (1):
- `X.0cjR#A00(com.instagram.common.session.UserSession)boolean`

Log:
```
   [HdrUploadsHook.installUltraHdrGate:138] (Eclipse 2 | HdrUploads): ✅ Ultra HDR gate hooked
!! [HdrUploadsHook.installColorGainmapFlag:178] (Eclipse 2 | HdrUploads): ⚠️ color gain map flag not found
   [HdrUploadsHook.install:96] (Eclipse 2 | HdrUploads): ✅ 1 HDR upload hook(s) installed
```

## OK — DisableVideoAutoPlayHook

`new DisableVideoAutoPlayHook().handleAutoPlayDisable(dexKitBridge)` (489 ms)

Hooked (8):
- `android.content.res.Resources#getDrawable(int)android.graphics.drawable.Drawable`
- `android.content.res.Resources#getDrawable(int,android.content.res.Resources$Theme)android.graphics.drawable.Drawable`
- `android.content.res.Resources#getDrawableForDensity(int,int)android.graphics.drawable.Drawable`
- `android.content.res.Resources#getDrawableForDensity(int,int,android.content.res.Resources$Theme)android.graphics.drawable.Drawable`
- `android.widget.ImageView#setImageResource(int)void`
- `android.widget.ImageView#setImageDrawable(android.graphics.drawable.Drawable)void`
- `android.view.View#performClick()boolean`
- `android.view.View#callOnClick()boolean`

Log:
```
   [DisableVideoAutoPlayHook.hookManualPlayOverlayLifecycle:135] (Eclipse 2 | AutoPlayDisable): Hooked manual play overlay lifecycle.
   [DisableVideoAutoPlayHook.findAndHookDynamicMethod:96] (Eclipse 2 | AutoPlayDisable): autoplay toggle anchor unavailable in this build; overlay hooks remain active.
```

## OK — BuildExpiredPopupHook

`new BuildExpiredPopupHook().install(dexKitBridge, lpparam.classLoader)` (265 ms)

Hooked (2):
- `X.01wN#A03(androidx.fragment.app.FragmentActivity,X.0Qmv)void`
- `X.01wN#A05()boolean`

Log:
```
   [BuildExpiredPopupHook.hookShowPopup:140] (Eclipse2|BuildExpired) ✅ hooked show-popup → X.01wN.A03
   [BuildExpiredPopupHook.install:114] (Eclipse2|BuildExpired) ✅ hooked snooze-check → X.01wN.A05
```

## NO-HOOK — FeedVideoDownloadHook

`new FeedVideoDownloadHook().install(lpparam.classLoader)` (99 ms)

Log:
```
   [FeedVideoDownloadHook.install:192] (Eclipse2|DL) media model: mutable=false liveTree=false listCandidates=0
```

## OK — FeedVideoDownloadHook

`FeedVideoDownloadHook.installVideoUrlCaptureHook(dexKitBridge, lpparam.classLoader)` (1972 ms)

Hooked (2):
- `com.instagram.api.schemas.ImmutablePandoVideoVersion#getUrl()java.lang.String`
- `com.instagram.api.schemas.VideoVersion#getUrl()java.lang.String`

Log:
```
   [SelectedMediaAdapter.install:114] (Eclipse2|MediaAdapter) resolved properties=4 manifest=false direct=false story=true hashed=true searched=18 absent=[video_dash_manifest, video_versions, image_versions2, carousel_media, user, has_audio, media_type, original_media_type, is_story_image_with_music, username, frame_rate, codecs, bitrate] in 1266 ms
   [FeedVideoDownloadHook.discoverDynamicMediaModel:1315] (Eclipse2|DL|DexKit) dynamic media dict=X.08sd
   [FeedVideoDownloadHook.resolveVideoVersionsGetters:1371] (Eclipse2|DL|DexKit) video_versions getters=0
   [FeedVideoDownloadHook.resolveCarouselGetter:1416] (Eclipse2|DL|DexKit) carousel getter=hash(carousel_media)
   [FeedVideoDownloadHook.resolveDashManifestGetter:1489] (Eclipse2|DL|DexKit) dash manifest getter=hash(video_dash_manifest)
   [FeedVideoDownloadHook.resolveHasAudioGetter:1443] (Eclipse2|DL|DexKit) has_audio getter=hash(has_audio)
   [FeedVideoDownloadHook.resolveIsVideoMethod:1878] (Eclipse2|DL|DexKit) isVideo: no Media ()Z getter (458+ layout), using hash(video_versions) presence
   [FeedVideoDownloadHook.installVideoUrlCaptureHook:1241] (Eclipse2|DL|DexKit) VideoVersionIntf implementors found: 2
   [FeedVideoDownloadHook.installVideoUrlCaptureHook:1257] (Eclipse2|DL|DexKit) ✅ Hooked getUrl() on com.instagram.api.schemas.ImmutablePandoVideoVersion
   [FeedVideoDownloadHook.installVideoUrlCaptureHook:1257] (Eclipse2|DL|DexKit) ✅ Hooked getUrl() on com.instagram.api.schemas.VideoVersion
   [FeedVideoDownloadHook.resolveUsernameGetter:1925] (Eclipse2|DL|Username) userClass=X.02gr
   [FeedVideoDownloadHook.resolveUsernameGetter:1970] (Eclipse2|DL|Username) ✅ username via hashed accessor on X.02gr
   [FeedVideoDownloadHook.resolveMediaAuthorGetter:2016] (Eclipse2|DL|Username) ✅ media author via hash(user)
   [FeedVideoDownloadHook.resolveDictUserGetter:2094] (Eclipse2|DL|Username) dictUserGetter: not needed (458+ layout), using hash(user)
```

## NO-HOOK — MediaInfo

`io.github.somilkhan.instaeclipse2.mods.media.MediaInfo.preResolveGetters()` (90 ms)

## OK — PostDownloadContextMenuHook

`new PostDownloadContextMenuHook().install(dexKitBridge, lpparam.classLoader)` (164 ms)

Hooked (4):
- `X.0kzD#A00(X.001J,com.instagram.feed.media.mediaoption.MediaOption$Option,X.0kzD,X.0cJW,java.lang.CharSequence,java.util.ArrayList,boolean)void`
- `X.0BsQ#A0f(com.instagram.feed.media.mediaoption.MediaOption$Option)void`
- `X.0lKn#A0A(com.instagram.feed.media.mediaoption.MediaOption$Option)void`
- `X.0kEN#A01(boolean)java.util.List`

Log:
```
   [PostDownloadContextMenuHook.installAddButtonHook:362] (Eclipse2|Post) ✅ Post menu inject hook installed
   [PostDownloadContextMenuHook.resolveReelClickDispatcher:411] (Eclipse2|Post) selected Reel dispatcher bound=false
   [PostDownloadContextMenuHook.installAllowlistPatchHook:570] (Eclipse2|Post) ✅ Allowlist patch hooked: X.0kEN.A01
```

## OK — InstantSaveHook

`new io.github.somilkhan.instaeclipse2.mods.media.InstantSaveHook().install(lpparam.classLoader)` (120 ms)

Hooked (2):
- `com.instagram.quicksnap.viewer.compose.QuickSnapMediaViewerScreenKt$QuickSnapMediaViewerScreen$40$1$1$20$1#<init>(androidx.compose.runtime.MutableState,androidx.compose.runtime.MutableState,androidx.compose.runtime.MutableState,X.0eVJ,com.instagram.common.session.UserSession,com.instagram.compose.ui.emitter.AnimatedParticleEffectState,X.07WC,java.util.List,java.util.List,X.0KtQ,int,boolean)`
- `com.instagram.quicksnap.viewer.compose.PointerTouchKt$handleTapAndLongPressWithRelease$2$1$1$1#<init>(X.0E9T,X.0E9T,X.0E9T,X.0KtQ,kotlin.jvm.functions.Function1,kotlin.jvm.functions.Function1,float)`

Log:
```
   [InstantSaveHook.cacheCurrentInstant:89] (Eclipse2|InstantSave) ✅ viewer cache hooked: com.instagram.quicksnap.viewer.compose.QuickSnapMediaViewerScreenKt$QuickSnapMediaViewerScreen$40$1$1$20$1
   [InstantSaveHook.wrapLongPress:195] (Eclipse2|InstantSave) ✅ long-press hooked
```

## OK — InstantUploadHook

`new io.github.somilkhan.instaeclipse2.mods.media.InstantUploadHook().install(lpparam.classLoader)` (87 ms)

Hooked (10):
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1Z(android.content.Context,android.graphics.Bitmap,X.003K,X.0Tp7,X.0oh1,X.0mxW,java.lang.Long,java.lang.String,java.lang.String,X.0KtQ,X.02pn,X.0phr,float,long,boolean)java.lang.Object`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A08()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1X()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1b()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1c()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1d()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1e()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1f()void`
- `com.instagram.quicksnap.camera.domain.QuickSnapCameraViewModel#A1g()void`
- `android.app.Activity#onActivityResult(int,int,android.content.Intent)void`

Log:
```
   [InstantUploadHook.hookSwap:118] (Eclipse2|InstantUpload) ✅ capture handler hooked
   [InstantUploadHook.hookCameraOpen:239] (Eclipse2|InstantUpload) ✅ camera-open hooked (8 VM methods)
   [InstantUploadHook.hookPickerResult:686] (Eclipse2|InstantUpload) ✅ picker-result hooked
```

## OK — GhostEphemeralKeepHook

`new GhostEphemeralKeepHook().install(dexKitBridge, lpparam.classLoader)` (364 ms)

Hooked (7):
- `X.02If#A0b(boolean)boolean`
- `X.02If#A0Z()boolean`
- `X.06ef#H5E(X.02vv,X.0Vwl,X.02Y8)void`
- `X.02Pl#unsafeParseFromJson(X.02X8)java.lang.Object`
- `X.02oO#unsafeParseFromJson(X.02X8)java.lang.Object`
- `X.02Pl#parseFromJsonParser(X.02X8)java.lang.Object`
- `X.02oO#parseFromJsonParser(X.02X8)java.lang.Object`

Log:
```
   [GhostEphemeralKeepHook.hookVanishLocalDelete:113] (Eclipse2|Ephemeral) ✅ local purge hook → X.02If.A0b
   [GhostEphemeralKeepHook.hookVanishLocalDelete:113] (Eclipse2|Ephemeral) ✅ local purge hook → X.02If.A0Z
   [GhostEphemeralKeepHook.hookServerPing:188] (Eclipse2|Ephemeral) ✅ server-ping hook → X.06ef.H5E
   [GhostEphemeralKeepHook.hookExpiryParser:254] (Eclipse2|Ephemeral) ✅ expiry-parser hook → X.02Pl.unsafeParseFromJson
   [GhostEphemeralKeepHook.hookExpiryParser:254] (Eclipse2|Ephemeral) ✅ expiry-parser hook → X.02oO.unsafeParseFromJson
   [GhostEphemeralKeepHook.hookExpiryParser:254] (Eclipse2|Ephemeral) ✅ expiry-parser hook → X.02Pl.parseFromJsonParser
   [GhostEphemeralKeepHook.hookExpiryParser:254] (Eclipse2|Ephemeral) ✅ expiry-parser hook → X.02oO.parseFromJsonParser
```

## OK — GhostPermanentViewHook

`new GhostPermanentViewHook().install(dexKitBridge, lpparam.classLoader)` (186 ms)

Hooked (1):
- `X.01Yu#unsafeParseFromJson(X.02X8)java.lang.Object`

Log:
```
   [GhostPermanentViewHook.install:99] (Eclipse2|ViewOnceMedia) ✅ hooking X.01Yu.unsafeParseFromJson
   [GhostPermanentViewHook.install:106] (Eclipse2|ViewOnceMedia) ✅ hooked
```

## OK — ViewOnceBadgeHook

`new ViewOnceBadgeHook().install(dexKitBridge, lpparam.classLoader)` (92 ms)

Hooked (1):
- `X.0AUL#<init>(X.05ZE,X.0FBu,X.0Ci1,com.instagram.direct.thread.analytics.DirectThreadAnalyticsParams,com.instagram.direct.wellbeing.harmfulcontent.ondevicenudity.view.data.PrivacyMediaOverlayViewModel,X.0BgQ,java.lang.String,java.lang.String,boolean,boolean,boolean,boolean)`

Log:
```
   [ViewOnceBadgeHook.install:76] (Eclipse2|VOBadge) ✅ hooked X.0AUL.<init>
```

## OK — LockedCollectionsHook

`new io.github.somilkhan.instaeclipse2.mods.ui.LockedCollectionsHook().install(hostClassLoader)` (76 ms)

Hooked (1):
- `androidx.fragment.app.Fragment#onResume()void`

Log:
```
   [LockedCollectionsHook.install:77] (Eclipse2|LockedColl) ✅ installed
```

## OK — SavedOnProfileHook

`new io.github.somilkhan.instaeclipse2.mods.ui.SavedOnProfileHook().install(dexKitBridge, hostClassLoader)` (78 ms)

Hooked (1):
- `androidx.fragment.app.Fragment#onResume()void`

Log:
```
   [SavedOnProfileHook.install:129] (Eclipse2|SavedProfile) ✅ X.0SCg.A00 / public static X.02Bs X.01X3.A0W(androidx.fragment.app.FragmentActivity,X.01xi)
```

## OK — HideHeaderButtonsHook

`new io.github.somilkhan.instaeclipse2.mods.ui.HideHeaderButtonsHook().install(hostClassLoader)` (57 ms)

Hooked (1):
- `android.app.Activity#onResume()void`

Log:
```
   [HideHeaderButtonsHook.install:45] (Eclipse2|HideButtons) ✅ installed
```

## OK — ShareLinkDownloadHook

`new io.github.somilkhan.instaeclipse2.mods.media.ShareLinkDownloadHook().install(hostClassLoader)` (92 ms)

Hooked (3):
- `com.instagram.common.session.UserSession#<init>(X.08kL,java.lang.String,X.02cd,boolean,boolean)`
- `android.app.Activity#onCreate(android.os.Bundle)void`
- `android.app.Activity#onNewIntent(android.content.Intent)void`

Log:
```
   [ShareLinkDownloadHook.install:75] (Eclipse2|ShareDL) ✅ installed
```

## OK — CallConfirmHook

`io.github.somilkhan.instaeclipse2.mods.ghost.CallConfirmHook.install()` (61 ms)

Hooked (1):
- `android.view.View#performClick()boolean`

Log:
```
   [CallConfirmHook.install:59] (Eclipse2|CallConfirm) ✅ hooked View.performClick
```

## OK — CallBlockerHook

`io.github.somilkhan.instaeclipse2.mods.ghost.CallBlockerHook.install(dexKitBridge, hostClassLoader)` (200 ms)

Hooked (1):
- `X.0mQP#A01(android.content.Context,X.0rAC,com.instagram.common.session.UserSession,com.instagram.rtc.signaling.models.RtcConnectionEntity,boolean)void`

Log:
```
   [CallBlockerHook.install:161] (Eclipse2|CallBlocker) ✅ hooked 1/1 incoming-call method(s)
```

## OK — SearchHistoryHook

`io.github.somilkhan.instaeclipse2.mods.ghost.SearchHistoryHook.install(dexKitBridge, hostClassLoader)` (173 ms)

Hooked (1):
- `X.0BYe#A04(java.lang.Object)void`

Log:
```
   [SearchHistoryHook.install:69] (Eclipse2|SearchHistory) ✅ X.0BYe.A04
```

## OK — FeedRefreshConfirmHook

`io.github.somilkhan.instaeclipse2.mods.feed.FeedRefreshConfirmHook.install(hostClassLoader)` (73 ms)

Hooked (1):
- `com.instagram.ui.widget.refresh.RefreshableNestedScrollingParent#onNestedScrollAccepted(android.view.View,android.view.View,int)void`

Log:
```
   [FeedRefreshConfirmHook.install:79] (Eclipse2|RefreshConfirm) ✅ hooked com.instagram.ui.widget.refresh.RefreshableNestedScrollingParent
```

## OK — RoundedFeedPostsHook

`io.github.somilkhan.instaeclipse2.mods.feed.RoundedFeedPostsHook.install(hostClassLoader)` (76 ms)

Hooked (4):
- `com.instagram.ui.widget.framelayout.MediaFrameLayout#<init>(android.content.Context,android.util.AttributeSet,int,int,kotlin.jvm.internal.DefaultConstructorMarker)`
- `com.instagram.ui.widget.framelayout.MediaFrameLayout#<init>(android.content.Context,android.util.AttributeSet,int)`
- `com.instagram.ui.widget.framelayout.MediaFrameLayout#<init>(android.content.Context,android.util.AttributeSet)`
- `com.instagram.ui.widget.framelayout.MediaFrameLayout#<init>(android.content.Context)`

Log:
```
   [RoundedFeedPostsHook.install:77] (Eclipse2|RoundedPosts) ✅ hooked com.instagram.ui.widget.framelayout.MediaFrameLayout
```

## OK — StoryTrayHook

`io.github.somilkhan.instaeclipse2.mods.ui.StoryTrayHook.install(dexKitBridge, hostClassLoader)` (177 ms)

Hooked (6):
- `com.instagram.ui.widget.gradientspinner.GradientSpinner#A00(float[],float[],float[],int[],int,int)android.graphics.LinearGradient`
- `com.instagram.ui.widget.gradientspinner.GradientSpinner#A05(float[],float[],float[],int[],int,int)void`
- `X.050a#A02(java.util.List,java.util.List,int,long,long)android.graphics.LinearGradient`
- `X.050a#A04(java.util.List,java.util.List,long)android.graphics.SweepGradient`
- `com.instagram.compose.ui.gradientspinner.GradientSpinnerNode#Aj4(X.0rA6)void`
- `X.0KLA#A0F(long)android.graphics.Shader`

Log:
```
   [StoryTrayHook.install:104] (Eclipse2|StoryTray) tray ring apply hook=1 (A05)
   [StoryTrayHook.install:109] (Eclipse2|StoryTray) ring gradient hooks=2
   [StoryTrayHook.installCompose:239] (Eclipse2|StoryTray) compose ring brush hooks=2 (050a.A02 linear, 050a.A04 sweep)
   [StoryTrayHook.installComposeNode:488] (Eclipse2|StoryTray) compose ring node draw hook=1 (GradientSpinnerNode.Aj4)
   [StoryTrayHook.installComposeShaderHook:621] (Eclipse2|StoryTray) compose ring node shader hook=1 (0KLA.A0F)
```

## NO-HOOK — DownloadHistoryHook

`io.github.somilkhan.instaeclipse2.mods.media.DownloadHistoryHook.install()` (61 ms)

## OK — StoryTrayOrderHook

`new io.github.somilkhan.instaeclipse2.mods.misc.StoryTrayOrderHook().install(dexKitBridge)` (171 ms)

Hooked (2):
- `X.04so#A0c(boolean,boolean)java.util.List`
- `X.04so#A0b(java.util.List)java.util.List`

Log:
```
   [StoryTrayOrderHook.install:279] (Eclipse2 | StoryTrayOrder): ✅ reel store X.04so: hooked 2 tray lister(s)
```

## OK — LoopStoryHook

`new io.github.somilkhan.instaeclipse2.mods.misc.LoopStoryHook().install(dexKitBridge)` (234 ms)

Hooked (2):
- `instagram.features.stories.fragment.ReelViewerFragment#A1c(com.instagram.model.reels.ReelItem)void`
- `instagram.features.stories.fragment.ReelViewerFragment#A1M(com.instagram.model.reels.ReelItem)boolean`

Log:
```
   [LoopStoryHook.install:139] (Eclipse2 | LoopStory): completion found without end_scene (photo timer + comment)
   [LoopStoryHook.install:205] (Eclipse2 | LoopStory): ✅ Hooked A1c / A1M (video seek H4T)
```

## OK — StoryDownloadHook

`new StoryDownloadHook().install(dexKitBridge, lpparam.classLoader)` (576 ms)

Hooked (16):
- `X.0lw7#A12(X.04xJ,X.0lw7,X.0CfH,boolean)java.lang.CharSequence[]`
- `X.0lw7#A13(X.0lw7)java.lang.CharSequence[]`
- `X.0lw7#A14(X.0lw7,boolean)java.lang.CharSequence[]`
- `X.0lw7#A06(X.0lw7)java.util.ArrayList`
- `X.0lw7#A07(X.0lw7,boolean)java.util.ArrayList`
- `X.0kyT#A01(android.content.Context,X.0kyT)void`
- `X.0kyT#A03(X.0kyT,java.lang.CharSequence)void`
- `X.0lw7#A0D(android.content.Context,X.0fBB,com.instagram.model.reels.ReelItem,X.0lw7,X.04W9)void`
- `X.0lw7#A0F(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0paW,X.0paX,X.0Qid,X.0paa,X.0pag,X.0lw7,X.04WX,X.04W7,X.0504,X.04WQ,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0H(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0pbn,X.0Qid,X.0pag,X.0lw7,X.04Z0,X.04W7,X.04W9,java.lang.CharSequence)void`
- `X.0lw7#A0I(android.content.DialogInterface$OnDismissListener,X.0LLy,X.0Qid,X.0pha,X.0pab,X.0lw7,X.0504,X.04Z4,X.04W9,X.0503,java.lang.CharSequence)void`
- `X.0lw7#A0h(java.util.List)void`
- `X.0lw7#A15(android.content.Context,android.content.DialogInterface$OnDismissListener,android.view.View,X.0LLy,X.0nbu,X.0Qid,X.0pha,X.0pab,X.0pac,X.0504,X.04Z4,X.04W9,X.0503,X.0502)void`
- `X.0gbp#A0L(android.view.View,X.0nay,com.instagram.model.reels.ReelItem,java.lang.Integer)void`
- `X.0fBC#A00()java.util.List`
- `instagram.features.stories.fragment.ReelViewerFragment#FGV(com.instagram.model.reels.ReelItem,X.0RIa)void`

Log:
```
   [StoryDownloadHook.install:200] (Eclipse2|Highlight) reel class X.04sw
   [StoryDownloadHook.installButtonInjectorHook:621] (Eclipse2|Story) button injector hooked 3 builder(s)
   [StoryDownloadHook.installHighlightButtonInjectorHook:697] (Eclipse2|Story) Highlight injector hooked 2 builder(s)
   [StoryDownloadHook.installClickHandlerHook:831] (Eclipse2|Story) click handler hooked 8 dispatcher(s)
   [StoryDownloadHook.installHighlightTrayHook:298] (Eclipse2|HighlightTray) ✅ X.0gbp legacy=true popup=false loader=false
   [StoryDownloadHook.installStoryCaptureHook:456] (Eclipse2|StoryCache) capture hook: 1 method(s)
```

## OK — ReelDownloadHook

`new ReelDownloadHook().install(dexKitBridge, lpparam.classLoader)` (384 ms)

Hooked (6):
- `X.0BqL#A07(X.05t1,X.0Nip)java.util.ArrayList`
- `X.0CPD#A0B(X.0cmC,com.instagram.common.session.UserSession)boolean`
- `X.0BqL#A0C(android.graphics.PointF,android.view.View,android.view.View,X.05t1,X.0Cis,X.0Od4,X.0BqL)void`
- `X.0BqL#A0K(com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBC)void`
- `X.0BqL#A0L(com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBC)void`
- `X.0BsQ#A0c(android.content.Context,com.instagram.feed.media.mediaoption.MediaOption$Option,X.0fBB,X.0Nzh,java.lang.Integer,java.lang.String)void`

Log:
```
   [ReelDownloadHook.installGateHook:611] (Eclipse2|Reel) gate config 36313978552585585 absent (pre-457 gate; 457 uses the sheet row injection)
   [ReelDownloadHook.installGateHook:611] (Eclipse2|Reel) gate config 36313978552847731 absent (pre-457 gate; 457 uses the sheet row injection)
   [ReelDownloadHook.installReduceOptionsListPatch:244] (Eclipse2|Reel) ✅ Options-list patch hooked: X.0BqL.A07
   [ReelDownloadHook.install:82] (Eclipse2|Reel) string matches=4 candidateClasses=3
   [ReelDownloadHook.installEligibilityGate457:528] (Eclipse2|Reel) ✅ 457 eligibility gate: X.0CPD.A0B
   [ReelDownloadHook.installSheetRowInjection:430] (Eclipse2|Reel) ✅ sheet row injection: X.0BqL builders=1 rowAdders=3
```

## OK — ProfilePicDownloadHook

`ProfilePicDownloadHook.install(dexKitBridge, hostClassLoader)` (85 ms)

Hooked (2):
- `androidx.fragment.app.Fragment#onResume()void`
- `android.view.View#onAttachedToWindow()void`

Log:
```
   [ProfilePicDownloadHook.resolveHdGetter:119] (Eclipse2|ProfileDL) ✅ HD url via X.02gr hash(hd_profile_pic_url_info)
```

## OK — ProfilePictureViewerHook

`io.github.somilkhan.instaeclipse2.mods.media.ProfilePictureViewerHook.install()` (70 ms)

Hooked (1):
- `android.view.View#onAttachedToWindow()void`

Log:
```
   [ProfilePictureViewerHook.install:118] (Eclipse2|ProfileViewer) ✅ hook installed
```

## OK — interceptor

`interceptor.handleInterceptor(toCompatParam(lpparam))` (101 ms)

Hooked (2):
- `com.instagram.api.tigon.TigonServiceLayer#startRequest(X.04fl,X.04fr,X.04ol)X.0Lwt`
- `X.01xp#startRequest(X.04fl,X.04fr,X.04ol)X.0Lwt`

Log:
```
   [IGNetworkInterceptor.hookChainEntry:86] (Eclipse 2 | Interceptor): chain-entry hooks: 1
```

## OK — TerminatedExecutorGuard

`new io.github.somilkhan.instaeclipse2.mods.core.TerminatedExecutorGuard().install(lpparam.classLoader)` (63 ms)

Hooked (1):
- `java.util.concurrent.ThreadPoolExecutor$AbortPolicy#rejectedExecution(java.lang.Runnable,java.util.concurrent.ThreadPoolExecutor)void`

Log:
```
   [TerminatedExecutorGuard.install:53] (Eclipse2|ExecGuard) ✅ installed
```

