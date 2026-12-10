/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no buffered PCM capture source. This keeps
 * the audio subtitle translation code compiling; capture is always
 * unavailable.
 */
package androidx.media3.common.audio;

import androidx.annotation.Nullable;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.audio.CapturingAudioProcessor;

@UnstableApi
public final class BufferedPlaybackPcmCapture implements AudioPcmSource {

  public BufferedPlaybackPcmCapture(PlaybackPcmCapture source) {
  }

  public BufferedPlaybackPcmCapture(CapturingAudioProcessor source) {
  }

  @Override
  public boolean capture(@Nullable Object token) {
    return false;
  }

  @Override
  public void drain(Runnable callback) {
  }

  @Override
  @Nullable
  public Stream stream() {
    return null;
  }
}
