package io.github.somilkhan.instaeclipse2.Xposed;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;

import androidx.core.content.ContextCompat;

import org.luckypray.dexkit.DexKitBridge;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import io.github.somilkhan.instaeclipse2.xposedcompat.XC_MethodHook;
import io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge;
import io.github.somilkhan.instaeclipse2.xposedcompat.XposedHelpers;
import io.github.somilkhan.instaeclipse2.xposedcompat.XC_LoadPackage;
import io.github.somilkhan.instaeclipse2.mods.ads.AdBlocker;
import io.github.somilkhan.instaeclipse2.mods.feed.FeedPhotoZoomHook;
import io.github.somilkhan.instaeclipse2.mods.location.LocationSpoofHook;
import io.github.somilkhan.instaeclipse2.utils.log.Logging;
import io.github.somilkhan.instaeclipse2.mods.media.ForceReelQualityHook;
import io.github.somilkhan.instaeclipse2.mods.feed.HideSuggestedFeedItemsHook;
import io.github.somilkhan.instaeclipse2.mods.ads.TrackingLinkDisable;
import io.github.somilkhan.instaeclipse2.mods.devops.BuildExpiredPopupHook;
import io.github.somilkhan.instaeclipse2.mods.devops.DevOptionsUnlockHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostChannelMarkAsReadHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostDMMarkAsReadHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostDMSeenHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostEphemeralKeepHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostPermanentViewHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.ViewOnceBadgeHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.KeepUnsentMessagesHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostScreenshotDetectionHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostStorySeenHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostTypingIndicatorHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.GhostViewOnceHook;
import io.github.somilkhan.instaeclipse2.mods.ghost.ScreenshotPermissionHook;
import io.github.somilkhan.instaeclipse2.mods.media.FeedVideoDownloadHook;
import io.github.somilkhan.instaeclipse2.mods.media.PostDownloadContextMenuHook;
import io.github.somilkhan.instaeclipse2.mods.media.ProfilePicDownloadHook;
import io.github.somilkhan.instaeclipse2.mods.media.ReelDownloadHook;
import io.github.somilkhan.instaeclipse2.mods.media.StoryDownloadHook;
import io.github.somilkhan.instaeclipse2.mods.misc.CommentCopyHook;
import io.github.somilkhan.instaeclipse2.mods.misc.CaptionCopyContextMenuHook;
import io.github.somilkhan.instaeclipse2.mods.misc.DisableDoubleTapLikeHook;
import io.github.somilkhan.instaeclipse2.mods.misc.DisableStoryFlippingHook;
import io.github.somilkhan.instaeclipse2.mods.misc.DisableVideoAutoPlayHook;
import io.github.somilkhan.instaeclipse2.mods.misc.StoryMentionHook;
import io.github.somilkhan.instaeclipse2.mods.network.IGNetworkInterceptor;
import io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager;
import io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeEngine;
import io.github.somilkhan.instaeclipse2.mods.ui.theme.IgThemeHook;
import io.github.somilkhan.instaeclipse2.utils.core.CommonUtils;
import io.github.somilkhan.instaeclipse2.utils.core.DexKitCache;
import io.github.somilkhan.instaeclipse2.utils.core.SettingsManager;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureManager;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;


@SuppressLint("UnsafeDynamicallyLoadedCode")
/**
 * The module's bootstrap, shared by both entry points: {@code LegacyEntry} (assets/xposed_init,
 * legacy frameworks) and {@code ModernEntry} (META-INF/xposed/java_init.list, libxposed 102).
 * It references no framework API itself, so it loads on either. See docs/xposed-api-102.
 */
public class Module {
    // List of supported Instagram package names (maintained in CommonUtils)
    private static final List<String> SUPPORTED_PACKAGES = CommonUtils.SUPPORTED_PACKAGES;
    /** Read from hook/runtime threads, written once by the sweep thread: volatile + synchronized init. */
    public static volatile DexKitBridge dexKitBridge;
    /** Cap on DexKit's native parallel query threads (see initDexKitBridge). */
    private static final int DEXKIT_MAX_THREADS = 4;
    public static ClassLoader hostClassLoader;
    private static android.content.pm.ApplicationInfo hostAppInfo;
    /** Set once the background feature sweep has been started; attach must never start it twice. */
    private static final java.util.concurrent.atomic.AtomicBoolean featureSweepStarted =
            new java.util.concurrent.atomic.AtomicBoolean();
    /** Startup segment the guard marker covers: DexKit load/create + the whole feature sweep. */
    private static final String DEXKIT_SEGMENT = "DexKitInit";
    public static String moduleSourceDir;
    private static String moduleLibDir;

    // for dev usage
    /*
    public static void showToast(final String text) {
        new Handler(Looper.getMainLooper()).post(() -> io.github.somilkhan.instaeclipse2.utils.toast.IeToast.makeText(AndroidAppHelper.currentApplication().getApplicationContext(), text, Toast.LENGTH_LONG).show());
    }
    */

    /** The module APK, and its native library folder when the framework knows it (else derived). */
    public static void setModulePaths(String apkPath, String nativeLibDir) {
        moduleSourceDir = apkPath;
        io.github.somilkhan.instaeclipse2.xposedcompat.ModuleResources.setApkPath(apkPath);
        if (nativeLibDir != null && new java.io.File(nativeLibDir, "libdexkit.so").exists()) {
            moduleLibDir = nativeLibDir;
            return;
        }

        String abi = Build.SUPPORTED_ABIS[0];
        String abiFolder;
        if (abi.equalsIgnoreCase("arm64-v8a")) abiFolder = "arm64";
        else if (abi.equalsIgnoreCase("armeabi-v7a") || abi.equalsIgnoreCase("armeabi") || abi.equalsIgnoreCase("armv8i"))
            abiFolder = "arm";
        else if (abi.equalsIgnoreCase("x86")) abiFolder = "x86";
        else if (abi.equalsIgnoreCase("x86_64")) abiFolder = "x86_64";
        else abiFolder = abi;

        moduleLibDir = moduleSourceDir.substring(0, moduleSourceDir.lastIndexOf("/")) + "/lib/" + abiFolder;
    }

    public void handleLoadPackage(final XC_LoadPackage.LoadPackageParam lpparam) {
        // Ensure preferences are loaded


        // Hook into Instagram and its clones
        // Debug kill switch: `adb shell setprop debug.instaeclipse.off 1` loads the module but
        // installs no hooks (isolates crashes to the framework vs. this module).
        if (SUPPORTED_PACKAGES.contains(lpparam.packageName) && "1".equals(debugProp("debug.instaeclipse.off"))) {
            android.util.Log.i("Eclipse2", "debug.instaeclipse.off=1 -> no hooks installed");
            return;
        }
        if (SUPPORTED_PACKAGES.contains(lpparam.packageName)) {
            // Only the main app process: Instagram's helper processes (":fbns" push, browser,
            // video …) never show our features, so hooking them only costs startup time and memory.
            if (lpparam.processName != null && !lpparam.processName.equals(lpparam.packageName)) {
                return;
            }
            // Legacy framework = loud unsupported, skip-all (B3 3.2; spike verdict FAIL in
            // docs/audit/b3-backend-spike.md). ModuleLog.line also writes android.util.Log, so
            // this single call is the one error line; return before any install attempt.
            if (io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge.isLegacyUnsupported()) {
                ModuleLog.line("(Eclipse 2): legacy Xposed framework is unsupported in 1.0.0 - libxposed API 102 is required; no hooks installed");
                // C-18 best effort: register ONLY the prefs-ping responder (no feature
                // hooks) so the companion can tell legacy-unsupported apart from
                // "Instagram not running". Needs an Application context, which does
                // not exist yet at load-package time, so it comes from a single
                // Application.attach hook on the dual (xposedcompat) backend — the
                // same backend LegacyEntry selected. Any failure leaves the
                // skip-all behaviour above untouched.
                registerLegacyFrameworkSignal();
                return;
            }
            // Earliest point: catches crashes during our own hook setup too. (Eclipse2 crash pipeline)
            io.github.somilkhan.instaeclipse2.utils.crash.CrashReporter.install(lpparam.packageName);
            ModuleLog.line("(Eclipse 2): Xposed backend: " + io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge.backend().name());
            // The LSPatch embedding makes a few IG classes fail runtime verification on some
            // launches; those linkage errors are contained instead of killing the process.
            io.github.somilkhan.instaeclipse2.utils.crash.LinkageShield.install();
            try {
                // DexKit is created lazily inside the background sweep (see
                // initDexKitBridge): create() parses the host APK and is documented as
                // time-consuming, and a native abort inside it is exactly what the
                // startup guard's in-flight marker exists to blame. Nothing before the
                // sweep touches the bridge — the attach-time lifecycle hooks are
                // reflection-only.
                hostAppInfo = lpparam.appInfo;
                // Use the target app's ClassLoader
                hostClassLoader = lpparam.classLoader;

                // Call the method to hook the target app
                hookInstagram(lpparam);

            } catch (Throwable e) {
                // Throwable, not just Exception: a linkage failure raised while
                // registering the attach hook must not escape into the host process.
                ModuleLog.line("(Eclipse 2): Failed to initialize for " + lpparam.packageName + ": " + e.getMessage());
            }
        }
    }

    /** DexKitCache key set once every feature hook has been installed for this IG version. */
    private static final String CACHE_COMPLETE_KEY = "InstallComplete";
    /** Sweep staging clock: start of the current sweep / of the current group (sweep thread only). */
    private static long sweepStartMs, sweepGroupStartMs;

