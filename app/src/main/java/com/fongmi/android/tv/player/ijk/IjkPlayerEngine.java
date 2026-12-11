package com.fongmi.android.tv.player.ijk;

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

import tv.danmaku.ijk.media.player.IjkMediaPlayer;

/**
 * IJK playback core: upstream bilibili/ijkplayer adapted to TV-custom's
 * {@link PlayerEngine} contract via {@link IjkSimplePlayer}. Java side only —
 * the native libraries ({@code libijkffmpeg.so}, {@code libijksdl.so},
 * {@code libijkplayer.so}) live in {@code app/src/main/jniLibs/<abi>/} and are
 * supplied separately.
 * <p>
 * No track model (IJK reports {@code Tracks.EMPTY}) and no subtitle rendering
 * in v1: every subtitle/track API returns the safe default (UNSUPPORTED /
 * EMPTY / no-op). DASH, DRM, offline and smb:// playback are forced back to
 * EXO by the factory.
 */
@UnstableApi
public class IjkPlayerEngine implements PlayerEngine {

    private static volatile Boolean available;
    private final IjkSimplePlayer player;

    public IjkPlayerEngine(Player.Listener listener) {
        this.player = new IjkSimplePlayer();
        this.player.addListener(listener);
    }

    /**
     * True only when the IJK native libraries load. Returns false — never
     * throws — when the {@code .so} files are absent, so the factory and the
     * engine dialog can hide/fall back from IJK gracefully.
     */
    public static boolean isAvailable() {
        Boolean cached = available;
        if (cached != null) return cached;
        boolean result;
        try {
            IjkMediaPlayer.loadLibrariesOnce(null);
            result = true;
        } catch (Throwable e) {
            result = false;
        }
        available = result;
        return result;
    }

    @Override
    public Type getType() {
        return Type.IJK;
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
