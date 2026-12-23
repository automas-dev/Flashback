package com.moulberry.flashback.editor.ui.windows;

import com.moulberry.flashback.DefaultFlashbackConfig;
import com.moulberry.flashback.MinecraftBootstrap;
import com.moulberry.flashback.state.EditorScene;
import com.moulberry.flashback.state.EditorState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Tests the scene selection of the export dialog, without drawing it */
@ExtendWith({MinecraftBootstrap.class, DefaultFlashbackConfig.class})
class StartExportWindowSceneTest {

    @AfterEach
    void reset() {
        StartExportWindow.exportSceneIndex = -1;
        StartExportWindow.startEndTick[0] = -1;
        StartExportWindow.startEndTick[1] = -1;
    }

    /** "Scene 1" with no export range, "Scene 2" exporting ticks 30..60 */
    private static EditorState twoScenes() {
        EditorState state = new EditorState();
        long stamp = state.acquireWrite();
        try {
            state.getScenes(stamp).add(new EditorScene("Scene 2"));
        } finally {
            state.release(stamp);
        }
        state.setExportTicks(1, 30, 60, 1000);
        return state;
    }

    @Test
    void selectingSceneLoadsItsExportRange() {
        EditorState state = twoScenes();

        StartExportWindow.selectExportScene(state, 1);
        assertEquals(1, StartExportWindow.exportSceneIndex);
        assertArrayEquals(new int[]{30, 60}, StartExportWindow.startEndTick);

        // A scene without a range hides the start/end tick input
        StartExportWindow.selectExportScene(state, 0);
        assertEquals(0, StartExportWindow.exportSceneIndex);
        assertArrayEquals(new int[]{-1, -1}, StartExportWindow.startEndTick);
    }

    @Test
    void exportSceneNameFollowsSelection() {
        EditorState state = twoScenes();
        assertNull(StartExportWindow.getExportSceneName(null));
        assertNull(StartExportWindow.getExportSceneName(state));

        StartExportWindow.selectExportScene(state, 1);
        assertEquals("Scene 2", StartExportWindow.getExportSceneName(state));

        // The selected scene was deleted
        StartExportWindow.exportSceneIndex = 5;
        assertNull(StartExportWindow.getExportSceneName(state));
    }

}
