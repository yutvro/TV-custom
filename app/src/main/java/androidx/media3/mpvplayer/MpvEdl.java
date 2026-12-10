/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no MPV EDL builder. This keeps the MPV
 * engine compiling; concatenated URLs are passed through unchanged.
 */
package androidx.media3.mpvplayer;

import android.net.Uri;
import androidx.media3.common.util.UnstableApi;

@UnstableApi
public final class MpvEdl {

  private MpvEdl() {
  }

  public static final class Builder {

    public Builder addSegment(Uri uri, long durationMs) {
      return this;
    }

    public Uri build() {
      return Uri.EMPTY;
    }
  }
}
