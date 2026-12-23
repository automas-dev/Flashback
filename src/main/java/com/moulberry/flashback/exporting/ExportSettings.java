package com.moulberry.flashback.exporting;

import com.moulberry.flashback.combo_options.AudioCodec;
import com.moulberry.flashback.combo_options.ExportProjection;
import com.moulberry.flashback.combo_options.VideoCodec;
import com.moulberry.flashback.combo_options.VideoContainer;
import com.moulberry.flashback.state.EditorState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

public record ExportSettings(@Nullable String name, EditorState editorState,
                             // Initial state
                             Vec3 initialCameraPosition, float initialCameraYaw, float initialCameraPitch,
                             // Capture
                             int resolutionX, int resolutionY, int startTick, int endTick,
                             ExportProjection projection, float orthographicZoom,
                             double framerate, boolean resetRng, boolean depthMap,
                             // Video
                             VideoContainer container, VideoCodec codec, String encoder, int bitrate, boolean transparent, boolean ssaa, boolean noGui,
                             // Audio
                             boolean stereoAudio, AudioCodec audioCodec,
                             // Output
                             Path output, @Nullable String pngSequenceFormat) {


    public boolean recordAudio() {
        return this.audioCodec != null;
    }

    /**
     * Returns these settings with a copy of the editor state, so that running an export can't
     * change the settings of a queued job that may be run again.
     */
    public ExportSettings withEditorStateCopy() {
        return new ExportSettings(this.name, this.editorState == null ? null : this.editorState.copy(),
            this.initialCameraPosition, this.initialCameraYaw, this.initialCameraPitch,
            this.resolutionX, this.resolutionY, this.startTick, this.endTick,
            this.projection, this.orthographicZoom,
            this.framerate, this.resetRng, this.depthMap,
            this.container, this.codec, this.encoder, this.bitrate, this.transparent, this.ssaa, this.noGui,
            this.stereoAudio, this.audioCodec,
            this.output, this.pngSequenceFormat);
    }

}
