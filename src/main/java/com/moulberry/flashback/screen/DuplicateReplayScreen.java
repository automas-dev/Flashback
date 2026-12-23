package com.moulberry.flashback.screen;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.FlashbackTextComponents;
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
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/**
 * Asks for a filename and makes a copy of a replay, like duplicating a file in a file manager.
 * The default filename is the original filename with the first free copy number, e.g. {@code "replay (1).zip"}.
 */
public class DuplicateReplayScreen extends Screen {

    private static final Component TITLE = Component.translatable("flashback.duplicate_replay");
    private static final Component DUPLICATE = Component.translatable("flashback.select_replay.duplicate");

    @Nullable
    private final Screen lastScreen;
    private final Path source;
    private final Path folder;
    private final Runnable onDuplicated;

    private String fileName;
    private String replayName;

    private StringWidget errorWidget;
    private Button duplicateButton;

    public DuplicateReplayScreen(@Nullable Screen lastScreen, ReplaySummary summary, Runnable onDuplicated) {
        super(TITLE);
        this.lastScreen = lastScreen;
        this.source = summary.getPath();
        this.folder = this.source.toAbsolutePath().getParent();
        this.onDuplicated = onDuplicated;

        String sourceFileName = this.source.getFileName().toString();
        int copyNumber = ReplayCopier.findFreeCopyNumber(this.folder, sourceFileName);
        this.fileName = ReplayCopier.copyFilename(sourceFileName, copyNumber);

        String sourceName = summary.getReplayMetadata().name;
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

        rowHelper.addChild(new StringWidget(204, 20, TITLE, this.font), 2);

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

        this.duplicateButton = rowHelper.addChild(Button.builder(DUPLICATE, button -> this.duplicate()).width(98).build());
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
            this.duplicateButton.active = true;
        } else {
            this.errorWidget.setMessage(Component.translatable(error).withStyle(ChatFormatting.RED));
            this.duplicateButton.active = false;
        }
    }

    private void duplicate() {
        if (ReplayCopier.validateFilename(this.folder, this.fileName) != null) {
            return;
        }

        Path target = this.folder.resolve(ReplayCopier.withExtension(this.fileName));
        String newName = this.replayName;

        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new GenericMessageScreen(Component.translatable("flashback.duplicate_replay.duplicating")));

        CompletableFuture.supplyAsync(() -> {
            try {
                return ReplayCopier.copy(this.source, target, newName, false);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, Util.backgroundExecutor()).whenComplete((result, throwable) -> minecraft.execute(() -> {
            if (throwable != null) {
                Flashback.LOGGER.error("Unable to duplicate replay {} to {}", this.source, target, throwable);
                Throwable cause = throwable;
                while (cause.getCause() != null && cause.getCause() != cause) {
                    cause = cause.getCause();
                }
                minecraft.gui.setScreen(new AlertScreen(() -> minecraft.gui.setScreen(this),
                    Component.translatable("flashback.duplicate_replay.failed"), Component.literal(String.valueOf(cause.getMessage()))));
                return;
            }

            EditorStateManager.copy(result.sourceIdentifier(), result.copyMetadata().replayIdentifier, target);
            this.onDuplicated.run();
            minecraft.gui.setScreen(this.lastScreen);
        }));
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.lastScreen);
    }

}
