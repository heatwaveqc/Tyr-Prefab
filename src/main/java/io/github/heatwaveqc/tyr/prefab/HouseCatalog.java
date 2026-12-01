package io.github.heatwaveqc.tyr.prefab;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.prefab.structures.base.Structure;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.neoforged.fml.loading.FMLPaths;

/** Pack-owned, restart-loaded catalog; no client uploads or network-supplied paths. */
public final class HouseCatalog {
    private static final int MAX_COMPRESSED = 8 * 1024 * 1024;
    private static final int MAX_EXPANDED = 32 * 1024 * 1024;
    private static final int MAX_TOTAL = 192 * 1024 * 1024;
    private static final Gson GSON = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();
    public record Entry(CatalogManifest.House metadata, byte[] nativeGzip) {
        public Structure freshStructure() {
            // Identical deserialization strategy to Prefab Structure.CreateInstance.
            try {
                return Objects.requireNonNull(GSON.fromJson(new String(inflate(nativeGzip), StandardCharsets.UTF_8),
                    metadata.preserveOmitted() ? SparseCatalogStructure.class : Structure.class));
            } catch (IOException ex) { throw new IllegalArgumentException("Invalid native gzip", ex); }
        }
    }
    private static final class Snapshot {
        static final List<Entry> ENTRIES = load(FMLPaths.CONFIGDIR.get().resolve("tyr_prefab"));
    }
    public static List<Entry> entries() { return Snapshot.ENTRIES; }
    public static Entry find(String id, String digest) {
        return entries().stream().filter(e -> e.metadata.id().equals(id)
            && e.metadata.sha256().equals(digest)).findFirst().orElse(null);
    }
    static List<Entry> load(Path root) {
        Path manifest = root.resolve("houses.json");
        if (!Files.exists(manifest)) return List.of();
        try {
            if (Files.isSymbolicLink(root)) throw new IOException("Catalog directory may not be a symlink");
            String json = new String(read(manifest, 256 * 1024), StandardCharsets.UTF_8);
            List<Entry> result = new ArrayList<>();
            long total = 0;
            for (CatalogManifest.House h : CatalogManifest.parse(json)) {
                byte[] bytes = read(root.resolve(h.file()), MAX_COMPRESSED);
                String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
                if (!hash.equals(h.sha256())) throw new IOException("Digest mismatch: " + h.id());
                byte[] nativeBytes = inflate(bytes);
                if (nativeBytes.length > MAX_EXPANDED || (total += nativeBytes.length) > MAX_TOTAL)
                    throw new IOException("Catalog exceeds decompression budget");
                Entry entry = new Entry(h, bytes);
                result.add(entry);
            }
            return List.copyOf(result);
        } catch (Exception ex) {
            TyrPrefab.LOGGER.error("Tyr Prefab catalog rejected; stock houses remain available", ex);
            return List.of();
        }
    }
    private static byte[] inflate(byte[] bytes) throws IOException {
        try (var gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
            byte[] result = gzip.readNBytes(MAX_EXPANDED + 1);
            if (result.length > MAX_EXPANDED) throw new IOException("Expanded house too large");
            return result;
        }
    }
    private static byte[] read(Path path, int limit) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Not a regular file: " + path);
        try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = stream.readNBytes(limit + 1);
            if (bytes.length > limit) throw new IOException("File exceeds limit: " + path);
            return bytes;
        }
    }
    private HouseCatalog() {}
}
