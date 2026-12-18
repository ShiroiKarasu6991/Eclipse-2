package io.github.somilkhan.instaeclipse2.mods.media;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitQueryCache;

import android.app.Activity;
import android.content.Context;

import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import org.luckypray.dexkit.result.MethodData;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import io.github.somilkhan.instaeclipse2.compat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.compat.XposedBridge;
import io.github.somilkhan.instaeclipse2.R;
import io.github.somilkhan.instaeclipse2.utils.core.IgModels;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.i18n.I18n;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Download voice messages from the DM long-press menu (#223).
 *
 * - The menu is built by the static factory of the named class MessageActionsViewModel; its
 *   main action list is a List<LongPressActionData> argument. We append a row built like IG's own
 *   helper (new LongPressActionData(null, style, action, null, null, icon, null, label, ...)),
 *   carried by the action enum value named SAVE_MEDIA (not used in the DM long-press list).
 * - The long-pressed message comes from the message lookup in the class using
 *   ": null_direct_message" (X.0BVY on 452); we keep the last one returned.
 * - Taps of every DM menu renderer end in the dispatcher using
 *   "DirectReportDailyPromptInteractor.reportDailyPrompt" (X.0RAg.A06), which receives the
 *   action and the message; SAVE_MEDIA on a voice message is consumed and downloaded.
 * - Audio URL: the message's AudioInfoIntf (found through its fields / Media) mapped by IG's
 *   serializer (static AudioInfoIntf -> Map using "audio_src_expiration_timestamp_us" +
 *   "waveform_sampling_frequency_hz") → "audio_src".
 */
public class VoiceMessageDownloadHook {

    private static final String TAG = "(Eclipse2|VoiceDL) ";
    private static final String VIEW_MODEL = "com.instagram.direct.messagethread.messageactions.model.MessageActionsViewModel";
    private static final String ACTION_DATA = "com.instagram.direct.messagethread.interaction.longpressaction.LongPressActionData";
    private static final String AUDIO_INFO = "com.instagram.api.schemas.AudioInfoIntf";
    private static final String ANIMATED_MEDIA = "com.instagram.model.direct.gifs.DirectAnimatedMedia";
    private static final String GIF_URL = "com.instagram.model.mediasize.GifUrlImpl";
    private static final String STORE_STICKER = "com.instagram.model.direct.stickerstore.DirectStoreSticker";
    private static final String TYPED_IMAGE_URL = "com.instagram.model.direct.stickerstore.TypedImageUrl";
    private static final String IMAGE_URL = "com.instagram.common.typedurl.ImageUrl";
    // Row carrier: an action IG fully wires (click → dispatch) but never offers on voice messages.
    private static final String CARRIER = "COPY_TEXT";
    // Translate row carrier: a staff-only action every menu renderer dispatches but that never
    // appears for normal users, so the action alone identifies our tap (COPY_TEXT would be
    // indistinguishable from IG's own Copy row on text messages).
    private static final String TRANSLATE_CARRIER = "DEBUG";
    // Bulk unsend row carrier: another staff-only action (never shown to normal users).
    private static final String BULK_CARRIER = "REPORT_BUG_FOR_VISUAL_MEDIA";

    private static volatile Object lastMessage;
    private static volatile long lastMessageAt;
    private static Class<?> messageClass;
    private static Class<?> audioInfoClass;
    private static Method audioMapper;
    private static Class<?> animatedMediaClass, gifUrlClass, storeStickerClass, typedImageUrlClass, imageUrlClass;
    /** Instagram's user caches (one per signed-in account), kept from their constructor. */
    private static final java.util.List<java.lang.ref.WeakReference<Object>> userCaches = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static Object saveMediaAction;

    public void install(DexKitBridge bridge, ClassLoader cl) {
        IgModels.ensure(bridge, cl);
        IgModels.ensureUserCache(bridge, cl);
        try {
            audioInfoClass = cl.loadClass(AUDIO_INFO);
            try {
                animatedMediaClass = cl.loadClass(ANIMATED_MEDIA);
                gifUrlClass = cl.loadClass(GIF_URL);
                storeStickerClass = cl.loadClass(STORE_STICKER);
                typedImageUrlClass = cl.loadClass(TYPED_IMAGE_URL);
                imageUrlClass = cl.loadClass(IMAGE_URL);
            } catch (Throwable t) {
                ModuleLog.line(TAG + "sticker classes: " + t);
            }
            // UserCache is only for sticker downloads: resolve it separately so a missing
            // rename can never take the sticker classes (or the audio path) down with it.
            try {
                Class<?> userCache = IgModels.userCacheClass(cl);
                if (userCache == null) {
                    ModuleLog.line(TAG + "⚠️ sticker user cache not found");
                } else {
                    io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge.hookAllConstructors(userCache, new io.github.somilkhan.instaeclipse2.xposedcompat.XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            userCaches.removeIf(r -> r.get() == null);
                            userCaches.add(new java.lang.ref.WeakReference<>(param.thisObject));
                        }
                    });
                }
            } catch (Throwable t) {
                ModuleLog.line(TAG + "sticker user cache: " + t);
            }
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .usingStrings("audio_src_expiration_timestamp_us", "waveform_sampling_frequency_hz")
                    .returnType("java.util.Map")))) {
                Method m = md.getMethodInstance(cl);
                if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == audioInfoClass) { audioMapper = m; break; }
            }
            ModuleLog.line(TAG + "audio mapper=" + (audioMapper != null
                    ? audioMapper.getDeclaringClass().getName() + "->" + audioMapper.getName() : "not found"));

            // message lookup → remember the long-pressed message. 457 has a static lookup that
            // takes the thread cache; 459 made it an instance method, so accept both (only
            // methods that take an id argument, so plain getters of the same return type are
            // not hooked).
            int lookups = 0;
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .usingStrings(": null_direct_message")))) {
                Method found = md.getMethodInstance(cl);
                Class<?> owner = found.getDeclaringClass();
                messageClass = found.getReturnType();
                for (Method m : owner.getDeclaredMethods()) {
                    if (m.getReturnType() != messageClass || Modifier.isAbstract(m.getModifiers())) continue;
                    boolean takesId = false;
                    for (Class<?> p : m.getParameterTypes()) if (p == String.class || p == String[].class) takesId = true;
                    if (!takesId) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                            if (param.getResult() != null) {
                                lastMessage = param.getResult();
                                lastMessageAt = System.currentTimeMillis();
                                // 457 passes the thread cache first; 459 passes the id array.
                                if (param.args.length > 0 && param.args[0] != null
                                        && !(param.args[0] instanceof String) && !param.args[0].getClass().isArray())
                                    io.github.somilkhan.instaeclipse2.mods.ghost.BulkUnsend.onLookup(param.args[0]);
                            }
                        }
                    });
                    lookups++;
                }
                break;
            }
            ModuleLog.line(TAG + "message lookup hooks=" + lookups
                    + (messageClass != null ? " class=" + messageClass.getName() : " (no message class)"));

            // menu factory → add our row for voice messages
            Class<?> vm = cl.loadClass(VIEW_MODEL);
            Class<?> data = cl.loadClass(ACTION_DATA);
            Constructor<?> dataCtor = null;
            for (Constructor<?> c : data.getDeclaredConstructors()) if (c.getParameterCount() == 11) dataCtor = c;
            final Constructor<?> ctor = dataCtor;
            if (ctor != null) {
                for (Object v : ctor.getParameterTypes()[2].getEnumConstants())
                    if (CARRIER.equals(((Enum<?>) v).name())) saveMediaAction = v;
            }
            int factories = 0;
            for (Method m : vm.getDeclaredMethods()) {
                if (!Modifier.isStatic(m.getModifiers()) || m.getReturnType() != vm) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                        if ((!FeatureFlags.enableVoiceDownload && !FeatureFlags.translateMessages && !FeatureFlags.bulkUnsend) || ctor == null) return;
                        Object msg = recentMessage();
                        String url = FeatureFlags.enableVoiceDownload && msg != null ? downloadUrl(msg) : null;
                        // Translate (like comments): hand a text message to the user's translator app.
                        String text = FeatureFlags.translateMessages && url == null && msg != null ? messageText(msg) : null;
                        ModuleLog.line(TAG + "menu: message=" + (msg != null) + " voice=" + (url != null) + " text=" + (text != null));
                        for (int i = 0; i < param.args.length; i++) {
                            if (!(param.args[i] instanceof List<?> list) || list.isEmpty() || !data.isInstance(list.get(0))) continue;
                            // Bulk unsend: only on messages IG itself lets you unsend (your own).
                            boolean bulk = FeatureFlags.bulkUnsend && io.github.somilkhan.instaeclipse2.mods.ghost.BulkUnsend.ready()
                                    && hasRow(list, "UNSEND");
                            if (url == null && text == null && !bulk) {
                                if (msg != null && FeatureFlags.enableVoiceDownload)
                                    ModuleLog.line(TAG + "menu: no voice url (mapper=" + (audioMapper != null)
                                            + " audioInfo=" + lastAudioHadInfo + " media=" + lastAudioMediaSeen
                                            + " visited=" + lastAudioVisited + ")");
                                return;
                            }
                            // style template: a regular action row (the first item is the
                            // non-clickable timestamp header)
                            Object template = list.get(0);
                            for (Object r : list) {
                                String an = actionName(r);
                                if ("FORWARD".equals(an) || "REPLY".equals(an) || "PIN".equals(an) || "UNPIN".equals(an)) { template = r; break; }
                            }
                            Context c = param.args[0] instanceof Context cc ? cc : null;
                            List<Object> copy = new ArrayList<>(list);
                            if (url != null || text != null) {
                                Object row = url != null
                                        ? buildRow(ctor, template, c, downloadLabel(), "instagram_download_outline_24", CARRIER)
                                        : buildRow(ctor, template, c, translateLabel(), "instagram_translate_pano_outline_24", TRANSLATE_CARRIER);
                                if (row != null) {
                                    copy.add(row);
                                    if (url != null) {
                                        pendingVoiceUrl = url;
                                        pendingVoiceAt = System.currentTimeMillis();
                                        pendingVoiceRow = row;
                                        wireRowWhenShown(downloadLabel(), act -> startDownload(act, url));
                                    } else {
                                        pendingText = text;
                                        pendingTranslateRow = row;
                                        wireRowWhenShown(translateLabel(), act -> translate(act));
                                    }
                                }
                            }
                            if (bulk) {
                                // styled from IG's own Unsend row, so it keeps the same icon
                                Object unsendRow = template;
                                for (Object r : list) if ("UNSEND".equals(actionName(r))) unsendRow = r;
                                Object row = buildRow(ctor, unsendRow, c, bulkLabel(), "", BULK_CARRIER);
                                if (row != null) {
                                    copy.add(row);
                                    pendingBulk = msg;
                                    pendingBulkRow = row;
                                    wireRowWhenShown(bulkLabel(), act -> bulkUnsend(act));
                                }
                            }
                            if (copy.size() > list.size()) param.args[i] = copy;
                            return;
                        }
                    }
                });
                factories++;
            }

            // tap dispatcher
            int dispatchers = 0;
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .usingStrings("DirectReportDailyPromptInteractor.reportDailyPrompt")))) {
                Method m = md.getMethodInstance(cl);
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                        if (FeatureFlags.bulkUnsend && hasAction(param.args, BULK_CARRIER)) {
                            Activity bctx = null;
                            for (Object a : param.args) if (a instanceof Activity act) bctx = act;
                            param.setResult(null);
                            bulkUnsend(bctx);
                            return;
                        }
                        if (FeatureFlags.translateMessages && hasAction(param.args, TRANSLATE_CARRIER)) {
                            Context tctx = null;
                            for (Object a : param.args) if (a instanceof Activity act) tctx = act;
                            ModuleLog.line(TAG + "dispatch: translate");
                            param.setResult(null);
                            translate(tctx);
                            return;
                        }
                        // DM photos/videos: IG's own "Save" goes through our downloader instead (its
                        // save lands in Pictures/Instagram as IMG_<date>, no username or folder).
                        if (FeatureFlags.enableDmMediaDownload && hasAction(param.args, "SAVE_MEDIA")) {
                            Object media = null;
                            Context sctx = null;
                            for (Object a : param.args) {
                                if (a != null && messageClass != null && messageClass.isInstance(a)) media = mediaOf(a);
                                else if (a instanceof Activity act) sctx = act;
                            }
                            if (media != null && sctx != null) {
                                param.setResult(null);
                                downloadDmMedia(sctx, media);
                                return;
                            }
                        }
                        if (!FeatureFlags.enableVoiceDownload) return;
                        Object action = null, msg = null;
                        Context ctx = null;
                        for (Object a : param.args) {
                            if (a instanceof Enum<?> e && CARRIER.equals(e.name())) action = a;
                            else if (a != null && messageClass != null && messageClass.isInstance(a)) msg = a;
                            else if (a instanceof Activity act) ctx = act;
                        }
                        if (action == null) return;
                        if (msg == null) msg = recentMessage();
                        String url = msg != null ? downloadUrl(msg) : null;
                        if (url == null) url = freshPendingVoiceUrl();
                        if (url == null) return;
                        param.setResult(null);
                        startDownload(ctx, url);
                    }
                });
                dispatchers++;
            }
            // Row taps of the long-press menu go through the static method of the menu controller
            // that takes a LongPressActionData (MessageActionsController.A02 on 452).
            for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                    .paramTypes(ACTION_DATA, null, "java.lang.String")))) {
                Method m = md.getMethodInstance(cl);
                if (!Modifier.isStatic(m.getModifiers())) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                        if (!FeatureFlags.enableVoiceDownload && !FeatureFlags.translateMessages && !FeatureFlags.bulkUnsend) return;
                        Object row = null;
                        for (Object a : param.args) if (data.isInstance(a)) row = a;
                        if (row == null) return;
                        if (isOurRow(row, bulkLabel(), BULK_CARRIER)) {
                            param.setResult(null);
                            bulkUnsend(null);
                            return;
                        }
                        if (isOurRow(row, translateLabel(), TRANSLATE_CARRIER)) {
                            ModuleLog.line(TAG + "row tap: translate");
                            param.setResult(null);
                            translate(null);
                            return;
                        }
                        if (!FeatureFlags.enableVoiceDownload || !(isSaveMedia(row) || row == pendingVoiceRow)) return;
                        Object msg = recentMessage();
                        String url = row == pendingVoiceRow && pendingVoiceUrl != null
                                ? pendingVoiceUrl : msg != null ? downloadUrl(msg) : null;
                        ModuleLog.line(TAG + "row tap: voice=" + (url != null));
                        if (url == null) return;
                        startDownload(null, url);
                    }
                });
                dispatchers++;
            }
            // "Action selected" listeners: (ActionEnum, String) -> void, e.g. X.0lMj.E5t on 452.
            if (ctor != null) {
                String actionEnum = ctor.getParameterTypes()[2].getName();
                for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                        .paramTypes(actionEnum, "java.lang.String").returnType("void")))) {
                    Method m;
                    try { m = md.getMethodInstance(cl); } catch (Throwable t) { continue; }
                    if (Modifier.isStatic(m.getModifiers()) || Modifier.isAbstract(m.getModifiers())) continue;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                            if (FeatureFlags.bulkUnsend && param.args[0] instanceof Enum<?> be && BULK_CARRIER.equals(be.name())) {
                                param.setResult(null);
                                bulkUnsend(null);
                                return;
                            }
                            if (FeatureFlags.translateMessages && param.args[0] instanceof Enum<?> te && TRANSLATE_CARRIER.equals(te.name())) {
                                ModuleLog.line(TAG + "action selected: translate");
                                param.setResult(null);
                                translate(null);
                                return;
                            }
                            if (!FeatureFlags.enableVoiceDownload) return;
                            if (!(param.args[0] instanceof Enum<?> e) || !CARRIER.equals(e.name())) return;
                            Object msg = recentMessage();
                            String url = msg != null ? downloadUrl(msg) : null;
                            if (url == null) url = freshPendingVoiceUrl();
                            ModuleLog.line(TAG + "action selected via " + param.method.getDeclaringClass().getName() + ": voice=" + (url != null));
                            if (url == null) return;
                            param.setResult(null);
                            startDownload(null, url);
                        }
                    });
                    dispatchers++;
                }
            }
            // Compose menu rows: every method that reads the row label field and takes a Kotlin
            // Function1 click callback (X.0Ssj.A00 on 452). Wrap the callback so a tap on our row
            // downloads; other rows are passed through untouched.
            int composeRows = 0;
            try {
                java.lang.reflect.Field labelField = null;
                for (Field f : data.getDeclaredFields()) {
                    if (f.getType() == String.class && !Modifier.isStatic(f.getModifiers())) {
                        // label = constructor param 8 (index 7); pick the field set from it
                        Class<?>[] cp = ctor.getParameterTypes();
                        Object style = cp[1].isEnum() ? cp[1].getEnumConstants()[0] : null;
                        Object act = cp[2].getEnumConstants()[0];
                        ctor.setAccessible(true);
                        Object probe = ctor.newInstance(null, style, act, null, null, null, null, "ie", null, null, null);
                        f.setAccessible(true);
                        if ("ie".equals(f.get(probe))) { labelField = f; break; }
                    }
                }
                if (labelField != null) {
                    labelFieldRef = labelField;
                    final Field lf = labelField;
                    String desc = "L" + ACTION_DATA.replace('.', '/') + ";->" + lf.getName() + ":Ljava/lang/String;";
                    Class<?> fn1 = cl.loadClass("kotlin.jvm.functions.Function1");
                    for (MethodData md : DexKitQueryCache.findMethod(bridge, FindMethod.create().matcher(MethodMatcher.create()
                            .addUsingField(desc)))) {
                        if (!md.isMethod()) continue;
                        Method m;
                        try { m = md.getMethodInstance(cl); } catch (Throwable t) { continue; }
                        boolean takesFn = false;
                        for (Class<?> pt : m.getParameterTypes()) if (pt == fn1) takesFn = true;
                        if (!takesFn) continue;
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                                if (!FeatureFlags.enableVoiceDownload && !FeatureFlags.translateMessages && !FeatureFlags.bulkUnsend) return;
                                for (int i = 0; i < param.args.length; i++) {
                                    Object orig = param.args[i];
                                    if (!fn1.isInstance(orig) || java.lang.reflect.Proxy.isProxyClass(orig.getClass())) continue;
                                    param.args[i] = java.lang.reflect.Proxy.newProxyInstance(cl, new Class<?>[]{fn1}, (proxy, method, margs) -> {
                                        if (method.getName().equals("invoke") && margs != null && margs.length == 1
                                                && data.isInstance(margs[0]) && isOurRow(margs[0], bulkLabel(), BULK_CARRIER)) {
                                            dismissMenu();
                                            bulkUnsend(null);
                                            return null;
                                        }
                                        if (method.getName().equals("invoke") && margs != null && margs.length == 1
                                                && data.isInstance(margs[0]) && isOurRow(margs[0], translateLabel(), TRANSLATE_CARRIER)) {
                                            ModuleLog.line(TAG + "compose row tap: translate");
                                            dismissMenu();
                                            translate(null);
                                            return null;
                                        }
                                        if (method.getName().equals("invoke") && margs != null && margs.length == 1
                                                && data.isInstance(margs[0]) && isOurRow(margs[0], downloadLabel(), CARRIER)) {
                                            Object msg = recentMessage();
                                            String url = margs[0] == pendingVoiceRow && pendingVoiceUrl != null
                                                    ? pendingVoiceUrl : msg != null ? downloadUrl(msg) : null;
                                            ModuleLog.line(TAG + "compose row tap: voice=" + (url != null));
                                            if (url != null) {
                                                startDownload(null, url);
                                                dismissMenu();
                                                return null;
                                            }
                                        }
                                        if (method.getDeclaringClass() == Object.class) {
                                            if (method.getName().equals("equals")) return proxy == margs[0];
                                            if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                                            if (method.getName().equals("toString")) return "IEWrappedClick";
                                        }
                                        return method.invoke(orig, margs);
                                    });
                                }
                            }
                        });
                        composeRows++;
                    }
                }
            } catch (Throwable t) {
                ModuleLog.line(TAG + "⚠️ compose rows: " + t + " / " + t.getCause());
            }
            ModuleLog.line(TAG + "compose row hooks=" + composeRows + " (label field "
                    + (labelFieldRef != null ? labelFieldRef.getName() : "not found") + ")");
            ModuleLog.line(TAG + "✅ lookups=" + lookups + " factories=" + factories + " dispatchers=" + dispatchers
                    + " mapper=" + (audioMapper != null) + " message=" + (messageClass != null ? messageClass.getName() : "?"));
            if (factories > 0 && dispatchers > 0) {
                FeatureStatusTracker.setHooked("VoiceDownload");
                FeatureStatusTracker.setHooked("DmMediaDownload");
                if (animatedMediaClass != null && gifUrlClass != null) FeatureStatusTracker.setHooked("StickerDownload");
            }
            if (factories > 0 && labelFieldRef != null) {
                FeatureStatusTracker.setHooked("ChatTranslate");
            } else if (FeatureFlags.translateMessages) {
                // Translate needs the row label field; without it the row never shows.
                ModuleLog.line(TAG + "⚠️ translate row unavailable: factories=" + factories + " labelField=" + (labelFieldRef != null));
                FeatureStatusTracker.setBroken("ChatTranslate");
            }
            io.github.somilkhan.instaeclipse2.mods.ghost.BulkUnsend.install(bridge, cl, messageClass);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "❌ " + t);
        }
    }

    /**
     * The menu renders our row but routes unknown actions to a dismiss-only branch, so attach our
     * own click handler to the row once it is on screen (found by its label), then close the menu.
     */
    private static void wireRowWhenShown(String label, java.util.function.Consumer<Activity> onTap) {
        android.app.Activity act = io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity();
        if (act == null) return;
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final int[] tries = {0};
        h.post(new Runnable() {
            @Override
            public void run() {
                android.view.View row = findRow(act.getWindow().getDecorView(), label);
                if (row == null) {
                    if (++tries[0] < 25) h.postDelayed(this, 80);
                    else ModuleLog.line(TAG + "row not found to wire: " + label);
                    return;
                }
                row.setOnClickListener(v -> {
                    onTap.accept(act);
                    act.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK));
                    act.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BACK));
                });
                ModuleLog.line(TAG + "row wired (" + row.getClass().getSimpleName() + ")");
            }
        });
    }

    /** The clickable row containing a TextView whose text is exactly {@code label}. */
    private static android.view.View findRow(android.view.View root, String label) {
        java.util.ArrayDeque<android.view.View> st = new java.util.ArrayDeque<>();
        st.push(root);
        while (!st.isEmpty()) {
            android.view.View v = st.pop();
            if (v instanceof android.widget.TextView tv && tv.isShown() && label.contentEquals(tv.getText())) {
                android.view.View r = tv;
                for (int i = 0; i < 4 && r.getParent() instanceof android.view.View p; i++) {
                    r = p;
                    if (r.isClickable()) return r;
                }
                return tv.getParent() instanceof android.view.View p ? p : tv;
            }
            if (v instanceof android.view.ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) st.push(g.getChildAt(i));
        }
        return null;
    }

    private static volatile String voiceMediaId;

    /** Sender of the voice clip (its Media's owner, like post downloads), else the chat name. */
    private static String voiceUsername(Object message) {
        try {
            if (message != null) {
                Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
                ArrayDeque<Object[]> q = new ArrayDeque<>();
                q.add(new Object[]{message, 0});
                while (!q.isEmpty() && seen.size() < 200) {
                    Object[] e = q.poll();
                    Object o = e[0];
                    int d = (int) e[1];
                    if (o == null || !seen.add(o)) continue;
                    if (IgModels.isMedia(o)) {
                        try {
                            Object id = o.getClass().getMethod("getId").invoke(o);
                            if (id instanceof String sid && !sid.isEmpty()) voiceMediaId = sid.split("_")[0];
                        } catch (Throwable ignored) {}
                        String u = FeedVideoDownloadHook.extractUsernameFromMediaObject(o);
                        if (u != null && !u.isEmpty()) return u;
                        continue;
                    }
                    if (d >= 3) continue;
                    String n = o.getClass().getName();
                    if (!n.startsWith("X.") && !n.startsWith("com.instagram.")) continue;
                    for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass())
                        for (Field f : k.getDeclaredFields()) {
                            if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || f.getType() == String.class) continue;
                            try { f.setAccessible(true); q.add(new Object[]{f.get(o), d + 1}); } catch (Throwable ignored) {}
                        }
                }
            }
            String chat = io.github.somilkhan.instaeclipse2.utils.ghost.ThreadNames.resolve(
                    io.github.somilkhan.instaeclipse2.utils.ghost.CurrentThreadTracker.currentThreadId());
            if (chat != null && !chat.isEmpty()) return chat.replaceAll("[^A-Za-z0-9._-]", "_");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ username: " + t);
        }
        return "voice";
    }

    /** Our injected row with this label (carried by the CARRIER action, so IG's own rows with the
     *  same text, e.g. its native "Translate", never match). */
    private static boolean isOurRow(Object row, String label, String carrier) {
        if (isInjectedRow(row, carrier)) return true;
        try {
            Field lf = labelFieldRef;
            return lf != null && label.equals(lf.get(row)) && carrier.equals(actionName(row));
        } catch (Throwable t) {
            return false;
        }
    }

    /** The row object we put into the menu, matched by identity and carried action. */
    private static boolean isInjectedRow(Object row, String carrier) {
        if (row == null) return false;
        if (CARRIER.equals(carrier)) return row == pendingVoiceRow;
        if (TRANSLATE_CARRIER.equals(carrier)) return row == pendingTranslateRow;
        if (BULK_CARRIER.equals(carrier)) return row == pendingBulkRow;
        return false;
    }

    private static volatile Field labelFieldRef;
    private static volatile String pendingText;
    // The rows we injected into the open menu and the voice URL resolved for them. Tap paths use
    // the identity of the row (and this URL) instead of re-reading the label field or the message,
    // both of which can be gone by the time the menu is tapped (Compose rebuilds, 15 s message
    // window). Falls back to the old lookups when IG hands over a different row instance.
    private static volatile Object pendingVoiceRow, pendingTranslateRow, pendingBulkRow;
    private static volatile String pendingVoiceUrl;
    private static volatile long pendingVoiceAt;

    private static String freshPendingVoiceUrl() {
        String url = pendingVoiceUrl;
        return url != null && System.currentTimeMillis() - pendingVoiceAt < 120000 ? url : null;
    }

    private static String downloadLabel() {
        Context c = io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper.currentApplication();
        return c != null ? I18n.t(c, R.string.ig_dl_title) : "Download";
    }

    private static String translateLabel() {
        Context c = io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper.currentApplication();
        return c != null ? I18n.t(c, R.string.ig_chat_translate_row) : "Translate with app";
    }

    private static volatile long lastTranslateAt;
    private static volatile long lastBulkAt;
    private static volatile Object pendingBulk;

    private static String bulkLabel() {
        Context c = io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper.currentApplication();
        return c != null ? I18n.t(c, R.string.ig_bulk_unsend_row) : "Unsend multiple";
    }

    /** Opens the bulk-unsend picker for the long-pressed message (several tap paths fire). */
    private static void bulkUnsend(Activity act) {
        if (System.currentTimeMillis() - lastBulkAt < 1500) return;
        lastBulkAt = System.currentTimeMillis();
        Object msg = pendingBulk != null ? pendingBulk : recentMessage();
        Activity a = act != null ? act : io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity();
        if (a == null) return;
        // after the menu has closed
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                () -> io.github.somilkhan.instaeclipse2.mods.ghost.BulkUnsend.show(a, msg), 250);
    }

    /** True when the menu list has a row carrying IG's {@code action}. */
    private static boolean hasRow(List<?> list, String action) {
        for (Object r : list) if (action.equals(actionName(r))) return true;
        return false;
    }

    /** Hands the long-pressed message's text to the user's translator app (same as comments). */
    private static void translate(Context ctx) {
        if (System.currentTimeMillis() - lastTranslateAt < 1500) return; // several tap paths fire
        lastTranslateAt = System.currentTimeMillis();
        String text = pendingText;
        if (text == null) {
            Object msg = recentMessage();
            text = msg != null ? messageText(msg) : null;
        }
        if (text == null) return;
        Context c = ctx != null ? ctx : io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity();
        if (c == null) c = io.github.somilkhan.instaeclipse2.compat.AndroidAppHelper.currentApplication();
        final Context host = c;
        final String t = text;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(
                () -> io.github.somilkhan.instaeclipse2.utils.core.TextTranslator.translate(host, t));
    }

    /**
     * The message's own text, found by shape rather than by (obfuscated) name: a String field
     * declared on the message object whose value is repeated inside its inner message model
     * (wrapper + model both carry the text). Ids ("mid.…", digits) are skipped. Falls back to the
     * single non-id String field when nothing repeats.
     */
    public static String messageText(Object msg) {
        try {
            List<String> own = new ArrayList<>();
            List<Object> children = new ArrayList<>();
            boolean textType = false; // the message type enum (TEXT on 451); skips media/stickers
            for (Class<?> k = msg.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                for (Field f : k.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                    f.setAccessible(true);
                    Object v = f.get(msg);
                    if (v instanceof Enum<?> e && ("TEXT".equals(e.name()) || "LINK".equals(e.name()))) textType = true;
                    if (v instanceof String s) { if (isTextLike(s)) own.add(s); }
                    else if (v != null && (v.getClass().getName().startsWith("X.") || v.getClass().getName().startsWith("com.instagram."))) children.add(v);
                }
            }
            if (own.isEmpty() || !textType) return null;
            Set<String> nested = new java.util.HashSet<>();
            for (Object c : children)
                for (Class<?> k = c.getClass(); k != null && k != Object.class; k = k.getSuperclass())
                    for (Field f : k.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType() != String.class) continue;
                        try { f.setAccessible(true); Object v = f.get(c); if (v instanceof String s) nested.add(s); } catch (Throwable ignored) {}
                    }
            // The text is stored twice on 451 (a field of the message class and one of its base
            // class); count both that and copies in a nested model.
            java.util.Map<String, Integer> seenCount = new java.util.HashMap<>();
            for (String s : own) seenCount.merge(s, 1, Integer::sum);
            String best = null;
            for (String s : own) {
                boolean repeated = seenCount.get(s) > 1 || nested.contains(s);
                if (repeated && (best == null || s.length() > best.length())) best = s;
            }
            if (best == null && own.size() == 1) best = own.get(0);
            return best;
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ text: " + t);
            return null;
        }
    }

    private static boolean isTextLike(String s) {
        if (s == null || s.trim().isEmpty()) return false;
        if (s.startsWith("mid.") || s.matches("[0-9]+")) return false;
        return true;
    }

    private static void dismissMenu() {
        android.app.Activity act = io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity();
        if (act == null) return;
        act.runOnUiThread(() -> {
            act.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK));
            act.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BACK));
        });
    }

    private static volatile long lastDownloadAt;

    private static void startDownload(Context ctx, String url) {
        if (url == null || url.isEmpty()) return;
        if (System.currentTimeMillis() - lastDownloadAt < 1500) return; // both tap paths fired
        if (ctx == null) ctx = io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity();
        if (ctx == null) {
            ModuleLog.line(TAG + "start: no activity");
            return;
        }
        lastDownloadAt = System.currentTimeMillis();
        voiceMediaId = null;
        Object msg = recentMessage();
        String user = voiceUsername(msg);
        String id = voiceMediaId != null ? voiceMediaId : String.valueOf(System.currentTimeMillis());
        String name = audioFilename(user, id);
        ModuleLog.line(TAG + "start: user=" + io.github.somilkhan.instaeclipse2.utils.log.LogRedact.id(user)
                + " media=" + io.github.somilkhan.instaeclipse2.utils.log.LogRedact.id(id) + " file=" + name);
        FeedVideoDownloadHook.downloadAudio(ctx, url, name, user);
    }

    /** The .mp4 name from {@link FeedVideoDownloadHook#buildFilename} as an .m4a audio name. */
    static String audioFilename(String user, String id) {
        return toAudioName(FeedVideoDownloadHook.buildFilename(user, "voice", id, true));
    }

    /** Replaces only the extension (a dot inside the id or user name must survive). */
    static String toAudioName(String base) {
        int dot = base.lastIndexOf('.');
        return (dot > 0 ? base.substring(0, dot) : base) + ".m4a";
    }

    private static final java.util.regex.Pattern URL_SIZE = java.util.regex.Pattern.compile("[-.]w(\\d{2,5})h(\\d{2,5})");

    /** Pixel area named in a CDN URL's cache key ("...-w1080h1920..."), or 0 when it has none. */
    private static long urlArea(String url) {
        java.util.regex.Matcher m = URL_SIZE.matcher(url);
        long best = 0;
        while (m.find()) best = Math.max(best, Long.parseLong(m.group(1)) * Long.parseLong(m.group(2)));
        return best;
    }

    /** The message's Media (its photo or video), found by its stable class name. */
    private static Object mediaOf(Object message) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Object[]> q = new ArrayDeque<>();
        q.add(new Object[]{message, 0});
        while (!q.isEmpty() && seen.size() < 300) {
            Object[] e = q.poll();
            Object o = e[0];
            int d = (int) e[1];
            if (o == null || !seen.add(o)) continue;
            if (IgModels.isMedia(o)) return o;
            if (d >= 3) continue;
            String n = o.getClass().getName();
            if (!n.startsWith("X.") && !n.startsWith("com.instagram.")) continue;
            for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass())
                for (Field f : k.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || f.getType() == String.class) continue;
                    try { f.setAccessible(true); q.add(new Object[]{f.get(o), d + 1}); } catch (Throwable ignored) {}
                }
        }
        return null;
    }

    /** Saves a DM photo/video (every item of a carousel) like posts: username in the name and
     *  the username subfolder, at the best quality the downloader finds. */
    private static void downloadDmMedia(Context ctx, Object media) {
        String user = FeedVideoDownloadHook.extractUsernameFromMediaObject(media);
        if (user == null || user.isEmpty()) user = voiceUsername(null);
        String id = null;
        try {
            Object v = media.getClass().getMethod("getId").invoke(media);
            if (v instanceof String sid && !sid.isEmpty()) id = sid.split("_")[0];
        } catch (Throwable ignored) {}
        final String fUser = user, fId = id != null ? id : String.valueOf(System.currentTimeMillis());
        io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(ctx, I18n.t(ctx, R.string.ig_toast_downloading), android.widget.Toast.LENGTH_SHORT).show();
        FeedVideoDownloadHook.executor.submit(() -> {
            try {
                List<String> urls = FeedVideoDownloadHook.extractAllUrlsFromMedia(ctx, media);
                // a single photo: IG's own URL is sized for the screen; take the largest version
                if (urls.size() == 1 && !FeedVideoDownloadHook.isVideoUrl(urls.get(0))) {
                    Object[] big = StoryDownloadHook.largestImage(media);
                    long igArea = urlArea(urls.get(0));
                    ModuleLog.line(TAG + "DM photo: largest=" + (big != null ? big[1] : null) + " ig=" + igArea);
                    if (big != null && igArea > 0 && (int) big[1] > igArea) urls.set(0, (String) big[0]);
                }
                ModuleLog.line(TAG + "DM media: " + urls.size() + " item(s), user=" + io.github.somilkhan.instaeclipse2.utils.log.LogRedact.id(fUser));
                if (urls.isEmpty()) throw new IllegalStateException("no media URL");
                boolean delegated = false, anyVideo = false;
                for (int i = 0; i < urls.size(); i++) {
                    String u = urls.get(i);
                    boolean video = FeedVideoDownloadHook.isVideoUrl(u);
                    anyVideo |= video;
                    String itemId = urls.size() > 1 ? fId + "_" + (i + 1) : fId;
                    delegated |= FeedVideoDownloadHook.downloadAndSave(ctx, u,
                            FeedVideoDownloadHook.buildFilename(fUser, "dm", itemId, video), video, fUser);
                }
                int saved = anyVideo ? R.string.ig_toast_video_saved : R.string.ig_toast_photo_saved;
                if (!delegated) FeedVideoDownloadHook.mainHandler.post(() -> io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(ctx,
                        I18n.t(ctx, saved), android.widget.Toast.LENGTH_SHORT).show());
            } catch (Throwable t) {
                ModuleLog.line(TAG + "DM media download failed: " + t);
                FeedVideoDownloadHook.mainHandler.post(() -> io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(ctx,
                        I18n.t(ctx, R.string.ig_toast_download_failed, String.valueOf(t.getMessage())), android.widget.Toast.LENGTH_SHORT).show());
            }
        });
    }

    private static String actionName(Object row) {
        try {
            Field f = row.getClass().getDeclaredFields()[0];
            for (Field g : row.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(g.getModifiers()) || !g.getType().isEnum()) continue;
                g.setAccessible(true);
                Object v = g.get(row);
                // the action enum is the constructor's 3rd param type; its values have names like REPLY
                if (v instanceof Enum<?> e && e.getDeclaringClass() == (saveMediaAction != null ? saveMediaAction.getClass() : e.getDeclaringClass())) {
                    String n = e.name();
                    if (n.equals(n.toUpperCase(java.util.Locale.ROOT)) && n.length() > 2) return n;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isSaveMedia(Object row) {
        for (Field f : row.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !f.getType().isEnum()) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(row);
                if (v instanceof Enum<?> e && CARRIER.equals(e.name())) return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static boolean hasAction(Object[] args, String name) {
        for (Object a : args) if (a instanceof Enum<?> e && name.equals(e.name())) return true;
        return false;
    }

    private static Object recentMessage() {
        return System.currentTimeMillis() - lastMessageAt < 15000 ? lastMessage : null;
    }

    /** Our injected row ("Download" / "Translate with app"), styled like an existing row. */
    private static Object buildRow(Constructor<?> ctor, Object template, Context ctx, String label, String iconName, String carrier) {
        try {
            Class<?>[] p = ctor.getParameterTypes();
            if (saveMediaAction == null) {
                for (Object v : p[2].getEnumConstants()) if (CARRIER.equals(((Enum<?>) v).name())) saveMediaAction = v;
            }
            if (saveMediaAction == null) return null;
            Object style = null;
            Integer icon = null;
            for (Field f : template.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if (f.getType() == p[1] && style == null) style = f.get(template);
                if (f.getType() == Integer.class && icon == null) icon = (Integer) f.get(template);
            }
            Context c = ctx != null ? ctx : io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity();
            if (c != null) {
                @SuppressWarnings("DiscouragedApi")
                int id = c.getResources().getIdentifier(iconName, "drawable", c.getPackageName());
                if (id != 0) icon = id;
            }
            ctor.setAccessible(true);
            Object action = saveMediaAction;
            for (Object v : p[2].getEnumConstants()) if (carrier.equals(((Enum<?>) v).name())) action = v;
            return ctor.newInstance(null, style, action, null, null, icon, null, label, null, null, null);
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ row: " + t);
            return null;
        }
    }

    /** audio_src of the message's voice clip, or null when it isn't a voice message. */
    private static boolean downloadEnabled() {
        return FeatureFlags.enableVoiceDownload || FeatureFlags.enableStickerDownload;
    }

    private static String downloadUrl(Object message) {
        String url = FeatureFlags.enableVoiceDownload ? audioUrl(message) : null;
        if (url == null && FeatureFlags.enableStickerDownload) {
            url = stickerUrl(message);
            if (url != null) lastStickerUrl = url;
        }
        return url;
    }

    static String stickerUrl(Object message) {
        if (animatedMediaClass == null || gifUrlClass == null) return null;
        try {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            ArrayDeque<Object[]> q = new ArrayDeque<>();
            q.add(new Object[]{message, 0});
            while (!q.isEmpty() && seen.size() < 300) {
                Object[] e = q.poll();
                Object o = e[0];
                int d = (int) e[1];
                if (o == null || !seen.add(o)) continue;
                if (storeStickerClass != null && storeStickerClass.isInstance(o)) {
                    String store = storeStickerUrl(o);
                    if (store != null) return store;
                    continue;
                }
                if (animatedMediaClass.isInstance(o)) {
                    String best = null;
                    for (Field f : io.github.somilkhan.instaeclipse2.utils.core.SafeReflect.fields(animatedMediaClass)) {
                        if (f.getType() != gifUrlClass || Modifier.isStatic(f.getModifiers())) continue;
                        f.setAccessible(true);
                        Object gif = f.get(o);
                        if (gif == null) continue;
                        for (Field g : io.github.somilkhan.instaeclipse2.utils.core.SafeReflect.fields(gifUrlClass)) {
                            if (g.getType() != String.class || Modifier.isStatic(g.getModifiers())) continue;
                            g.setAccessible(true);
                            if (!(g.get(gif) instanceof String u) || !u.startsWith("http")) continue;
                            String path = u.split("\\?", 2)[0].toLowerCase(Locale.ROOT);
                            if (path.endsWith(".gif")) return u;
                            if (best == null) best = u;
                        }
                    }
                    return best;
                }
                if (d >= 3) continue;
                String n = o.getClass().getName();
                if (!n.startsWith("X.") && !n.startsWith("com.instagram.")) continue;
                for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                    for (Field f : io.github.somilkhan.instaeclipse2.utils.core.SafeReflect.fields(k)) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || f.getType() == String.class) continue;
                        try { f.setAccessible(true); q.add(new Object[]{f.get(o), d + 1}); } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable t) {
            ModuleLog.line(TAG + "\u26a0\ufe0f sticker url: " + t);
        }
        return null;
    }

    private static String storeStickerUrl(Object sticker) throws ReflectiveOperationException {
        if (typedImageUrlClass == null || imageUrlClass == null) return null;
        String best = null;
        long bestArea = -1;
        for (Field f : io.github.somilkhan.instaeclipse2.utils.core.SafeReflect.fields(storeStickerClass)) {
            if (f.getType() != typedImageUrlClass || Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            Object typed = f.get(sticker);
            if (typed == null) continue;
            String type = null;
            Object image = null;
            for (Field g : io.github.somilkhan.instaeclipse2.utils.core.SafeReflect.fields(typedImageUrlClass)) {
                if (Modifier.isStatic(g.getModifiers())) continue;
                g.setAccessible(true);
                if (g.getType() == String.class) type = (String) g.get(typed);
                else if (imageUrlClass.isAssignableFrom(g.getType())) image = g.get(typed);
            }
            if (image == null) continue;
            String url = (String) imageUrlClass.getMethod("getUrl").invoke(image);
            long area = (long) (int) imageUrlClass.getMethod("getWidth").invoke(image)
                    * (int) imageUrlClass.getMethod("getHeight").invoke(image);
            ModuleLog.line(TAG + "store sticker: " + type + " " + area + " " + url);
            if (url != null && url.startsWith("http") && area > bestArea) { best = url; bestArea = area; }
        }
        return best;
    }

    private static volatile String lastStickerUrl;
    /** What the last {@link #audioUrl} walk saw (for the menu log). */
    private static volatile boolean lastAudioHadInfo;
    private static volatile boolean lastAudioMediaSeen;
    private static volatile int lastAudioVisited;

    /** Walks the message graph for audio: AudioInfo models, Media accessors, containers and
     *  audio-url fields. Bounded by object count and depth, so it always terminates. */
    static String audioUrl(Object message) {
        lastAudioHadInfo = false;
        lastAudioMediaSeen = false;
        lastAudioVisited = 0;
        if (audioMapper == null || audioInfoClass == null) {
            ModuleLog.line(TAG + "audio: mapper=" + (audioMapper != null) + " info=" + (audioInfoClass != null));
            return null;
        }
        try {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            ArrayDeque<Object[]> q = new ArrayDeque<>();
            q.add(new Object[]{message, 0});
            while (!q.isEmpty() && seen.size() < 300) {
                Object[] e = q.poll();
                Object o = e[0];
                int d = (int) e[1];
                if (o == null || !seen.add(o)) continue;
                lastAudioVisited = seen.size();
                if (audioInfoClass.isInstance(o)) {
                    lastAudioHadInfo = true;
                    String src = audioInfoSrc(o);
                    if (src != null) return src;
                    continue;
                }
                String n = o.getClass().getName();
                boolean ig = n.startsWith("X.") || n.startsWith("com.instagram.");
                // IG's own zero-arg accessors: Media -> AudioInfo, and the message's
                // Media getters (A0X/A0Y on 457) which read an Object field, so walking
                // fields alone can miss the media.
                if (ig && d <= 3) {
                    for (Method m : o.getClass().getMethods()) {
                        if (m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
                        Class<?> rt = m.getReturnType();
                        boolean media = IgModels.isMediaClass(rt.getName());
                        if (!media && !audioInfoClass.isAssignableFrom(rt)) continue;
                        try {
                            Object v = m.invoke(o);
                            if (v == null) continue;
                            if (media) lastAudioMediaSeen = true;
                            q.addLast(new Object[]{v, d + 1});
                        } catch (Throwable ignored) {}
                    }
                }
                // Content is often carried in a list/map rather than a direct field.
                if (o instanceof Iterable<?> it) {
                    if (d < 4) {
                        int added = 0;
                        for (Object x : it) {
                            if (x == null) continue;
                            q.addLast(new Object[]{x, d + 1});
                            if (++added >= 40) break;
                        }
                    }
                    continue;
                }
                if (o instanceof Map<?, ?> mp) {
                    if (d < 4) {
                        int added = 0;
                        for (Object x : mp.values()) {
                            if (x == null) continue;
                            q.addLast(new Object[]{x, d + 1});
                            if (++added >= 40) break;
                        }
                    }
                    continue;
                }
                if (o.getClass().isArray()) {
                    if (d >= 4 || o.getClass().getComponentType().isPrimitive()) continue;
                    int len = Math.min(java.lang.reflect.Array.getLength(o), 40);
                    for (int i = 0; i < len; i++) {
                        Object x = java.lang.reflect.Array.get(o, i);
                        if (x != null) q.addLast(new Object[]{x, d + 1});
                    }
                    continue;
                }
                if (d >= 4 || !ig) continue;
                for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                    for (Field f : k.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                        try {
                            f.setAccessible(true);
                            Object v = f.get(o);
                            if (v == null) continue;
                            if (v instanceof String s) {
                                // Plain-string audio models (protobuf AudioMessage.audioSrc_).
                                if (isAudioSrcName(f.getName()) && s.startsWith("http")) return s;
                                if (s.startsWith("http")) logUrlField(k, f, s);
                                continue;
                            }
                            // Visit likely audio/media fields first, so the object cap does
                            // not get used up by unrelated subtrees.
                            String ft = f.getType().getName();
                            if (ft.contains("Audio") || ft.contains("Voice") || ft.contains("Media"))
                                q.addFirst(new Object[]{v, d + 1});
                            else q.addLast(new Object[]{v, d + 1});
                        } catch (Throwable ignored) {}
                    }
                }
            }
            ModuleLog.line(TAG + "audio: none (visited=" + lastAudioVisited + " media=" + lastAudioMediaSeen + ")");
        } catch (Throwable t) {
            ModuleLog.line(TAG + "⚠️ audio url: " + t);
        }
        return null;
    }

    /** audio_src through IG's Map serializer, else the AudioInfoIntf audio-src getter itself. */
    private static String audioInfoSrc(Object info) {
        Object map = null;
        try {
            map = audioMapper.invoke(null, info);
            Object src = map instanceof Map<?, ?> m ? m.get("audio_src") : null;
            if (src instanceof String s && s.startsWith("http")) return s;
        } catch (Throwable t) {
            ModuleLog.line(TAG + "audio: map failed: " + t.getClass().getSimpleName());
        }
        try {
            Object direct = audioInfoClass.getMethod("BIH").invoke(info);
            if (direct instanceof String s && s.startsWith("http")) return s;
        } catch (Throwable ignored) {}
        ModuleLog.line(TAG + "audio: AudioInfo without audio_src ("
                + (map instanceof Map ? "keys=" + ((Map<?, ?>) map).keySet() : "map=" + map) + ")");
        return null;
    }

    /** A field name that carries an audio source URL, e.g. audioSrc_, audio_src, audioUrl. */
    static boolean isAudioSrcName(String name) {
        String n = name.toLowerCase(Locale.ROOT).replace("_", "");
        return n.contains("audiosrc") || n.contains("audiourl") || n.equals("audiosource");
    }

    /** URL-bearing fields seen this process, so the diagnostic stays one line per field. */
    private static final Set<String> loggedUrlFields = Collections.synchronizedSet(new java.util.HashSet<>());

    /** Normal-level diagnostic: shows which string fields of the message graph carry CDN URLs
     *  (redacted) when no audio source could be identified. */
    private static void logUrlField(Class<?> owner, Field f, String url) {
        if (url == null || !loggedUrlFields.add(owner.getName() + "." + f.getName())) return;
        ModuleLog.line(TAG + "audio: url field " + owner.getSimpleName() + "." + f.getName()
                + " = " + io.github.somilkhan.instaeclipse2.utils.log.LogRedact.url(url));
    }
}
