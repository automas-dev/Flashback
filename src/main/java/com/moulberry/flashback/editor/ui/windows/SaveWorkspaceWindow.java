package com.moulberry.flashback.editor.ui.windows;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ImGuiHelper;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.editor.ui.WorkspaceManager;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiWindowFlags;
import imgui.moulberry90.type.ImString;
import net.minecraft.client.resources.language.I18n;

public class SaveWorkspaceWindow {

    private static final ImString workspaceName = ImGuiHelper.createResizableImString("");
    private static boolean open = false;

    public static void open() {
        open = true;
    }

    public static void render() {
        boolean opening = open;
        if (open) {
            String currentName = WorkspaceManager.getCurrentName();
            workspaceName.set(currentName == null ? "" : currentName);
            ImGui.openPopup("###SaveWorkspace");
            open = false;
        }

        String title = I18n.get("flashback.menu.workspace.save");
        if (ImGuiHelper.beginPopupModalCloseable(title + "###SaveWorkspace", ImGuiWindowFlags.AlwaysAutoResize)) {
            if (opening) {
                ImGui.setKeyboardFocusHere();
            }
            ImGui.setNextItemWidth(ReplayUI.scaleUi(200));
            ImGui.inputText(I18n.get("flashback.name"), workspaceName);

            String name = ImGuiHelper.getString(workspaceName);
            if (Flashback.getConfig().workspaces.contains(name)) {
                ImGui.textDisabled(I18n.get("flashback.menu.workspace.overwrite"));
            }

            boolean canSave = !name.isBlank();
            if (!canSave) ImGui.beginDisabled();
            if ((ImGui.button(I18n.get("flashback.menu.workspace.save_button")) || ReplayUI.consumeConfirm()) && canSave) {
                WorkspaceManager.save(name);
                ImGui.closeCurrentPopup();
            }
            if (!canSave) ImGui.endDisabled();
            ImGui.sameLine();
            if (ImGui.button(I18n.get("gui.cancel"))) {
                ImGui.closeCurrentPopup();
            }
            ImGuiHelper.endPopupModalCloseable();
        }
    }

}
