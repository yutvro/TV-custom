/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no WebVTT writer. This keeps the
 * translated subtitle writer compiling; cues are discarded.
 */
package androidx.media3.common.text;

import androidx.media3.common.util.UnstableApi;
import java.io.IOException;
import java.io.Writer;

@UnstableApi
public final class WebvttWriter {

  public WebvttWriter(Writer output) {
  }

  public void writeCue(long startTimeUs, long endTimeUs, String text) throws IOException {
  }
}
