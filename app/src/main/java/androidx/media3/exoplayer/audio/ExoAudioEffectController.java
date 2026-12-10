/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no ExoPlayer audio effect controller.
 * This keeps the audio effect code compiling; effects are never applied.
 */
package androidx.media3.exoplayer.audio;

import android.content.Context;
import androidx.media3.common.audio.AudioEffectParameters;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.AudioProcessor.AudioFormat;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import java.nio.ByteBuffer;

@UnstableApi
public final class ExoAudioEffectController {

  public ExoAudioEffectController(Context context) {
  }

  public AudioProcessor getProcessor() {
    return new PassthroughAudioProcessor();
  }

  public void release() {
  }

  public boolean apply(ExoPlayer player, AudioEffectParameters config) {
    return false;
  }

  private static final class PassthroughAudioProcessor extends BaseAudioProcessor {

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
}