    /**
     * Logs how long the hook group ending here took (and the sweep total), then writes a
     * persisted checkpoint so an interrupted sweep's resolved queries survive the kill
     * instead of being re-scanned from zero next launch. Hooks themselves are re-installed
     * every process by design; the checkpoint protects the expensive query results, which
     * {@link DexKitCache#flush()} commits to disk at each group boundary.
     */
    private static void sweepGroupDone(String stage) {
        long now = android.os.SystemClock.elapsedRealtime();
        ModuleLog.line("(Eclipse 2): sweep group " + stage + " took "
                + (now - sweepGroupStartMs) + " ms (total " + (now - sweepStartMs) + " ms)");
        sweepGroupStartMs = now;
        if (dexKitBridge != null) {
            DexKitCache.saveCheckpoint(CACHE_COMPLETE_KEY, CACHE_COMPLETE_VALUE, stage);
            DexKitCache.flush();
        }
    }
    /** ...by this module build: a new build can bring new lookups, so its first launch is a cold
     *  one too (the old "1" marker predates DexKitQueryCache, whose entries that launch fills). */
    private static final String CACHE_COMPLETE_VALUE = String.valueOf(io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_CODE);

    /**
     * Loads libdexkit and creates the bridge, once, on the sweep's background thread.
     * DexKit 2.0.7 (pinned in gradle/libs.versions.toml) has exactly this shape upstream:
     * {@code DexKitBridge.create(apkPath)} is the documented entry point, and its only other
     * overloads take raw dex bytes or a ClassLoader + useMemoryDexFile flag — there is no
     * fail-soft boolean mode to switch to. Fail-soft therefore lives here: any throw, or a
     * bridge whose native token never initialised ({@code !isValid()}), leaves
     * {@link #dexKitBridge} null and the sweep degrades per-hook instead of aborting startup.
     * The caller wraps this in the startup guard's in-flight segment, so a native abort
     * inside create() is blamed on the segment at the next start.
     *
     * @return true when a usable bridge exists afterwards.
     */
    private static synchronized boolean initDexKitBridge() {
        if (dexKitBridge != null) return dexKitBridge.isValid();
        try {
            loadDexKit(hostAppInfo);
            DexKitBridge created = DexKitBridge.create(hostAppInfo.sourceDir);
            if (created == null || !created.isValid()) {
                ModuleLog.line("(Eclipse 2): DexKitBridge.create returned an invalid bridge");
                dexKitBridge = null;
                return false;
            }
            // DexKit parallelises scans natively; cap the pool so a cold sweep cannot
            // oversubscribe a small phone (and so the count is a chosen constant, not
            // whatever the native default happens to be).
            int threads = Math.min(DEXKIT_MAX_THREADS,
                    Math.max(1, Runtime.getRuntime().availableProcessors()));
            created.setThreadNum(threads);
            // create(String) opens only the base APK. Instagram installs with split APKs put
            // some dex files in the splits, so verify what was actually loaded: getDexNum()
            // plus the split count from the host info. A splits>0 / dexNum==1 result means
            // split dex files are NOT covered by this bridge (logged, not fatal — lookups
            // that miss degrade per-hook). DexKit 2.0.7 has no multi-path create(String).
            int dexNum = -1;
            try { dexNum = created.getDexNum(); } catch (Throwable ignored) {}
            int splits = hostAppInfo.splitSourceDirs == null ? 0 : hostAppInfo.splitSourceDirs.length;
            ModuleLog.line("(Eclipse 2): DexKitBridge ready threads=" + threads
                    + " dexNum=" + dexNum + " splits=" + splits);
            if (splits > 0 && dexNum == 1) {
                ModuleLog.line("(Eclipse 2): WARNING host has " + splits
                        + " split APK(s) but bridge loaded only the base dex (dexNum=1)");
            }
            dexKitBridge = created;
            // 457 string-table lookups need the APK path to read switch
            // tables (the offline harness inits this too — without it
            // table fallbacks like MaxUploadQuality never resolve).
            io.github.somilkhan.instaeclipse2.utils.core.StringTables.init(hostAppInfo.sourceDir);
            return true;
        } catch (Throwable e) {
            ModuleLog.line("(Eclipse 2): Failed to initialize DexKitBridge: " + e.getMessage());
            dexKitBridge = null;
            return false;
        }
    }

