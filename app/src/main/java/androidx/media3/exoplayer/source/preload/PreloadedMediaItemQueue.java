/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no preloaded media item queue. This keeps
 * the ExoPlayer engine compiling; preloading is reported as unavailable.
 */
package androidx.media3.exoplayer.source.preload;

import androidx.annotation.Nullable;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.EndTrimMediaSource;
import androidx.media3.exoplayer.source.MediaSource;

@UnstableApi
public final class PreloadedMediaItemQueue {

  public PreloadedMediaItemQueue(ExoPlayer player) {
  }

  public void setEndTrimDurationMs(long endingMs) {
  }

  public void expect(MediaItem item) {
  }

  public boolean isExpected(MediaItem item) {
    return false;
  }

  public void enqueue(MediaItem item, MediaSource source, long startPositionMs, long endingMs) {
  }

  public boolean seekToNext() {
    return false;
  }

  public boolean setDefaultPositionMs(long positionMs) {
    return false;
  }

  @Nullable
  public EndTrimMediaSource consume(MediaItem item) {
    return null;
  }

  public void clear() {
  }
}
