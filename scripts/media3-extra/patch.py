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

# Copied verbatim from ciweihaha/TV's scripts/media3-stubs/stubs/media3: the libass
# checkout is built separately, so these two shims must also exist in the media3-ass
# tree (install.py only copies four extra shims there, and these are not among them).
# Needed by LibassSubtitleController.getSubtitleContent and
# LibassPlaybackSession.createMediaComponentsForSource, added for TV 5.9.3.
SUBTITLE_CONTENT = """/*
 * Compatibility shim for the FongMi/TV fork (see DecoderMode.java).
 *
 * The parsed content of a subtitle track, as shown by the subtitle-content dialog (list of
 * subtitle lines with timings). The real implementation downloads and parses external
 * subtitle files; the shim only carries the already-parsed state.
 */
package androidx.media3.common.text;

import androidx.media3.common.util.UnstableApi;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@UnstableApi
public final class SubtitleContent {

  public enum State {
    LOADING,
    COMPLETE,
    ERROR,
    UNSUPPORTED,
    PARTIAL,
    TRUNCATED
  }

  /** One subtitle line. */
  public static final class Entry {
    public final long startTimeUs;
    public final long endTimeUs;
    public final String text;
    public final boolean image;

    public Entry(long startTimeUs, long endTimeUs, String text, boolean image) {
      this.startTimeUs = startTimeUs;
      this.endTimeUs = endTimeUs;
      this.text = text == null ? "" : text;
      this.image = image;
    }
  }

  public static final SubtitleContent UNSUPPORTED =
      new SubtitleContent(State.UNSUPPORTED, List.of());
  public static final SubtitleContent LOADING = new SubtitleContent(State.LOADING, List.of());

  public final State state;
  public final List<Entry> entries;

  public SubtitleContent(State state, List<Entry> entries) {
    this.state = state;
    this.entries =
        entries == null
            ? List.of()
            : Collections.unmodifiableList(new ArrayList<>(entries));
  }
}
"""

