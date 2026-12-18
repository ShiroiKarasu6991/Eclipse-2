package io.github.somilkhan.instaeclipse2.mods.network;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.compat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.compat.callbacks.XC_LoadPackage;
import io.github.somilkhan.instaeclipse2.mods.misc.FollowStatusHook;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

public class IGNetworkInterceptor {

    private static final URI FAKE_URI = URI.create("https://127.0.0.1/404");
    private static final String FAKE_URL = "https://127.0.0.1/404";

    /** Features already reported hooked by this process. The drop hook runs on network threads for
     *  every request, so {@code FeatureStatusTracker.setHooked} (synchronized sets/maps) must only
     *  fire on the first matching request per feature, not on each one. */
    private static final java.util.Set<String> REPORTED_HOOKED =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private static void markHookedOnce(String name) {
        if (REPORTED_HOOKED.add(name)) FeatureStatusTracker.setHooked(name);
    }

    /**
     * Neutralise a dropped request by redirecting it to a dead local URL. IG 446+/447.0.0.39+ keeps
     * the request URL in MULTIPLE fields on the request object (e.g. a String copy plus two java.net.URI
     * copies), and the actual dispatch reads one of the copies — not necessarily the single URI field
     * we resolve for inspection. Rewriting only that one field is silently ignored, so the request
     * still goes out. Rewrite EVERY url-bearing field: every java.net.URI field, and every String
     * field that currently holds this request's URL (matched by the original value / same path).
     */
    private static void neutralizeUrlFields(Object requestObj, URI original) {
        String orig = original.toString();
        String origPath = original.getPath();
        for (java.lang.reflect.Field f : requestObj.getClass().getDeclaredFields()) {
            try {
                // Never touch statics: the request class keeps a shared static URI constant
                // ("https://malformed.url.invalid/") that other requests read.
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(requestObj);
                if (v instanceof URI) {
                    f.set(requestObj, FAKE_URI);
                } else if (v instanceof String s && s.startsWith("http")
                        && (s.equals(orig) || (origPath != null && !origPath.isEmpty() && s.contains(origPath)))) {
                    f.set(requestObj, FAKE_URL);
                }
            } catch (Throwable ignored) {}
        }
    }

    /**
     * TigonServiceLayer is the LAST of ~25 decorator layers (RequestCacheServiceLayer,
     * ZeroRewriteAsyncServiceLayer, ...) that all implement the same startRequest interface. A
     * layer that answers from cache never reaches TigonServiceLayer, so also apply the same
     * (idempotent) drop at the chain ENTRY, AsyncHttpService.startRequest — anchored by its stable
     * systrace string (present in 447 and 451). Rewritten URLs no longer match any drop rule, so a
     * request passing through both hooks is handled exactly once. Best-effort: on failure the
     * TigonServiceLayer hook alone still applies, as before.
     */
    private static void hookChainEntry(ClassLoader classLoader, Class<?> p1, Class<?> p2, Class<?> p3,
                                       XC_MethodHook dropHook) {
        try {
            if (io.github.somilkhan.instaeclipse2.Xposed.Module.dexKitBridge == null) return;
            java.util.List<org.luckypray.dexkit.result.MethodData> found =
                    io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache.findMethod(io.github.somilkhan.instaeclipse2.Xposed.Module.dexKitBridge,
                            org.luckypray.dexkit.query.FindMethod.create().matcher(
                                    org.luckypray.dexkit.query.matchers.MethodMatcher.create()
                                            .name("startRequest")
                                            .usingStrings("AsyncHttpService.startRequest")));
            int n = 0;
            for (org.luckypray.dexkit.result.MethodData md : found) {
                Method m = md.getMethodInstance(classLoader);
                Class<?>[] pt = m.getParameterTypes();
                if (pt.length != 3 || pt[0] != p1 || pt[1] != p2 || pt[2] != p3) continue;
                XposedBridge.hookMethod(m, dropHook);
                n++;
            }
            ModuleLog.line("(Eclipse 2 | Interceptor): chain-entry hooks: " + n);
        } catch (Throwable t) {
            ModuleLog.line("(Eclipse 2 | Interceptor): ⚠️ chain-entry hook: " + t.getMessage());
        }
    }

