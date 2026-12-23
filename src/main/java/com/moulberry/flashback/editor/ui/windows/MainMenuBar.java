package com.moulberry.flashback.editor.ui.windows;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.configuration.FlashbackConfigV1;
import com.moulberry.flashback.editor.ReplaySaveAs;
import com.moulberry.flashback.editor.ui.ImGuiHelper;
import com.moulberry.flashback.exporting.ExportJobQueue;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import com.moulberry.flashback.utils.AsyncFileDialogs;
import imgui.moulberry90.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;

public class MainMenuBar {

    public static void render() {
        if (ImGui.beginMainMenuBar()) {
            renderInner();
            renderReplayName();
            ImGui.endMainMenuBar();
        }
    }

    private static void renderReplayName() {
        ReplayServer replayServer = Flashback.getReplayServer();
        if (replayServer == null) {
            return;
        }

        String name = replayServer.getMetadata().name;
        Path replayPath = replayServer.getReplayPath();
        String fileName = replayPath == null ? null : replayPath.getFileName().toString();
        if (name == null || name.isBlank()) {
            // Without a name, the file name is shown on its own as the main label
            name = fileName;
            fileName = null;
        }
        if (name == null) {
            return;
        }

        float spacing = ImGui.getStyle().getItemSpacingX();
        float textWidth = ImGuiHelper.calcTextWidth(name);
        if (fileName != null) {
            textWidth += spacing + ImGuiHelper.calcTextWidth(fileName);
        }

        float centeredX = (ImGui.getWindowWidth() - textWidth) / 2;
        // Never draw over the menu items when the window is too narrow
        float minX = ImGui.getCursorPosX() + spacing;
        ImGui.setCursorPosX(Math.max(centeredX, minX));

        ImGui.text(name);
        if (fileName != null) {
            // The menu bar lays items out horizontally, so this follows the name
            ImGui.textDisabled(fileName);
        }
    }

    public static void renderInner() {
        FlashbackConfigV1 config = Flashback.getConfig();

        if (ImGui.beginMenu(I18n.get("flashback.menu.file") + "##File")) {
            if (ImGui.menuItem(I18n.get("flashback.menu.file.export_video") + "##ExportVideo")) {
                StartExportWindow.open();
            }
            if (!ExportJobQueue.queuedJobs.isEmpty()) {
                String name = I18n.get("flashback.menu.file.export_queue", ExportJobQueue.count());
                if (ImGui.menuItem(name + "###QueuedJobs")) {
                    ExportQueueWindow.open();
                }
            }
            if (ImGui.menuItem(I18n.get("flashback.export_screenshot") + "##ExportScreenshot")) {
                ExportScreenshotWindow.open();
            }
            ImGui.separator();
            if (ImGui.menuItem(I18n.get("flashback.select_replay.open") + "##Open")) {
                Flashback.openReplayFromFileBrowser();
            }
            if (!config.internal.recentReplays.isEmpty()) {
                if (ImGui.beginMenu(I18n.get("flashback.open_recent_replay") + "##OpenRecentReplay")) {
                    Path replayFolder = Flashback.getReplayFolder();
                    for (String recentReplay : config.internal.recentReplays) {
                        Path path = Path.of(recentReplay);

                        if (Files.exists(path)) {
                            String display = path.toString();

                            try {
                                Path relative = replayFolder.relativize(path);
                                String relativeStr = relative.toString();
                                if (!relativeStr.contains("..")) {
                                    display = relativeStr;
                                }
                            } catch (Exception ignored) {}

                            if (ImGui.menuItem(display)) {
                                Flashback.openReplayWorld(path);
                                break;
                            }
                        }
                    }
                    ImGui.endMenu();
                }
            }
            boolean canSaveAs = !ReplaySaveAs.isSaving() && !AsyncFileDialogs.hasDialog();
            if (ImGui.menuItem(I18n.get("flashback.menu.file.save_as") + "##SaveAs", false, canSaveAs)) {
                ReplaySaveAs.open(true);
            }
            if (ImGui.menuItem(I18n.get("flashback.menu.file.save_copy_as") + "##SaveCopyAs", false, canSaveAs)) {
                ReplaySaveAs.open(false);
            }
            ImGui.separator();
            if (ImGui.menuItem(I18n.get("flashback.exit_replay") + "##ExitReplay")) {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.level != null) {
                    minecraft.level.disconnect(Component.empty());
                }
                minecraft.disconnectWithProgressScreen();
                minecraft.gui.setScreen(new SelectReplayScreen(new TitleScreen()));
            }
            ImGui.endMenu();
        }
        if (ImGui.menuItem(I18n.get("flashback.preferences") + "##Preferences")) {
            PreferencesWindow.open();
        }

        if (ImGui.beginMenu(I18n.get("flashback.menu.view") + "##View")) {
            renderWindowToggle(WindowType.PLAYER_LIST, "flashback.player_list", "PlayerList");
            renderWindowToggle(WindowType.MOVEMENT, "flashback.movement", "Movement");
            renderWindowToggle(WindowType.RENDER_FILTER, "flashback.render_filter", "RenderFilter");
            renderWindowToggle(WindowType.KEYBINDS, "flashback.keybinds", "Keybinds");
            ImGui.endMenu();
        }

        ImGui.separator();

        if (ImGui.menuItem(I18n.get("flashback.hide_replay_ui") + "##HideReplayUI")) {
            Minecraft.getInstance().gui.hud.toggle();
        }
    }

    private static void renderWindowToggle(WindowType windowType, String translationKey, String id) {
        // Shows a check mark while the window is open, clicking toggles it
        if (ImGui.menuItem(I18n.get(translationKey) + "##" + id, windowType.isOpen())) {
            windowType.toggle();
        }
    }

}
