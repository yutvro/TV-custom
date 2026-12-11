package com.fongmi.android.tv.player.system;

import androidx.annotation.Nullable;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.text.CueGroup;
import androidx.media3.common.text.SubtitleOffsets;
import androidx.media3.common.util.Consumer;
import androidx.media3.common.util.NullableType;
import androidx.media3.common.util.UnstableApi;

import com.fongmi.android.tv.bean.Sub;
import com.fongmi.android.tv.player.engine.PlayerEngine;
import com.fongmi.android.tv.player.media.MediaItemFactory;
import com.fongmi.android.tv.player.media.PlaySpec;

/**
 * System playback core: the framework {@link android.media.MediaPlayer} adapted
 * to TV-custom's {@link PlayerEngine} contract via {@link SystemSimplePlayer}.
 * <p>
 * No native libraries, no track/subtitle model: every subtitle/track API
 * returns the safe default (UNSUPPORTED / EMPTY / no-op). DASH, DRM, offline
 * and smb:// playback are forced back to EXO by the factory.
 */
@UnstableApi
public class SystemPlayerEngine implements PlayerEngine {

    private final SystemSimplePlayer player;

    public SystemPlayerEngine(Player.Listener listener) {
        this.player = new SystemSimplePlayer();
        this.player.addListener(listener);
    }

    /** Framework MediaPlayer is always present; the System core never needs a native check. */
    public static boolean isAvailable() {
        return true;
    }

    @Override
    public Type getType() {
        return Type.SYSTEM;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public int getAudioChannelCount() {
        return Format.NO_VALUE;
    }

    @Override
    public void release() {
        player.release();
    }

    @Override
    public boolean setMediaItem(PlaySpec spec, long startPositionMs) {
        player.setMediaItem(MediaItemFactory.from(spec), startPositionMs);
        return true;
    }

    @Override
    public void stop() {
        player.stop();
    }

    @Override
    public SubtitleOffsets getSubtitleOffsets() {
        return SubtitleOffsets.ZERO;
    }

    @Override
    public void setSubtitleOffsets(SubtitleOffsets offsets) {
    }

    @Override
    public boolean supportsSubtitleOffsets() {
        return false;
    }

    @Override
    public void setSecondarySubtitleSelection(@Nullable TrackSelectionOverride selection) {
    }

    @Override
    public void restoreSecondarySubtitleSelection(@Nullable TrackSelectionOverride selection) {
    }

    @Override
    public Runnable observeSubtitleText(TrackSelectionOverride selection, Consumer<String> listener) {
        return () -> {
        };
    }

    @Override
    public Runnable observeBitmapSubtitleOutput(TrackSelectionOverride selection, Consumer<CueGroup> listener) {
        return () -> {
        };
    }

    @Override
    public boolean addTranslatedSubtitle(MediaItem.SubtitleConfiguration subtitle, Consumer<@NullableType TrackSelectionOverride> onCompleted) {
        return false;
    }

    @Override
    public SubtitleAddition addSubtitle(Sub sub, Consumer<Boolean> onCompleted) {
        return SubtitleAddition.REJECTED;
    }

    @Override
    public String getErrorMessage(PlaybackException e) {
        String message = e == null ? null : e.getMessage();
        return message == null || message.isEmpty() ? "Playback error" : message;
    }

    @Override
    public ErrorAction handleError(PlaybackException e) {
        return ErrorAction.FATAL;
    }
}
