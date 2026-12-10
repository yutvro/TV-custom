/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no PCM capture source. This keeps the
 * audio subtitle translation code compiling; capture is always unavailable.
 */
package androidx.media3.common.audio;

import androidx.annotation.Nullable;
import androidx.media3.common.audio.AudioProcessor.AudioFormat;
import androidx.media3.common.util.UnstableApi;

@UnstableApi
public interface AudioPcmSource {

  boolean capture(@Nullable Object token);

  void drain(Runnable callback);

  @Nullable Stream stream();

  interface Stream {

    Object generation();

    TimedPcmBuffer queue();

    Object periodUid();

    AudioFormat format();
  }
}
