package com.moulberry.flashback.screen;

import com.google.common.base.Throwables;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.FlashbackTextComponents;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.io.ReplayCopier;
import com.moulberry.flashback.state.EditorStateManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Asks for a filename and makes a copy of a replay, with its own copy of the editor state. Used by the
 * Duplicate button in the replay list and by "Save Copy As" in the editor.
 * <p>
 * The default filename is the original filename with the first free copy number, e.g. {@code "replay (1).zip"},
 * like a file manager. While the copy is written a {@link ProgressScreen} is shown, which also hides the
 * editor UI, so the replay can't be edited or closed until the copy is done.
 */
public class CopyReplayScreen extends Screen {

    private static final Component DUPLICATE_TITLE = Component.translatable("flashback.duplicate_replay");
    private static final Component DUPLICATE_BUTTON = Component.translatable("flashback.select_replay.duplicate");
    private static final Component SAVE_COPY_TITLE = Component.translatable("flashback.save_copy_as");
    private static final Component SAVE_COPY_BUTTON = Component.translatable("flashback.save_copy_as.save");

    @Nullable
    private final Screen lastScreen;
    private final Component confirmLabel;
    private final Path source;
    private final Path folder;
    private final Consumer<Path> onCopied;

    private String fileName;
    private String replayName;

    private StringWidget errorWidget;
    private Button confirmButton;

    /**
     * Duplicate a replay from the replay list. Returns to the list when done.
     */
    public static CopyReplayScreen duplicate(@Nullable Screen lastScreen, ReplaySummary summary, Runnable onDuplicated) {
        return new CopyReplayScreen(lastScreen, DUPLICATE_TITLE, DUPLICATE_BUTTON, summary.getPath(), summary.getReplayMetadata().name, copy -> {
            onDuplicated.run();
            Minecraft.getInstance().gui.setScreen(lastScreen);
        });
    }

    /**
     * Save a copy of the open replay. Returns to the replay when done, which stays open on the original.
     */
    public static CopyReplayScreen saveCopy(Path source, String replayName) {
        return new CopyReplayScreen(null, SAVE_COPY_TITLE, SAVE_COPY_BUTTON, source, replayName, copy -> {
            Minecraft.getInstance().gui.setScreen(null);
            ReplayUI.setInfoOverlay(I18n.get("flashback.save_copy_as.saved", copy.getFileName().toString()));
        });
    }

    private CopyReplayScreen(@Nullable Screen lastScreen, Component title, Component confirmLabel, Path source, String sourceName,
                             Consumer<Path> onCopied) {
        super(title);
        this.lastScreen = lastScreen;
        this.confirmLabel = confirmLabel;
        this.source = source.toAbsolutePath();
        this.folder = this.source.getParent();
        this.onCopied = onCopied;

        String sourceFileName = this.source.getFileName().toString();
        int copyNumber = ReplayCopier.findFreeCopyNumber(this.folder, sourceFileName);
        this.fileName = ReplayCopier.copyFilename(sourceFileName, copyNumber);
        this.replayName = sourceName.isEmpty() ? sourceName : ReplayCopier.withCopyNumber(sourceName, copyNumber);
    }

    @Override
    protected void setInitialFocus() {
    }

