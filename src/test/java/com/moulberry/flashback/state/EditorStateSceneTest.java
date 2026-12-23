package com.moulberry.flashback.state;

import com.moulberry.flashback.DefaultFlashbackConfig;
import com.moulberry.flashback.MinecraftBootstrap;
import com.moulberry.flashback.keyframe.KeyframeRegistry;
import com.moulberry.flashback.keyframe.impl.FOVKeyframe;
import com.moulberry.flashback.keyframe.interpolation.InterpolationType;
import com.moulberry.flashback.keyframe.types.FOVKeyframeType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests the EditorState methods used to export a scene other than the one being edited */
@ExtendWith({MinecraftBootstrap.class, DefaultFlashbackConfig.class})
class EditorStateSceneTest {

    @BeforeAll
    static void setup() {
        // Normally done by Flashback's initializer. Registering twice is harmless
        KeyframeRegistry.register(FOVKeyframeType.INSTANCE);
    }

    /** A state with "Scene 1" (current, keyframes at 10..20) and "Scene 2" (keyframes at 100..150) */
    private static EditorState twoScenes() {
        EditorState state = new EditorState();
        long stamp = state.acquireWrite();
        try {
            List<EditorScene> scenes = state.getScenes(stamp);
            scenes.getFirst().keyframeTracks.add(fovTrack(10, 20));
            EditorScene second = new EditorScene("Scene 2");
            second.keyframeTracks.add(fovTrack(100, 150));
            scenes.add(second);
        } finally {
            state.release(stamp);
        }
        return state;
    }

    private static KeyframeTrack fovTrack(int... ticks) {
        KeyframeTrack track = new KeyframeTrack(FOVKeyframeType.INSTANCE);
        for (int tick : ticks) {
            track.keyframesByTick.put(tick, new FOVKeyframe(70, InterpolationType.LINEAR));
        }
        return track;
    }

    @Test
    void sceneNamesAreInOrder() {
        assertEquals(List.of("Scene 1", "Scene 2"), twoScenes().getSceneNames());
    }

    @Test
    void exportTicksAreSetAndReadPerScene() {
        EditorState state = twoScenes();
        assertEquals(new EditorState.StartAndEnd(-1, -1), state.getExportStartAndEnd(1));

        state.setExportTicks(1, 30, 60, 1000);
        assertEquals(new EditorState.StartAndEnd(30, 60), state.getExportStartAndEnd(1));
        // The current scene is untouched
        assertEquals(new EditorState.StartAndEnd(-1, -1), state.getExportStartAndEnd());

        state.setExportTicks(5, 40, 80, 1000);
        assertEquals(new EditorState.StartAndEnd(40, 80), state.getExportStartAndEnd(0));
        assertEquals(new EditorState.StartAndEnd(40, 80), state.getExportStartAndEnd());
    }

    @Test
    void copyWithSceneMakesThatSceneCurrent() {
        EditorState state = twoScenes();

        EditorState copy = state.copyWithScene(1);
        assertEquals(1, copy.getSceneIndex());
        assertEquals("Scene 2", copy.getSceneNames().get(copy.getSceneIndex()));
        assertEquals(new EditorState.StartAndEnd(100, 150), copy.getFirstAndLastTicksInTracks());

        // The original still edits the first scene
        assertEquals(0, state.getSceneIndex());
        assertEquals("Scene 1", state.getSceneNames().get(state.getSceneIndex()));

        assertEquals(0, state.copyWithScene(7).getSceneIndex());
        assertEquals(0, state.copyWithScene(-1).getSceneIndex());
    }

    /**
     * Save As and Duplicate save the open state and load it back under a new replay ID, so the per-scene export
     * ranges set from the export dialog must survive that
     */
    @Test
    void exportRangesPerSceneSurviveSaveAndLoad(@TempDir Path dir) {
        EditorState state = twoScenes();
        state.setExportTicks(1, 30, 60, 1000);
        state.setExportTicks(0, 5, 15, 1000);

        Path path = dir.resolve("state.json");
        state.save(path);
        EditorState loaded = EditorState.load(path);

        assertEquals(List.of("Scene 1", "Scene 2"), loaded.getSceneNames());
        assertEquals(0, loaded.getSceneIndex());
        assertEquals(new EditorState.StartAndEnd(5, 15), loaded.getExportStartAndEnd(0));
        assertEquals(new EditorState.StartAndEnd(30, 60), loaded.getExportStartAndEnd(1));
    }

    /** Exporting another scene works on a copy, so it must not change which scene the saved state has open */
    @Test
    void copyWithSceneDoesNotChangeSavedScene(@TempDir Path dir) {
        EditorState state = twoScenes();
        state.copyWithScene(1);

        Path path = dir.resolve("state.json");
        state.save(path);
        assertEquals(0, EditorState.load(path).getSceneIndex());
    }

}
