"""Add playback APIs that current FongMi/TV calls and this Media3 pin does not have."""

import sys
from pathlib import Path


def replace_once(path: Path, old: str, new: str, label: str) -> None:
    text = path.read_text(encoding="utf-8")
    if new in text:
        print(f"already present: {label}")
        return
    if old not in text:
        raise SystemExit(f"anchor missing for {label}: {path}")
    path.write_text(text.replace(old, new, 1), encoding="utf-8")
    print(f"patched {label}")


def write_new_file(path: Path, content: str, label: str) -> None:
    if path.exists() and path.read_text(encoding="utf-8") == content:
        print(f"already present: {label}")
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content, encoding="utf-8")
    print(f"wrote {label}")


SUBTITLE_TRACK_INFO = """package androidx.media3.exoplayer.text;

import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.util.UnstableApi;

/**
 * FongMi extension (shim, TV 5.9.3): info about the currently selected subtitle track.
 * Only exists in FongMi's official APK; the stub reports "no subtitle track" (null from the
 * players, LiveOutput.NONE from the live-output query).
 */
@UnstableApi
public final class SubtitleTrackInfo {

  /** Where a live subtitle track renders to. */
  public enum LiveOutput {
    NONE,
    BITMAP
  }

  public final @Nullable Uri externalUri;
  public final @Nullable String embeddedMimeType;
  public final int matroskaTrackNumber;
  public final LiveOutput liveOutput;

  public SubtitleTrackInfo(
      @Nullable Uri externalUri,
      @Nullable String embeddedMimeType,
      int matroskaTrackNumber,
      LiveOutput liveOutput) {
    this.externalUri = externalUri;
    this.embeddedMimeType = embeddedMimeType;
    this.matroskaTrackNumber = matroskaTrackNumber;
    this.liveOutput = liveOutput;
  }
}
"""

PLAYBACK_PCM_CAPTURE = """package androidx.media3.common.audio;

import androidx.media3.common.util.UnstableApi;

/**
 * FongMi extension (shim, TV 5.9.3): capture of the player's PCM output for live audio
 * translation. Only exists in FongMi's official APK; the stub reports the output as
 * AVAILABLE with no captured audio.
 */
@UnstableApi
public class PlaybackPcmCapture {

  /** Availability of PCM capture for the current output. */
  public enum Status {
    AVAILABLE,
    PENDING,
    PASSTHROUGH,
    TUNNELING,
    NATIVE_CAPTURE_UNAVAILABLE,
    UNSUPPORTED_OUTPUT
  }

  public Status getStatus() {
    return Status.AVAILABLE;
  }
}
"""


