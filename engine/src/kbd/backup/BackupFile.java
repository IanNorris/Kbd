package kbd.backup;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Portable, versioned container for backup entries. */
public final class BackupFile {
    private static final byte[] MAGIC = {'K', 'B', 'D', 'B', 'A', 'K', '\r', '\n'};
    private static final byte VERSION = 1;
    private static final byte PLAINTEXT = 0;
    private static final byte ENCRYPTED = 1;
    private static final int HEADER_BYTES = MAGIC.length + 2;
    private static final int SALT_BYTES = 16;
    private static final int NONCE_BYTES = 12;
    private static final int ENCRYPTED_HEADER_BYTES = HEADER_BYTES + SALT_BYTES + NONCE_BYTES;
    private static final int CHECKSUM_BYTES = 32;
    private static final int TAG_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final int PBKDF2_ITERATIONS = 600_000;
    private static final int MAX_FILE_BYTES = 24 * 1024 * 1024;
    private static final int MAX_STRING_BYTES = 16 * 1024 * 1024;
    private static final int MAX_ENTRIES = 65_536;
    private static final int MIN_ENTRY_BYTES = Integer.BYTES + 2;
    private static final byte BOOLEAN = 1;
    private static final byte STRING = 2;
    private static final byte INTEGER = 3;
    private static final byte LONG = 4;

    private BackupFile() { }

    /** A null or empty password writes a plaintext backup with a checksum. */
    public static byte[] encode(Map<String, ?> entries, char[] password) throws IOException {
        boolean encrypted = hasPassword(password);
        int headerBytes = encrypted ? ENCRYPTED_HEADER_BYTES : HEADER_BYTES;
        int footerBytes = encrypted ? TAG_BYTES : CHECKSUM_BYTES;
        int payloadBytes = payloadBytes(entries, MAX_FILE_BYTES - headerBytes - footerBytes);
        byte[] data = new byte[headerBytes + payloadBytes + footerBytes];
        ByteBuffer.wrap(data).put(MAGIC).put(VERSION).put(encrypted ? ENCRYPTED : PLAINTEXT);
        if (!encrypted) {
            ByteBuffer payload = ByteBuffer.wrap(data, headerBytes, payloadBytes);
            writePayload(payload, entries);
            int end = headerBytes + payloadBytes;
            System.arraycopy(checksum(data, end), 0, data, end, CHECKSUM_BYTES);
            return data;
        }

        byte[] encryptionHeader = new byte[SALT_BYTES + NONCE_BYTES];
        new SecureRandom().nextBytes(encryptionHeader);
        System.arraycopy(encryptionHeader, 0, data, HEADER_BYTES, encryptionHeader.length);
        byte[] payload = new byte[payloadBytes];
        try {
            writePayload(ByteBuffer.wrap(payload), entries);
            cipher(Cipher.ENCRYPT_MODE, data, password).doFinal(payload, 0, payload.length, data, headerBytes);
            return data;
        } catch (GeneralSecurityException exception) {
            throw new IOException("Could not encrypt the backup", exception);
        } finally {
            Arrays.fill(payload, (byte) 0);
        }
    }

    public static Map<String, Object> decode(byte[] data, char[] password) throws IOException {
        if (!encrypted(data)) {
            int end = data.length - CHECKSUM_BYTES;
            if (!MessageDigest.isEqual(checksum(data, end), Arrays.copyOfRange(data, end, data.length))) {
                throw new IOException("Backup checksum does not match");
            }
            return readPayload(ByteBuffer.wrap(data, HEADER_BYTES, end - HEADER_BYTES));
        }

        if (!hasPassword(password)) throw new IOException("This backup requires a password");
        byte[] payload;
        try {
            payload = cipher(Cipher.DECRYPT_MODE, data, password).doFinal(
                    data, ENCRYPTED_HEADER_BYTES, data.length - ENCRYPTED_HEADER_BYTES);
        } catch (BadPaddingException exception) {
            throw new IOException("Incorrect password or damaged backup");
        } catch (GeneralSecurityException exception) {
            throw new IOException("Could not decrypt the backup", exception);
        }
        try {
            return readPayload(ByteBuffer.wrap(payload));
        } finally {
            Arrays.fill(payload, (byte) 0);
        }
    }

