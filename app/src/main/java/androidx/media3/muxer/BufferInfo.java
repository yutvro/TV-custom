/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no muxer buffer info. This keeps the
 * speech audio file writer compiling.
 */
package androidx.media3.muxer;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public final class BufferInfo {

  public final int offset;
  public final int size;
  public final long presentationTimeUs;
  public final int flags;

  public BufferInfo(int offset, int size, long presentationTimeUs) {
    this.offset = offset;
    this.size = size;
    this.presentationTimeUs = presentationTimeUs;
    this.flags = 0;
  }
}