SUBTITLE_TRANSCRIPT_PARSER_FACTORY = """/*
 * Compatibility shim for the FongMi/TV fork (see DecoderMode.java).
 *
 * SubtitleParser factory backed by a live subtitle transcript. The shim parser emits no
 * cues (no transcript is available), so transcript subtitles stay inactive.
 */
package androidx.media3.exoplayer.text;

import androidx.annotation.Nullable;
import androidx.media3.common.Format;
import androidx.media3.common.util.Consumer;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.extractor.text.CuesWithTiming;
import androidx.media3.extractor.text.SubtitleParser;

@UnstableApi
public final class SubtitleTranscriptParserFactory implements SubtitleParser.Factory {

  private final @Nullable SubtitleTranscript transcript;

  public SubtitleTranscriptParserFactory(@Nullable SubtitleTranscript transcript) {
    this.transcript = transcript;
  }

  @Override
  public boolean supportsFormat(Format format) {
    return transcript != null;
  }

  @Override
  public @Format.CueReplacementBehavior int getCueReplacementBehavior(Format format) {
    return Format.CUE_REPLACEMENT_BEHAVIOR_MERGE;
  }

  @Override
  public SubtitleParser create(Format format) {
    return new SubtitleParser() {
      @Override
      public void parse(
          byte[] data,
          int offset,
          int length,
          OutputOptions outputOptions,
          Consumer<CuesWithTiming> output) {
        // No-op: no transcript available.
      }

      @Override
      public @Format.CueReplacementBehavior int getCueReplacementBehavior() {
        return Format.CUE_REPLACEMENT_BEHAVIOR_MERGE;
      }
    };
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
        write_new_file(
            media3_ass
            / "libraries/common/src/main/java/androidx/media3/common/text/SubtitleContent.java",
            SUBTITLE_CONTENT,
            "SubtitleContent (media3-ass)",
        )
        write_new_file(
            media3_ass
            / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/text/SubtitleTranscriptParserFactory.java",
            SUBTITLE_TRANSCRIPT_PARSER_FACTORY,
            "SubtitleTranscriptParserFactory (media3-ass)",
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
        "import androidx.media3.common.Player;\n",
        "import androidx.media3.common.Player;\n"
        "import androidx.media3.common.audio.AudioEffectParameters;\n",
        "MpvPlayer AudioEffectParameters import",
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
        "import java.util.function.BiConsumer;\n",
        "MpvPlayer BiConsumer import",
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
      TrackSelectionOverride selection,
      androidx.media3.common.util.Consumer<String> listener) {
    return () -> {};
  }

  public Runnable observeBitmapSubtitleOutput(
      TrackSelectionOverride selection,
      androidx.media3.common.util.Consumer<CueGroup> listener) {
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
      androidx.media3.common.util.Consumer<@NullableType TrackSelectionOverride>
          onCompleted) {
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

  public static boolean supportsDrm(MediaItem item) {
    return false;
  }

  public boolean setStartupScripts(
      List<File> scripts, BiConsumer<File, Boolean> onLoaded) {
    return setStartupScripts(scripts);
  }

  public boolean addSubtitle(
      MediaItem.SubtitleConfiguration subtitle,
      androidx.media3.common.util.Consumer<@NullableType TrackSelectionOverride>
          onCompleted) {
    return addSubtitle(subtitle);
  }

  public boolean setAudioEffectParameters(AudioEffectParameters parameters) {
    return false;
  }

  public void setSubtitleOutputVisibility(boolean primaryVisible, boolean secondaryVisible) {}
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
    # --- DefaultExtractorsFactory.setMatroskaCueIndex: TV 5.9.3 calls it from
    # ExoMediaSourceFactory when building an audio-clip source; the pin and the
    # 5.8.7-era shims do not have it. The stub accepts the index and ignores it.
    replace_once(
        media3
        / "libraries/extractor/src/main/java/androidx/media3/extractor/DefaultExtractorsFactory.java",
        """  @CanIgnoreReturnValue
  public synchronized DefaultExtractorsFactory setMatroskaExtractorFlags(
      @MatroskaExtractor.Flags int flags) {
    this.matroskaFlags = flags;
    return this;
  }
""",
        """  @CanIgnoreReturnValue
  public synchronized DefaultExtractorsFactory setMatroskaExtractorFlags(
      @MatroskaExtractor.Flags int flags) {
    this.matroskaFlags = flags;
    return this;
  }

  /**
   * Sets a Matroska cue index used to seek into audio clips (FongMi extension shim:
   * accepted but not applied).
   */
  @CanIgnoreReturnValue
  public synchronized DefaultExtractorsFactory setMatroskaCueIndex(
      @Nullable MatroskaExtractor.CueIndex cueIndex) {
    return this;
  }
