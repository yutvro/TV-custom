/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no audio clip reader. This keeps the
 * prefetched audio translation code compiling; no audio clip is ever
 * supported or exported.
 */
package androidx.media3.transformer;

import android.content.Context;
import androidx.media3.common.MediaItem;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.audio.TeeAudioProcessor;
import androidx.media3.exoplayer.source.MediaSource;
import java.io.File;
import java.util.function.Consumer;

@UnstableApi
public final class AudioClipReader {

  public AudioClipReader(
      Context context,
      MediaSource.Factory factory,
      int sampleRateHz,
      int bitrate,
      TrackSelectionOverride audioTrack) {
  }

  public static boolean supports(MediaItem item) {
    return false;
  }

  public void export(
      MediaItem item,
      long clipStartMs,
      long clipEndMs,
      Consumer<File> onExtracted,
      Consumer<Exception> onError) {
  }

  public void readPcm(
      MediaItem item,
      long clipStartMs,
      long clipEndMs,
      TeeAudioProcessor.AudioBufferSink windows,
      Runnable onComplete,
      Consumer<Exception> onError) {
  }

  public void close() {
  }
}