    /** Startup-guard key: Instagram versionCode + module build (versionCode + git sha). */
    private static String startupBuildKey(Context context) {
        String ig = "?";
        try {
            ig = String.valueOf(context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).getLongVersionCode());
        } catch (Throwable ignored) {
            // Stable fallback: the key stays consistent across launches and still
            // resets on a module build change via VERSION_CODE + GIT_SHA below.
        }
        return ig + "|" + io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_CODE
                + "|" + io.github.somilkhan.instaeclipse2.BuildConfig.GIT_SHA;
    }

    /**
     * Loads DexKit's native library whichever way this module was installed.
     *
     * Under a normal Xposed install the module APK is on disk and the platform has extracted its
     * libraries to {@code <app>/lib/<shortAbi>/}, which is what {@link #moduleLibDir} points at.
     * Under LSPatch the module is a copied APK with the libraries still inside it
     * ({@code …apk!/lib/<abi>/}), so the extracted path does not exist. Try the framework's own
     * library lookup first, then copy the library out of the module APK and load that.
     */
    private static void loadDexKit(android.content.pm.ApplicationInfo appInfo) {
        File extracted = moduleLibDir != null ? new File(moduleLibDir, "libdexkit.so") : null;
        if (extracted != null && extracted.isFile()) {
            System.load(extracted.getAbsolutePath());
            return;
        }

        try {
            System.loadLibrary("dexkit");
            return;
        } catch (Throwable ignored) {
            // The module classloader of some loaders does not map the APK's libraries.
        }

        Set<String> packaged = packagedDexKitAbis();
        // A directory install (or an unreadable module APK) gives no packaged-ABI list here.
        // Try every process-compatible device ABI so the extraction attempt reports the real
        // missing path instead of a vague "no candidate" error.
        Set<String> available = packaged.isEmpty()
                ? new LinkedHashSet<>(java.util.Arrays.asList(Build.SUPPORTED_ABIS))
                : packaged;
        List<String> candidates = DexKitAbi.candidates(
                Build.SUPPORTED_ABIS, available, android.os.Process.is64Bit());
        if (candidates.isEmpty()) {
            throw new UnsatisfiedLinkError("no compatible libdexkit.so in " + moduleSourceDir
                    + " (device ABIs " + java.util.Arrays.toString(Build.SUPPORTED_ABIS)
                    + ", packaged " + packaged + ")");
        }

        List<String> failures = new ArrayList<>();
        for (String abi : candidates) {
            try {
                File library = extractDexKit(abi, appInfo);
                // Android 15+ refuses to dlopen a writable .so (W^X): the extracted
                // file starts rw------- from FileOutputStream, so drop every write bit.
                if (!DexKitLibrary.makeReadOnlyForLoad(library)) {
                    throw new java.io.IOException("cannot make " + library + " read-only for loading");
                }
                System.load(library.getAbsolutePath());
                ModuleLog.line("(Eclipse 2) libdexkit.so loaded for " + abi
                        + " (pageSize=" + pageSizeBytes() + ") from " + library);
                return;
            } catch (Throwable failure) {
                // A foreign-bitness or unreadable variant can fail; try the next packaged ABI
                // the process supports before giving up.
                failures.add(abi + ": " + failure);
            }
        }
        throw new UnsatisfiedLinkError(
                "libdexkit.so could not be loaded from " + moduleSourceDir
                        + " (pageSize=" + pageSizeBytes() + "); tried " + failures);
    }

    /** Page size for the 16 KB compatibility diagnostics; -1 when the platform call is unavailable. */
    private static long pageSizeBytes() {
        try {
            return android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** ABI directories inside this module APK that carry DexKit's native library. */
    private static Set<String> packagedDexKitAbis() {
        Set<String> abis = new LinkedHashSet<>();
        if (moduleSourceDir == null) return abis;
        try (ZipFile apk = new ZipFile(moduleSourceDir)) {
            Enumeration<? extends ZipEntry> entries = apk.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.startsWith("lib/") || !name.endsWith("/libdexkit.so")) continue;
                String[] parts = name.split("/");
                if (parts.length == 3) abis.add(parts[1]);
            }
        } catch (Throwable ignored) {
            // Not a zip (directory install) or unreadable: the caller reports the mismatch.
        }
        return abis;
    }

    /** Copies the requested ABI's library out of the module APK (idempotent). */
    private static File extractDexKit(String abi, android.content.pm.ApplicationInfo appInfo) throws java.io.IOException {
        File dir = new File(appInfo.dataDir, "code_cache/eclipse2");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new java.io.IOException("cannot create " + dir);
        }
        try (ZipFile apk = new ZipFile(moduleSourceDir)) {
            ZipEntry entry = apk.getEntry("lib/" + abi + "/libdexkit.so");
            if (entry == null) {
                throw new java.io.FileNotFoundException("lib/" + abi + "/libdexkit.so in " + moduleSourceDir);
            }
            // Include the entry CRC in the extracted name: a module update must not keep loading
            // a lib copied from the previous APK. In particular, a pre-16 KB lib cached here
            // would keep failing on a 16 KB-page device even after the bundle was fixed.
            File library = new File(dir,
                    "libdexkit-" + abi + "-" + Long.toHexString(entry.getCrc()) + ".so");
            if (!library.isFile() || library.length() == 0) {
                File temp = new File(dir, library.getName() + ".tmp");
                try (InputStream in = apk.getInputStream(entry);
                        OutputStream out = new FileOutputStream(temp)) {
                    byte[] buffer = new byte[64 * 1024];
                    for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                        out.write(buffer, 0, read);
                    }
                }
                if (!temp.renameTo(library)) {
                    java.nio.file.Files.move(
                            temp.toPath(), library.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
            return library;
        }
    }

    private static java.util.Set<String> skipped;

    /** Debug bisect switch: `setprop debug.instaeclipse.skip A,B` skips those hook installs. */
    static boolean skip(String name) {
        if (skipped == null) {
            skipped = new java.util.HashSet<>();
            for (String prop : new String[]{"skip", "skip2", "skip3", "skip4", "skip5", "skip6"}) // props max 91 chars each
                for (String k : debugProp("debug.instaeclipse." + prop).split(",")) if (!k.trim().isEmpty()) skipped.add(k.trim());
            if (!skipped.isEmpty()) ModuleLog.line("(Eclipse 2) debug skip: " + skipped);
        }
        return skipped.contains(name);
    }

    /**
     * Like {@link #skip}, for a hook that needs DexKit: also skipped when the native bridge
     * never initialized. Non-DexKit hooks keep their plain {@link #skip} calls and still run,
     * so an unavailable bridge degrades the DexKit features instead of the whole sweep.
     */
    static boolean skipDexKit(String name) {
        return dexKitBridge == null || skip(name);
    }

    /** Reads a system property (debug switches); empty string when unavailable. */
    static String debugProp(String key) {
        try {
            Object v = Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, key);
            return v instanceof String ? (String) v : "";
        } catch (Throwable t) {
            return "";
        }
    }

    private void hookInstagram(XC_LoadPackage.LoadPackageParam lpparam) {

        try {


            XposedHelpers.findAndHookMethod("android.app.Application", lpparam.classLoader, "attach", Context.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);
                    // Install CommentCopyButtonHook BEFORE Instagram's Application.attach() runs
                    // so we catch any ViewBinding pre-inflation that happens during attach()
                    Context context = (Context) param.args[0];
                    if (param.thisObject instanceof android.app.Application app)
                        io.github.somilkhan.instaeclipse2.xposedcompat.AndroidAppHelper.setCurrentApplication(app);
                    SettingsManager.init(context);
                    SettingsManager.loadAllFlags(context);

                    // Before Instagram reads anything about the device; a change applies on the next start.
                    io.github.somilkhan.instaeclipse2.mods.misc.DeviceSpoofHook.apply(lpparam.classLoader);
                    io.github.somilkhan.instaeclipse2.mods.misc.DeviceSpoofHook.syncOverrides(context);

                    // Init DexKit cache — invalidates when IG *or* the InstaEclipse module
                    // build changes, so new matchers are not skipped via stale descriptors.
                    // Must run before any hook that calls DexKitCache.isCacheValid().
                    try {
                        android.content.pm.PackageInfo pi =
                                context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
                        long vc = pi.getLongVersionCode();
                        DexKitCache.init(context, String.valueOf(vc), CACHE_COMPLETE_VALUE);
                        // Seed-test switch: adb shell setprop debug.instaeclipse.clearcache 1
                        // wipes the runtime cache first, so the bundled seed is exercised exactly
                        // like a fresh install. Never runs unless the property is set.
                        if ("1".equals(debugProp("debug.instaeclipse.clearcache"))) {
                            DexKitCache.clearCache();
                            DexKitCache.init(context, String.valueOf(vc), CACHE_COMPLETE_VALUE);
                        }
                    } catch (Throwable e) {
                        ModuleLog.line("(DexKitCache) ❌ init failed: " + e.getMessage());
                    }

                    // Settings entry (long-press the search pill) lives on the main activity's
                    // onCreate/onResume. Install those reflection-only hooks NOW: the background
                    // DexKit sweep can take minutes on a cold cache, and until it reached the
                    // sweep the entry would not exist at all. Only the DexKit bottom-sheet half
                    // waits for the sweep (UIHookManager.mainActivity); the lifecycle half is
                    // guarded inside UIHookManager, so the sweep call later is a no-op.
                    try {
                        if (!skip("instagramUI")) new UIHookManager().installLifecycleHooks(lpparam.classLoader);
                    } catch (Throwable th) {
                        ModuleLog.line("(Eclipse 2 | InstagramUI early): ❌ Failed to hook: " + th);
                    }
                }

                @Override
                protected void afterHookedMethod(MethodHookParam param) { io.github.somilkhan.instaeclipse2.utils.core.JitGuard.tick(param.method);

                    // Setup context, preferences
                    Context context = (Context) param.args[0];
                    // Register the protected companion bridge before any optional sync, cache, or
                    // DexKit work. A startup failure must not make diagnostics and settings IPC
                    // silently unavailable.
                    registerSyncReceiver(context);
                    io.github.somilkhan.instaeclipse2.utils.i18n.ResourceDiagnostics.runOnce(context);
                    SettingsManager.init(context);
                    // Settings changed in the companion while Instagram wasn't running.
                    io.github.somilkhan.instaeclipse2.utils.core.CompanionSync.pull(context);
                    SettingsManager.loadAllFlags(context);
                    // ...and the other way: bring the companion's copy up to date with changes
                    // made in this menu (newer side wins per key, see PrefsMerge).
                    io.github.somilkhan.instaeclipse2.utils.core.CompanionSync.pushAsync(context);
                    // ...and while it sat frozen in the background: check again on every resume.
                    if (param.thisObject instanceof android.app.Application) {
                        io.github.somilkhan.instaeclipse2.utils.ghost.CurrentConversation.registerApplication((android.app.Application) param.thisObject);
                        ((android.app.Application) param.thisObject).registerActivityLifecycleCallbacks(
                                new android.app.Application.ActivityLifecycleCallbacks() {
                                    @Override public void onActivityResumed(android.app.Activity a) {
                                        io.github.somilkhan.instaeclipse2.utils.core.CompanionSync.pullAsync(a);
                                    }
                                    @Override public void onActivityCreated(android.app.Activity a, Bundle b) {}
                                    @Override public void onActivityStarted(android.app.Activity a) {}
                                    @Override public void onActivityPaused(android.app.Activity a) {}
                                    @Override public void onActivityStopped(android.app.Activity a) {}
                                    @Override public void onActivitySaveInstanceState(android.app.Activity a, Bundle b) {}
                                    @Override public void onActivityDestroyed(android.app.Activity a) {}
                                });
                    }

                    // In-app log viewer: every ModuleLog.line(...) call across the hook codebase
                    // appends to this buffer, which the companion app can read via IPC.
                    Logging.init(context, "eclipse2_module.log");
                    logSessionBanner(context);
                    LegacyModuleCheck.schedule(context);
                    // Mirror the buffer into a file owned by the companion app (LogMirrorProvider)
                    // so its Logs tab works even when Instagram is backgrounded or killed.
                    Logging.enableMirror(context);
                    // Hand pending/previous-session crash reports to the companion.
                    io.github.somilkhan.instaeclipse2.utils.crash.CrashReporter.onAppReady(context);

                    // Pull downloader path from companion app's cache so it's available even
                    // when Instagram was started without ever receiving the sync broadcast.
                    try {
                        String path = io.github.somilkhan.instaeclipse2.xposedcompat.CompanionPrefs.getString("downloaderCustomPath", "");
                        String uri  = io.github.somilkhan.instaeclipse2.xposedcompat.CompanionPrefs.getString("downloaderCustomUri",  "");
                        if (!path.isEmpty()) FeatureFlags.downloaderCustomPath = path;
                        if (!uri.isEmpty())  FeatureFlags.downloaderCustomUri  = uri;
                    } catch (Throwable ignored) {
                    }

                    FeatureManager.refreshFeatureStatus(); // Update internal feature states


                    try {
                        UIHookManager.registerConfigImportReceiver(context);
                    } catch (Throwable e) {
                        ModuleLog.line("(Eclipse 2 | ImportReceiver): ❌ " + e.getMessage());
                    }
                    try {
                        UIHookManager.registerSettingsRestoreReceiver(context);
                        io.github.somilkhan.instaeclipse2.mods.media.DataBackup.registerRestoreReceiver(context);
                    } catch (Throwable e) {
                        ModuleLog.line("(Eclipse 2 | RestoreReceiver): ❌ " + e.getMessage());
                    }
                    final Runnable installFeatureHooks = () -> {
                    sweepStartMs = android.os.SystemClock.elapsedRealtime();
                    sweepGroupStartMs = sweepStartMs;
                    String resumedStage = DexKitCache.checkpointStage(
                            DexKitCache.loadString(CACHE_COMPLETE_KEY), CACHE_COMPLETE_VALUE);
                    if (resumedStage != null) {
                        // A previous process died mid-sweep. Its resolved queries were
                        // flushed at each group checkpoint; this process re-installs the
                        // hooks (required every process) from those persisted results.
                        ModuleLog.line("(Eclipse 2): resuming interrupted sweep, previous checkpoint stage="
                                + resumedStage);
                    }
                    UIHookManager instagramUI = new UIHookManager();
                    // The bottom-sheet half of the menu resolves through DexKit; the
                    // lifecycle half was already installed at attach.
                    try {
                        if (!skipDexKit("instagramUI")) instagramUI.mainActivity(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | InstagramUI): ❌ Failed to hook");
                    }

                    IGNetworkInterceptor interceptor = new IGNetworkInterceptor();

                    // --- Feature Hooks ---

                    // home feed shows only accounts you follow
                    // (installed first in the sweep: the feed request can start seconds after
                    // launch, so this hook must be in place before the slow groups run)
                    try {
                        if (!skipDexKit("FollowingOnlyFeedHook")) new io.github.somilkhan.instaeclipse2.mods.feed.FollowingOnlyFeedHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | FollowingOnlyFeed): ❌ Failed to hook");
                    }

                    // Developer Options
                    try {
                        // Runs with a null bridge too: it reports "DexKit unavailable" as the
                        // DevOptions health reason instead of silently doing nothing.
                        if (!skip("DevOptionsUnlockHook")) new DevOptionsUnlockHook().handleDevOptions(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | DevOptions): ❌ Failed to hook");
                    }

                    sweepGroupDone("dev");
                    // Ghost Mode
                    try {
                        if (!skipDexKit("GhostDMSeenHook")) new GhostDMSeenHook().handleSeenBlock(dexKitBridge); // DM Seen
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostSeen): ❌ Failed to hook");
                    }
                    try {
                        if (!skip("GhostDMMarkAsReadHook")) new GhostDMMarkAsReadHook(moduleSourceDir).install(lpparam.classLoader); // Mark as Read Button
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostSeen): ❌ Failed to hook");
                    }
                    try {
                        if (!skip("GhostChannelMarkAsReadHook")) new GhostChannelMarkAsReadHook().install(lpparam.classLoader); // Channel Mark as Read Button
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostSeen): ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("GhostTypingIndicatorHook")) new GhostTypingIndicatorHook().handleTypingBlock(dexKitBridge); // DM Typing
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostTyping): ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("GhostScreenshotDetectionHook")) new GhostScreenshotDetectionHook().handleScreenshotBlock(dexKitBridge); // Screenshot
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostScreenshot): ❌ Failed to hook");
                    }

                    try {
                        if (!skip("ScreenshotPermissionHook")) new ScreenshotPermissionHook().install(lpparam.classLoader); // Allow Screenshots
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ScreenshotPermission): ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("GhostViewOnceHook")) new GhostViewOnceHook().handleViewOnceBlock(dexKitBridge); // View Once
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostViewOnce): ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("GhostStorySeenHook")) new GhostStorySeenHook().handleStorySeenBlock(dexKitBridge); // Story Seen
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | GhostStorySeen): ❌ Failed to hook");
                    }
                    try {
                        if (dexKitBridge != null) io.github.somilkhan.instaeclipse2.utils.ghost.CurrentConversation.install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CurrentConversation): ❌ Failed to hook");
                    }

                    try {
                        io.github.somilkhan.instaeclipse2.mods.ghost.ConversationMenuHook.install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ConversationMenu): ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("KeepUnsentMessagesHook")) new KeepUnsentMessagesHook().install(dexKitBridge, lpparam.classLoader); // Keep Unsent
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | KeepUnsent): ❌ Failed to hook");
                    }

                    try {
                        if (!skip("UnsentThreadButtonHook")) new io.github.somilkhan.instaeclipse2.mods.ghost.UnsentThreadButtonHook().install(lpparam.classLoader); // per-thread unsent button
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | UnsentBtn): ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("HideChatsHook")) new io.github.somilkhan.instaeclipse2.mods.ghost.HideChatsHook().install(dexKitBridge, lpparam.classLoader); // Hide Specific Chats
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | HideChats): ❌ Failed to hook");
                    }

                    try {
                        if (!skip("CustomFontHook")) new io.github.somilkhan.instaeclipse2.mods.ui.CustomFontHook().install(lpparam.classLoader); // Custom UI font
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CustomFont): ❌ Failed to hook");
                    }

                    io.github.somilkhan.instaeclipse2.mods.ui.RemoveMetaAIHook metaAi = new io.github.somilkhan.instaeclipse2.mods.ui.RemoveMetaAIHook();
                    try {
                        if (!skip("metaAi")) metaAi.install(lpparam.classLoader);              // composer/search XML layouts
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | RemoveMetaAI): ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("metaAi")) metaAi.installReels(dexKitBridge, lpparam.classLoader); // reels Litho unit (#179)
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | RemoveMetaAI): ❌ Failed to hook");
                    }

                    sweepGroupDone("ghost-metaai");
                    // Disable Repost (feed + reels) — UI/action level; network drop is ineffective
                    try {
                        if (!skipDexKit("DisableRepostHook")) new io.github.somilkhan.instaeclipse2.mods.ui.DisableRepostHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | DisableRepost): ❌ Failed to hook");
                    }

                    try {
                        if (!skip("LockDirectMessagesHook")) new io.github.somilkhan.instaeclipse2.mods.ui.LockDirectMessagesHook().install(lpparam.classLoader); // Lock DMs (#182)
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | LockDMs): ❌ Failed to hook");
                    }

                    // Hide in-feed widget units (suggested users panels, surveys, carousels, etc.)
                    try {
                        if (!skipDexKit("HideSuggestedFeedItemsHook")) new HideSuggestedFeedItemsHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | HideSuggested): ❌ Failed to hook");
                    }

                    sweepGroupDone("feed");
                    // Ads Blocker
                    try {
                        if (!skipDexKit("AdBlocker")) new AdBlocker().disableSponsoredContent(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | AdBlocker): ❌ Failed to hook");
                    }

                    // tracking link disable
                    try {
                        if (!skip("TrackingLinkDisable")) new TrackingLinkDisable().disableTrackingLinks(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | TrackingLinkDisable): ❌ Failed to hook");
                    }

                    // Exact timestamps instead of "3h ago" (#232)
                    try {
                        if (!skipDexKit("ExactTimestampHook")) new io.github.somilkhan.instaeclipse2.mods.misc.ExactTimestampHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ExactTime): ❌ Failed to hook");
                    }

                    // Auto-expand feed captions (#246)
                    try {
                        if (!skipDexKit("ExpandCaptionsHook")) new io.github.somilkhan.instaeclipse2.mods.feed.ExpandCaptionsHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ExpandCaptions): ❌ Failed to hook");
                    }

                    // Hide community notes (#259)
                    try {
                        if (!skipDexKit("HideCommunityNotesHook")) new io.github.somilkhan.instaeclipse2.mods.feed.HideCommunityNotesHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CommunityNotes): ❌ Failed to hook");
                    }

                    sweepGroupDone("ads-feedflags");
                    // Extras: tapping a reel mutes instead of pausing
                    try {
                        if (!skipDexKit("ReelsControlsHook")) new io.github.somilkhan.instaeclipse2.mods.extras.ReelsControlsHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | Reels): ❌ Failed to hook: " + t);
                    }

                    // Reels viewer: hide the comment bar
                    try {
                        if (!skip("HideReelsCommentBarHook")) io.github.somilkhan.instaeclipse2.mods.ui.HideReelsCommentBarHook.install();
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | ReelsCommentBar): ❌ Failed to hook: " + t);
                    }

                    // Extras: lift the 5-account limit
                    try {
                        if (!skipDexKit("AccountLimitHook")) new io.github.somilkhan.instaeclipse2.mods.extras.AccountLimitHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | UnlimitedAccounts): ❌ Failed to hook: " + t);
                    }

                    // Extras: keep Instagram's realtime connection down (appear offline)
                    try {
                        if (!skip("AirplaneModeHook")) new io.github.somilkhan.instaeclipse2.mods.extras.AirplaneModeHook().install(hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | Airplane): ❌ Failed to hook: " + t);
                    }

                    // Extras: pick the largest image candidate
                    try {
                        if (!skipDexKit("HighResolutionImageHook")) new io.github.somilkhan.instaeclipse2.mods.extras.HighResolutionImageHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | HighResImages): ❌ Failed to hook: " + t);
                    }

                    // Extras: skip contact/location onboarding pages
                    try {
                        if (!skipDexKit("OnboardingPromptHook")) new io.github.somilkhan.instaeclipse2.mods.extras.OnboardingPromptHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | Onboarding): ❌ Failed to hook: " + t);
                    }

                    // Extras: add FLAG_IMMUTABLE to IG's legacy push registration intent
                    try {
                        if (!skip("NotificationRegistrationHook")) new io.github.somilkhan.instaeclipse2.mods.extras.NotificationRegistrationHook().install();
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | NotificationFix): ❌ Failed to hook: " + t);
                    }

                    // Extras: group Instagram's notifications with a counted summary
                    try {
                        if (!skip("NotificationGroupsHook")) new io.github.somilkhan.instaeclipse2.mods.extras.NotificationGroupsHook().install();
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | NotificationGroups): ❌ Failed to hook: " + t);
                    }

                    // Startup tab
                    try {
                        if (!skip("StartupTabHook")) new io.github.somilkhan.instaeclipse2.mods.ui.StartupTabHook().install(hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | StartupTab): ❌ Failed to hook: " + t);
                    }

                    // Back on the home feed leaves Instagram (#272)
                    try {
                        if (!skip("BackLeavesHomeHook")) new io.github.somilkhan.instaeclipse2.mods.ui.BackLeavesHomeHook().install(hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse2|BackLeavesHome): ❌ Failed to hook: " + t);
                    }

                    // Extras: no swipe to camera from the feed
                    try {
                        if (!skip("SwipeToCameraHook")) new io.github.somilkhan.instaeclipse2.mods.extras.SwipeToCameraHook().install(hostClassLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | SwipeCamera): ❌ Failed to hook: " + t);
                    }

                    // "Follows you" label on profiles (#239)
                    try {
                        if (!skipDexKit("ProfileFollowsYouHook")) new io.github.somilkhan.instaeclipse2.mods.ui.ProfileFollowsYouHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | FollowsYou): ❌ Failed to hook");
                    }

                    // Playback speed for feed videos + forced reel seek bar (#247)
                    try {
                        if (!skipDexKit("PlaybackSpeedHook")) new io.github.somilkhan.instaeclipse2.mods.media.PlaybackSpeedHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | PlaybackSpeed): ❌ Failed to hook");
                    }

                    // Hide the DM Notes tray (#241)
                    try {
                        if (!skipDexKit("HideNotesTrayHook")) new io.github.somilkhan.instaeclipse2.mods.ui.HideNotesTrayHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | NotesTray): ❌ Failed to hook");
                    }

                    // Download DM voice messages (#223)
                    try {
                        if (!skipDexKit("VoiceMessageDownloadHook")) new io.github.somilkhan.instaeclipse2.mods.media.VoiceMessageDownloadHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|VoiceDL) ❌ Failed to hook");
                    }

                    // Send keyboard GIFs as animated media in DMs
                    try {
                        if (!skipDexKit("KeyboardGifHook")) new io.github.somilkhan.instaeclipse2.mods.media.KeyboardGifHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | KeyboardGifs): ❌ Failed to hook");
                    }

                    // Keep DM edit history (#243)
                    try {
                        if (!skipDexKit("EditHistoryHook")) new io.github.somilkhan.instaeclipse2.mods.ghost.EditHistoryHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|EditHistory) ❌ Failed to hook");
                    }

                    // Jump to the first message of a DM (#244)
                    try {
                        if (!skip("JumpToFirstMessageHook")) new io.github.somilkhan.instaeclipse2.mods.ghost.JumpToFirstMessageHook().install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|JumpFirst) ❌ Failed to hook");
                    }
                    try {
                        if (!skip("ReadReceiptChatHook")) new io.github.somilkhan.instaeclipse2.mods.ghost.ReadReceiptChatHook().install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|JumpFirst) ❌ Failed to hook");
                    }

                    // Search your story viewers (Plus-style)
                    try {
                        if (!skipDexKit("StoryViewerSearchHook")) new io.github.somilkhan.instaeclipse2.mods.ui.StoryViewerSearchHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|ViewerSearch) ❌ Failed to hook");
                    }

                    // Search inside the comments sheet (#230)
                    try {
                        if (!skipDexKit("CommentSearchHook")) new io.github.somilkhan.instaeclipse2.mods.misc.CommentSearchHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|CommentSearch) ❌ Failed to hook");
                    }

                    // Export a DM chat to HTML (#225)
                    try {
                        if (!skipDexKit("ChatExportHook")) new io.github.somilkhan.instaeclipse2.mods.ghost.ChatExportHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|ChatExport) ❌ Failed to hook");
                    }

                    // Export followers / following to CSV (#224)
                    try {
                        if (!skipDexKit("FollowListExportHook")) new io.github.somilkhan.instaeclipse2.mods.misc.FollowListExportHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|FollowExport) ❌ Failed to hook");
                    }

                    // Like undo window (#235) — after HideSuggestedFeedItemsHook (has_liked getter)
                    try {
                        if (!skipDexKit("LikeUndoHook")) new io.github.somilkhan.instaeclipse2.mods.misc.LikeUndoHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | LikeUndo): ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("FollowConfirmHook")) new io.github.somilkhan.instaeclipse2.mods.misc.FollowConfirmHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | FollowConfirm): ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("ProfileMenuHook")) new io.github.somilkhan.instaeclipse2.mods.ui.ProfileMenuHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|ProfileMenu) ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("PostCountSpoof")) io.github.somilkhan.instaeclipse2.mods.feed.PostCountSpoof.install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|ProfileMenu) ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("ProfileSpoofHook")) new io.github.somilkhan.instaeclipse2.mods.ui.ProfileSpoofHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|ProfileSpoof) ❌ Failed to hook");
                    }

                    // Hide "Create group" on the DM share sheet (#240)
                    try {
                        if (!skip("ShareSheetCleanupHook")) new io.github.somilkhan.instaeclipse2.mods.ui.ShareSheetCleanupHook().install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ShareSheet): ❌ Failed to hook");
                    }

                    // Open links in the external browser (#229)
                    try {
                        if (!skip("ExternalBrowserHook")) new io.github.somilkhan.instaeclipse2.mods.misc.ExternalBrowserHook().install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ExternalBrowser): ❌ Failed to hook");
                    }

                    sweepGroupDone("extras-dm");
                    // Miscellaneous
                    try {
                        if (!skipDexKit("DisableStoryFlippingHook")) new DisableStoryFlippingHook().handleStoryFlippingDisable(dexKitBridge); // Story Flipping
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryFlipping): ❌ Failed to hook");
                    }

                    // Story Mentions
                    try {
                        if (!skipDexKit("StoryMentionHook")) new StoryMentionHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryMentions): ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("StoryLinksHook")) new io.github.somilkhan.instaeclipse2.mods.misc.StoryLinksHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryMentions): ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("StoryInfoHook")) new io.github.somilkhan.instaeclipse2.mods.misc.StoryInfoHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryMentions): ❌ Failed to hook");
                    }

                    // Comment Copy
                    try {
                        if (!skipDexKit("CommentCopyHook")) new CommentCopyHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CopyComment): ❌ Failed to hook");
                    }

                    // Comment GIF favorites (rows in the comment copy popup)
                    try {
                        if (!skipDexKit("CommentGifFavoritesHook")) new io.github.somilkhan.instaeclipse2.mods.misc.CommentGifFavoritesHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CommentGifFavorites): ❌ Failed to hook");
                    }

                    // Comment photo zoom
                    try {
                        if (!skipDexKit("CommentPhotoZoomHook")) new io.github.somilkhan.instaeclipse2.mods.misc.CommentPhotoZoomHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CommentPhotoZoom): ❌ Failed to hook");
                    }

                    // Caption Copy
                    try {
                        if (!skipDexKit("CaptionCopyContextMenuHook")) new CaptionCopyContextMenuHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | Caption): ❌ Failed to hook");
                    }

                    // Disable Double Tap to Like
                    try {
                        if (!skipDexKit("DisableDoubleTapLikeHook")) new DisableDoubleTapLikeHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | DoubleTapLike): ❌ Failed to hook");
                    }
                    // ...and in comments and DMs
                    try {
                        if (!skipDexKit("DoubleTapExtrasHook")) new io.github.somilkhan.instaeclipse2.mods.misc.DoubleTapExtrasHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable t) {
                        ModuleLog.line("(Eclipse 2 | DoubleTapLike): ❌ comments/DMs: " + t);
                    }

                    // Photo Zoom (long-press)
                    try {
                        if (!skip("FeedPhotoZoomHook")) new FeedPhotoZoomHook().install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | PhotoZoom): ❌ Failed to hook");
                    }

                    // Location Spoof
                    try {
                        if (!skip("LocationSpoofHook")) new LocationSpoofHook().install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | SpoofLocation): ❌ Failed to hook");
                    }

                    // Custom Theme
                    try {
                        if (!skip("IgThemeHook")) new IgThemeHook().install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | Theme): ❌ Failed to hook");
                    }

                    // Force Reel Quality
                    try {
                        if (!skipDexKit("ForceReelQualityHook")) new ForceReelQualityHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ForceReelQuality): ❌ Failed to hook");
                    }

                    // Force "Upload at highest quality" always on
                    try {
                        if (!skipDexKit("MaxUploadQualityHook")) new io.github.somilkhan.instaeclipse2.mods.media.MaxUploadQualityHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|MaxUploadQuality) ❌ Failed to hook");
                    }

                    // Keep HDR gain maps on photo uploads
                    try {
                        if (!skipDexKit("HdrUploadsHook")) new io.github.somilkhan.instaeclipse2.mods.media.HdrUploadsHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|HdrUploads) ❌ Failed to hook");
                    }

                    try {
                        if (!skipDexKit("DisableVideoAutoPlayHook")) new DisableVideoAutoPlayHook().handleAutoPlayDisable(dexKitBridge); // Video Autoplay
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | AutoPlayDisable): ❌ Failed to hook");
                    }

                    // Build Expired Popup
                    try {
                        if (!skipDexKit("BuildExpiredPopupHook")) new BuildExpiredPopupHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | BuildExpired): ❌ Failed to hook");
                    }

                    // Media Download (feed)
                    try {
                        if (!skip("FeedVideoDownloadHook")) new FeedVideoDownloadHook().install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | MediaDownload): ❌ Failed to hook");
                    }
                    try {
                        if (!skipDexKit("FeedVideoDownloadHook")) FeedVideoDownloadHook.installVideoUrlCaptureHook(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | MediaDownload): ❌ Failed to hook");
                    }

                    // Media info getters (#231): pre-resolve on this background sweep
                    // thread so the tap-time lazy lookup finds a warm cache. Gated on
                    // offerMediaInfo inside (flag off = no scan, fail-fast).
                    try {
                        if (!skipDexKit("MediaInfo")) io.github.somilkhan.instaeclipse2.mods.media.MediaInfo.preResolveGetters();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | MediaInfo): ❌ Failed to pre-resolve");
                    }

                    // Post Download — three-dots menu (replaces floating button + long-press)
                    try {
                        if (!skipDexKit("PostDownloadContextMenuHook")) new PostDownloadContextMenuHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | PostDownload): ❌ Failed to hook");
                    }

                    // Save Instants (#184) — long-press a received Instant (quicksnap) to save it
                    try {
                        if (!skip("InstantSaveHook")) new io.github.somilkhan.instaeclipse2.mods.media.InstantSaveHook().install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | InstantSave): ❌ Failed to hook");
                    }

                    // Upload Instants from gallery (#199) — swap gallery bitmap into quicksnap send
                    try {
                        if (!skip("InstantUploadHook")) new io.github.somilkhan.instaeclipse2.mods.media.InstantUploadHook().install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | InstantUpload): ❌ Failed to hook");
                    }

                    // Keep Ephemeral Messages
                    try {
                        if (!skipDexKit("GhostEphemeralKeepHook")) new GhostEphemeralKeepHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | EphemeralHook): ❌ Failed to hook");
                    }

                    // Permanent View Mode (view-once / view-twice → permanent)
                    try {
                        if (!skipDexKit("GhostPermanentViewHook")) new GhostPermanentViewHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ViewOnceMedia): ❌ Failed to hook");
                    }

                    // Restore IG's native view-once/twice corner icon when Permanent View is on
                    try {
                        if (!skipDexKit("ViewOnceBadgeHook")) new ViewOnceBadgeHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | VOBadge): ❌ Failed to hook");
                    }

                    // Locked saved collections (#219)
                    try {
                        if (!skip("LockedCollectionsHook")) new io.github.somilkhan.instaeclipse2.mods.ui.LockedCollectionsHook().install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|LockedColl) ❌ Failed to hook");
                    }

                    // Saved button on your own profile (#237)
                    try {
                        if (!skipDexKit("SavedOnProfileHook")) new io.github.somilkhan.instaeclipse2.mods.ui.SavedOnProfileHook().install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|SavedProfile) ❌ Failed to hook");
                    }
                    try {
                        if (!skip("HideHeaderButtonsHook")) new io.github.somilkhan.instaeclipse2.mods.ui.HideHeaderButtonsHook().install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|SavedProfile) ❌ Failed to hook");
                    }

                    // Download a post/reel link shared to InstaEclipse from another app (#236)
                    try {
                        if (!skip("ShareLinkDownloadHook")) new io.github.somilkhan.instaeclipse2.mods.media.ShareLinkDownloadHook().install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse2|ShareDL) ❌ Failed to hook");
                    }

                    // Ask before calling (#277)
                    try {
                        if (!skip("CallConfirmHook")) io.github.somilkhan.instaeclipse2.mods.ghost.CallConfirmHook.install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CallConfirm): ❌ Failed to hook");
                    }

                    // Block incoming calls
                    try {
                        if (!skipDexKit("CallBlockerHook")) io.github.somilkhan.instaeclipse2.mods.ghost.CallBlockerHook.install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CallBlocker): ❌ Failed to hook");
                    }

                    // Don't save searches (#280)
                    try {
                        if (!skipDexKit("SearchHistoryHook")) io.github.somilkhan.instaeclipse2.mods.ghost.SearchHistoryHook.install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | SearchHistory): ❌ Failed to hook");
                    }

                    // Ask before refreshing the feed (#278)
                    try {
                        if (!skip("FeedRefreshConfirmHook")) io.github.somilkhan.instaeclipse2.mods.feed.FeedRefreshConfirmHook.install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | RefreshConfirm): ❌ Failed to hook");
                    }

                    // Rounded feed post corners (#276)
                    try {
                        if (!skip("RoundedFeedPostsHook")) io.github.somilkhan.instaeclipse2.mods.feed.RoundedFeedPostsHook.install(hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | RoundedPosts): ❌ Failed to hook");
                    }

                    // Window refresh rate
                    try {
                        if (!skip("RefreshRateHook")) io.github.somilkhan.instaeclipse2.mods.ui.RefreshRateHook.install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | RefreshRate): ❌ Failed to hook");
                    }

                    // Story tray size and ring color (#283)
                    try {
                        if (!skipDexKit("StoryTrayHook")) io.github.somilkhan.instaeclipse2.mods.ui.StoryTrayHook.install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryTray): ❌ Failed to hook");
                    }

                    // Download history (records saves; the page lives in the companion app)
                    try {
                        if (!skip("DownloadHistoryHook")) io.github.somilkhan.instaeclipse2.mods.media.DownloadHistoryHook.install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | DownloadHistory): ❌ Failed to hook");
                    }

                    // Story tray priority order
                    try {
                        if (!skipDexKit("StoryTrayOrderHook")) new io.github.somilkhan.instaeclipse2.mods.misc.StoryTrayOrderHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryTrayOrder): ❌ Failed to hook");
                    }

                    // Loop the playing story
                    try {
                        if (!skipDexKit("LoopStoryHook")) new io.github.somilkhan.instaeclipse2.mods.misc.LoopStoryHook().install(dexKitBridge);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | LoopStory): ❌ Failed to hook");
                    }

                    // Story Download
                    try {
                        if (!skipDexKit("StoryDownloadHook")) new StoryDownloadHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | StoryDownload): ❌ Failed to hook");
                    }

                    // Copy on-screen text with Lens (shares the story menu anchors)
                    try {
                        if (!skipDexKit("CopyTextViaLensHook")) new io.github.somilkhan.instaeclipse2.mods.media.CopyTextViaLensHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | CopyTextLens): ❌ Failed to hook");
                    }

                    // Reel Download
                    try {
                        if (!skipDexKit("ReelDownloadHook")) new ReelDownloadHook().install(dexKitBridge, lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ReelDownload): ❌ Failed to hook");
                    }

                    // Profile Picture Download
                    try {
                        if (!skipDexKit("ProfilePicDownloadHook")) ProfilePicDownloadHook.install(dexKitBridge, hostClassLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ProfileDownload): ❌ Failed to hook");
                    }

                    // Profile Picture Viewer (fullscreen, long-press)
                    try {
                        if (!skip("ProfilePictureViewerHook")) io.github.somilkhan.instaeclipse2.mods.media.ProfilePictureViewerHook.install();
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ProfileViewer): ❌ Failed to hook");
                    }

                    // Network Interceptor (Eclipse2 interceptor expects the compat param type)
                    try {
                        if (!skip("interceptor")) interceptor.handleInterceptor(toCompatParam(lpparam));
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | Interceptor): ❌ Failed to hook");
                    }

                    // App-only proxy (Tigon reads Android's proxy settings otherwise)
                    try {
                        io.github.somilkhan.instaeclipse2.mods.network.AppProxyHook.setProxyServer(FeatureFlags.appProxyServer);
                        if (!skip("AppProxyHook")) io.github.somilkhan.instaeclipse2.mods.network.AppProxyHook.install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | AppProxy): ❌ Failed to hook");
                    }

                    // Crash guard: drop tasks rejected by already-shut-down executors (carousel/
                    // realtime teardown race on IG 446+/447.0.0.39+) instead of letting AbortPolicy
                    // throw and hard-crash the app.
                    try {
                        if (!skip("TerminatedExecutorGuard")) new io.github.somilkhan.instaeclipse2.mods.core.TerminatedExecutorGuard().install(lpparam.classLoader);
                    } catch (Throwable ignored) {
                        ModuleLog.line("(Eclipse 2 | ExecGuard): ❌ Failed to hook");
                    }

                    sweepGroupDone("misc-media");
                    // Every lookup is cached now: later launches install inline. A sweep
                    // without DexKit did not resolve anything, so it must not mark the
                    // cache complete (the next launch retries with a working bridge).
                    if (dexKitBridge != null) {
                        DexKitCache.saveString(CACHE_COMPLETE_KEY, CACHE_COMPLETE_VALUE);
                        // apply() is asynchronous; flush before the process can be killed so the
                        // warm path is not lost after a completed sweep.
                        DexKitCache.flush();
                    }
                    // One-off seed generation: adb shell setprop debug.instaeclipse.exportcache 1
                    // before launch, then pull files/eclipse2_dexkit_seed.json from the host's
                    // external files dir. Never runs unless the property is set.
                    if ("1".equals(debugProp("debug.instaeclipse.exportcache"))) {
                        try {
                            File dir = context.getExternalFilesDir(null);
                            if (dir != null) DexKitCache.exportTo(new File(dir, "eclipse2_dexkit_seed.json"));
                            String json = DexKitCache.exportJson();
                            if (json != null) {
                                for (int i = 0; i < json.length(); i += 1500) {
                                    ModuleLog.line("(DexKitCache) seedchunk " + i + " "
                                            + json.substring(i, Math.min(json.length(), i + 1500)));
                                }
                                ModuleLog.line("(DexKitCache) seedchunkend " + json.length());
                            }
                        } catch (Throwable th) {
                            ModuleLog.line("(DexKitCache) seed export trigger failed: " + th);
                        }
                    }
                    };

                    // The whole sweep -- DexKit load/create plus every feature install --
                    // runs on one background thread, warm cache or cold. It used to run
                    // inline on this (main) thread when the cache was warm, which blocked
                    // Application.attach for the full install list at every launch; the
                    // cold path already proved background installation safe, and the
                    // attach-time lifecycle hooks above keep the menu entry available
                    // while the sweep runs. Guarded once per process, and covered by the
                    // startup guard's persisted marker for the whole segment.
                    if (!featureSweepStarted.compareAndSet(false, true)) {
                        ModuleLog.line("(Eclipse 2): feature sweep already started in this process, skipping duplicate");
                        return;
                    }
                    boolean warm = DexKitCache.isCacheValid()
                            && CACHE_COMPLETE_VALUE.equals(DexKitCache.loadString(CACHE_COMPLETE_KEY));
                    ModuleLog.line("(Eclipse 2): installing hooks in background"
                            + (warm ? " (warm cache)" : " (first launch for this Instagram version or module build)"));
                    Thread t = new Thread(() -> {
                        long start = android.os.SystemClock.elapsedRealtime();
                        // Guard first, on this background thread: resolving a leftover
                        // marker may call ApplicationExitInfo, which must not block
                        // attach on the main thread either.
                        io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.init(
                                context, startupBuildKey(context));
                        if (io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.isSegmentSkipped(DEXKIT_SEGMENT)) {
                            // Core-only: early lifecycle + menu hooks are already installed
                            // from attach; the DexKit sweep stays off until Instagram or
                            // the module build changes (which resets the guard).
                            ModuleLog.line("(Eclipse 2): startup guard "
                                    + io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.skipReason(DEXKIT_SEGMENT)
                                    + " for " + DEXKIT_SEGMENT + " — core-only, skipping DexKit sweep");
                            return;
                        }
                        io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.beginSegment(DEXKIT_SEGMENT);
                        try {
                            boolean dexKitReady = initDexKitBridge();
                            if (!dexKitReady) {
                                ModuleLog.line("(Eclipse 2): ⚠️ DexKit unavailable (native bridge failed to initialize) — "
                                        + "DexKit-dependent hooks are skipped; non-DexKit hooks still install");
                            }
                            installFeatureHooks.run();
                        } catch (Throwable th) {
                            // An uncaught throw on this thread is a FATAL
                            // crash of the host process — log and stop here.
                            ModuleLog.line("(Eclipse 2): ❌ background hook installation failed: " + th);
                        } finally {
                            // The bridge is deliberately NOT closed here: its lifetime
                            // is the process's (process exit is the close point) because
                            // guarded runtime lazy lookups resolve through
                            // Module.dexKitBridge after the sweep — MediaInfo's Media
                            // getters and ViewPager2Input's user-input field. Both are
                            // LazyScanGuard-gated: a main-thread cache miss kicks a
                            // background resolve and returns null for that tap instead
                            // of scanning inline. (The network interceptor and custom
                            // font are NOT lazy: both install during this sweep, above,
                            // on this background thread.)
                            io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.endSegment(DEXKIT_SEGMENT);
                        }
                        ModuleLog.line("(Eclipse 2): background hook installation took "
                                + (android.os.SystemClock.elapsedRealtime() - start) + " ms");
                    }, "InstaEclipse-Init");
                    t.setPriority(Thread.NORM_PRIORITY - 1);
                    t.start();
                }

            });

        } catch (Exception e) {
            ModuleLog.line("(Eclipse 2): Failed to hook " + lpparam.packageName + ": " + e.getMessage());
        }
    }

    /** First line of every Instagram session, so a shared log always says which build wrote it. (Eclipse2 port) */
    private static void logSessionBanner(Context context) {
        String ig = "?";
        try {
            android.content.pm.PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            ig = pi.versionName + " (" + pi.getLongVersionCode() + ")";
        } catch (Throwable ignored) {
        }
        ModuleLog.line("(Eclipse 2) session start: module "
                + io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME + " ("
                + io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_CODE + "), "
                + context.getPackageName() + " " + ig
                + " build=" + io.github.somilkhan.instaeclipse2.BuildConfig.GIT_SHA);
    }

    /** Bridge the dual-backend load param to the compat type the interceptor expects. */
    private static io.github.somilkhan.instaeclipse2.compat.callbacks.XC_LoadPackage.LoadPackageParam toCompatParam(
            io.github.somilkhan.instaeclipse2.xposedcompat.XC_LoadPackage.LoadPackageParam lp) {
        io.github.somilkhan.instaeclipse2.compat.callbacks.XC_LoadPackage.LoadPackageParam out =
                new io.github.somilkhan.instaeclipse2.compat.callbacks.XC_LoadPackage.LoadPackageParam();
        out.packageName = lp.packageName;
        out.processName = lp.processName;
        out.classLoader = lp.classLoader;
        out.appInfo = lp.appInfo;
        out.isFirstApplication = lp.isFirstApplication;
        return out;
    }

    /** Companion-requested diagnostics report (Eclipse2 port of the same receiver action). */
    private static String diagnosticReport(Context context) {
        java.util.Map<String, io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState> health =
                io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.getHealthStatus();
        int runtime = 0, installed = 0, pending = 0, failed = 0;
        StringBuilder out = new StringBuilder();
        out.append("Eclipse 2 Instagram-side patch diagnostics\n")
                .append("package: ").append(context.getPackageName()).append('\n')
                .append("module: ").append(io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_NAME)
                .append(" (").append(io.github.somilkhan.instaeclipse2.BuildConfig.VERSION_CODE).append(")\n\n")
                .append("FEATURE HEALTH (enabled features)\n");
        for (java.util.Map.Entry<String, io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState> e : health.entrySet()) {
            io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState state = e.getValue();
            if (state == io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState.RUNTIME_OBSERVED) runtime++;
            else if (state == io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState.INSTALLED) installed++;
            else if (state == io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState.FAILED) failed++;
            else pending++;
            out.append(state).append(" | ")
                    .append(io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.getLabel(context, e.getKey()));
            if (state == io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.HealthState.FAILED) {
                out.append(" | ").append(io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker.getFailureReason(e.getKey()));
            }
            out.append('\n');
        }
        out.append("summary: runtime=").append(runtime).append(", installed=").append(installed)
                .append(", not_exercised=").append(pending).append(", failed=").append(failed)
                .append("\n\nHOOK INSTALL ATTEMPTS\n")
                .append(io.github.somilkhan.instaeclipse2.utils.feature.DiagnosticTracker.format());
        out.append("\nSTARTUP GUARD\n");
        java.util.List<String> guardState =
                io.github.somilkhan.instaeclipse2.utils.crash.StartupGuard.describe();
        if (guardState.isEmpty()) out.append("(no quarantine, safe mode off)\n");
        for (String line : guardState) out.append(line).append('\n');
        out.append("\nInterpretation: PASS means the install call returned normally. Runtime observed means a real Instagram code path reported success. This report does not claim UI behavior was manually exercised.\n");
        return out.toString();
    }

    private static volatile boolean legacySignalHooked;

    /**
     * Legacy-framework signal (C-18): registers the prefs-ping responder only —
     * no feature hooks, no sync receiver. The responder answers
     * ACTION_REQUEST_PREFS on the same nonce-echoed Binder reply channel as the
     * modern path, carrying framework=legacy-unsupported and no preferences.
     * Best effort: every failure is swallowed so the B3 skip-all gate holds.
     */
    private void registerLegacyFrameworkSignal() {
        if (legacySignalHooked) return;
        legacySignalHooked = true;
        try {
            // attach() is protected: getMethod would miss it (the modern path finds
            // it the same way, via findAndHookMethod's declared-method walk).
            java.lang.reflect.Method attach = android.app.Application.class.getDeclaredMethod("attach", Context.class);
            // Dual backend only: the compat bridge is unattached on a legacy
            // framework (B3 spike), xposedcompat is the backend LegacyEntry set.
            io.github.somilkhan.instaeclipse2.xposedcompat.XposedBridge.hookMethod(attach, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Context context = (Context) param.args[0];
                        BroadcastReceiver receiver = new BroadcastReceiver() {
                            @Override
                            public void onReceive(Context ctx, Intent intent) {
                                try {
                                    if (intent == null
                                            || !"io.github.somilkhan.instaeclipse2.ACTION_REQUEST_PREFS".equals(intent.getAction())) return;
                                    Intent reply = new Intent("io.github.somilkhan.instaeclipse2.ACTION_SEND_PREFS");
                                    reply.setPackage(io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.MY_PACKAGE_NAME);
                                    reply.putExtra(io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.EXTRA_FRAMEWORK,
                                            io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.FRAMEWORK_LEGACY_UNSUPPORTED);
                                    io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                                    io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());
                                } catch (Throwable ignored) {
                                }
                            }
                        };
                        IntentFilter filter = new IntentFilter();
                        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_REQUEST_PREFS");
                        io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.registerCompanionOnlyReceiver(context, receiver, filter);
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /**
     * Injects a dynamic receiver into Instagram to listen for settings changes
     * sent from the InstaEclipse companion app (FeaturesFragment staging system).
     */
    private void registerSyncReceiver(Context context) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (action != null && action.startsWith("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF")
                        && !io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.isPreferenceUpdate(action,
                            intent.getStringExtra("key"), intent.getExtras() == null ? null : intent.getExtras().get("value"))) return;
                if ("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF".equals(action)) {
                    String key = intent.getStringExtra("key");
                    io.github.somilkhan.instaeclipse2.utils.core.CompanionSync.markApplied(ctx, key, intent.getLongExtra("ts", 0));
                    boolean value = intent.getBooleanExtra("value", false);

                    ModuleLog.line("(Eclipse 2) Sync: Updating " + key + " to " + value);

                    android.content.SharedPreferences prefs = ctx.getSharedPreferences(io.github.somilkhan.instaeclipse2.utils.core.SettingsManager.PREF_NAME, Context.MODE_PRIVATE);
                    prefs.edit().putBoolean(key, value).apply();

                    SettingsManager.loadAllFlags(ctx);
                    io.github.somilkhan.instaeclipse2.mods.ui.ProfileMenuHook.refreshAllBars();
                    if ("airplaneMode".equals(key)) io.github.somilkhan.instaeclipse2.mods.extras.AirplaneModeHook.apply();
                    FeatureManager.refreshFeatureStatus();
                    IgThemeHook.ensureInstalled();
                    IgThemeEngine.invalidate();
                    IgThemeHook.refreshCurrentActivity();

                } else if ("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF_STRING".equals(action)) {
                    String key = intent.getStringExtra("key");
                    io.github.somilkhan.instaeclipse2.utils.core.CompanionSync.markApplied(ctx, key, intent.getLongExtra("ts", 0));
                    String value = intent.getStringExtra("value");

                    ModuleLog.line("(Eclipse 2) Sync: Updating string pref " + key);

                    android.content.SharedPreferences prefs = ctx.getSharedPreferences(io.github.somilkhan.instaeclipse2.utils.core.SettingsManager.PREF_NAME, Context.MODE_PRIVATE);
                    prefs.edit().putString(key, value).apply();

                    SettingsManager.loadAllFlags(ctx);
                    io.github.somilkhan.instaeclipse2.mods.ui.ProfileMenuHook.refreshAllBars();
                    IgThemeHook.ensureInstalled();
                    IgThemeEngine.invalidate();
                    IgThemeHook.refreshCurrentActivity();

                } else if ("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF_INT".equals(action)) {
                    String key = intent.getStringExtra("key");
                    io.github.somilkhan.instaeclipse2.utils.core.CompanionSync.markApplied(ctx, key, intent.getLongExtra("ts", 0));
                    int value = intent.getIntExtra("value", 0);

                    ModuleLog.line("(Eclipse 2) Sync: Updating int pref " + key + " to " + value);

                    android.content.SharedPreferences prefs = ctx.getSharedPreferences(io.github.somilkhan.instaeclipse2.utils.core.SettingsManager.PREF_NAME, Context.MODE_PRIVATE);
                    prefs.edit().putInt(key, value).apply();

                    SettingsManager.loadAllFlags(ctx);
                    io.github.somilkhan.instaeclipse2.mods.ui.ProfileMenuHook.refreshAllBars();
                    FeatureManager.refreshFeatureStatus();
                    IgThemeHook.ensureInstalled();
                    IgThemeEngine.invalidate();
                    IgThemeHook.refreshCurrentActivity();

                } else if (CommonUtils.ACTION_REQUEST_LOGS.equals(action)) {
                    // Re-attach/rewrite the companion-side mirror file first (covers the companion
                    // having cleared its data), then reply; the companion re-reads the file on
                    // reply and only uses the inline text as a fallback.
                    Logging.refreshMirror(ctx, () -> {
                        try {
                            Intent reply = new Intent(CommonUtils.ACTION_LOGS_REPLY);
                            reply.setPackage(CommonUtils.MY_PACKAGE_NAME);
                            // Mirror active -> companion reads the file; skip the big (binder-limited) extra.
                            reply.putExtra(CommonUtils.EXTRA_LOG_TEXT, Logging.isMirrorActive() ? "" : Logging.getSnapshotForIpc());
                            reply.putExtra(CommonUtils.EXTRA_LOG_SOURCE, ctx.getPackageName());
                            io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                            io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());
                        } catch (Throwable t) {
                            Intent reply = new Intent(CommonUtils.ACTION_LOGS_REPLY);
                            reply.setPackage(CommonUtils.MY_PACKAGE_NAME);
                            reply.putExtra(CommonUtils.EXTRA_LOG_ERROR, "Logs are unavailable");
                            reply.putExtra(CommonUtils.EXTRA_LOG_SOURCE, ctx.getPackageName());
                            io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                            io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());
                        }
                    });

                } else if (CommonUtils.ACTION_CLEAR_LOGS.equals(action)) {
                    Logging.clear();

                } else if (CommonUtils.ACTION_REQUEST_DIAGNOSTICS.equals(action)) {
                    FeatureManager.refreshFeatureStatus();
                    Intent reply = new Intent(CommonUtils.ACTION_DIAGNOSTICS_REPLY);
                    reply.setPackage(CommonUtils.MY_PACKAGE_NAME);
                    reply.putExtra(CommonUtils.EXTRA_DIAGNOSTICS_REPORT, diagnosticReport(ctx));
                    io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                    io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());

                } else if ("io.github.somilkhan.instaeclipse2.ACTION_REQUEST_PREFS".equals(action)) {
                    ModuleLog.line("(Eclipse 2) Sync: Companion app requested current preferences.");

                    android.content.SharedPreferences prefs = ctx.getSharedPreferences(io.github.somilkhan.instaeclipse2.utils.core.SettingsManager.PREF_NAME, Context.MODE_PRIVATE);
                    Intent reply = new Intent("io.github.somilkhan.instaeclipse2.ACTION_SEND_PREFS");
                    reply.setPackage("io.github.somilkhan.instaeclipse2");

                    Bundle bundle = new Bundle();
                    for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                        // The lock passcode hash and its salt never leave Instagram's process.
                        if ("lockDirectPasscode".equals(entry.getKey()) || "lockDirectSalt".equals(entry.getKey())) continue;
                        // Change stamps, so the companion keeps its own newer changes (PrefsMerge).
                        if (io.github.somilkhan.instaeclipse2.utils.core.PrefsMerge.isSharedStamp(entry.getKey(), entry.getValue())) {
                            bundle.putLong(entry.getKey(), (Long) entry.getValue());
                        } else if (entry.getValue() instanceof Boolean) {
                            bundle.putBoolean(entry.getKey(), (Boolean) entry.getValue());
                        } else if (entry.getValue() instanceof String) {
                            bundle.putString(entry.getKey(), (String) entry.getValue());
                        } else if (entry.getValue() instanceof Integer) {
                            bundle.putInt(entry.getKey(), (Integer) entry.getValue());
                        }
                    }
                    reply.putExtras(bundle);
                    // Framework signal (C-18): this process reached the sync receiver only
                    // through the modern path. Bookkeeping extra, dropped by PrefsMerge.
                    reply.putExtra(io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.EXTRA_FRAMEWORK,
                            io.github.somilkhan.instaeclipse2.utils.core.CommonUtils.FRAMEWORK_MODERN);
                    io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                            io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());

                } else if ("io.github.somilkhan.instaeclipse2.ACTION_EXPORT_CONFIG".equals(action)) {
                    ModuleLog.line("(Eclipse 2) Sync: Companion app requested Dev Config export.");
                    try {
                        java.io.File source = new java.io.File(ctx.getFilesDir(), "mobileconfig/mc_overrides.json");
                        if (!source.exists()) {
                            ModuleLog.line("(Eclipse 2) Export: mc_overrides.json not found.");
                            Intent reply = new Intent("io.github.somilkhan.instaeclipse2.ACTION_SEND_CONFIG");
                            reply.setPackage("io.github.somilkhan.instaeclipse2");
                            reply.putExtra("error", "mc_overrides.json not found.");
                            io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                            io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());
                            return;
                        }
                        String json;
                        try (java.io.InputStream input = new java.io.FileInputStream(source)) {
                            json = io.github.somilkhan.instaeclipse2.utils.ipc.BrokerPayload.readConfig(input);
                        }
                        Intent reply = new Intent("io.github.somilkhan.instaeclipse2.ACTION_SEND_CONFIG");
                        reply.setPackage("io.github.somilkhan.instaeclipse2");
                        reply.putExtra("json_content", json);
                        io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                            io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());
                        ModuleLog.line("(Eclipse 2) Export: config reply sent to companion.");
                    } catch (Exception e) {
                        Intent reply = new Intent("io.github.somilkhan.instaeclipse2.ACTION_SEND_CONFIG");
                        reply.putExtra("error", "Configuration could not be read or exceeds the supported size");
                        io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.echoNonce(intent, reply);
                        io.github.somilkhan.instaeclipse2.utils.ipc.ModuleReplies.reply(intent, reply.getExtras());
                        ModuleLog.line("(Eclipse2|Config) Configuration export failed");
                    }

                } else if ("io.github.somilkhan.instaeclipse2.ACTION_BACKUP_SETTINGS".equals(action)) {
                    ModuleLog.line("(Eclipse 2) Sync: Companion app requested Settings backup.");
                    try {
                        String json = io.github.somilkhan.instaeclipse2.utils.backup.SettingsBackupManager.toJson();
                        Intent exportIntent = new Intent();
                        exportIntent.setComponent(new android.content.ComponentName("io.github.somilkhan.instaeclipse2", "io.github.somilkhan.instaeclipse2.mods.devops.config.JsonExportActivity"));
                        exportIntent.putExtra("json_content", json);
                        exportIntent.putExtra("file_name", "instaeclipse_settings.json");
                        exportIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        io.github.somilkhan.instaeclipse2.utils.ipc.CompanionBridge.launchActivity(io.github.somilkhan.instaeclipse2.mods.ui.UIHookManager.getCurrentActivity(), exportIntent);
                    } catch (Exception e) {
                        ModuleLog.line("(Eclipse 2) Failed to create backup: " + e.getMessage());
                    }
                }
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF");
        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF_STRING");
        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_UPDATE_PREF_INT");
        filter.addAction(CommonUtils.ACTION_REQUEST_LOGS);
        filter.addAction(CommonUtils.ACTION_CLEAR_LOGS);
        filter.addAction(CommonUtils.ACTION_REQUEST_DIAGNOSTICS);
        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_REQUEST_PREFS");
        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_EXPORT_CONFIG");
        filter.addAction("io.github.somilkhan.instaeclipse2.ACTION_BACKUP_SETTINGS");

        // Only the companion (holding the signature permission) can reach this receiver.
        io.github.somilkhan.instaeclipse2.utils.core.IpcSecurity.registerCompanionOnlyReceiver(context, receiver, filter);
    }
}
