package com.moulberry.flashback.configuration;

import java.util.Set;

/**
 * A saved editor window layout: where the windows are docked and which optional windows are open.
 *
 * @param layout the ImGui ini settings, holding only the window and docking sections
 * @param openedWindows the ids of the optional windows that are open, as in
 *                      {@link FlashbackConfigV1.SubcategoryInternal#openedWindows}
 */
public record Workspace(String layout, Set<String> openedWindows) {

    public Workspace {
        // A hand-edited config can leave either out
        layout = layout == null ? "" : layout;
        openedWindows = openedWindows == null ? Set.of() : Set.copyOf(openedWindows);
    }

    /**
     * Makes a workspace from the ImGui ini settings, leaving out sections that aren't about the layout
     * (such as table column widths), so that loading a workspace doesn't reset them.
     */
    public static Workspace fromIni(String ini, Set<String> openedWindows) {
        return new Workspace(layoutSections(ini), openedWindows);
    }

    /**
     * Keeps the {@code [Window]} and {@code [Docking]} sections of ImGui ini settings.
     */
    static String layoutSections(String ini) {
        if (ini == null) {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        boolean keep = false;
        for (String line : ini.split("\r?\n")) {
            if (line.startsWith("[")) {
                keep = line.startsWith("[Window][") || line.startsWith("[Docking][");
            }
            if (keep) {
                builder.append(line).append('\n');
            }
        }
        return builder.toString();
    }

}
