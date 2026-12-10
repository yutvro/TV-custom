/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no capturing audio processor. This keeps
 * the audio subtitle translation code compiling; capture is always
 * available but produces no audio.
 */
package androidx.media3.exoplayer.audio;

import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.AudioProcessor.AudioFormat;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.audio.PlaybackPcmCapture;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import java.nio.ByteBuffer;

@UnstableApi
public final class CapturingAudioProcessor extends BaseAudioProcessor {

  public CapturingAudioProcessor(AudioProcessor wrapped) {
  }

  public void bindToPlayer(ExoPlayer player) {
  }

  public PlaybackPcmCapture.Status getStatus() {
    return PlaybackPcmCapture.Status.AVAILABLE;
  }

  @Override
  protected AudioFormat onConfigure(AudioFormat inputAudioFormat) {
    return inputAudioFormat;
  }

  // 直通：把输入原样写到输出。之前这里是空实现，会把全部音频吃掉，
  // 导致 Exo 全程无声，且音频时钟不走、视频也不出帧（黑屏）。
  @Override
  public void queueInput(ByteBuffer inputBuffer) {
    int remaining = inputBuffer.remaining();
    if (remaining == 0) {
      return;
    }
    ByteBuffer outputBuffer = replaceOutputBuffer(remaining);
    outputBuffer.put(inputBuffer);
    outputBuffer.flip();
  }
}
