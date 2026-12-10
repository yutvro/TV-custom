/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no HLS playback timeline. This keeps the
 * prefetched audio translation code compiling; HLS timelines are reported
 * as unavailable.
 */
package androidx.media3.exoplayer.hls;

import androidx.annotation.Nullable;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.exoplayer.source.MediaSource;
import java.util.function.Supplier;

@UnstableApi
public final class HlsPlaybackTimeline {

  public enum UpdateResult {
    INVALIDATED,
    UNAVAILABLE
  }

  public HlsPlaybackTimeline(Player player, MediaItem item) {
  }

  public static boolean canRead(@Nullable Player source, MediaItem item) {
    return false;
  }

  public UpdateResult update(Timeline timeline, long horizonUs) {
    return UpdateResult.UNAVAILABLE;
  }

  @Nullable
  public MediaSource.Factory createMediaSourceFactory(
      DataSource.Factory dataSource, Supplier<MediaSource.Factory> audioClipSourceFactory) {
    return null;
  }
}
