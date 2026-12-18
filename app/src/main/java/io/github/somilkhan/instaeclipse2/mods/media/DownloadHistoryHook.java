package io.github.somilkhan.instaeclipse2.mods.media;

import android.content.Context;

import java.io.File;
import java.util.Collections;
import java.util.List;

import io.github.somilkhan.instaeclipse2.utils.download.DownloadHistory;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureFlags;
import io.github.somilkhan.instaeclipse2.utils.feature.FeatureStatusTracker;
import io.github.somilkhan.instaeclipse2.utils.log.ModuleLog;

/**
 * Download history: what the downloader saved, when and where, kept so the companion app's
 * Download history page can list it and clear it.
 *
 * <p>Recording is one call after a save has been published (the gallery entry exists): pass the
 * media's id, its owner, the file name, the MIME type, where it went and its size. Nothing is
 * recorded when the feature is off, and a failed write is logged and dropped, never raised into
 * the download that already succeeded.
 *
 * <p>Self-contained: settings, menu and download-path wiring are separate tasks. Until they
 * land, {@link #featureFlagValue()} is false, so nothing is recorded; the list and Clear work
 * regardless, on what the file already holds.
 */
public final class DownloadHistoryHook {

    private static final String TAG = "(Eclipse2|DownloadHistory): ";

    private DownloadHistoryHook() {
    }

    /**
     * Sweep entry: this hook has no Instagram method to hook, it only records saves. The step
     * keeps the feature in health/registry like every other install and marks it installed
     * when it is on.
     */
    public static void install() {
        if (featureFlagValue()) FeatureStatusTracker.setHooked("DownloadHistory");
    }

    // --- Settings wiring point -------------------------------------------------
    /** Current value of the Download History setting. */
    static boolean featureFlagValue() {
        return FeatureFlags.downloadHistory;
    }

    /** Whether the user turned Download History on. */
    public static boolean enabled() {
        return featureFlagValue();
    }

    /**
     * Records one finished download into {@code history} when the feature is on; true when it was
     * written. Never throws.
     */
    static boolean record(File history, DownloadHistory.Entry entry) {
        if (!enabled() || history == null || entry == null) return false;
        try {
            DownloadHistory.add(history, entry);
            return true;
        } catch (Throwable failure) {
            ModuleLog.line(TAG + "record failed: " + failure.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * Records a download the gallery published. Call it only after the save succeeded, from a
     * process that can read the companion app's files (the download service, the frame picker).
     */
    public static void record(Context context, String mediaId, String owner, String filename,
            String mime, String location, long bytes) {
        if (context == null) return;
        Context app = context.getApplicationContext() != null
                ? context.getApplicationContext() : context;
        record(historyFile(app), new DownloadHistory.Entry(mediaId, filename, owner, mime, location,
                bytes, System.currentTimeMillis()));
    }

    /** The history file in the companion app's private files. */
    public static File historyFile(Context context) {
        return DownloadHistory.fileIn(context.getFilesDir());
    }

    /** The remembered downloads, newest first. */
    public static List<DownloadHistory.Entry> entries(Context context) {
        if (context == null) return Collections.emptyList();
        return DownloadHistory.list(historyFile(context));
    }

    /** Forgets every remembered download; true when the list is gone. */
    public static boolean clear(Context context) {
        return context != null && DownloadHistory.clear(historyFile(context));
    }
}
