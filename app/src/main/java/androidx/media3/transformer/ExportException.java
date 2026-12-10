/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no transformer export exception. This
 * keeps the prefetched audio translation code compiling.
 */
package androidx.media3.transformer;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class ExportException extends Exception {

  public ExportException() {
    super();
  }

  public ExportException(String message) {
    super(message);
  }

  public ExportException(String message, Throwable cause) {
    super(message, cause);
  }

  public String getErrorCodeName() {
    return "";
  }
}
