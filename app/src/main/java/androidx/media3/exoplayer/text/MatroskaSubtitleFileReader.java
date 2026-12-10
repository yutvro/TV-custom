/*
 * Compatibility shim for the current FongMi/TV source.
 *
 * The public Media3 checkout has no Matroska subtitle file reader. This
 * keeps the subtitle translation code compiling; embedded subtitles are
 * never read.
 */
package androidx.media3.exoplayer.text;

import android.net.Uri;
import androidx.media3.common.text.Cue;
import androidx.media3.common.text.SubtitleContent;
import androidx.media3.common.util.UnstableApi;
import java.io.IOException;
import java.util.List;

@UnstableApi
public final class MatroskaSubtitleFileReader {

  private MatroskaSubtitleFileReader() {
  }

  public interface PresentationConsumer {

    void accept(List<Cue> cues, long startUs, long endUs) throws IOException;
  }

  public static void readDvb(Uri uri, int trackNumber, PresentationConsumer consumer) throws IOException {
  }

  public static void readPgs(Uri uri, int trackNumber, PresentationConsumer consumer) throws IOException {
  }

  public static byte[] readAss(Uri uri, int trackNumber) throws IOException {
    return new byte[0];
  }

  public static SubtitleContent readText(Uri uri, int trackNumber, String mimeType) throws IOException {
    return new SubtitleContent(SubtitleContent.State.COMPLETE, List.of());
  }
}
