package com.moulberry.flashback.editor.ui;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.configuration.FlashbackConfigV1;
import com.moulberry.flashback.configuration.Workspace;
import imgui.moulberry90.ImGui;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Saves and loads editor workspaces. ImGui can't change its layout while a frame is being built, so
 * requests made from the UI are queued and carried out by {@link #applyPending()} before the next frame.
 */
public class WorkspaceManager {

    private static final Workspace DEFAULT = new Workspace(ReplayUIDefaults.LAYOUT, Set.of());

    private static @Nullable String pendingSaveName = null;
    private static @Nullable Workspace pendingLoad = null;
    private static boolean writeIniNextFrame = false;

    /**
     * Name of the workspace that was last saved or loaded, offered as the name when saving again.
     */
    private static @Nullable String currentName = null;

    public static void save(String name) {
        pendingSaveName = name;
    }

    public static void load(String name) {
        Workspace workspace = Flashback.getConfig().workspaces.get(name);
        if (workspace != null) {
            pendingLoad = workspace;
            currentName = name;
        }
    }

    public static void restoreDefault() {
        pendingLoad = DEFAULT;
        currentName = null;
    }

    public static void delete(String name) {
        FlashbackConfigV1 config = Flashback.getConfig();
        if (config.workspaces.delete(name)) {
            config.saveToDefaultFolder();
        }
        if (name.equals(currentName)) {
            currentName = null;
        }
    }

    public static @Nullable String getCurrentName() {
        return currentName;
    }

    /**
     * Must be called with the editor's ImGui context current, outside of a frame.
     */
    public static void applyPending() {
        if (writeIniNextFrame) {
            // Waits a frame after loading so the windows have been placed in their new dock nodes
            writeIniNextFrame = false;
            writeIniToDisk();
        }

        FlashbackConfigV1 config = Flashback.getConfig();

        if (pendingSaveName != null) {
            String name = pendingSaveName;
            pendingSaveName = null;

            Workspace workspace = Workspace.fromIni(ImGui.saveIniSettingsToMemory(), config.internal.openedWindows);
            // Capturing cancels ImGui's pending auto-save of imgui.ini, so write it now
            writeIniToDisk();
            String savedName = config.workspaces.save(name, workspace);
            if (savedName != null) {
                currentName = savedName;
                config.saveToDefaultFolder();
            }
        }

        if (pendingLoad != null) {
            Workspace workspace = pendingLoad;
            pendingLoad = null;

            config.internal.openedWindows = new HashSet<>(workspace.openedWindows());
            config.delayedSaveToDefaultFolder();

            if (!workspace.layout().isBlank()) {
                // Loading replaces all dock nodes, and moves and resizes the windows it has settings for
                ImGui.loadIniSettingsFromMemory(workspace.layout());
                writeIniNextFrame = true;
            }
        }
    }

    private static void writeIniToDisk() {
        String iniFilename = ReplayUI.getIO().getIniFilename();
        if (iniFilename != null) {
            ImGui.saveIniSettingsToDisk(iniFilename);
        }
    }

}
