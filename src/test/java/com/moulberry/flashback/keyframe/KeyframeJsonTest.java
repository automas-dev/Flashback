package com.moulberry.flashback.keyframe;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.combo_options.TrackingBodyPart;
import com.moulberry.flashback.keyframe.impl.*;
import com.moulberry.flashback.keyframe.interpolation.InterpolationType;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3d;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * The JSON here is what's stored in users' saved scenes. If one of these tests fails because
 * the format changed, make sure that scenes in the old format can still be loaded.
 */
class KeyframeJsonTest {

    private static final Gson GSON = FlashbackGson.COMPRESSED;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    static Stream<Arguments> keyframes() {
        return Stream.of(
            arguments(new CameraKeyframe(new Vector3d(1.5, 64, -3.25), 90, -45, 10, InterpolationType.LINEAR), """
                {"type":"camera","position":[1.5,64.0,-3.25],"yaw":90.0,"pitch":-45.0,"roll":10.0,"interpolation_type":"LINEAR"}"""),
            arguments(new CameraOrbitKeyframe(new Vector3d(1, 2, 3), 8.5f, 720, 30, InterpolationType.EASE_IN), """
                {"type":"camera_orbit","center":[1.0,2.0,3.0],"distance":8.5,"yaw":720.0,"pitch":30.0,"interpolation_type":"EASE_IN"}"""),
            arguments(new TrackEntityKeyframe(new UUID(1, 2), TrackingBodyPart.BODY, 15, -20,
                new Vector3d(1, 2, 3), new Vector3d(4, 5, 6), 7, InterpolationType.EASE_OUT), """
                {"type":"track_entity","target":"00000000-0000-0001-0000-000000000002","bodyPart":"BODY","yawOffset":15.0,"pitchOffset":-20.0,
                "positionOffset":[1.0,2.0,3.0],"viewOffset":[4.0,5.0,6.0],"roll":7.0,"interpolation_type":"EASE_OUT"}"""),
            arguments(new FOVKeyframe(70.5f, InterpolationType.HERMITE), """
                {"type":"fov","fov":70.5,"interpolation_type":"HERMITE"}"""),
            arguments(new CameraShakeKeyframe(1, 2, 3, 4, true, InterpolationType.SMOOTH), """
                {"type":"camera_shake","frequencyX":1.0,"amplitudeX":2.0,"frequencyY":3.0,"amplitudeY":4.0,"splitParams":true,"interpolation_type":"SMOOTH"}"""),
            arguments(new CameraShakeKeyframe(1, 2, 1, 2, false, InterpolationType.SMOOTH), """
                {"type":"camera_shake","frequencyX":1.0,"amplitudeX":2.0,"frequencyY":1.0,"amplitudeY":2.0,"interpolation_type":"SMOOTH"}"""),
            arguments(new TickrateKeyframe(2.5f, InterpolationType.EASE_IN_OUT), """
                {"type":"tickrate","tickrate":2.5,"interpolation_type":"EASE_IN_OUT"}"""),
            arguments(new FreezeKeyframe(true, 5, InterpolationType.HOLD), """
                {"type":"freeze","freeze":true,"freezeDelay":5,"interpolation_type":"HOLD"}"""),
            arguments(new TimeOfDayKeyframe(6000, InterpolationType.LINEAR), """
                {"type":"time","time":6000,"interpolation_type":"LINEAR"}"""),
            arguments(new TimelapseKeyframe(1200), """
                {"type":"timelapse","ticks":1200}"""),
            arguments(new AudioKeyframe(Path.of("music.ogg")), """
                {"type":"audio","path":"music.ogg"}""")
        );
    }

    @ParameterizedTest
    @MethodSource("keyframes")
    void serializesToExpectedJson(Keyframe keyframe, String json) {
        assertEquals(JsonParser.parseString(json), JsonParser.parseString(GSON.toJson(keyframe)));
    }

    @ParameterizedTest
    @MethodSource("keyframes")
    void loadsFromJson(Keyframe keyframe, String json) {
        Keyframe loaded = GSON.fromJson(json, Keyframe.class);
        assertEquals(keyframe.getClass(), loaded.getClass());
        assertEquals(keyframe.interpolationType(), loaded.interpolationType());
        assertEquals(JsonParser.parseString(json), JsonParser.parseString(GSON.toJson(loaded)));
    }

