/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no timeshift timeline. This keeps the
 * timeshift playback code compiling; all operations are no-ops.
 */
package androidx.media3.common;

import androidx.media3.common.SimpleBasePlayer.State;
import androidx.media3.common.util.Clock;
import androidx.media3.common.util.UnstableApi;

@UnstableApi
public final class TimeshiftTimeline {

  private final Clock clock;

  public TimeshiftTimeline(Clock clock) {
    this.clock = clock;
  }

  public void start(MediaItem mediaItem) {
  }

  public void clear() {
  }

  public boolean isReplaying() {
    return false;
  }

  public void onSourceRestart() {
  }

  public void onSourceResolved(long timeMs) {
  }

  public void updateWindow(long startMs, long endMs) {
  }

  public long getDurationMs() {
    return 0;
  }

  public long getPositionMs(Player player) {
    return 0;
  }

  public long getSeekTimeMs(long positionMs) {
    return positionMs;
  }

  public State projectState(Player player, State state) {
    return state;
  }
}
