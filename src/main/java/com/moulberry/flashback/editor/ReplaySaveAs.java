package com.moulberry.flashback.editor;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.io.ReplayCopier;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.state.EditorStateManager;
import com.moulberry.flashback.utils.AsyncFileDialogs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * "Save As" and "Save Copy As" for the open replay. Both write a copy of the replay file, with its
 * own editor state. "Save As" then keeps editing the copy, "Save Copy As" keeps editing the original.
 */
public class ReplaySaveAs {

    private static volatile boolean saving = false;

    public static boolean isSaving() {
        return saving;
    }

    /**
     * @param switchToCopy true for "Save As", false for "Save Copy As"
     */
    public static void open(boolean switchToCopy) {
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer == null || saving || Flashback.isExporting()) {
            return;
        }

        Path source = replayServer.getReplayPath();
        if (source == null) {
            return;
        }
        source = source.toAbsolutePath();

        Path folder = source.getParent();
        String fileName = source.getFileName().toString();
        String defaultName = ReplayCopier.copyFilename(fileName, ReplayCopier.findFreeCopyNumber(folder, fileName));

        Path finalSource = source;
        AsyncFileDialogs.saveFileDialog(folder.toString(), defaultName, "Replay Archive", "zip").thenAccept(pathStr -> {
            if (pathStr != null) {
                Minecraft.getInstance().submit(() -> save(replayServer, finalSource, Path.of(pathStr), switchToCopy));
            }
        });
    }

    private static void save(ReplayServer replayServer, Path source, Path target, boolean switchToCopy) {
        if (saving || Flashback.getReplayServer() != replayServer) {
            return;
        }

        target = target.toAbsolutePath();
        if (!target.getFileName().toString().contains(".")) {
            target = target.resolveSibling(ReplayCopier.withExtension(target.getFileName().toString()));
        }

        if (isSameFile(source, target)) {
            // The editor state is saved automatically, so there is nothing to do
            ReplayUI.setInfoOverlay(I18n.get("flashback.save_as.same_file"));
            return;
        }

        saving = true;
        ReplayUI.setInfoOverlay(I18n.get("flashback.save_as.saving"));

        Path finalTarget = target;
        CompletableFuture.supplyAsync(() -> {
            try {
                return ReplayCopier.copy(source, finalTarget, null, true);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, Util.backgroundExecutor()).whenComplete((result, throwable) -> Minecraft.getInstance().submit(() -> {
            try {
                if (throwable != null) {
                    Flashback.LOGGER.error("Unable to save replay to {}", finalTarget, throwable);
                    ReplayUI.setInfoOverlay(I18n.get("flashback.save_as.failed", String.valueOf(rootCause(throwable).getMessage())));
                    return;
                }

                boolean stillOpen = Flashback.getReplayServer() == replayServer
                    && Objects.equals(replayServer.getMetadata().replayIdentifier, result.sourceIdentifier());

                if (switchToCopy && stillOpen) {
                    EditorStateManager.moveCurrentTo(result.sourceIdentifier(), result.copyMetadata().replayIdentifier, finalTarget, () -> {
                        replayServer.getMetadata().replayIdentifier = result.copyMetadata().replayIdentifier;
                        replayServer.setReplayPath(finalTarget);
                    });
                    Flashback.addRecentReplay(finalTarget);
                } else {
                    EditorStateManager.copy(result.sourceIdentifier(), result.copyMetadata().replayIdentifier, finalTarget);
                }

                ReplayUI.setInfoOverlay(I18n.get("flashback.save_as.saved", finalTarget.getFileName().toString()));
            } finally {
                saving = false;
            }
        }));
    }

    private static boolean isSameFile(Path a, Path b) {
        if (a.equals(b)) {
            return true;
        }
        try {
            return Files.exists(b) && Files.isSameFile(a, b);
        } catch (Exception e) {
            return false;
        }
    }

    private static Throwable rootCause(Throwable throwable) {
        while (throwable.getCause() != null && throwable.getCause() != throwable) {
            throwable = throwable.getCause();
        }
        return throwable;
    }

}
