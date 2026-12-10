/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no preload audio track selection. This
 * keeps the ExoPlayer session code compiling; preloading uses a plain
 * track selector.
 */
package androidx.media3.exoplayer.trackselection;

import android.content.Context;
import androidx.media3.common.util.UnstableApi;

@UnstableApi
public final class PreloadAudioTrackSelection {

  public PreloadAudioTrackSelection() {
  }

  public DecodeTrackSelector createTrackSelector(Context context) {
    return new DecodeTrackSelector(context);
  }
}
