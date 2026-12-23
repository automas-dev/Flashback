package com.moulberry.flashback.io;

import com.google.gson.JsonObject;
import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.record.FlashbackMeta;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Copies replay files. A copy gets a new replay identifier, so that it has its own editor state
 * (keyframes, scenes, etc.) instead of sharing the editor state of the original.
 */
public final class ReplayCopier {

    public static final String EXTENSION = ".zip";

    private static final Pattern COPY_NUMBER = Pattern.compile("^(.*) \\((\\d+)\\)$");

    private ReplayCopier() {
    }

    /**
     * @param sourceIdentifier the replay identifier of the replay that was copied
     * @param copyMetadata the metadata written to the copy
     */
    public record CopyResult(UUID sourceIdentifier, FlashbackMeta copyMetadata) {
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
            return "flashback.duplicate_replay.error.empty";
        }
        if (trimmed.contains("/") || trimmed.contains("\\") || trimmed.equals(".") || trimmed.equals("..")) {
            return "flashback.duplicate_replay.error.invalid";
        }
        try {
            if (Files.exists(folder.resolve(withExtension(trimmed)))) {
                return "flashback.duplicate_replay.error.exists";
            }
        } catch (RuntimeException e) {
            // Characters that aren't allowed by the OS
            return "flashback.duplicate_replay.error.invalid";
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
     * Copies a replay file and gives the copy a new replay identifier.
     *
     * @param source the replay to copy
     * @param target where to write the copy
     * @param newName the replay name to give the copy, or null to keep the name of the source
     * @param replaceExisting whether to overwrite an existing file at the target
     */
    public static CopyResult copy(Path source, Path target, @Nullable String newName, boolean replaceExisting) throws IOException {
        source = source.toAbsolutePath();
        target = target.toAbsolutePath();

        if (Files.exists(target)) {
            if (Files.isSameFile(source, target)) {
                throw new IOException("Cannot copy a replay onto itself: " + target);
            }
            if (!replaceExisting) {
                throw new IOException("File already exists: " + target);
            }
        }

        Path folder = target.getParent();
        Files.createDirectories(folder);

        // Write to a temporary file first, so a failed copy doesn't leave a broken replay behind
        Path temp = Files.createTempFile(folder, ".flashback-copy-", EXTENSION + ".tmp");
        try {
            Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);

            UUID sourceIdentifier;
            FlashbackMeta metadata;

            try (FileSystem fileSystem = FileSystems.newFileSystem(temp)) {
                Path metadataPath = fileSystem.getPath("/metadata.json");
                if (!Files.exists(metadataPath)) {
                    throw new IOException("Replay has no metadata: " + source);
                }

                JsonObject metadataJson = FlashbackGson.PRETTY.fromJson(Files.readString(metadataPath), JsonObject.class);
                metadata = metadataJson == null ? null : FlashbackMeta.fromJson(metadataJson);
                if (metadata == null) {
                    throw new IOException("Unable to read replay metadata: " + source);
                }

                sourceIdentifier = metadata.replayIdentifier;
                metadata.replayIdentifier = UUID.randomUUID();
                if (newName != null) {
                    metadata.name = newName;
                }

                // Only change the identifier and name, so fields this version doesn't know about are kept
                metadataJson.addProperty("uuid", metadata.replayIdentifier.toString());
                metadataJson.addProperty("name", metadata.name);
                Files.writeString(metadataPath, FlashbackGson.PRETTY.toJson(metadataJson));
            }

            if (replaceExisting) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(temp, target);
            }

            return new CopyResult(sourceIdentifier, metadata);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

}
