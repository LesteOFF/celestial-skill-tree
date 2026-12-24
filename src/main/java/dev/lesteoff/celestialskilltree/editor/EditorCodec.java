package dev.lesteoff.celestialskilltree.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class EditorCodec {
    public static final int MAX_PACKED_BYTES = 900 * 1024;
    public static final int MAX_DOCUMENT_BYTES = 16 * 1024 * 1024;
    private static final int CHUNK = 8192;

    private EditorCodec() {
    }

    public static int kilobytes(int bytes) {
        return Math.ceilDiv(bytes, 1024);
    }

    public static String largestFile(Map<String, String> files) {
        return files.entrySet().stream().max(Comparator.comparingInt(file -> file.getValue().length()))
                .map(Map.Entry::getKey).orElse("");
    }

    public static byte[] pack(Map<String, String> files) {
        JsonObject root = new JsonObject();
        files.forEach(root::addProperty);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
            zip.write(root.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        return bytes.toByteArray();
    }

    public static Optional<Map<String, String>> unpack(byte[] packed, int maxBytes) {
        try (InputStream zip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
            Optional<byte[]> text = readAtMost(zip, maxBytes);
            if (text.isEmpty()) {
                return Optional.empty();
            }
            JsonElement root = JsonParser.parseString(new String(text.get(), StandardCharsets.UTF_8));
            if (!root.isJsonObject()) {
                return Optional.empty();
            }
            Map<String, String> files = new TreeMap<>();
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet()) {
                if (!entry.getValue().isJsonPrimitive()) {
                    return Optional.empty();
                }
                files.put(entry.getKey(), entry.getValue().getAsString());
            }
            return Optional.of(files);
        } catch (IOException | RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    private static Optional<byte[]> readAtMost(InputStream input, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[CHUNK];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (out.size() + read > maxBytes) {
                return Optional.empty();
            }
            out.write(buffer, 0, read);
        }
        return Optional.of(out.toByteArray());
    }
}
