/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no track selection restorer. This keeps
 * the track restore code compiling; restore requests are no-ops.
 */
package androidx.media3.common.util;

import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

@UnstableApi
public final class TrackSelectionRestorer {

  public TrackSelectionRestorer() {
  }

  public void clear() {
  }

  public void restore(Player player, List<Selection> selections, Consumer<TrackSelectionOverride> restoreSecondary) {
  }

  public void cancel(int type, boolean secondary) {
  }

  public void onTracksChanged(Player player, Tracks tracks, Consumer<TrackSelectionOverride> restoreSecondary) {
  }

  public record Selection(
      int type,
      boolean secondary,
      boolean selected,
      Function<Tracks, TrackSelectionOverride> resolver) {
  }
}
