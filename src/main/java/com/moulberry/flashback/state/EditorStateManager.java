package com.moulberry.flashback.state;

import com.moulberry.flashback.Flashback;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

public class EditorStateManager {

    private static long AUTOSAVE_INTERVAL_MILLIS = 30 * 1000; // 30 seconds

    private static final ReentrantLock lock = new ReentrantLock();
    private static UUID currentUuid = null;
    // The identifier the open state had before moveCurrentTo, still accepted by get
    private static UUID previousUuid = null;
    private static EditorState current = null;
    private static long lastSave = 0;

    public static void saveIfNeeded() {
        try {
            lock.lock();

            if (current == null || currentUuid == null) {
                return;
            }

            long currentTime = System.currentTimeMillis();

            if (!current.dirty) {
                lastSave = currentTime;
            } else if (currentTime < lastSave || currentTime - lastSave > AUTOSAVE_INTERVAL_MILLIS) {
                save();
            }
        } finally {
            lock.unlock();
        }

    }

    private static void save() {
        if (current == null || currentUuid == null) {
            return;
        }

        Path normalPath = getPath(currentUuid, false);
        Path oldPath = getPath(currentUuid, true);

        // Backup
        if (Files.exists(normalPath)) {
            try {
                Files.move(normalPath, oldPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {}
        }

        // Save
        current.save(normalPath);
        lastSave = System.currentTimeMillis();
    }

    private static void load() {
        lastSave = System.currentTimeMillis();

        Path normalPath = getPath(currentUuid, false);
        Path backupPath = getPath(currentUuid, true);

        if (Files.exists(normalPath)) {
            current = EditorState.load(normalPath);
            if (current == null) {
                try {
                    Files.deleteIfExists(normalPath);
                } catch (IOException ignored) {}
            } else {
                return;
            }
        }

        if (Files.exists(backupPath)) {
            current = EditorState.load(backupPath);
            if (current == null) {
                try {
                    Files.deleteIfExists(backupPath);
                } catch (IOException ignored) {}
            } else {
                return;
            }
        }

        current = new EditorState();
    }

    public static void reset() {
        try {
            lock.lock();

            save();
            current = null;
            currentUuid = null;
            previousUuid = null;
        } finally {
            lock.unlock();
        }
    }

    @Nullable
    public static EditorState getCurrent() {
        if (Flashback.isExporting()) {
            return Flashback.EXPORT_JOB.getSettings().editorState();
        }
        if (!Flashback.isInReplay()) {
            return null;
        }
        return current;
    }

    public static EditorState get(UUID replayUuid) {
        Objects.requireNonNull(replayUuid);
        try {
            lock.lock();

            // A caller may have read the identifier just before moveCurrentTo changed it
            if (current != null && previousUuid != null && Objects.equals(previousUuid, replayUuid)) {
                return current;
            }

            if (current == null || !Objects.equals(currentUuid, replayUuid)) {
                save();
                currentUuid = replayUuid;
                previousUuid = null;
                load();
            }

            return current;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Copies the editor state of one replay to another replay, used when a replay file is copied.
     * Saves the state first if it's the one currently open, so the copy has the latest changes.
     */
    public static void copy(UUID fromUuid, UUID toUuid, Path usedByPath) {
        Objects.requireNonNull(fromUuid);
        Objects.requireNonNull(toUuid);
        try {
            lock.lock();

            if (current != null && Objects.equals(currentUuid, fromUuid)) {
                save();
            }

            EditorState state = EditorState.load(getPath(fromUuid, false));
            if (state == null) {
                state = EditorState.load(getPath(fromUuid, true));
            }
            if (state == null) {
                return;
            }

            state.usedByPaths.clear();
            state.usedByPaths.add(usedByPath.toString());
            state.save(getPath(toUuid, false));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Moves the open editor state to a new replay identifier, used by "Save As". The state of the old
     * identifier is saved as it is now and stays with the original replay. Edits from now on are saved
     * under the new identifier.
     *
     * @param setIdentifier called with the lock held, to point the open replay at the new identifier
     */
    public static void moveCurrentTo(UUID fromUuid, UUID toUuid, Path usedByPath, Runnable setIdentifier) {
        Objects.requireNonNull(fromUuid);
        Objects.requireNonNull(toUuid);
        try {
            lock.lock();

            if (current == null || !Objects.equals(currentUuid, fromUuid)) {
                copy(fromUuid, toUuid, usedByPath);
                setIdentifier.run();
                return;
            }

            save();

            current.usedByPaths.clear();
            current.usedByPaths.add(usedByPath.toString());
            currentUuid = toUuid;
            previousUuid = fromUuid;
            setIdentifier.run();
            save();
        } finally {
            lock.unlock();
        }
    }

    private static Path getPath(UUID replayUuid, boolean old) {
        Objects.requireNonNull(replayUuid);

        String filename = replayUuid + ".json";
        if (old) {
            filename += ".old";
        }
        return Flashback.getDataDirectory()
                .resolve("editor_states")
                .resolve(filename);
    }

}