    /** Reads the version and mode so the caller can prompt for a password before decoding. */
    public static boolean encrypted(byte[] data) throws IOException {
        if (data.length > MAX_FILE_BYTES) throw new IOException("Backup file is too large");
        if (data.length < HEADER_BYTES) throw new IOException("Incomplete backup header");
        for (int index = 0; index < MAGIC.length; index++) {
            if (data[index] != MAGIC[index]) throw new IOException("Unrecognized backup file");
        }
        if (data[MAGIC.length] != VERSION) throw new IOException("Unsupported backup version");
        byte mode = data[MAGIC.length + 1];
        if (mode != PLAINTEXT && mode != ENCRYPTED) throw new IOException("Unsupported backup mode");
        int overhead = mode == ENCRYPTED ? ENCRYPTED_HEADER_BYTES + TAG_BYTES : HEADER_BYTES + CHECKSUM_BYTES;
        if (data.length < overhead + Integer.BYTES) throw new IOException("Incomplete backup file");
        return mode == ENCRYPTED;
    }

    /** Reads at most the file size limit plus one byte to detect overflow. The caller owns the stream. */
    public static byte[] read(InputStream stream) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        while (true) {
            int count = stream.read(buffer, 0, Math.min(buffer.length, MAX_FILE_BYTES - data.size() + 1));
            if (count < 0) return data.toByteArray();
            if (count == 0) {
                int next = stream.read();
                if (next < 0) return data.toByteArray();
                buffer[0] = (byte) next;
                count = 1;
            }
            if (count > MAX_FILE_BYTES - data.size()) throw new IOException("Backup file is too large");
            data.write(buffer, 0, count);
        }
    }

    private static boolean hasPassword(char[] password) {
        return password != null && password.length != 0;
    }

    private static byte[] checksum(byte[] data, int end) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(data, 0, end);
            return digest.digest();
        } catch (NoSuchAlgorithmException exception) {
            throw new IOException("Could not verify the backup checksum", exception);
        }
    }

    private static Cipher cipher(int mode, byte[] data, char[] password) throws GeneralSecurityException, IOException {
        // Both Android and the JDK encode PBKDF2-HMAC-SHA256 passwords as UTF-8.
        utf8Length(CharBuffer.wrap(password));
        byte[] salt = Arrays.copyOfRange(data, HEADER_BYTES, HEADER_BYTES + SALT_BYTES);
        PBEKeySpec passwordSpec = new PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS);
        byte[] key;
        try {
            key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(passwordSpec).getEncoded();
        } finally {
            passwordSpec.clearPassword();
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            GCMParameterSpec parameters = new GCMParameterSpec(TAG_BYTES * Byte.SIZE,
                    data, HEADER_BYTES + SALT_BYTES, NONCE_BYTES);
            cipher.init(mode, new SecretKeySpec(key, "AES"), parameters);
            // The mode and format version are covered by the same tag as the payload.
            cipher.updateAAD(data, 0, ENCRYPTED_HEADER_BYTES);
            return cipher;
        } finally {
            Arrays.fill(key, (byte) 0);
        }
    }

    private static int payloadBytes(Map<String, ?> entries, int limit) throws IOException {
        if (entries.size() > MAX_ENTRIES) throw new IOException("Too many backup entries");
        int size = Integer.BYTES;
        for (Map.Entry<String, ?> entry : entries.entrySet()) {
            if (entry.getKey() == null) throw new IOException("Missing backup entry name");
            size += Integer.BYTES + utf8Length(entry.getKey()) + Byte.BYTES;
            Object value = entry.getValue();
            if (value instanceof Boolean) size += Byte.BYTES;
            else if (value instanceof String) size += Integer.BYTES + utf8Length((String) value);
            else if (value instanceof Integer) size += Integer.BYTES;
            else if (value instanceof Long) size += Long.BYTES;
            else throw new IOException("Unsupported backup entry type");
            if (size > limit) throw new IOException("Backup file is too large");
        }
        return size;
    }

    private static int utf8Length(CharSequence value) throws IOException {
        if (value.length() > MAX_STRING_BYTES) throw new IOException("Backup text is too large");
        int size = 0;
        for (int index = 0; index < value.length(); index++) {
            char symbol = value.charAt(index);
            if (symbol < 0x80) size++;
            else if (symbol < 0x800) size += 2;
            else if (Character.isHighSurrogate(symbol)) {
                if (++index == value.length() || !Character.isLowSurrogate(value.charAt(index))) {
                    throw new IOException("Invalid backup text");
                }
                size += 4;
            } else if (Character.isLowSurrogate(symbol)) {
                throw new IOException("Invalid backup text");
            } else size += 3;
        }
        if (size > MAX_STRING_BYTES) throw new IOException("Backup text is too large");
        return size;
    }

    // The payload is a big-endian count followed by UTF-8 names, one-byte type tags and values.
    private static void writePayload(ByteBuffer output, Map<String, ?> entries) {
        output.putInt(entries.size());
        for (Map.Entry<String, ?> entry : entries.entrySet()) {
            writeString(output, entry.getKey());
            Object value = entry.getValue();
            if (value instanceof Boolean) output.put(BOOLEAN).put((byte) ((Boolean) value ? 1 : 0));
            else if (value instanceof String) {
                output.put(STRING);
                writeString(output, (String) value);
            } else if (value instanceof Integer) output.put(INTEGER).putInt((Integer) value);
            else output.put(LONG).putLong((Long) value);
        }
    }

    private static void writeString(ByteBuffer output, String value) {
        byte[] utf8 = value.getBytes(StandardCharsets.UTF_8);
        output.putInt(utf8.length).put(utf8);
        Arrays.fill(utf8, (byte) 0);
    }

    private static Map<String, Object> readPayload(ByteBuffer input) throws IOException {
        try {
            int count = input.getInt();
            if (count < 0 || count > MAX_ENTRIES || count > input.remaining() / MIN_ENTRY_BYTES) {
                throw new IOException("Invalid backup entry count");
            }
            Map<String, Object> entries = new LinkedHashMap<>();
            for (int index = 0; index < count; index++) {
                String name = readString(input);
                if (entries.containsKey(name)) throw new IOException("Duplicate backup entry");
                entries.put(name, readValue(input));
            }
            if (input.hasRemaining()) throw new IOException("Unexpected data after backup entries");
            return entries;
        } catch (BufferUnderflowException exception) {
            throw new IOException("Incomplete backup entry");
        }
    }

    private static Object readValue(ByteBuffer input) throws IOException {
        switch (input.get()) {
            case BOOLEAN:
                byte value = input.get();
                if (value != 0 && value != 1) throw new IOException("Invalid backup boolean");
                return value == 1;
            case STRING: return readString(input);
            case INTEGER: return input.getInt();
            case LONG: return input.getLong();
            default: throw new IOException("Unsupported backup entry type");
        }
    }

    private static String readString(ByteBuffer input) throws IOException {
        int length = input.getInt();
        if (length < 0 || length > MAX_STRING_BYTES || length > input.remaining()) {
            throw new IOException("Invalid backup text length");
        }
        ByteBuffer utf8 = input.slice();
        utf8.limit(length);
        try {
            String value = StandardCharsets.UTF_8.newDecoder().decode(utf8).toString();
            input.position(input.position() + length);
            return value;
        } catch (CharacterCodingException exception) {
            throw new IOException("Invalid UTF-8 in backup text");
        }
    }
}
