/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no WAV muxer. This keeps the speech audio
 * file writer compiling; no audio is actually written.
 */
package androidx.media3.muxer;

import androidx.media3.common.Format;
import androidx.media3.common.util.UnstableApi;
import java.nio.ByteBuffer;

@UnstableApi
public final class WavMuxer implements AutoCloseable {

  public WavMuxer(FileOutputStreamSeekableMuxerOutput output) {
  }

  public int addTrack(Format format) throws MuxerException {
    return 0;
  }

  public void writeSampleData(int trackIndex, ByteBuffer byteBuffer, BufferInfo bufferInfo) throws MuxerException {
  }

  @Override
  public void close() throws MuxerException {
  }
}
