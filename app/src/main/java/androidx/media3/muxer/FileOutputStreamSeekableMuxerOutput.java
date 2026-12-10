/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no seekable muxer output. This keeps the
 * speech audio file writer compiling; output is discarded.
 */
package androidx.media3.muxer;

import androidx.media3.common.util.UnstableApi;
import java.io.OutputStream;

@UnstableApi
public final class FileOutputStreamSeekableMuxerOutput {

  private final OutputStream output;

  public FileOutputStreamSeekableMuxerOutput(OutputStream output) {
    this.output = output;
  }
}
