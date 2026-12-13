package kbd.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Provides a single read-only attachment to a recipient granted its exact URI. */
public final class ReplayProvider extends ContentProvider {
    static final String AUTHORITY_SUFFIX = ".replay";
    static final String MIME_TYPE = "application/octet-stream";
    private static final String[] DEFAULT_COLUMNS = {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};

    @Override public boolean onCreate() {
        return true;
    }

    @Override public String getType(Uri uri) {
        try {
            attachment(uri);
            return MIME_TYPE;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] arguments,
                                  String order) {
        ReplayShareStore.Attachment attachment = attachment(uri);
        String[] columns = projection == null ? DEFAULT_COLUMNS : projection;
        MatrixCursor cursor = new MatrixCursor(columns, 1);
        try {
            File file = attachment.readFrom(getContext().getCacheDir());
            Object[] row = new Object[columns.length];
            for (int index = 0; index < columns.length; index++) {
                if (OpenableColumns.DISPLAY_NAME.equals(columns[index])) row[index] = attachment.displayName;
                else if (OpenableColumns.SIZE.equals(columns[index])) row[index] = file.length();
            }
            cursor.addRow(row);
        } catch (IOException unavailable) {
            // The cache can be cleared by Android between the chooser and a receiver's metadata query.
        }
        return cursor;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Replay attachments are read-only");
        try {
            File file = attachment(uri).readFrom(getContext().getCacheDir());
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IllegalArgumentException | IOException unavailable) {
            throw new FileNotFoundException("Replay attachment unavailable");
        }
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Replay attachments are read-only");
    }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] arguments) {
        throw new UnsupportedOperationException("Replay attachments are read-only");
    }

    @Override public int delete(Uri uri, String selection, String[] arguments) {
        throw new UnsupportedOperationException("Replay attachments are read-only");
    }

    private ReplayShareStore.Attachment attachment(Uri uri) {
        if (!"content".equals(uri.getScheme())
                || !(getContext().getPackageName() + AUTHORITY_SUFFIX).equals(uri.getEncodedAuthority())
                || uri.getEncodedQuery() != null || uri.getEncodedFragment() != null) {
            throw new IllegalArgumentException("Invalid replay URI");
        }
        return ReplayShareStore.parse(uri.getEncodedPath());
    }
}