    @Test
    void loadsFieldValues() {
        CameraKeyframe camera = assertInstanceOf(CameraKeyframe.class, GSON.fromJson("""
            {"type":"camera","position":[1,2,3],"yaw":4,"pitch":5,"roll":6}""", Keyframe.class));
        assertEquals(new Vector3d(1, 2, 3), camera.position);
        assertEquals(List.of(4f, 5f, 6f), List.of(camera.yaw, camera.pitch, camera.roll));

        TrackEntityKeyframe track = assertInstanceOf(TrackEntityKeyframe.class, GSON.fromJson("""
            {"type":"track_entity","target":"00000000-0000-0001-0000-000000000002","bodyPart":"ROOT","yawOffset":1,"pitchOffset":2,
            "positionOffset":[1,2,3],"viewOffset":[4,5,6],"roll":3}""", Keyframe.class));
        assertEquals(new UUID(1, 2), track.target);
        assertEquals(TrackingBodyPart.ROOT, track.trackingBodyPart);
        assertEquals(List.of(1f, 2f, 3f), List.of(track.yawOffset, track.pitchOffset, track.roll));
        assertEquals(new Vector3d(1, 2, 3), track.positionOffset);
        assertEquals(new Vector3d(4, 5, 6), track.viewOffset);
    }

    @Test
    void missingOptionalFieldsUseDefaults() {
        CameraKeyframe camera = (CameraKeyframe) GSON.fromJson("""
            {"type":"camera","position":[1,2,3]}""", Keyframe.class);
        assertEquals(List.of(0f, 0f, 0f), List.of(camera.yaw, camera.pitch, camera.roll));

        TrackEntityKeyframe track = (TrackEntityKeyframe) GSON.fromJson("""
            {"type":"track_entity","target":"00000000-0000-0001-0000-000000000002","bodyPart":"HEAD","yawOffset":1,"pitchOffset":2}""", Keyframe.class);
        assertEquals(new Vector3d(), track.positionOffset);
        assertEquals(new Vector3d(), track.viewOffset);
        assertEquals(0f, track.roll);

        JsonObject freeze = GSON.toJsonTree(GSON.fromJson("""
            {"type":"freeze","freeze":true}""", Keyframe.class)).getAsJsonObject();
        assertEquals(0, freeze.get("freezeDelay").getAsInt());
    }

    @Test
    void missingOrUnknownInterpolationTypeUsesDefault() {
        assertEquals(InterpolationType.getDefault(), GSON.fromJson("""
            {"type":"fov","fov":70}""", Keyframe.class).interpolationType());
        assertEquals(InterpolationType.getDefault(), GSON.fromJson("""
            {"type":"fov","fov":70,"interpolation_type":"NOT_A_TYPE"}""", Keyframe.class).interpolationType());
    }

    @ParameterizedTest
    @EnumSource(InterpolationType.class)
    void everyInterpolationTypeRoundTrips(InterpolationType type) {
        String json = GSON.toJson(new FOVKeyframe(70, type));
        assertEquals(type, GSON.fromJson(json, Keyframe.class).interpolationType());
    }

    @Test
    void rejectsMissingOrUnknownKeyframeType() {
        assertThrows(RuntimeException.class, () -> GSON.fromJson("{\"fov\":70}", Keyframe.class));
        assertThrows(RuntimeException.class, () -> GSON.fromJson("{\"type\":\"unknown\"}", Keyframe.class));
    }

    @Test
    void blockOverrideRoundTrips() {
        BlockOverrideKeyframe keyframe = new BlockOverrideKeyframe();
        keyframe.setBlock(1, 2, 3, Blocks.STONE.defaultBlockState());
        keyframe.setBlock(-1, -2, -3, Blocks.OAK_LOG.defaultBlockState());

        BlockOverrideKeyframe loaded = assertInstanceOf(BlockOverrideKeyframe.class,
            GSON.fromJson(GSON.toJson(keyframe), Keyframe.class));

        assertEquals(keyframe.blocks.keySet(), loaded.blocks.keySet());
        var first = loaded.blocks.get(BlockPos.asLong(0, 0, 0));
        assertEquals(Blocks.STONE.defaultBlockState(), first.get(1, 2, 3));
        assertEquals(BlockOverrideKeyframe.EMPTY_STATE, first.get(0, 0, 0));
        assertEquals(Blocks.OAK_LOG.defaultBlockState(), loaded.blocks.get(BlockPos.asLong(-1, -1, -1)).get(15, 14, 13));
    }

}
