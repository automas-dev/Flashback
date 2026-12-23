package com.moulberry.flashback.io;

import com.google.gson.JsonObject;
import com.moulberry.flashback.FlashbackGson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleConsumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ReplayCopierTest {

    private static final UUID SOURCE_UUID = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");
    private static final byte[] CHUNK_BYTES = "chunk data".getBytes(StandardCharsets.UTF_8);

    private static final DoubleConsumer NO_PROGRESS = fraction -> {};

    @TempDir
    Path folder;

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "My Replay|My Replay",
        "My Replay (1)|My Replay",
        "My Replay (12)|My Replay",
        "My Replay(1)|My Replay(1)", // file managers put a space before the number
        "My Replay (x)|My Replay (x)",
        "(1)|(1)",
        "' (1)'|' (1)'", // nothing would be left
    })
    void stripCopyNumber(String name, String expected) {
        assertEquals(expected, ReplayCopier.stripCopyNumber(name));
    }

    @Test
    void withCopyNumberReplacesExistingNumber() {
        assertEquals("My Replay (1)", ReplayCopier.withCopyNumber("My Replay", 1));
        assertEquals("My Replay (3)", ReplayCopier.withCopyNumber("My Replay (2)", 3));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "replay.zip|replay|.zip",
        "my.replay.zip|my.replay|.zip",
        "replay|replay|''",
        ".zip|.zip|''",
    })
    void splitExtension(String fileName, String stem, String extension) {
        assertArrayEquals(new String[]{stem, extension}, ReplayCopier.splitExtension(fileName));
    }

    @Test
    void copyFilename() {
        assertEquals("replay (1).zip", ReplayCopier.copyFilename("replay.zip", 1));
        assertEquals("replay (2).zip", ReplayCopier.copyFilename("replay (1).zip", 2));
        assertEquals("replay (4)", ReplayCopier.copyFilename("replay", 4));
    }

    @Test
    void findFreeCopyNumberSkipsExistingFiles() throws IOException {
        assertEquals(1, ReplayCopier.findFreeCopyNumber(this.folder, "replay.zip"));

        Files.createFile(this.folder.resolve("replay (1).zip"));
        Files.createFile(this.folder.resolve("replay (2).zip"));
        Files.createFile(this.folder.resolve("replay (4).zip"));
        assertEquals(3, ReplayCopier.findFreeCopyNumber(this.folder, "replay.zip"));

        // Duplicating a copy numbers it like the original, instead of giving "replay (1) (1).zip"
        assertEquals(3, ReplayCopier.findFreeCopyNumber(this.folder, "replay (1).zip"));
    }

    @Test
    void withExtension() {
        assertEquals("replay.zip", ReplayCopier.withExtension("replay"));
        assertEquals("replay.zip", ReplayCopier.withExtension(" replay.zip "));
        assertEquals("replay.ZIP", ReplayCopier.withExtension("replay.ZIP"));
    }

    @Test
    void validateFilename() throws IOException {
        Files.createFile(this.folder.resolve("taken.zip"));

        assertNull(ReplayCopier.validateFilename(this.folder, "free.zip"));
        assertNull(ReplayCopier.validateFilename(this.folder, "free"));
        assertEquals("flashback.copy_replay.error.empty", ReplayCopier.validateFilename(this.folder, "  "));
        assertEquals("flashback.copy_replay.error.empty", ReplayCopier.validateFilename(this.folder, ".zip"));
        assertEquals("flashback.copy_replay.error.invalid", ReplayCopier.validateFilename(this.folder, "a/b.zip"));
        assertEquals("flashback.copy_replay.error.invalid", ReplayCopier.validateFilename(this.folder, "a\\b.zip"));
        assertEquals("flashback.copy_replay.error.invalid", ReplayCopier.validateFilename(this.folder, ".."));
        assertEquals("flashback.copy_replay.error.exists", ReplayCopier.validateFilename(this.folder, "taken.zip"));
        assertEquals("flashback.copy_replay.error.exists", ReplayCopier.validateFilename(this.folder, "taken"));
    }

    @Test
    void copyGivesNewIdentifierAndKeepsContents() throws IOException {
        Path source = this.createReplay("source.zip");
        Path target = this.folder.resolve("copy.zip");

        List<Double> progress = new ArrayList<>();
        ReplayCopier.CopyResult result = ReplayCopier.copy(source, target, null, progress::add);

        assertEquals(SOURCE_UUID, result.sourceIdentifier());
        assertNotEquals(SOURCE_UUID, result.copyIdentifier());

        JsonObject copyMetadata = readMetadata(target);
        assertEquals(result.copyIdentifier().toString(), copyMetadata.get("uuid").getAsString());
        assertEquals("Original", copyMetadata.get("name").getAsString());
        // Fields that FlashbackMeta doesn't know about are kept
        assertEquals("kept", copyMetadata.get("unknown_field").getAsString());
        assertArrayEquals(CHUNK_BYTES, readEntry(target, "/c0.flashback"));

        // Progress goes up to 1
        assertFalse(progress.isEmpty());
        assertEquals(1.0, progress.getLast());
        for (int i = 1; i < progress.size(); i++) {
            assertTrue(progress.get(i) >= progress.get(i - 1));
        }

        // The source is unchanged
        assertEquals(SOURCE_UUID.toString(), readMetadata(source).get("uuid").getAsString());

        // No temporary files are left behind
        try (Stream<Path> files = Files.list(this.folder)) {
            assertEquals(List.of("copy.zip", "source.zip"), files.map(path -> path.getFileName().toString()).sorted().toList());
        }
    }

    @Test
    void copyCanRename() throws IOException {
        Path source = this.createReplay("source.zip");
        Path target = this.folder.resolve("copy.zip");

        ReplayCopier.copy(source, target, "Renamed", NO_PROGRESS);

        assertEquals("Renamed", readMetadata(target).get("name").getAsString());
        assertEquals("Original", readMetadata(source).get("name").getAsString());
    }

    @Test
    void copyIntoNewFolder() throws IOException {
        Path source = this.createReplay("source.zip");
        Path target = this.folder.resolve("sub").resolve("copy.zip");

        ReplayCopier.copy(source, target, null, NO_PROGRESS);

        assertArrayEquals(CHUNK_BYTES, readEntry(target, "/c0.flashback"));
    }

    @Test
    void copyOfReplayWrittenWithZipOutputStream() throws IOException {
        // Like ReplayExporter, which streams entries and so writes data descriptors
        Path source = this.folder.resolve("streamed.zip");
        JsonObject metadata = createMetadata();
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(source))) {
            out.putNextEntry(new ZipEntry("metadata.json"));
            out.write(FlashbackGson.PRETTY.toJson(metadata).getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
            out.putNextEntry(new ZipEntry("c0.flashback"));
            out.write(CHUNK_BYTES);
            out.closeEntry();
        }
        Path target = this.folder.resolve("copy.zip");

        ReplayCopier.CopyResult result = ReplayCopier.copy(source, target, null, NO_PROGRESS);

        assertEquals(result.copyIdentifier().toString(), readMetadata(target).get("uuid").getAsString());
        assertArrayEquals(CHUNK_BYTES, readEntry(target, "/c0.flashback"));
    }

    @Test
    void copyHasDefaultPermissions() throws IOException {
        Path source = this.createReplay("source.zip");
        Path target = this.folder.resolve("copy.zip");
        Path plainFile = Files.createFile(this.folder.resolve("plain.txt"));
        assumeTrue(Files.getFileAttributeView(plainFile, PosixFileAttributeView.class) != null);

        ReplayCopier.copy(source, target, null, NO_PROGRESS);

        assertEquals(Files.getPosixFilePermissions(plainFile), Files.getPosixFilePermissions(target));
    }

    @Test
    void copyRefusesExistingFile() throws IOException {
        Path source = this.createReplay("source.zip");
        Path target = this.folder.resolve("copy.zip");
        Files.writeString(target, "existing");

        assertThrows(IOException.class, () -> ReplayCopier.copy(source, target, null, NO_PROGRESS));
        assertEquals("existing", Files.readString(target));
    }

    @Test
    void copyOntoItselfFails() throws IOException {
        Path source = this.createReplay("source.zip");

        assertThrows(IOException.class, () -> ReplayCopier.copy(source, source, null, NO_PROGRESS));
        assertEquals(SOURCE_UUID.toString(), readMetadata(source).get("uuid").getAsString());
    }

    @Test
    void copyOfInvalidReplayFailsAndLeavesNothing() throws IOException {
        Path source = this.folder.resolve("invalid.zip");
        try (FileSystem fileSystem = FileSystems.newFileSystem(source, Map.of("create", "true"))) {
            Files.writeString(fileSystem.getPath("/other.txt"), "no metadata");
        }
        Path target = this.folder.resolve("copy.zip");

        assertThrows(IOException.class, () -> ReplayCopier.copy(source, target, null, NO_PROGRESS));

        try (Stream<Path> files = Files.list(this.folder)) {
            assertEquals(List.of("invalid.zip"), files.map(path -> path.getFileName().toString()).toList());
        }
    }

    private static JsonObject createMetadata() {
        JsonObject metadata = new JsonObject();
        metadata.addProperty("uuid", SOURCE_UUID.toString());
        metadata.addProperty("name", "Original");
        metadata.addProperty("unknown_field", "kept");
        metadata.add("chunks", new JsonObject());
        return metadata;
    }

    private Path createReplay(String fileName) throws IOException {
        Path path = this.folder.resolve(fileName);
        JsonObject metadata = createMetadata();

        try (FileSystem fileSystem = FileSystems.newFileSystem(path, Map.of("create", "true"))) {
            Files.writeString(fileSystem.getPath("/metadata.json"), FlashbackGson.PRETTY.toJson(metadata));
            Files.write(fileSystem.getPath("/c0.flashback"), CHUNK_BYTES);
        }

        return path;
    }

    private static JsonObject readMetadata(Path replay) throws IOException {
        return FlashbackGson.PRETTY.fromJson(new String(readEntry(replay, "/metadata.json"), StandardCharsets.UTF_8), JsonObject.class);
    }

    private static byte[] readEntry(Path replay, String entry) throws IOException {
        try (FileSystem fileSystem = FileSystems.newFileSystem(replay)) {
            return Files.readAllBytes(fileSystem.getPath(entry));
        }
    }

}
