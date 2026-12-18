package io.github.somilkhan.instaeclipse2.Xposed;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

public class DexKitLibraryTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File extractedLibrary() throws Exception {
        File library = new File(tmp.getRoot(), "libdexkit-arm64-v8a-deadbeef.so");
        Files.write(library.toPath(), "native".getBytes(StandardCharsets.UTF_8));
        // FileOutputStream creates the extracted file owner-writable, like extractDexKit.
        assertTrue(library.setReadable(true, true));
        assertTrue(library.setWritable(true, true));
        return library;
    }

    private static void assumePosix() {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
    }

    private static Set<PosixFilePermission> permissions(File file) throws Exception {
        return Files.getPosixFilePermissions(file.toPath());
    }

    @Test
    public void clearsEveryWriteBitOnAFreshlyExtractedLibrary() throws Exception {
        assumePosix();
        File library = extractedLibrary();

        assertTrue(DexKitLibrary.makeReadOnlyForLoad(library));

        Set<PosixFilePermission> perms = permissions(library);
        assertFalse(perms.contains(PosixFilePermission.OWNER_WRITE));
        assertFalse(perms.contains(PosixFilePermission.GROUP_WRITE));
        assertFalse(perms.contains(PosixFilePermission.OTHERS_WRITE));
        assertTrue(perms.contains(PosixFilePermission.OWNER_READ));
        assertTrue(perms.contains(PosixFilePermission.OWNER_EXECUTE));
        assertArrayEquals("native".getBytes(StandardCharsets.UTF_8),
                Files.readAllBytes(library.toPath()));
    }

    @Test
    public void hardensALibraryCachedByAnOlderBuild() throws Exception {
        assumePosix();
        File library = extractedLibrary();
        // A pre-fix extraction left the file writable and world-readable.
        assertTrue(library.setReadable(true, false));
        assertTrue(library.setWritable(true, false));

        assertTrue(DexKitLibrary.makeReadOnlyForLoad(library));

        Set<PosixFilePermission> perms = permissions(library);
        assertFalse(perms.contains(PosixFilePermission.OWNER_WRITE));
        assertFalse(perms.contains(PosixFilePermission.GROUP_WRITE));
        assertFalse(perms.contains(PosixFilePermission.OTHERS_WRITE));
        assertFalse(perms.contains(PosixFilePermission.GROUP_READ));
        assertFalse(perms.contains(PosixFilePermission.OTHERS_READ));
    }

    @Test
    public void isIdempotent() throws Exception {
        assumePosix();
        File library = extractedLibrary();

        assertTrue(DexKitLibrary.makeReadOnlyForLoad(library));
        assertTrue(DexKitLibrary.makeReadOnlyForLoad(library));

        assertFalse(permissions(library).contains(PosixFilePermission.OWNER_WRITE));
    }

    @Test
    public void reportsFailureForAMissingFile() {
        assertFalse(DexKitLibrary.makeReadOnlyForLoad(null));
        assertFalse(DexKitLibrary.makeReadOnlyForLoad(new File(tmp.getRoot(), "absent.so")));
    }
}
