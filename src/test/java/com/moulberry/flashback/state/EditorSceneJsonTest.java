package com.moulberry.flashback.state;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.combo_options.TrackingBodyPart;
import com.moulberry.flashback.keyframe.Keyframe;
import com.moulberry.flashback.keyframe.KeyframeRegistry;
import com.moulberry.flashback.keyframe.KeyframeType;
import com.moulberry.flashback.keyframe.impl.*;
import com.moulberry.flashback.keyframe.interpolation.InterpolationType;
import com.moulberry.flashback.keyframe.types.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.joml.Vector3d;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests the parts of EditorState's JSON which contain keyframes */
class EditorSceneJsonTest {

    private static final Gson GSON = FlashbackGson.COMPRESSED;

    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        // Normally done by Flashback's initializer. Registering twice is harmless
        List.of(CameraKeyframeType.INSTANCE, CameraOrbitKeyframeType.INSTANCE, TrackEntityKeyframeType.INSTANCE,
            CameraShakeKeyframeType.INSTANCE, FOVKeyframeType.INSTANCE, SpeedKeyframeType.INSTANCE,
            TimelapseKeyframeType.INSTANCE, TimeOfDayKeyframeType.INSTANCE, FreezeKeyframeType.INSTANCE,
            BlockOverrideKeyframeType.INSTANCE, AudioKeyframeType.INSTANCE).forEach(KeyframeRegistry::register);
    }

    private static EditorScene roundTrip(EditorScene scene) {
        String json = GSON.toJson(scene);
        EditorScene loaded = GSON.fromJson(json, EditorScene.class);
        assertEquals(JsonParser.parseString(json), JsonParser.parseString(GSON.toJson(loaded)));
        return loaded;
    }

    @Test
    void keyframeTypesRoundTripById() {
        assertEquals("\"TIME_OF_DAY\"", GSON.toJson(TimeOfDayKeyframeType.INSTANCE));
        for (KeyframeType<?> type : KeyframeRegistry.getTypes()) {
            assertSame(type, GSON.fromJson(GSON.toJson(type), KeyframeType.class));
        }
        assertThrows(RuntimeException.class, () -> GSON.fromJson("\"UNKNOWN\"", KeyframeType.class));
    }

    @Test
    void everyKindOfKeyframeSurvivesInTrack() {
        List<Keyframe> keyframes = List.of(
            new CameraKeyframe(new Vector3d(1, 2, 3), 4, 5, 6, InterpolationType.LINEAR),
            new CameraOrbitKeyframe(new Vector3d(1, 2, 3), 4, 5, 6, InterpolationType.LINEAR),
            new TrackEntityKeyframe(new UUID(1, 2), TrackingBodyPart.HEAD, 1, 2, new Vector3d(), new Vector3d(), 3, InterpolationType.LINEAR),
            new CameraShakeKeyframe(1, 2, 3, 4, true, InterpolationType.LINEAR),
            new FOVKeyframe(70, InterpolationType.LINEAR),
            new TickrateKeyframe(10, InterpolationType.LINEAR),
            new TimelapseKeyframe(100),
            new TimeOfDayKeyframe(6000, InterpolationType.LINEAR),
            new FreezeKeyframe(true, 5, InterpolationType.LINEAR),
            new BlockOverrideKeyframe(),
            new AudioKeyframe(Path.of("music.ogg"))
        );

        for (Keyframe keyframe : keyframes) {
            EditorScene scene = new EditorScene("Scene");
            KeyframeTrack track = new KeyframeTrack(keyframe.keyframeType());
            track.keyframesByTick.put(20, keyframe);
            scene.keyframeTracks.add(track);

            KeyframeTrack loaded = roundTrip(scene).keyframeTracks.getFirst();
            assertSame(keyframe.keyframeType(), loaded.keyframeType);
            assertEquals(Set.of(20), loaded.keyframesByTick.keySet());
            assertEquals(keyframe.getClass(), loaded.keyframesByTick.get(20).getClass());
        }
    }

    @Test
    void sceneAndTrackPropertiesRoundTrip() {
        EditorScene scene = new EditorScene("My scene");
        scene.exportStartTicks = 10;
        scene.exportEndTicks = 200;
        KeyframeTrack track = new KeyframeTrack(FOVKeyframeType.INSTANCE);
        track.enabled = false;
        track.customName = "Zoom";
        track.customColour = 0xFF00FF;
        track.keyframesByTick.put(100, new FOVKeyframe(30, InterpolationType.LINEAR));
        track.keyframesByTick.put(9, new FOVKeyframe(70, InterpolationType.HOLD));
        scene.keyframeTracks.add(track);

        EditorScene loaded = roundTrip(scene);
        assertEquals("My scene", loaded.name);
        assertEquals(10, loaded.exportStartTicks);
        assertEquals(200, loaded.exportEndTicks);

        KeyframeTrack loadedTrack = loaded.keyframeTracks.getFirst();
        assertFalse(loadedTrack.enabled);
        assertEquals("Zoom", loadedTrack.customName);
        assertEquals(0xFF00FF, loadedTrack.customColour);
        assertEquals(List.of(9, 100), List.copyOf(loadedTrack.keyframesByTick.keySet()));
        assertEquals(30f, ((FOVKeyframe) loadedTrack.keyframesByTick.get(100)).fov);
    }

    @Test
    void undoHistoryWorksAfterLoading() {
        EditorScene scene = new EditorScene("Scene");
        scene.push(new EditorSceneHistoryEntry(
            List.of(new EditorSceneHistoryAction.RemoveTrack(FOVKeyframeType.INSTANCE, 0)),
            List.of(new EditorSceneHistoryAction.AddTrack(FOVKeyframeType.INSTANCE, 0)),
            "Added track"));
        scene.setKeyframe(0, 20, new FOVKeyframe(70, InterpolationType.LINEAR));
        scene.setKeyframe(0, 20, new FOVKeyframe(30, InterpolationType.LINEAR));

        EditorScene loaded = roundTrip(scene);
        assertEquals(30f, fovAt20(loaded));
        loaded.undo(description -> {});
        assertEquals(70f, fovAt20(loaded));
        loaded.undo(description -> {});
        assertEquals(0, loaded.keyframeTracks.getFirst().keyframesByTick.size());
        loaded.undo(description -> {});
        assertEquals(0, loaded.keyframeTracks.size());

        for (int i = 0; i < 3; i++) {
            loaded.redo(description -> {});
        }
        assertEquals(30f, fovAt20(loaded));
    }

    private static float fovAt20(EditorScene scene) {
        return ((FOVKeyframe) scene.keyframeTracks.getFirst().keyframesByTick.get(20)).fov;
    }

}
