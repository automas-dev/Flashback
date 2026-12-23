package com.moulberry.flashback.editor.ui.windows;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.configuration.FlashbackConfigV1;
import com.moulberry.flashback.editor.ui.ImGuiHelper;
import com.moulberry.flashback.editor.ui.WorkspaceManager;
import com.moulberry.flashback.exporting.ExportJobQueue;
import com.moulberry.flashback.playback.ReplayServer;
import com.moulberry.flashback.screen.CopyReplayScreen;
import com.moulberry.flashback.screen.select_replay.SelectReplayScreen;
import imgui.moulberry90.ImGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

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
            if (ImGui.menuItem(I18n.get("flashback.menu.file.save_copy_as") + "##SaveCopyAs")) {
                ReplayServer replayServer = Flashback.getReplayServer();
                if (replayServer != null) {
                    Minecraft.getInstance().gui.setScreen(CopyReplayScreen.saveCopy(replayServer.getReplayPath(), replayServer.getMetadata().name));
                }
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
            for (WindowType windowType : WindowType.values()) {
                // Shows a check mark while the window is open, clicking toggles it
                String translationKey = windowType.getTranslationKey();
                if (ImGui.menuItem(I18n.get(translationKey) + "##" + translationKey, windowType.isOpen())) {
                    windowType.toggle();
                }
            }
            ImGui.endMenu();
        }

        renderWorkspaceMenu(config);

        ImGui.separator();

        if (ImGui.menuItem(I18n.get("flashback.hide_replay_ui") + "##HideReplayUI")) {
            Minecraft.getInstance().gui.hud.toggle();
        }
    }

    private static void renderWorkspaceMenu(FlashbackConfigV1 config) {
        if (!ImGui.beginMenu(I18n.get("flashback.menu.workspace") + "##Workspace")) {
            return;
        }

        String[] names = config.workspaces.names();
        renderWorkspaceItems(names, WorkspaceManager::load);
        if (names.length > 0) {
            ImGui.separator();
        }

        if (ImGui.menuItem(I18n.get("flashback.menu.workspace.save") + "##SaveWorkspace")) {
            SaveWorkspaceWindow.open();
        }
        if (names.length > 0 && ImGui.beginMenu(I18n.get("flashback.menu.workspace.delete") + "##DeleteWorkspace")) {
            renderWorkspaceItems(names, WorkspaceManager::delete);
            ImGui.endMenu();
        }

        ImGui.separator();

        if (ImGui.menuItem(I18n.get("flashback.menu.workspace.restore_default") + "##RestoreDefaultWorkspace")) {
            WorkspaceManager.restoreDefault();
        }

        ImGui.endMenu();
    }

    private static void renderWorkspaceItems(String[] names, Consumer<String> onClick) {
        for (int i = 0; i < names.length; i++) {
            ImGui.pushID(i);
            if (ImGui.menuItem(names[i])) {
                onClick.accept(names[i]);
            }
            ImGui.popID();
        }
    }

}
