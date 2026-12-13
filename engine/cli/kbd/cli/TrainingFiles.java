package kbd.cli;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class TrainingFiles {
    private TrainingFiles() {}

    interface Writer {
        void write(OutputStream output) throws IOException;
    }

    static void save(Path destination, Writer writer) throws IOException {
        Path parent = destination.getParent();
        if (parent == null) throw new IOException("Output must be a file");
        Path staging = Files.createTempFile(parent, ".kbd-training-", ".part");
        try {
            try (OutputStream stream = Files.newOutputStream(staging)) {
                writer.write(stream);
            }
            try {
                Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(staging, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(staging);
        }
    }
}