    @Override
    protected void init() {
        super.init();

        GridLayout gridLayout = new GridLayout();
        gridLayout.defaultCellSetting().padding(4, 4, 4, 0);
        GridLayout.RowHelper rowHelper = gridLayout.createRowHelper(2);

        rowHelper.addChild(new StringWidget(204, 20, this.title, this.font), 2);

        rowHelper.addChild(new BottomTextWidget(204, 10, FlashbackTextComponents.FILENAME, this.font).alignLeft(), 2);

        EditBox fileNameEditBox = new EditBox(this.font, 0, 0, 204, 20, FlashbackTextComponents.FILENAME);
        fileNameEditBox.setMaxLength(255);
        fileNameEditBox.setValue(this.fileName);
        fileNameEditBox.setResponder(value -> {
            this.fileName = value;
            this.updateValidity();
        });
        rowHelper.addChild(fileNameEditBox, 2);

        rowHelper.addChild(new BottomTextWidget(204, 10, FlashbackTextComponents.REPLAY_NAME, this.font).alignLeft(), 2);

        EditBox replayNameEditBox = new EditBox(this.font, 0, 0, 204, 20, FlashbackTextComponents.REPLAY_NAME);
        replayNameEditBox.setMaxLength(128);
        replayNameEditBox.setValue(this.replayName);
        replayNameEditBox.setResponder(value -> this.replayName = value);
        rowHelper.addChild(replayNameEditBox, 2);

        this.errorWidget = rowHelper.addChild(new StringWidget(204, 10, CommonComponents.EMPTY, this.font).setMaxWidth(204), 2);

        this.confirmButton = rowHelper.addChild(Button.builder(this.confirmLabel, button -> this.startCopy()).width(98).build());
        rowHelper.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).width(98).build());

        gridLayout.arrangeElements();
        FrameLayout.alignInRectangle(gridLayout, 0, 0, this.width, this.height, 0.5f, 0.5f);
        gridLayout.visitWidgets(this::addRenderableWidget);

        this.updateValidity();
        this.setInitialFocus(fileNameEditBox);

        // Select the name without the extension, so typing replaces it, like a file manager does
        String stem = ReplayCopier.splitExtension(this.fileName)[0];
        fileNameEditBox.moveCursorToStart(false);
        fileNameEditBox.moveCursorTo(stem.length(), true);
    }

    private void updateValidity() {
        String error = ReplayCopier.validateFilename(this.folder, this.fileName);
        if (error == null) {
            this.errorWidget.setMessage(CommonComponents.EMPTY);
            this.confirmButton.active = true;
        } else {
            this.errorWidget.setMessage(Component.translatable(error).withStyle(ChatFormatting.RED));
            this.confirmButton.active = false;
        }
    }

    private void startCopy() {
        if (ReplayCopier.validateFilename(this.folder, this.fileName) != null) {
            return;
        }

        Path target = this.folder.resolve(ReplayCopier.withExtension(this.fileName));
        String newName = this.replayName;

        Minecraft minecraft = Minecraft.getInstance();
        ProgressScreen progressScreen = new ProgressScreen(false);
        progressScreen.progressStartNoAbort(Component.translatable("flashback.copy_replay.copying", target.getFileName().toString()));
        minecraft.gui.setScreen(progressScreen);

        AtomicInteger lastPercent = new AtomicInteger();
        CompletableFuture.runAsync(() -> {
            try {
                ReplayCopier.CopyResult result = ReplayCopier.copy(this.source, target, newName, fraction -> {
                    int percent = (int) (fraction * 100);
                    if (lastPercent.getAndSet(percent) != percent) {
                        minecraft.execute(() -> progressScreen.progressStagePercentage(percent));
                    }
                });
                try {
                    EditorStateManager.copy(result.sourceIdentifier(), result.copyIdentifier(), target);
                } catch (RuntimeException e) {
                    // Don't keep a copy without its keyframes
                    Files.deleteIfExists(target);
                    throw e;
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, Util.backgroundExecutor()).whenComplete((ignored, throwable) -> minecraft.execute(() -> {
            if (throwable != null) {
                Flashback.LOGGER.error("Unable to copy replay {} to {}", this.source, target, throwable);
                minecraft.gui.setScreen(new AlertScreen(() -> minecraft.gui.setScreen(this),
                    Component.translatable("flashback.copy_replay.failed"),
                    Component.literal(String.valueOf(Throwables.getRootCause(throwable).getMessage()))));
                return;
            }

            this.onCopied.accept(target);
        }));
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.lastScreen);
    }

}
