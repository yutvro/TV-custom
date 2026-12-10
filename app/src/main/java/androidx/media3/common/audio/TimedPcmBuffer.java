/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no timed PCM buffer. This keeps the
 * audio subtitle translation code compiling; the buffer stays empty.
 */
package androidx.media3.common.audio;

import androidx.annotation.Nullable;
import androidx.media3.common.audio.AudioProcessor.AudioFormat;
import androidx.media3.common.util.UnstableApi;
import java.nio.ByteBuffer;
import java.util.function.LongConsumer;

@UnstableApi
public final class TimedPcmBuffer {

  public final Object token = new Object();

  public TimedPcmBuffer(Object owner) {
  }

  public void setInputListener(LongConsumer listener) {
  }

  public void clearInputListener(LongConsumer listener) {
  }

  public boolean hasOverflowed() {
    return false;
  }

  @Nullable
  public Chunk peek() {
    return null;
  }

  public void remove() {
  }

  public void offer(ByteBuffer data, int position, AudioFormat format, int flags) {
  }

  public record Chunk(long startUs, long endUs, byte[] pcm) {
  }
}
