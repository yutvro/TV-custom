/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no track selection matcher. This keeps
 * the track lookup code compiling; no track is ever matched.
 */
package androidx.media3.common.util;

import androidx.annotation.Nullable;
import androidx.media3.common.Format;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.Tracks;
import java.util.function.Predicate;

@UnstableApi
public final class TrackSelectionMatcher {

  private TrackSelectionMatcher() {
  }

  @Nullable
  public static TrackSelectionOverride find(
      Tracks tracks,
      int type,
      int ordinal,
      @Nullable String label,
      @Nullable String language,
      @Nullable String mimeType,
      Predicate<Format> matcher) {
    return null;
  }
}
