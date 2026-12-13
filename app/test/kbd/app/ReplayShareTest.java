package kbd.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.stream.Stream;

public final class ReplayShareTest {
    private static final String NAME = "kbd-validation-2.kbd";
    private static final String PAYLOAD = "kbd-replay-1\tfixture";
    private static final int SHARE_ATTEMPTS = 12;
    private static final int CACHE_CAPACITY = 8;

    public static void main(String[] args) throws IOException {
        Path working = Files.createTempDirectory("replay-share-test");
        try {
            Path cache = Files.createDirectory(working.resolve("cache"));
            String path = ReplayShareStore.stage(cache.toFile(), NAME, PAYLOAD);
            ReplayShareStore.Attachment attachment = ReplayShareStore.parse(path);
            check(NAME.equals(attachment.displayName), "Unexpected attachment name");
            Path shared = attachment.readFrom(cache.toFile()).toPath();
            check(PAYLOAD.equals(new String(Files.readAllBytes(shared), StandardCharsets.UTF_8)),
                    "Staging must preserve export bytes");

            String prefix = path.substring(0, path.lastIndexOf('/') + 1);
            reject(prefix + "../" + NAME);
            reject(prefix + "%2e%2e%2f" + NAME);
            reject(prefix + "%2f" + NAME);
            reject(prefix + NAME + "/");
            reject(prefix + "/" + NAME);
            reject(prefix + "profile.db");
            reject(prefix + NAME + "?raw");
            reject("/" + NAME);
            reject(path.replace(NAME, "kbd-validation%2d2.kbd"));
            expectUnavailable(ReplayShareStore.parse(prefix + "other.kbd"), cache);

            Path unrelated = Files.write(working.resolve("profile.db"), new byte[] {1});
            Files.delete(shared);
            Files.createSymbolicLink(shared, unrelated);
            expectUnavailable(attachment, cache);
            Files.delete(shared);

            Path otherCache = Files.createDirectory(working.resolve("other"));
            Files.createSymbolicLink(otherCache.resolve(shared.getParent().getFileName()), shared.getParent());
            expectUnavailable(attachment, otherCache);
            try {
                ReplayShareStore.stage(otherCache.toFile(), NAME, PAYLOAD);
                throw new AssertionError("Staging followed a symbolic link");
            } catch (IOException expected) {
                // Staging uses only the dedicated directory under the supplied cache.
            }

            verifyCapacity(cache, shared.getParent());
            check(Files.readAllBytes(unrelated)[0] == 1, "An unrelated file changed");
        } finally {
            try (Stream<Path> paths = Files.walk(working)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) {
                    Files.delete(path);
                }
            }
        }
    }

    private static void verifyCapacity(Path cache, Path folder) throws IOException {
        ReplayShareStore.Attachment first = null;
        for (int count = 0; count < SHARE_ATTEMPTS; count++) {
            ReplayShareStore.Attachment attachment =
                    ReplayShareStore.parse(ReplayShareStore.stage(cache.toFile(), NAME, PAYLOAD));
            if (first == null) first = attachment;
            Files.setLastModifiedTime(attachment.readFrom(cache.toFile()).toPath(), FileTime.fromMillis(count));
        }
        try (Stream<Path> files = Files.list(folder)) {
            check(files.count() == CACHE_CAPACITY, "Replay cache exceeded its capacity");
        }
        expectUnavailable(first, cache);
    }

    private static void reject(String path) {
        try {
            ReplayShareStore.parse(path);
            throw new AssertionError("Accepted replay path " + path);
        } catch (IllegalArgumentException expected) {
            // Only the exact capability path is valid.
        }
    }

    private static void expectUnavailable(ReplayShareStore.Attachment attachment, Path cache) {
        try {
            attachment.readFrom(cache.toFile());
            throw new AssertionError("Opened a missing or unsafe cache file");
        } catch (IOException expected) {
            // Shape validation alone does not make a file readable.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