""",
        "DefaultExtractorsFactory.setMatroskaCueIndex",
    )
    # --- MediaSource.SideloadedSubtitleSupport: TV 5.9.3 switches on whether a
    # source supports sideloaded subtitles; the pin has no such API. The enum
    # lives on MediaSource so the anonymous WrappingMediaSource subclass in
    # ExoMediaSourceFactory can name it unqualified, and the getter is a
    # default method so existing sources keep compiling.
    replace_once(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/source/MediaSource.java",
        "public interface MediaSource {\n",
        """public interface MediaSource {

  /** FongMi extension (shim, TV 5.9.3): whether subtitles can be sideloaded. */
  enum SideloadedSubtitleSupport {
    DYNAMIC_ADDITION,
    MEDIA_ITEM_CONFIGURATION,
    UNAVAILABLE
  }

  default SideloadedSubtitleSupport getSideloadedSubtitleSupport() {
    return SideloadedSubtitleSupport.UNAVAILABLE;
  }
""",
        "MediaSource.SideloadedSubtitleSupport",
    )
    # --- ExoPlayer sideloaded-subtitle APIs used by ExoPlayerEngine.
    exo_player = (
        media3 / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/ExoPlayer.java"
    )
    replace_once(
        exo_player,
        "import androidx.media3.common.MediaItem;\n",
        "import androidx.media3.common.MediaItem;\n"
        "import androidx.media3.common.TrackGroup;\n",
        "ExoPlayer TrackGroup import",
    )
    replace_once(
        exo_player,
        "import java.util.List;\n",
        "import androidx.media3.common.util.Consumer;\nimport java.util.List;\n",
        "ExoPlayer Media3 Consumer import",
    )
    # --- DefaultMediaSourceFactory sideloaded-subtitle APIs used by
    # ExoMediaSourceFactory.
    default_media_source_factory = (
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/source/DefaultMediaSourceFactory.java"
    )
    replace_once(
        default_media_source_factory,
        "import com.google.common.primitives.Ints;\n",
        "import com.google.common.primitives.Ints;\n"
        "import java.util.function.Consumer;\n",
        "DefaultMediaSourceFactory Consumer import",
    )
    replace_once(
        default_media_source_factory,
        """  public DefaultMediaSourceFactory setSubtitleParserFactory(
      SubtitleParser.Factory subtitleParserFactory) {
    this.subtitleParserFactory = checkNotNull(subtitleParserFactory);
    delegateFactoryLoader.setSubtitleParserFactory(subtitleParserFactory);
    return this;
  }
""",
        """  public DefaultMediaSourceFactory setSubtitleParserFactory(
      SubtitleParser.Factory subtitleParserFactory) {
    this.subtitleParserFactory = checkNotNull(subtitleParserFactory);
    delegateFactoryLoader.setSubtitleParserFactory(subtitleParserFactory);
    return this;
  }

  /** FongMi extension (shim, TV 5.9.3): replaces a sideloaded subtitle. */
  public interface SideloadedSubtitleReplacementListener {
    void replaceExternalSubtitle(MediaItem.SubtitleConfiguration subtitle);
  }

  public DefaultMediaSourceFactory setProgressiveLiveEnabled(boolean live) {
    return this;
  }

  public DefaultMediaSourceFactory enableSideloadedSubtitleAddition(
      Consumer<MediaItem.SubtitleConfiguration> registerExternalSubtitle,
      SideloadedSubtitleReplacementListener replacementListener) {
    return this;
  }
""",
        "DefaultMediaSourceFactory sideloaded subtitle APIs",
    )
    # --- SubtitleTranscript: the shim has only a no-arg constructor and no
    # methods; TV 5.9.3 constructs it with the media item and passes its
    # replace/register methods as listeners.
    replace_once(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/text/SubtitleTranscript.java",
        "import androidx.media3.common.util.UnstableApi;\n",
        "import androidx.media3.common.MediaItem;\n"
        "import androidx.media3.common.util.UnstableApi;\n",
        "SubtitleTranscript MediaItem import",
    )
    replace_once(
        media3
        / "libraries/exoplayer/src/main/java/androidx/media3/exoplayer/text/SubtitleTranscript.java",
        "  public SubtitleTranscript() {}\n",
        """  public SubtitleTranscript() {}

  public SubtitleTranscript(MediaItem mediaItem) {}

  public void replaceExternalSubtitle(MediaItem.SubtitleConfiguration subtitle) {}

  public void registerExternalSubtitle(MediaItem.SubtitleConfiguration subtitle) {}
""",
        "SubtitleTranscript media-item APIs",
    )
    # --- PlayerView: live-translation subtitle views attached by
    # LiveSubtitleOverlay.
    replace_once(
        media3 / "libraries/ui/src/main/java/androidx/media3/ui/PlayerView.java",
        """  @UnstableApi
  @Nullable
  public View getVideoSurfaceView() {
    return surfaceView;
  }
""",
        """  @UnstableApi
  @Nullable
  public View getVideoSurfaceView() {
    return surfaceView;
  }

  /** FongMi extension (shim, TV 5.9.3): attaches a live-translation subtitle view. */
  @UnstableApi
  public void addSubtitleView(SubtitleView subtitleView) {}

  /** FongMi extension (shim, TV 5.9.3): detaches a live-translation subtitle view. */
  @UnstableApi
  public void removeSubtitleView(SubtitleView subtitleView) {}
""",
        "PlayerView subtitle views",
    )
    # --- MpvPlayerConfig.Builder: subtitle auto-selection exclusion, layout
    # defaults and proxy URL used by MpvUtil.
    mpv_player_config = (
        media3
        / "libraries/mpvplayer/src/main/java/androidx/media3/mpvplayer/MpvPlayerConfig.java"
    )
    replace_once(
        mpv_player_config,
        "import androidx.media3.common.DolbyVisionOutputPolicy;\n",
        "import androidx.media3.common.DolbyVisionOutputPolicy;\n"
        "import androidx.media3.common.MediaItem;\n",
        "MpvPlayerConfig MediaItem import",
    )
    replace_once(
        mpv_player_config,
        "import java.util.List;\n",
        "import java.util.List;\nimport java.util.function.Predicate;\n",
        "MpvPlayerConfig Predicate import",
    )
    replace_once(
        mpv_player_config,
        "    public MpvPlayerConfig build() {\n",
        """    @CanIgnoreReturnValue
    public Builder setSecondarySubtitleAutoSelectionExclusion(
        Predicate<MediaItem.SubtitleConfiguration> exclusion) {
      checkState(!buildCalled);
      return this;
    }

    @CanIgnoreReturnValue
    public Builder setSubtitleLayoutDefaults(
        List<String> layoutOptions, double referenceHeight, int bottomMargin) {
      checkState(!buildCalled);
      return this;
    }

    @CanIgnoreReturnValue
    public Builder setProxyUrl(String proxyUrl) {
      checkState(!buildCalled);
      return this;
    }

    public MpvPlayerConfig build() {
""",
        "MpvPlayerConfig.Builder subtitle/proxy options",
    )
    # --- MpvVideoEqualizer.fromSdrAdjustments: builds an equalizer from the
    # video-effect profile (MpvPlayerEffect).
    replace_once(
        media3
        / "libraries/mpvplayer/src/main/java/androidx/media3/mpvplayer/video/MpvVideoEqualizer.java",
        """  public static MpvVideoEqualizer create(
      double brightness,
      double contrast,
      double saturation,
      double gamma,
      double hue,
      double sharpness) {
    return new MpvVideoEqualizer(brightness, contrast, saturation, gamma, hue, sharpness);
  }
""",
        """  public static MpvVideoEqualizer create(
      double brightness,
      double contrast,
      double saturation,
      double gamma,
      double hue,
      double sharpness) {
    return new MpvVideoEqualizer(brightness, contrast, saturation, gamma, hue, sharpness);
  }

  public static MpvVideoEqualizer fromSdrAdjustments(
      double brightness,
      double contrast,
      double saturation,
      double gamma,
      double hue,
      double sharpness) {
    return create(brightness, contrast, saturation, gamma, hue, sharpness);
  }
""",
        "MpvVideoEqualizer.fromSdrAdjustments",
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
    # --- ExoPlayer sideloaded-subtitle APIs used by ExoPlayerEngine. Anchored
    # on the Dolby setters above so a re-run sees the full block (the setters
    # and these methods must stay adjacent for the idempotency check).
    replace_once(
        exo_player,
        """  default void setAudioPassthroughEnabled(boolean enabled) {}
""",
        """  default void setAudioPassthroughEnabled(boolean enabled) {}

  default MediaSource.SideloadedSubtitleSupport getSideloadedSubtitleSupport() {
    return MediaSource.SideloadedSubtitleSupport.UNAVAILABLE;
  }

  default boolean addSideloadedSubtitle(
      MediaItem.SubtitleConfiguration subtitle,
      boolean select,
      boolean autoselect,
      Consumer<TrackGroup> onCompleted) {
    return false;
  }

  default boolean addSideloadedSubtitle(
      MediaItem.SubtitleConfiguration subtitle,
      boolean select,
      Consumer<TrackGroup> onCompleted) {
    return false;
  }

  default void cancelPendingSideloadedSubtitleSelection() {}

  default boolean canAddSideloadedSubtitle() {
    return false;
  }
""",
        "ExoPlayer sideloaded subtitle APIs",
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
        libass_session = (
            media3_ass
            / "libraries/exoplayer_libass/src/main/java/androidx/media3/exoplayer/libass/LibassPlaybackSession.java"
        )
        replace_once(
            libass_session,
            "import androidx.media3.extractor.text.SubtitleParser;\n",
            "import androidx.media3.exoplayer.text.SubtitleTranscript;\n"
            "import androidx.media3.exoplayer.text.SubtitleTranscriptParserFactory;\n"
            "import androidx.media3.extractor.text.SubtitleParser;\n",
            "LibassPlaybackSession transcript imports",
        )
        replace_once(
            libass_session,
            """  /** Creates matching subtitle-parser and extractor factories for {@code mediaItem}. */
  public synchronized MediaComponents createMediaComponents(
      MediaItem mediaItem, ExtractorsFactory extractorsFactory) {
    checkOpenAndAvailable();
    LibassMediaState state = getOrCreate(mediaItem);
    SubtitleParser.Factory subtitleParserFactory = new LibassSubtitleParserFactory(state);
    return new MediaComponents(
        new LibassExtractorsFactory(extractorsFactory, state, subtitleParserFactory),
        subtitleParserFactory);
  }
""",
            """  /** Creates matching subtitle-parser and extractor factories for {@code mediaItem}. */
  public synchronized MediaComponents createMediaComponents(
      MediaItem mediaItem, ExtractorsFactory extractorsFactory) {
    checkOpenAndAvailable();
    LibassMediaState state = getOrCreate(mediaItem);
    SubtitleParser.Factory subtitleParserFactory = new LibassSubtitleParserFactory(state);
    return new MediaComponents(
        new LibassExtractorsFactory(extractorsFactory, state, subtitleParserFactory),
        subtitleParserFactory);
  }

  /** Creates matching factories for a subtitle transcript (FongMi extension shim). */
  public synchronized MediaComponents createMediaComponentsForSource(
      ExtractorsFactory extractorsFactory, SubtitleTranscript transcript) {
    return new MediaComponents(
        extractorsFactory, new SubtitleTranscriptParserFactory(transcript));
  }
""",
            "LibassPlaybackSession.createMediaComponentsForSource",
        )
        replace_once(
            libass_session,
            """    private MediaComponents(
        ExtractorsFactory extractorsFactory, SubtitleParser.Factory subtitleParserFactory) {
      this.extractorsFactory = extractorsFactory;
      this.subtitleParserFactory = subtitleParserFactory;
    }
""",
            """    private MediaComponents(
        ExtractorsFactory extractorsFactory, SubtitleParser.Factory subtitleParserFactory) {
      this.extractorsFactory = extractorsFactory;
      this.subtitleParserFactory = subtitleParserFactory;
    }

    public void replaceExternalSubtitle(MediaItem.SubtitleConfiguration subtitle) {}
""",
            "LibassPlaybackSession.MediaComponents.replaceExternalSubtitle",
        )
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
            "import androidx.media3.common.text.SubtitleContent;\n"
            "import androidx.media3.exoplayer.text.SubtitleTrackInfo;\n",
            "LibassSubtitleController subtitle imports",
        )
        replace_once(
            libass_controller,
            "import androidx.media3.exoplayer.trackselection.SecondaryTextTrackSelector;\n",
            "import androidx.media3.common.util.Consumer;\n"
            "import androidx.media3.exoplayer.trackselection.SecondaryTextTrackSelector;\n"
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

  @Nullable
  public SubtitleContent getSubtitleContent(
      TrackSelectionOverride selection, Object subtitleTranscriptSession) {
    return null;
  }
""",
            "LibassSubtitleController subtitle APIs",
        )


if __name__ == "__main__":
    main()
