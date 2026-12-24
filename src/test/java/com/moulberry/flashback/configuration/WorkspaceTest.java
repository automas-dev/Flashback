package com.moulberry.flashback.configuration;

import com.moulberry.flashback.FlashbackGson;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkspaceTest {

    private static final String INI = """
            [Window][###Timeline]
            Pos=0,830
            Size=1920,250
            DockId=0x00000002,0

            [Table][0x12345678,3]
            Column 0  Weight=1.0000

            [Window][###Visuals]
            Pos=1670,0
            Size=250,830

            [Docking][Data]
            DockSpace     ID=0x7C6B3D9B Window=0xA787BDB4 Pos=0,22 Size=1920,1080 Split=Y
              DockNode    ID=0x00000002 Parent=0x7C6B3D9B SizeRef=1920,250
            """;

    @Test
    void fromIniKeepsOnlyWindowAndDockingSections() {
        Workspace workspace = Workspace.fromIni(INI, Set.of("player_list"));

        assertEquals("""
                [Window][###Timeline]
                Pos=0,830
                Size=1920,250
                DockId=0x00000002,0

                [Window][###Visuals]
                Pos=1670,0
                Size=250,830

                [Docking][Data]
                DockSpace     ID=0x7C6B3D9B Window=0xA787BDB4 Pos=0,22 Size=1920,1080 Split=Y
                  DockNode    ID=0x00000002 Parent=0x7C6B3D9B SizeRef=1920,250
                """, workspace.layout());
        assertEquals(Set.of("player_list"), workspace.openedWindows());
    }

    @Test
    void layoutSectionsHandlesWindowsLineEndings() {
        assertEquals("[Window][A]\nPos=1,2\n", Workspace.layoutSections("[Window][A]\r\nPos=1,2\r\n[Table][B]\r\nX=1\r\n"));
    }

    @Test
    void layoutSectionsOfNullIsEmpty() {
        assertEquals("", Workspace.layoutSections(null));
    }

    @Test
    void openedWindowsCantBeChangedThroughTheWorkspace() {
        Set<String> opened = new HashSet<>(Set.of("movement"));
        Workspace workspace = Workspace.fromIni("", opened);
        opened.add("keybinds");

        assertEquals(Set.of("movement"), workspace.openedWindows());
        assertThrows(UnsupportedOperationException.class, () -> workspace.openedWindows().add("keybinds"));
    }

    @Test
    void missingFieldsBecomeEmpty() {
        Workspace workspace = FlashbackGson.PRETTY.fromJson("{}", Workspace.class);

        assertEquals("", workspace.layout());
        assertEquals(Set.of(), workspace.openedWindows());
    }

    @Test
    void survivesGsonRoundTripInOrder() {
        Workspaces workspaces = new Workspaces();
        workspaces.save("Second", Workspace.fromIni(INI, Set.of("movement", "keybinds")));
        workspaces.save("First", Workspace.fromIni("", Set.of()));

        String json = FlashbackGson.PRETTY.toJson(workspaces);
        Workspaces loaded = FlashbackGson.PRETTY.fromJson(json, Workspaces.class);

        assertArrayEquals(new String[]{"Second", "First"}, loaded.names());
        assertEquals(workspaces.get("Second"), loaded.get("Second"));
        assertEquals(workspaces.get("First"), loaded.get("First"));
    }

    @Test
    void nullMapFromConfigIsTreatedAsEmpty() {
        Workspaces workspaces = FlashbackGson.PRETTY.fromJson("{\"workspaces\": null}", Workspaces.class);

        assertEquals(0, workspaces.names().length);
        assertEquals("A", workspaces.save("A", Workspace.fromIni("", Set.of())));
    }

    @Test
    void configWithoutWorkspacesLoadsEmpty() {
        FlashbackConfigV1 config = FlashbackGson.PRETTY.fromJson("{\"configVersion\": 1}", FlashbackConfigV1.class);

        assertEquals(0, config.workspaces.names().length);
    }

}
