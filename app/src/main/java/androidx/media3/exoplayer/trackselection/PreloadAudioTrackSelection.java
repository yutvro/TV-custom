/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no preload audio track selection. This
 * keeps the ExoPlayer session code compiling; preloading uses a plain
 * track selector.
 */
package androidx.media3.exoplayer.trackselection;

import android.content.Context;
import androidx.annotation.Nullable;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Tracks;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.util.NullableType;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import com.google.common.base.Function;

@UnstableApi
public final class PreloadAudioTrackSelection {

  public PreloadAudioTrackSelection() {
  }

  public DecodeTrackSelector createTrackSelector(Context context) {
    return new DecodeTrackSelector(context);
  }

  public void set(
      MediaItem mediaItem,
      @Nullable Function<Tracks, @NullableType TrackSelectionOverride> preference) {
  }

  public void update(
      MediaItem mediaItem,
      @Nullable Function<Tracks, @NullableType TrackSelectionOverride> preference) {
  }

  public void clear() {
  }

  public void onTrackParametersRestored(ExoPlayer player) {
  }
}
