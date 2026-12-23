package com.moulberry.flashback.configuration;

import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.combo_options.AudioCodec;
import com.moulberry.flashback.combo_options.ExportProjection;
import com.moulberry.flashback.combo_options.VideoCodec;
import com.moulberry.flashback.combo_options.VideoContainer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportPresetTest {

    private static FlashbackConfigV1.SubcategoryInternalExport customSettings() {
        FlashbackConfigV1.SubcategoryInternalExport settings = new FlashbackConfigV1.SubcategoryInternalExport();
        settings.resolution = new int[]{3840, 2160};
        settings.framerate = new float[]{30};
        settings.projection = ExportProjection.ORTHOGRAPHIC;
        settings.orthographicZoom = new float[]{2.5f};
        settings.resetRng = true;
        settings.ssaa = true;
        settings.noGui = true;
        settings.depthMap = true;
        settings.container = VideoContainer.MKV;
        settings.videoCodec = VideoCodec.H265;
        settings.selectedVideoEncoder = "libx265";
        settings.useMaximumBitrate = true;
        settings.recordAudio = true;
        settings.transparentBackground = true;
        settings.audioCodec = AudioCodec.OPUS;
        settings.stereoAudio = true;
        settings.defaultExportPath = "/exports";
        return settings;
    }

    private static void assertSameSettings(FlashbackConfigV1.SubcategoryInternalExport expected,
                                           FlashbackConfigV1.SubcategoryInternalExport actual) {
        assertArrayEquals(expected.resolution, actual.resolution);
        assertArrayEquals(expected.framerate, actual.framerate);
        assertEquals(expected.projection, actual.projection);
        assertArrayEquals(expected.orthographicZoom, actual.orthographicZoom);
        assertEquals(expected.resetRng, actual.resetRng);
        assertEquals(expected.ssaa, actual.ssaa);
        assertEquals(expected.noGui, actual.noGui);
        assertEquals(expected.depthMap, actual.depthMap);
        assertEquals(expected.container, actual.container);
        assertEquals(expected.videoCodec, actual.videoCodec);
        assertEquals(expected.selectedVideoEncoder, actual.selectedVideoEncoder);
        assertEquals(expected.useMaximumBitrate, actual.useMaximumBitrate);
        assertEquals(expected.recordAudio, actual.recordAudio);
        assertEquals(expected.transparentBackground, actual.transparentBackground);
        assertEquals(expected.audioCodec, actual.audioCodec);
        assertEquals(expected.stereoAudio, actual.stereoAudio);
    }

    @Test
    void captureThenApplyRestoresSettings() {
        FlashbackConfigV1.SubcategoryInternalExport original = customSettings();
        ExportPreset preset = ExportPreset.capture(original, "50m", "frame_%05d");

        FlashbackConfigV1.SubcategoryInternalExport target = new FlashbackConfigV1.SubcategoryInternalExport();
        preset.applyTo(target);

        assertSameSettings(original, target);
        assertEquals("50m", preset.bitrate);
        assertEquals("frame_%05d", preset.pngSequenceFormat);
    }

    @Test
    void applyLeavesOutputFolderAlone() {
        ExportPreset preset = ExportPreset.capture(customSettings(), "20m", "%04d");
        FlashbackConfigV1.SubcategoryInternalExport target = new FlashbackConfigV1.SubcategoryInternalExport();
        target.defaultExportPath = "/somewhere/else";

        preset.applyTo(target);

        assertEquals("/somewhere/else", target.defaultExportPath);
    }

    @Test
    void arraysAreCopiedNotShared() {
        FlashbackConfigV1.SubcategoryInternalExport original = customSettings();
        ExportPreset preset = ExportPreset.capture(original, "20m", "%04d");
        assertNotSame(original.resolution, preset.resolution);

        // The export window edits these arrays in place
        original.resolution[0] = 100;
        assertEquals(3840, preset.resolution[0]);

        FlashbackConfigV1.SubcategoryInternalExport target = new FlashbackConfigV1.SubcategoryInternalExport();
        preset.applyTo(target);
        target.resolution[0] = 200;
        target.framerate[0] = 1;
        target.orthographicZoom[0] = 9;
        assertEquals(3840, preset.resolution[0]);
        assertEquals(30, preset.framerate[0]);
        assertEquals(2.5f, preset.orthographicZoom[0]);
    }

    @Test
    void applySkipsMissingAndMalformedValues() {
        ExportPreset preset = FlashbackGson.PRETTY.fromJson("""
            {"resolution": [1, 2, 3], "framerate": null, "container": null, "projection": null, "audioCodec": null}
            """, ExportPreset.class);

        FlashbackConfigV1.SubcategoryInternalExport target = customSettings();
        preset.applyTo(target);

        assertArrayEquals(new int[]{3840, 2160}, target.resolution);
        assertArrayEquals(new float[]{30}, target.framerate);
        assertEquals(VideoContainer.MKV, target.container);
        assertEquals(ExportProjection.ORTHOGRAPHIC, target.projection);
        assertEquals(AudioCodec.OPUS, target.audioCodec);
    }

    @Test
    void presetsSurviveConfigSerialization() {
        FlashbackConfigV1 config = FlashbackGson.PRETTY.fromJson("{}", FlashbackConfigV1.class);
        config.exportPresets.save("4K", ExportPreset.capture(customSettings(), "80m", "%04d"));
        config.exportPresets.save("1080p", ExportPreset.capture(new FlashbackConfigV1.SubcategoryInternalExport(), "20m", "%04d"));

        String json = FlashbackGson.PRETTY.toJson(config, FlashbackConfigV1.class);
        FlashbackConfigV1 loaded = FlashbackGson.PRETTY.fromJson(json, FlashbackConfigV1.class);

        assertArrayEquals(new String[]{"4K", "1080p"}, loaded.exportPresets.names());
        FlashbackConfigV1.SubcategoryInternalExport target = new FlashbackConfigV1.SubcategoryInternalExport();
        loaded.exportPresets.get("4K").applyTo(target);
        assertSameSettings(customSettings(), target);
        assertEquals("80m", loaded.exportPresets.get("4K").bitrate);
    }

    @Test
    void oldConfigWithoutPresetsLoadsEmpty() {
        FlashbackConfigV1 loaded = FlashbackGson.PRETTY.fromJson("{\"configVersion\": 1}", FlashbackConfigV1.class);
        assertTrue(loaded.exportPresets.isEmpty());

        ExportPresets nullMap = FlashbackGson.PRETTY.fromJson("{\"presets\": null}", ExportPresets.class);
        assertTrue(nullMap.isEmpty());
        assertEquals("a", nullMap.save("a", new ExportPreset()));
    }

    @Test
    void saveTrimsNamesAndReplacesExisting() {
        ExportPresets presets = new ExportPresets();
        ExportPreset first = new ExportPreset();
        ExportPreset second = new ExportPreset();

        assertEquals("Shot", presets.save("  Shot ", first));
        assertTrue(presets.contains("Shot "));
        assertSame(first, presets.get("Shot"));

        assertEquals("Shot", presets.save("Shot", second));
        assertSame(second, presets.get("Shot"));
        assertEquals(1, presets.names().length);
    }

    @Test
    void blankNamesAreRejected() {
        ExportPresets presets = new ExportPresets();
        assertNull(presets.save("   ", new ExportPreset()));
        assertNull(presets.save(null, new ExportPreset()));
        assertTrue(presets.isEmpty());
        assertFalse(presets.contains(null));
        assertNull(presets.get(null));
    }

    @Test
    void keepsSaveOrderAndDeletes() {
        ExportPresets presets = new ExportPresets();
        presets.save("b", new ExportPreset());
        presets.save("a", new ExportPreset());
        presets.save("c", new ExportPreset());
        assertArrayEquals(new String[]{"b", "a", "c"}, presets.names());

        assertTrue(presets.delete("a"));
        assertFalse(presets.delete("a"));
        assertFalse(presets.delete(null));
        assertArrayEquals(new String[]{"b", "c"}, presets.names());
    }

    @Test
    void applyDefaultsRestoresFreshSettingsButKeepsOutputFolder() {
        FlashbackConfigV1.SubcategoryInternalExport target = customSettings();
        ExportPreset.applyDefaults(target, null);

        FlashbackConfigV1.SubcategoryInternalExport fresh = new FlashbackConfigV1.SubcategoryInternalExport();
        assertSameSettings(fresh, target);
        assertNull(target.container);
        assertNull(target.videoCodec);
        assertEquals("/exports", target.defaultExportPath);
    }

    @Test
    void applyDefaultsUsesForcedDefaults() {
        ForceDefaultExportSettings forced = new ForceDefaultExportSettings();
        forced.resolution = new int[]{1280, 720};
        forced.container = VideoContainer.WEBM;

        FlashbackConfigV1.SubcategoryInternalExport target = customSettings();
        ExportPreset.applyDefaults(target, forced);

        assertArrayEquals(new int[]{1280, 720}, target.resolution);
        assertEquals(VideoContainer.WEBM, target.container);
        assertEquals(ExportProjection.PERSPECTIVE, target.projection);
    }

    @Test
    void defaultNameIsReserved() {
        ExportPresets presets = new ExportPresets();
        assertTrue(ExportPresets.isReservedName(" default "));
        assertFalse(ExportPresets.isReservedName("Defaults"));
        assertFalse(ExportPresets.isReservedName(null));
        assertNull(presets.save("Default", new ExportPreset()));
        assertNull(presets.save(" DEFAULT", new ExportPreset()));
        assertTrue(presets.isEmpty());
    }


}
