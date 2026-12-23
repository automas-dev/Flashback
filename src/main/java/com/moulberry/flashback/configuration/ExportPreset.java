package com.moulberry.flashback.configuration;

import com.moulberry.flashback.FlashbackGson;
import com.moulberry.flashback.combo_options.AudioCodec;
import com.moulberry.flashback.combo_options.ExportProjection;

/**
 * A named snapshot of the export window's settings, saved in the config so it can be loaded again
 * later. Holds the export window's settings plus the two that only live in the window. It never
 * holds an output folder, and has no tick range: those change from shot to shot.
 */
public class ExportPreset extends FlashbackConfigV1.SubcategoryInternalExport {

    public static final String DEFAULT_BITRATE = "20m";
    public static final String DEFAULT_PNG_SEQUENCE_FORMAT = "%04d";

    public String bitrate = DEFAULT_BITRATE;
    public String pngSequenceFormat = DEFAULT_PNG_SEQUENCE_FORMAT;

    public static ExportPreset capture(FlashbackConfigV1.SubcategoryInternalExport from, String bitrate, String pngSequenceFormat) {
        ExportPreset preset = copyAs(from, ExportPreset.class);
        preset.defaultExportPath = null;
        preset.bitrate = bitrate;
        preset.pngSequenceFormat = pngSequenceFormat;
        return preset;
    }

    /**
     * Returns export window settings with this preset's values and the given output folder. Missing
     * or malformed values (from hand-edited configs) are replaced with the defaults.
     */
    public FlashbackConfigV1.SubcategoryInternalExport toSettings(String outputFolder) {
        FlashbackConfigV1.SubcategoryInternalExport settings = copyAs(this, FlashbackConfigV1.SubcategoryInternalExport.class);
        settings.defaultExportPath = outputFolder;
        sanitize(settings);
        return settings;
    }

    /**
     * Returns the built-in default settings, as a fresh config has them, with any forced defaults
     * applied and the given output folder.
     */
    public static FlashbackConfigV1.SubcategoryInternalExport defaults(String outputFolder, ForceDefaultExportSettings forced) {
        FlashbackConfigV1.SubcategoryInternalExport settings = new FlashbackConfigV1.SubcategoryInternalExport();
        settings.defaultExportPath = outputFolder;
        if (forced != null) {
            forced.apply(settings);
        }
        return settings;
    }

    /**
     * Copies the export window settings into a new object of the type. A Gson round trip copies every
     * setting, so new settings are picked up without changes here.
     */
    private static <T> T copyAs(FlashbackConfigV1.SubcategoryInternalExport from, Class<T> type) {
        return FlashbackGson.COMPRESSED.fromJson(
            FlashbackGson.COMPRESSED.toJsonTree(from, FlashbackConfigV1.SubcategoryInternalExport.class), type);
    }

    private static void sanitize(FlashbackConfigV1.SubcategoryInternalExport settings) {
        FlashbackConfigV1.SubcategoryInternalExport fresh = new FlashbackConfigV1.SubcategoryInternalExport();
        if (settings.resolution == null || settings.resolution.length != fresh.resolution.length) {
            settings.resolution = fresh.resolution;
        }
        if (settings.framerate == null || settings.framerate.length != fresh.framerate.length) {
            settings.framerate = fresh.framerate;
        }
        if (settings.orthographicZoom == null || settings.orthographicZoom.length != fresh.orthographicZoom.length) {
            settings.orthographicZoom = fresh.orthographicZoom;
        }
        if (settings.projection == null) {
            settings.projection = ExportProjection.PERSPECTIVE;
        }
        if (settings.audioCodec == null) {
            settings.audioCodec = AudioCodec.AAC;
        }
    }

}