    public void handleInterceptor(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            ClassLoader classLoader = lpparam.classLoader;

            // Locate the TigonServiceLayer class dynamically
            Class<?> tigonClass = classLoader.loadClass("com.instagram.api.tigon.TigonServiceLayer");
            Method[] methods = tigonClass.getDeclaredMethods();

            Class<?> random_param_1 = null;
            Class<?> random_param_2 = null;
            Class<?> random_param_3 = null;
            String uriFieldName = null;

            // Analyze methods in TigonServiceLayer
            for (Method method : methods) {
                if (method.getName().equals("startRequest") && method.getParameterCount() == 3) {
                    Class<?>[] paramTypes = method.getParameterTypes();
                    random_param_1 = paramTypes[0];
                    random_param_2 = paramTypes[1];
                    random_param_3 = paramTypes[2];
                    break;
                }
            }

            // Dynamically identify the URI field in the request object
            if (random_param_1 != null) {
                for (Field field : random_param_1.getDeclaredFields()) {
                    if (field.getType().equals(URI.class)
                            && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                        uriFieldName = field.getName();
                        break;
                    }
                }
            }

            // If classes and fields are resolved, hook the method
            if (random_param_1 != null && random_param_2 != null && random_param_3 != null && uriFieldName != null) {
                String finalUriFieldName = uriFieldName;
                XC_MethodHook dropHook = new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                              try {
                                Object requestObj = param.args[0];
                                URI uri = (URI) XposedHelpers.getObjectField(requestObj, finalUriFieldName);

                                if (uri != null && uri.getPath() != null) {
                                    final String host = uri.getHost(); // null for opaque/relative URIs — guard before use
                                    boolean shouldDrop = false;


                                    // Ghost Mode URIs
                                    if (io.github.somilkhan.instaeclipse2.utils.ghost.GhostSeenBypass.blocksSeen()) {
                                        shouldDrop |= uri.getPath().contains("/threads/") && uri.getPath().contains("/opened")
                                                && !io.github.somilkhan.instaeclipse2.utils.ghost.ReadReceiptWhitelist.pathMentionsAllowed(uri.getPath());
                                    }
                                    if (FeatureFlags.keepEphemeralMessages) {
                                        shouldDrop |= uri.getPath().contains("/mark_ephemeral_item_ranges_viewed");
                                    }
                                    if (FeatureFlags.isGhostScreenshot) {
                                        shouldDrop |= uri.getPath().endsWith("/screenshot/") || uri.getPath().endsWith("/ephemeral_screenshot/");
                                    }
                                    if (FeatureFlags.isGhostViewOnce || FeatureFlags.permanentViewMode) {
                                        String p = uri.getPath();
                                        shouldDrop |= p.endsWith("/item_replayed/");
                                        shouldDrop |= (p.contains("/direct") && p.endsWith("/item_seen/"));
                                        // IG 457+ per-item visual seen mutation (view-once open).
                                        shouldDrop |= (p.contains("/direct") && p.contains("/visual_items/")
                                                && p.endsWith("/seen/"));
                                    }
                                    if (FeatureFlags.isGhostStory) {
                                        // Version-agnostic: getPath() excludes the ?reel=... query, so it
                                        // reads /api/vN/media/seen/ on both old (v2) and new (447: v1) builds.
                                        shouldDrop |= uri.getPath().contains("/media/seen/");
                                        markHookedOnce("GhostStories");
                                    }
                                    if (FeatureFlags.isGhostLive) {
                                        shouldDrop |= uri.getPath().contains("/heartbeat_and_get_viewer_count/");
                                        markHookedOnce("GhostLive");
                                    }
                                    // Remove Meta AI (#179): stop Meta AI from replying/loading.
                                    if (FeatureFlags.removeMetaAI) {
                                        String p = uri.getPath();
                                        shouldDrop |= p.contains("/ig_meta_ai_side_chat_send_contextual_query/")
                                                || p.contains("/ig_meta_ai_side_chat_new_session/")
                                                || p.contains("/create_ig_meta_ai_side_chat/")
                                                || p.contains("/genai/response")
                                                || (uri.getHost() != null && uri.getHost().contains("aistudio.instagram.com"));
                                    }

                                    // Distraction Free
                                    if (FeatureFlags.disableStories) {
                                        shouldDrop |= uri.getPath().contains("/feed/reels_tray/")
                                                || uri.getPath().contains("feed/get_latest_reel_media/")
                                                || uri.getPath().contains("direct_v2/pending_inbox/?visual_message")
                                                || uri.getPath().contains("stories/hallpass/")
                                                || uri.getPath().contains("/api/v1/feed/reels_media_stream/");
                                    }
                                    if (FeatureFlags.disableFeed) {
                                        shouldDrop |= uri.getPath().endsWith("/feed/timeline/");
                                    }
                                    // Full Disable Reels takes precedence over the except-DM exception:
                                    // when it is on, every clips endpoint is dropped — including
                                    // "Allow in DM" (disableReelsExceptDM) is the switch that controls DM
                                    // reels: when it is ON, DM-opened reels (/api/v1/clips/items/) are
                                    // allowed and only the reels feed/discover is dropped; when it is OFF,
                                    // full Disable Reels drops every clips endpoint including clips/items/.
                                    if (FeatureFlags.disableReels && !FeatureFlags.disableReelsExceptDM) {
                                        shouldDrop |= uri.getPath().endsWith("/qp/batch_fetch/")
                                                || uri.getPath().contains("api/v1/clips")
                                                || uri.getPath().contains("clips")
                                                || uri.getPath().contains("mixed_media")
                                                || uri.getPath().contains("mixed_media/discover/stream/");
                                    }
                                    if (FeatureFlags.disableReelsExceptDM) {
                                        // DM requests stay (they borrow the reels player) but must
                                        // still pass the other drop rules below, so only skip the
                                        // reels-feed drops here instead of returning.
                                        if (!uri.getPath().startsWith("/api/v1/direct_v2/")) {
                                            shouldDrop |= (uri.getPath().startsWith("/api/v1/clips/") && uri.getQuery() != null
                                                    && (uri.getQuery().contains("next_media_ids=")
                                                    || uri.getQuery().contains("max_id=")))
                                                    || uri.getPath().contains("/clips/discover/")
                                                    || uri.getPath().contains("/mixed_media/discover/stream/");
                                        }
                                    }
                                    if (FeatureFlags.disableExplore) {
                                        shouldDrop |= uri.getPath().contains("/discover/topical_explore")
                                                || uri.getPath().contains("/discover/topical_explore_stream")
                                                || (host != null && host.contains("i.instagram.com") && uri.getPath().contains("/api/v1/fbsearch/top_serp/"));
                                    }
                                    // Suggested accounts under the DM inbox: the inbox's
                                    // "empty state" unit carries them; the chat list is unaffected.
                                    if (FeatureFlags.hideDmSuggestions) {
                                        shouldDrop |= uri.getPath().contains("/dynamic_onboarding/get_direct_empty_state/");
                                        markHookedOnce("HideDmSuggestions");
                                    }
                                    if (FeatureFlags.disableComments) {
                                        shouldDrop |= uri.getPath().contains("/api/v1/media/") && uri.getPath().contains("comments/");
                                    }

                                    // Ads
                                    if (FeatureFlags.isAdBlockEnabled) {
                                        shouldDrop |= uri.getPath().contains("profile_ads/get_profile_ads/")
                                                || uri.getPath().contains("/async_ads/")
                                                || uri.getPath().contains("/feed/injected_reels_media/")
                                                || uri.getPath().equals("/api/v1/ads/graphql/");
                                    }

                                    // Analytics
                                    if (FeatureFlags.isAnalyticsBlocked) {
                                        shouldDrop |= (host != null && (host.contains("graph.instagram.com")
                                                || host.contains("graph.facebook.com")))
                                                || uri.getPath().contains("/logging_client_events");
                                    }

                                    // Misc
                                    if (FeatureFlags.spoofLastSeen) {
                                        String p = uri.getPath();
                                        shouldDrop |= p.contains("/push/setForegroundState/")
                                                || p.contains("/accounts/update_active_status")
                                                || p.contains("/notes/create_note")
                                                || p.contains("/accounts/set_presence_disabled")
                                                || p.contains("/update_active_status")
                                                || p.contains("/banyan/banyan/")
                                                || p.endsWith("/last_active/")
                                                || p.contains("/presence/");
                                        markHookedOnce("SpoofLastSeen");
                                    }
                                    // NOTE: Disable Repost is handled at the UI/action level in
                                    // mods.ui.DisableRepostHook — NOT here. Dropping the repost network
                                    // request is ineffective because IG applies the repost optimistically
                                    // client-side, so the repost completes even when the request is dropped.
                                    if (FeatureFlags.disableDiscoverPeople) {
                                        shouldDrop |= uri.getPath().contains("/discover/ayml/");
                                        shouldDrop |= uri.getPath().contains("discover/chaining/");
                                        markHookedOnce("DisableDiscoverPeople");
                                    }

                                    if (shouldDrop) {
                                        neutralizeUrlFields(requestObj, uri);
                                    }

                                    // Follow status
                                    if (FeatureFlags.showFollowerToast || FeatureFlags.profileFollowsYouLabel) {
                                        markHookedOnce("FollowerToast");
                                        FollowStatusHook.handleRequest(uri, param.args);
                                    }
                                }
                              } catch (Throwable ignored) {
                                  // A malformed/opaque request must never crash IG's network dispatch.
                              }
                            }
                        };
                XposedHelpers.findAndHookMethod("com.instagram.api.tigon.TigonServiceLayer", classLoader, "startRequest",
                        random_param_1, random_param_2, random_param_3, dropHook);
                // The drop hook attached successfully (a lookup failure throws above): report the
                // features it serves, gated by the same flags the hook body checks. The body's
                // markHookedOnce calls stay as the once-per-process guard for later requests.
                if (FeatureFlags.isGhostLive) FeatureStatusTracker.setHooked("GhostLive");
                if (FeatureFlags.hideDmSuggestions) FeatureStatusTracker.setHooked("HideDmSuggestions");
                if (FeatureFlags.spoofLastSeen) FeatureStatusTracker.setHooked("SpoofLastSeen");
                if (FeatureFlags.disableDiscoverPeople) FeatureStatusTracker.setHooked("DisableDiscoverPeople");
                if (FeatureFlags.showFollowerToast || FeatureFlags.profileFollowsYouLabel) FeatureStatusTracker.setHooked("FollowerToast");
                hookChainEntry(classLoader, random_param_1, random_param_2, random_param_3, dropHook);
            } else {
                ModuleLog.line("(Eclipse 2 | Interceptor): Could not resolve required classes or fields.");
            }

        } catch (Exception e) {
            ModuleLog.line("(Eclipse 2 | Interceptor): ❌ " + e.getMessage());
        }
    }
}
