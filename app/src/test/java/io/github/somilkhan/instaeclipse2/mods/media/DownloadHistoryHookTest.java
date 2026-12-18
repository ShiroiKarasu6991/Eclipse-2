package io.github.somilkhan.instaeclipse2.mods.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;

import io.github.somilkhan.instaeclipse2.utils.download.DownloadHistory;

/**
 * Download history gating: the setting is off until it is wired, and nothing is recorded while
 * it is off. The recording call itself is pure, so it runs on the JVM.
 */
public class DownloadHistoryHookTest {

    @Test
    public void theSettingIsOffUntilWired() {
        assertFalse(DownloadHistoryHook.featureFlagValue());
        assertFalse(DownloadHistoryHook.enabled());
    }

    @Test
    public void recordsNothingWhileOff() throws Exception {
        File dir = Files.createTempDirectory("download-history-hook").toFile();
        File file = DownloadHistory.fileIn(dir);
        try {
            DownloadHistory.Entry entry = new DownloadHistory.Entry("media", "a.jpg", "owner",
                    "image/jpeg", "Download/Eclipse2", 5, 1_000);
            assertFalse(DownloadHistoryHook.record(file, entry));
            assertFalse("nothing written while off", file.exists());
            assertEquals(0, DownloadHistory.count(file));
        } finally {
            DownloadHistory.clear(file);
            //noinspection ResultOfMethodCallIgnored
            dir.delete();
        }
    }
}
