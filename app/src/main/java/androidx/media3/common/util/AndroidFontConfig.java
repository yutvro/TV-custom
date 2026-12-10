/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no Android font config writer. This keeps
 * the external font code compiling; the native font config is not written.
 */
package androidx.media3.common.util;

import java.io.File;
import java.io.IOException;
import java.util.List;

@UnstableApi
public final class AndroidFontConfig {

  private AndroidFontConfig() {
  }

  public static File writeForNative(File configFile, File cacheDir, List<File> directories) throws IOException {
    return configFile;
  }
}
