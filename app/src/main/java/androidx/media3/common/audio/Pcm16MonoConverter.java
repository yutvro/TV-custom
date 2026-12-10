/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no PCM16 mono converter. This keeps the
 * audio subtitle translation code compiling; encoding produces no output.
 */
package androidx.media3.common.audio;

import androidx.media3.common.audio.AudioProcessor.AudioFormat;
import androidx.media3.common.util.UnstableApi;

@UnstableApi
public final class Pcm16MonoConverter {

  public Pcm16MonoConverter(AudioFormat format, int sampleRateHz) {
  }

  public byte[] encode(byte[] pcm) {
    return new byte[0];
  }

  public byte[] finish() {
    return new byte[0];
  }
}
