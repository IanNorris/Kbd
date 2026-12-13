package kbd.app;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stores only attachments staged for the replay chooser in private app cache. */
final class ReplayShareStore {
    private static final String DIRECTORY = "replay-shares";
    private static final int MAX_ATTACHMENTS = 8;
    private static final String TOKEN = "[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}";
    private static final String NAME = "[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}\\.kbd";
    private static final String SEPARATOR = "--";
    private static final Pattern URI_PATH = Pattern.compile("/(" + TOKEN + ")/(" + NAME + ")");
    private static final Pattern CACHE_NAME = Pattern.compile(TOKEN + SEPARATOR + NAME);

    private ReplayShareStore() {}

    static synchronized String stage(File cache, String name, String data) throws IOException {
        String path = "/" + UUID.randomUUID() + "/" + name;
        Attachment attachment = parse(path);
        File directory = directory(cache, true);
        File destination = attachment.fileIn(directory);
        if (!destination.createNewFile()) throw new IOException("Could not reserve replay attachment");
        boolean ready = false;
        try {
            try (FileOutputStream stream = new FileOutputStream(destination)) {
                stream.write(data.getBytes(StandardCharsets.UTF_8));
            }
            trim(directory, destination);
            ready = true;
            return path;
        } finally {
            if (!ready) destination.delete();
        }
    }

    static Attachment parse(String encodedPath) {
        if (encodedPath == null) throw new IllegalArgumentException("Missing replay path");
        // The encoded spelling must match exactly, including separators and the extension.
        Matcher matcher = URI_PATH.matcher(encodedPath);
        if (!matcher.matches()) throw new IllegalArgumentException("Invalid replay path");
        return new Attachment(matcher.group(1), matcher.group(2));
    }

    private static File directory(File cache, boolean create) throws IOException {
        File directory = new File(cache.getCanonicalFile(), DIRECTORY);
        if (!directory.equals(directory.getCanonicalFile())) throw new IOException("Invalid replay cache");
        if (!directory.isDirectory() && (!create || !directory.mkdir())) {
            throw new FileNotFoundException("Replay cache unavailable");
        }
        return directory;
    }

    private static void trim(File directory, File newest) throws IOException {
        File[] older = directory.listFiles(file -> !file.equals(newest) && file.isFile()
            && CACHE_NAME.matcher(file.getName()).matches());
        if (older == null) throw new IOException("Replay cache unavailable");
        Arrays.sort(older, Comparator.comparingLong(File::lastModified).thenComparing(File::getName));
        for (int index = 0; index < older.length - MAX_ATTACHMENTS + 1; index++) {
            if (!older[index].delete() && older[index].exists()) throw new IOException("Could not clear replay cache");
        }
    }

    static final class Attachment {
        final String displayName;
        private final String token;

        private Attachment(String token, String displayName) {
            this.token = token;
            this.displayName = displayName;
        }

        File readFrom(File cache) throws IOException {
            File file = fileIn(directory(cache, false));
            if (!file.equals(file.getCanonicalFile()) || !file.isFile()) {
                throw new FileNotFoundException("Replay attachment unavailable");
            }
            return file;
        }

        private File fileIn(File directory) {
            return new File(directory, token + SEPARATOR + displayName);
        }
    }
}
