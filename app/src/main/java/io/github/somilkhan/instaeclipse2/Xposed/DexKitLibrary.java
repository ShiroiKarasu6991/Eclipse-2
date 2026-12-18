package io.github.somilkhan.instaeclipse2.Xposed;

import java.io.File;

/**
 * Permissions of the DexKit native library this module loads itself.
 *
 * <p>Android 15+ enforces W^X in the dynamic linker: a shared object that is
 * writable by the process is refused with
 * {@code UnsatisfiedLinkError: Attempt to load writable file}. A library copied
 * out of the module APK is created by {@link java.io.FileOutputStream} as
 * {@code rw-------}, so it has to lose every write bit before {@code System.load}.
 */
final class DexKitLibrary {

    private DexKitLibrary() {}

    /**
     * Makes {@code library} owner-readable/executable and not writable by anyone.
     *
     * <p>Idempotent: a library extracted by an older build (or a previous run)
     * is hardened again on every load. Write permission is cleared last, for all
     * classes, so the final mode is {@code 0500} whatever the file started as.
     *
     * @return true when every chmod operation succeeded.
     */
    static boolean makeReadOnlyForLoad(File library) {
        if (library == null || !library.isFile()) return false;
        // Clear the inherited group/other bits first (a pre-fix extraction could
        // have left them set), then grant owner read+execute only. chmod calls
        // only touch the bits named by each call, so the final mode is 0500.
        library.setReadable(false, false);
        library.setExecutable(false, false);
        boolean readable = library.setReadable(true, true);
        boolean executable = library.setExecutable(true, true);
        boolean notWritable = library.setWritable(false, false);
        return readable && executable && notWritable;
    }
}