def main() -> None:
    media3 = Path(sys.argv[1])
    media3_ass = Path(sys.argv[2]) if len(sys.argv) > 2 else None
    replace_once(
        media3 / "libraries/mpvplayer/src/main/java/androidx/media3/mpvplayer/MpvPlayer.java",
        """  public boolean isMotionInterpolationSupported() {
    return false;
  }
""",
        """  public boolean isMotionInterpolationSupported() {
    return false;
  }

  public boolean canSetMotionInterpolationFps() {
    return isMotionInterpolationSupported();
  }
""",
        "MpvPlayer.canSetMotionInterpolationFps",
    )
    # --- SubtitleTrackInfo: new class, needed by MpvPlayer and the libass shim.
    write_new_file(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/text/SubtitleTrackInfo.java",
        SUBTITLE_TRACK_INFO,
        "SubtitleTrackInfo (media3)",
    )
    write_new_file(
        media3
        / "libraries/common/src/main/java/androidx/media3/common/audio/PlaybackPcmCapture.java",
        PLAYBACK_PCM_CAPTURE,
        "PlaybackPcmCapture (media3)",
    )
    if media3_ass is not None:
        write_new_file(
            media3_ass
            / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/text/SubtitleTrackInfo.java",
            SUBTITLE_TRACK_INFO,
            "SubtitleTrackInfo (media3-ass)",
        )
    # --- MpvPlayer: subtitle-track info, live output, audio passthrough change,
    # PCM capture, end-trim and subtitle-adding APIs used by TV 5.9.3.
    mpv_player = (
        media3 / "libraries/mpvplayer/src/main/java/androidx/media3/mpvplayer/MpvPlayer.java"
    )
    replace_once(
        mpv_player,
        "import android.os.Handler;\n",
        "import android.net.Uri;\nimport android.os.Handler;\n",
        "MpvPlayer Uri import",
    )
    replace_once(
        mpv_player,
        "import androidx.media3.common.TrackSelectionParameters;\n",
        "import androidx.media3.common.TrackSelectionOverride;\n"
        "import androidx.media3.common.TrackSelectionParameters;\n",
        "MpvPlayer TrackSelectionOverride import",
    )
    replace_once(
        mpv_player,
        "import androidx.media3.common.util.Util;\n",
        "import androidx.media3.common.audio.PlaybackPcmCapture;\n"
        "import androidx.media3.common.text.CueGroup;\n"
        "import androidx.media3.common.util.NullableType;\n"
        "import androidx.media3.common.util.Util;\n"
        "import androidx.media3.exoplayer.text.SubtitleTrackInfo;\n",
        "MpvPlayer subtitle/capture imports",
    )
    replace_once(
        mpv_player,
        "import java.util.List;\n",
        "import java.util.List;\n"
        "import java.util.function.Consumer;\n",
        "MpvPlayer Consumer import",
    )
    replace_once(
        mpv_player,
        """  public boolean canSetMotionInterpolationFps() {
    return isMotionInterpolationSupported();
  }
""",
        """  public boolean canSetMotionInterpolationFps() {
    return isMotionInterpolationSupported();
  }

  /** FongMi extension (shim, TV 5.9.3): a pending audio-passthrough switch. */
  public static final class AudioPassthroughChange {
    public final boolean enabled;
    public final ListenableFuture<Void> result;

    public AudioPassthroughChange(boolean enabled, ListenableFuture<Void> result) {
      this.enabled = enabled;
      this.result = result;
    }
  }

  @Nullable
  public AudioPassthroughChange getPendingAudioPassthroughChange() {
    return null;
  }

  @Nullable
  public SubtitleTrackInfo getSubtitleTrackInfo(TrackSelectionOverride selection) {
    return null;
  }

  public SubtitleTrackInfo.LiveOutput getSubtitleLiveOutput(TrackSelectionOverride selection) {
    return SubtitleTrackInfo.LiveOutput.NONE;
  }

  public Runnable observeSubtitleText(
      TrackSelectionOverride selection, Consumer<String> listener) {
    return () -> {};
  }

  public Runnable observeBitmapSubtitleOutput(
      TrackSelectionOverride selection, Consumer<CueGroup> listener) {
    return () -> {};
  }

  @Nullable
  public Uri getExternalSubtitleUri(TrackSelectionOverride selection) {
    return null;
  }

  public PlaybackPcmCapture getPlaybackPcmCapture() {
    return new PlaybackPcmCapture();
  }

  public boolean canAddSubtitle() {
    return false;
  }

  public boolean addSubtitleUnselected(
      MediaItem.SubtitleConfiguration subtitle,
      Consumer<@NullableType TrackSelectionOverride> onCompleted) {
    return false;
  }

  public void setEndTrimDurationMs(long endingMs) {}

  public boolean isEndTrimManaged() {
    return false;
  }

  public long getUntrimmedDurationMs() {
    return C.TIME_UNSET;
  }

  public boolean isExternalAudioTrack(TrackSelectionOverride track) {
    return false;
  }
""",
        "MpvPlayer subtitle/passthrough/capture APIs",
    )
    # --- PlayerTransferState.PlaybackSettings: snapshot/restore of playback settings.
    transfer_state = (
        media3
        / "libraries/common/src/main/java/androidx/media3/common/PlayerTransferState.java"
    )
    replace_once(
        transfer_state,
        "import androidx.media3.common.util.UnstableApi;\n",
        "import androidx.media3.common.text.SubtitleOffsets;\n"
        "import androidx.media3.common.util.UnstableApi;\n",
        "PlayerTransferState SubtitleOffsets import",
    )
    replace_once(
        transfer_state,
        "import java.util.Objects;\n",
        "import java.util.Objects;\nimport java.util.function.Consumer;\n",
        "PlayerTransferState Consumer import",
    )
    replace_once(
        transfer_state,
        "  public static PlayerTransferState fromPlayer(Player player) {\n",
        """  /**
   * FongMi extension (shim, TV 5.9.3): snapshot of the playback settings that must
   * survive a player rebuild (decoder mode, subtitle offsets, ...). The stub carries
   * no state; restore is a no-op.
   */
  public static final class PlaybackSettings {

    private PlaybackSettings() {}

    public static PlaybackSettings fromPlayer(
        Player player, @Nullable SubtitleOffsets offsets) {
      return new PlaybackSettings();
    }

    public void applyTo(
        Player player, @Nullable Consumer<SubtitleOffsets> subtitleOffsetsSetter) {}
  }

  public static PlayerTransferState fromPlayer(Player player) {
""",
        "PlayerTransferState.PlaybackSettings",
    )
    # --- MatroskaExtractor.CueIndex: cue index for a matroska URI.
    matroska = (
        media3
        / "libraries/extractor/src/main/java/androidx/media3/extractor/mkv/MatroskaExtractor.java"
    )
    replace_once(
        matroska,
        "import android.util.LongSparseArray;\n",
        "import android.net.Uri;\nimport android.util.LongSparseArray;\n",
        "MatroskaExtractor Uri import",
    )
    replace_once(
        matroska,
        "public class MatroskaExtractor implements Extractor {\n",
        """public class MatroskaExtractor implements Extractor {

  /**
   * FongMi extension (shim, TV 5.9.3): cue index of a matroska file, keyed by its URI.
   * The stub only carries the URI; no cue data is read.
   */
  public static final class CueIndex {
    public final Uri uri;

    public CueIndex(Uri uri) {
      this.uri = uri;
    }
  }
""",
        "MatroskaExtractor.CueIndex",
    )
    replace_once(
        media3
        / "libraries/decoder_ffmpeg/src/main/java/androidx/media3/decoder/ffmpeg/FfmpegMotionRenderersFactory.java",
        """  public FfmpegMotionRenderersFactory setEnableSurfaceControlFrameRetention(boolean enabled) {
    this.surfaceControlFrameRetentionEnabled = enabled;
    return this;
  }
}
""",
        """  public FfmpegMotionRenderersFactory setEnableSurfaceControlFrameRetention(boolean enabled) {
    this.surfaceControlFrameRetentionEnabled = enabled;
    return this;
  }

  public FfmpegMotionRenderersFactory setEnableRuntimeUpdates(boolean enabled) {
    return this;
  }

  public FfmpegMotionRenderersFactory setAudioPassthroughEnabled(boolean enabled) {
    return this;
  }
}
""",
        "FfmpegMotionRenderersFactory runtime setters",
    )
    replace_once(
        media3 / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/ExoPlayer.java",
        "  void setVideoEffects(List<Effect> videoEffects);\n",
        """  void setVideoEffects(List<Effect> videoEffects);

  default void setDolbyVisionOutputPolicy(int policy) {}

  default void setAudioPassthroughEnabled(boolean enabled) {}
""",
        "ExoPlayer live output setters",
    )
    replace_once(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/source/preload/DefaultPreloadManager.java",
        "  private final class PreloadMediaSourceHolder extends MediaSourceHolder {\n",
        """  public void setDolbyVisionOutputPolicy(int policy) {}

  public void setAudioPassthroughEnabled(boolean enabled) {}

  private final class PreloadMediaSourceHolder extends MediaSourceHolder {
""",
        "DefaultPreloadManager live output setters",
    )
    replace_once(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/trackselection/DecodeTrackSelector.java",
        "import androidx.media3.exoplayer.RendererCapabilities;\n",
        "import androidx.media3.common.Timeline;\n"
        "import androidx.media3.exoplayer.RendererCapabilities;\n"
        "import androidx.media3.exoplayer.source.MediaSource;\n",
        "DecodeTrackSelector imports",
    )
    replace_once(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/trackselection/DecodeTrackSelector.java",
        """  @Override
  protected boolean isRendererAllowed(RendererCapabilities rendererCapability, TrackGroup group) {
""",
        """  protected Parameters resolveParametersForSelection(
      MappedTrackInfo mappedTrackInfo,
      MediaSource.MediaPeriodId periodId,
      Timeline timeline,
      Parameters parameters) {
    return parameters;
  }

  @Override
  protected boolean isRendererAllowed(RendererCapabilities rendererCapability, TrackGroup group) {
""",
        "DecodeTrackSelector.resolveParametersForSelection",
    )
    if media3_ass is not None:
        replace_once(
            media3_ass
            / "libraries/exoplayer_libass/src/main/java/androidx/media3/exoplayer/libass/LibassPlaybackSession.java",
            """  public LibassPlaybackSession(LibassConfiguration configuration, boolean enabled) {
    this(
        configuration == null ? null : configuration.getFontConfig(),
        configuration == null ? null : configuration.getFontsDirectory(),
        configuration == null ? null : configuration.getDefaultFontFamily(),
        enabled);
  }
""",
            """  public LibassPlaybackSession(LibassConfiguration configuration) {
    this(configuration, true);
  }

  public LibassPlaybackSession(LibassConfiguration configuration, boolean enabled) {
    this(
        configuration == null ? null : configuration.getFontConfig(),
        configuration == null ? null : configuration.getFontsDirectory(),
        configuration == null ? null : configuration.getDefaultFontFamily(),
        enabled);
  }
""",
            "LibassPlaybackSession configuration constructor",
        )
        # --- LibassSubtitleController: TV 5.9.3 calls subtitle-track info / live-output
        # APIs on it that the 5.8.7-era shim does not have, and constructs it with a
        # 5th canAutoSelectSubtitle argument. The session parameter is typed Object:
        # SubtitleTranscriptSession lives in the app, not in the media3-ass checkout.
        libass_controller = (
            media3_ass
            / "libraries/exoplayer_libass/src/main/java/androidx/media3/exoplayer/libass/LibassSubtitleController.java"
        )
        replace_once(
            libass_controller,
            "import androidx.media3.common.TrackSelectionOverride;\n",
            "import androidx.media3.common.Format;\n"
            "import androidx.media3.common.TrackSelectionOverride;\n"
            "import androidx.media3.common.text.CueGroup;\n"
            "import androidx.media3.exoplayer.text.SubtitleTrackInfo;\n",
            "LibassSubtitleController subtitle imports",
        )
        replace_once(
            libass_controller,
            "import androidx.media3.exoplayer.trackselection.SecondaryTextTrackSelector;\n",
            "import androidx.media3.exoplayer.trackselection.SecondaryTextTrackSelector;\n"
            "import java.util.function.Consumer;\n"
            "import java.util.function.Predicate;\n",
            "LibassSubtitleController functional imports",
        )
        replace_once(
            libass_controller,
            """  public LibassSubtitleController(
      ExoPlayer player,
      LibassPlaybackSession session,
      SecondaryTextTrackSelector.Factory trackSelectorFactory,
      SecondaryTextOutput secondaryTextOutput) {
    this.player = player;
    this.session = session;
    this.trackSelectorFactory = trackSelectorFactory;
    this.secondaryTextOutput = secondaryTextOutput;
  }
""",
            """  public LibassSubtitleController(
      ExoPlayer player,
      LibassPlaybackSession session,
      SecondaryTextTrackSelector.Factory trackSelectorFactory,
      SecondaryTextOutput secondaryTextOutput,
      Predicate<Format> canAutoSelectSubtitle) {
    this.player = player;
    this.session = session;
    this.trackSelectorFactory = trackSelectorFactory;
    this.secondaryTextOutput = secondaryTextOutput;
  }

  @Nullable
  public SubtitleTrackInfo getSubtitleTrackInfo(
      TrackSelectionOverride selection, Object subtitleTranscriptSession) {
    return null;
  }

  public SubtitleTrackInfo.LiveOutput getSubtitleLiveOutput(
      TrackSelectionOverride selection, Object subtitleTranscriptSession) {
    return SubtitleTrackInfo.LiveOutput.NONE;
  }

  public Runnable observeSubtitleText(
      TrackSelectionOverride selection,
      Object subtitleTranscriptSession,
      Consumer<String> listener) {
    return () -> {};
  }

  public Runnable observeBitmapSubtitleOutput(
      TrackSelectionOverride selection, Consumer<CueGroup> listener) {
    return () -> {};
  }
""",
            "LibassSubtitleController subtitle APIs",
        )


if __name__ == "__main__":
    main()
