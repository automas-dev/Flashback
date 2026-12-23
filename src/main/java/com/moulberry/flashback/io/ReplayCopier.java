package com.moulberry.flashback.io;

import com.google.gson.JsonObject;
import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.record.FlashbackMeta;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.DoubleConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Copies replay files. A copy gets a new replay identifier, so that it has its own editor state
 * (keyframes, scenes, etc.) instead of sharing the editor state of the original.
 */
public final class ReplayCopier {

    public static final String EXTENSION = ".zip";

    private static final String METADATA = "metadata.json";
    private static final String TEMP_PREFIX = ".flashback-copy-";
    private static final Pattern COPY_NUMBER = Pattern.compile("^(.*) \\((\\d+)\\)$");

    private ReplayCopier() {
    }

    /**
     * @param sourceIdentifier the replay identifier of the replay that was copied
     * @param copyIdentifier the replay identifier given to the copy
     */
    public record CopyResult(UUID sourceIdentifier, UUID copyIdentifier) {
    }

    /**
     * Removes a trailing copy number, e.g. {@code "My Replay (2)"} becomes {@code "My Replay"}.
     */
    public static String stripCopyNumber(String name) {
        Matcher matcher = COPY_NUMBER.matcher(name);
        if (matcher.matches() && !matcher.group(1).isEmpty()) {
            return matcher.group(1);
        }
        return name;
    }

    /**
     * Replaces any trailing copy number with the given one, e.g. {@code ("My Replay (2)", 3)} gives {@code "My Replay (3)"}.
     */
    public static String withCopyNumber(String name, int number) {
        return stripCopyNumber(name) + " (" + number + ")";
    }

    /**
     * Splits a filename into its stem and extension, e.g. {@code "replay.zip"} gives {@code ["replay", ".zip"]}.
     * A leading dot does not start an extension.
     */
    public static String[] splitExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0) {
            return new String[]{fileName, ""};
        }
        return new String[]{fileName.substring(0, dot), fileName.substring(dot)};
    }

    /**
     * Finds the lowest copy number for which {@code "<name> (<number>)<extension>"} does not exist in the folder,
     * like a file manager does when duplicating a file.
     */
    public static int findFreeCopyNumber(Path folder, String fileName) {
        String[] parts = splitExtension(fileName);
        int number = 1;
        while (Files.exists(folder.resolve(withCopyNumber(parts[0], number) + parts[1]))) {
            number += 1;
        }
        return number;
    }

    /**
     * Gives the filename for a copy of the file with the given number, e.g. {@code ("replay.zip", 2)} gives {@code "replay (2).zip"}.
     */
    public static String copyFilename(String fileName, int number) {
        String[] parts = splitExtension(fileName);
        return withCopyNumber(parts[0], number) + parts[1];
    }

    /**
     * Checks a filename typed in by the user. Returns null if the filename is usable, otherwise the translation key
     * of the reason it isn't.
     */
    @Nullable
    public static String validateFilename(Path folder, String fileName) {
        String trimmed = fileName.trim();
        if (trimmed.isEmpty() || trimmed.equals(EXTENSION)) {
            return "flashback.copy_replay.error.empty";
        }
        if (trimmed.contains("/") || trimmed.contains("\\") || trimmed.equals(".") || trimmed.equals("..")) {
            return "flashback.copy_replay.error.invalid";
        }
        try {
            if (Files.exists(folder.resolve(withExtension(trimmed)))) {
                return "flashback.copy_replay.error.exists";
            }
        } catch (RuntimeException e) {
            // Characters that aren't allowed by the OS
            return "flashback.copy_replay.error.invalid";
        }
        return null;
    }

    /**
     * Adds the replay extension if the filename doesn't have it.
     */
    public static String withExtension(String fileName) {
        String trimmed = fileName.trim();
        if (trimmed.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            return trimmed;
        }
        return trimmed + EXTENSION;
    }

    /**
     * Copies a replay file in one pass and gives the copy a new replay identifier. Entries other than
     * {@code metadata.json} are copied without decompressing them.
     *
     * @param source the replay to copy
     * @param target where to write the copy, which must not exist yet
     * @param newName the replay name to give the copy, or null to keep the name of the source
     * @param progress called with the fraction copied so far, from 0 to 1, on the copying thread
     */
    public static CopyResult copy(Path source, Path target, @Nullable String newName, DoubleConsumer progress) throws IOException {
        source = source.toAbsolutePath();
        target = target.toAbsolutePath();

        if (Files.exists(target)) {
            throw new FileAlreadyExistsException(target.toString());
        }

        Path folder = target.getParent();
        Files.createDirectories(folder);

        // Write to a temporary file first, so a failed copy doesn't leave a broken replay behind.
        // Not Files.createTempFile, which makes the file readable only by its owner on POSIX systems
        Path temp = folder.resolve(TEMP_PREFIX + UUID.randomUUID() + EXTENSION + ".tmp");
        try {
            CopyResult result;

            try (ZipFile zipFile = ZipFile.builder().setPath(source).get();
                 ZipArchiveOutputStream out = new ZipArchiveOutputStream(temp)) {
                ZipArchiveEntry metadataEntry = zipFile.getEntry(METADATA);
                if (metadataEntry == null) {
                    throw new IOException("Replay has no metadata: " + source);
                }

                JsonObject metadataJson;
                try (Reader reader = new InputStreamReader(zipFile.getInputStream(metadataEntry), StandardCharsets.UTF_8)) {
                    metadataJson = FlashbackGson.PRETTY.fromJson(reader, JsonObject.class);
                }
                FlashbackMeta metadata = metadataJson == null ? null : FlashbackMeta.fromJson(metadataJson);
                if (metadata == null) {
                    throw new IOException("Unable to read replay metadata: " + source);
                }

                UUID copyIdentifier = UUID.randomUUID();
                result = new CopyResult(metadata.replayIdentifier, copyIdentifier);

                // Only change the identifier and name, so fields this version doesn't know about are kept
                metadataJson.addProperty("uuid", copyIdentifier.toString());
                if (newName != null) {
                    metadataJson.addProperty("name", newName);
                }
                byte[] newMetadata = FlashbackGson.PRETTY.toJson(metadataJson).getBytes(StandardCharsets.UTF_8);

                List<ZipArchiveEntry> entries = Collections.list(zipFile.getEntriesInPhysicalOrder());
                long totalBytes = 0;
                for (ZipArchiveEntry entry : entries) {
                    totalBytes += Math.max(0, entry.getCompressedSize());
                }

                long copiedBytes = 0;
                for (ZipArchiveEntry entry : entries) {
                    if (entry.getName().equals(METADATA)) {
                        out.putArchiveEntry(new ZipArchiveEntry(METADATA));
                        out.write(newMetadata);
                        out.closeArchiveEntry();
                    } else {
                        try (InputStream in = zipFile.getRawInputStream(entry)) {
                            out.addRawArchiveEntry(entry, in);
                        }
                    }

                    copiedBytes += Math.max(0, entry.getCompressedSize());
                    if (totalBytes > 0) {
                        progress.accept((double) copiedBytes / totalBytes);
                    }
                }
            }

            Files.move(temp, target);
            return result;
        } finally {
            Files.deleteIfExists(temp);
        }
    }

}
