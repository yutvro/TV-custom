/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no video adjustment controller. This keeps
 * the video effect code compiling; adjustments are discarded.
 */
package androidx.media3.effect;

import androidx.media3.common.Effect;
import androidx.media3.common.util.UnstableApi;
import java.util.List;
import java.util.function.Consumer;

@UnstableApi
public final class VideoAdjustmentController {

  public VideoAdjustmentController(Consumer<List<Effect>> setVideoEffects) {
  }

  public void setAdjustment(VideoAdjustment adjustment, boolean playWhenReady) {
  }

  public void clear() {
  }
}
