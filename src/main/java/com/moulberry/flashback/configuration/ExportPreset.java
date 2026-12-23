package com.moulberry.flashback.configuration;

import com.moulberry.flashback.combo_options.AudioCodec;
import com.moulberry.flashback.combo_options.ExportProjection;
import com.moulberry.flashback.combo_options.VideoCodec;
import com.moulberry.flashback.combo_options.VideoContainer;

import java.util.Arrays;

/**
 * A named snapshot of the export window's settings, saved in the config so it can be loaded again
 * later. Holds no tick range or output path: those change from shot to shot.
 */
public class ExportPreset {

    public int[] resolution = new int[]{1920, 1080};
    public float[] framerate = new float[]{60};
    public ExportProjection projection = ExportProjection.PERSPECTIVE;
    public float[] orthographicZoom = new float[]{1.0f};
    public boolean resetRng = false;
    public boolean ssaa = false;
    public boolean noGui = false;
    public boolean depthMap = false;

    public VideoContainer container = null;
    public VideoCodec videoCodec = null;
    public String selectedVideoEncoder = null;
    public boolean useMaximumBitrate = false;
    public String bitrate = "20m";

    public boolean recordAudio = false;
    public boolean transparentBackground = false;
    public AudioCodec audioCodec = AudioCodec.AAC;
    public boolean stereoAudio = false;

    public String pngSequenceFormat = "%04d";

    public static ExportPreset capture(FlashbackConfigV1.SubcategoryInternalExport from, String bitrate, String pngSequenceFormat) {
        ExportPreset preset = new ExportPreset();
        preset.resolution = copy(from.resolution, preset.resolution);
        preset.framerate = copy(from.framerate, preset.framerate);
        preset.projection = from.projection;
        preset.orthographicZoom = copy(from.orthographicZoom, preset.orthographicZoom);
        preset.resetRng = from.resetRng;
        preset.ssaa = from.ssaa;
        preset.noGui = from.noGui;
        preset.depthMap = from.depthMap;
        preset.container = from.container;
        preset.videoCodec = from.videoCodec;
        preset.selectedVideoEncoder = from.selectedVideoEncoder;
        preset.useMaximumBitrate = from.useMaximumBitrate;
        preset.bitrate = bitrate;
        preset.recordAudio = from.recordAudio;
        preset.transparentBackground = from.transparentBackground;
        preset.audioCodec = from.audioCodec;
        preset.stereoAudio = from.stereoAudio;
        preset.pngSequenceFormat = pngSequenceFormat;
        return preset;
    }

    /**
     * Copies the settings into the export window's settings. Arrays are copied so that editing the
     * window doesn't change the preset. Missing values (from hand-edited or older configs) are skipped.
     */
    public void applyTo(FlashbackConfigV1.SubcategoryInternalExport to) {
        to.resolution = copy(this.resolution, to.resolution);
        to.framerate = copy(this.framerate, to.framerate);
        if (this.projection != null) {
            to.projection = this.projection;
        }
        to.orthographicZoom = copy(this.orthographicZoom, to.orthographicZoom);
        to.resetRng = this.resetRng;
        to.ssaa = this.ssaa;
        to.noGui = this.noGui;
        to.depthMap = this.depthMap;
        if (this.container != null) {
            to.container = this.container;
        }
        if (this.videoCodec != null) {
            to.videoCodec = this.videoCodec;
        }
        to.selectedVideoEncoder = this.selectedVideoEncoder;
        to.useMaximumBitrate = this.useMaximumBitrate;
        to.recordAudio = this.recordAudio;
        to.transparentBackground = this.transparentBackground;
        if (this.audioCodec != null) {
            to.audioCodec = this.audioCodec;
        }
        to.stereoAudio = this.stereoAudio;
    }

    /**
     * Resets the settings to the built-in defaults, as a fresh config would have them, then applies
     * any forced defaults. The output folder is kept.
     */
    public static void applyDefaults(FlashbackConfigV1.SubcategoryInternalExport to, ForceDefaultExportSettings forced) {
        new ExportPreset().applyTo(to);
        // A fresh config has no container or codec; the export window picks the first supported one
        to.container = null;
        to.videoCodec = null;
        if (forced != null) {
            forced.apply(to);
        }
    }

    private static int[] copy(int[] value, int[] fallback) {
        if (value == null || value.length != fallback.length) {
            return Arrays.copyOf(fallback, fallback.length);
        }
        return Arrays.copyOf(value, value.length);
    }

    private static float[] copy(float[] value, float[] fallback) {
        if (value == null || value.length != fallback.length) {
            return Arrays.copyOf(fallback, fallback.length);
        }
        return Arrays.copyOf(value, value.length);
    }

}
