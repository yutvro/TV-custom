/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no muxer exception. This keeps the speech
 * audio file writer compiling.
 */
package androidx.media3.muxer;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class MuxerException extends Exception {

  public MuxerException() {
    super();
  }

  public MuxerException(String message) {
    super(message);
  }

  public MuxerException(String message, Throwable cause) {
    super(message, cause);
  }

  public MuxerException(Throwable cause) {
    super(cause);
  }
}
