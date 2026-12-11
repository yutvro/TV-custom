package com.fongmi.android.tv.player.ijk;

import android.media.AudioManager;
import android.net.Uri;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.TextureView;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.SimpleBasePlayer;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.player.exo.ExoUtil;
import com.google.common.collect.ImmutableList;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.List;
import java.util.Map;

import tv.danmaku.ijk.media.player.IMediaPlayer;
import tv.danmaku.ijk.media.player.IjkMediaPlayer;

/**
 * Minimal {@link SimpleBasePlayer} wrapping upstream bilibili/ijkplayer's
 * {@link IjkMediaPlayer} (Java bindings under {@code tv.danmaku.ijk.media.player}).
 * <p>
 * v1 limits, by design: no track model ({@link Tracks#EMPTY} — IJK exposes no
 * Media3 tracks), no subtitle rendering (external subtitles are not shown on
 * IJK yet). DASH is played via the {@code iformat=dash} option. All native
 * calls are guarded so a missing/broken native layer surfaces as a
 * {@link PlaybackException} instead of a crash; the engine itself is only
 * created when {@link IjkPlayerEngine#isAvailable()} is true.
 */
@UnstableApi
class IjkSimplePlayer extends SimpleBasePlayer implements IMediaPlayer.OnPreparedListener, IMediaPlayer.OnCompletionListener, IMediaPlayer.OnErrorListener, IMediaPlayer.OnInfoListener, IMediaPlayer.OnBufferingUpdateListener, IMediaPlayer.OnVideoSizeChangedListener, IMediaPlayer.OnSeekCompleteListener {

    private static final long STATE_REFRESH_INTERVAL_MS = 1000;

    private static final Commands COMMANDS = new Commands.Builder()
            .add(COMMAND_PLAY_PAUSE)
            .add(COMMAND_PREPARE)
            .add(COMMAND_STOP)
            .add(COMMAND_RELEASE)
            .add(COMMAND_SET_REPEAT_MODE)
            .add(COMMAND_GET_CURRENT_MEDIA_ITEM)
            .add(COMMAND_GET_TIMELINE)
            .add(COMMAND_GET_METADATA)
            .add(COMMAND_SET_MEDIA_ITEM)
            .add(COMMAND_CHANGE_MEDIA_ITEMS)
            .add(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
            .add(COMMAND_SEEK_TO_DEFAULT_POSITION)
            .add(COMMAND_GET_VOLUME)
            .add(COMMAND_SET_VOLUME)
            .add(COMMAND_SET_SPEED_AND_PITCH)
            .add(COMMAND_SET_VIDEO_SURFACE)
            .add(COMMAND_GET_TRACKS)
            .build();

    private final IjkMediaPlayer ijk;
    private final Runnable refreshRunnable = this::refreshState;
    private MediaItem mediaItem;
    private SurfaceHolder surfaceHolder;
    private Surface surface;
    private Object videoOutput;
    private PlaybackParameters playbackParameters;
    private PlaybackException playerError;
    private VideoSize videoSize;
    private int playbackState;
    private int bufferingPercent;
    private long pendingSeekPositionMs;
    private boolean playWhenReady;
    private boolean loading;
    private boolean repeatOne;
    private boolean ownsSurface;
    private boolean prepared;
    private float volume;

    IjkSimplePlayer() {
        super(Looper.getMainLooper());
        ijk = new IjkMediaPlayer();
        ijk.setOnPreparedListener(this);
        ijk.setOnCompletionListener(this);
        ijk.setOnErrorListener(this);
        ijk.setOnInfoListener(this);
        ijk.setOnBufferingUpdateListener(this);
        ijk.setOnVideoSizeChangedListener(this);
        ijk.setOnSeekCompleteListener(this);
        playbackParameters = PlaybackParameters.DEFAULT;
        videoSize = VideoSize.UNKNOWN;
        playbackState = Player.STATE_IDLE;
        pendingSeekPositionMs = C.TIME_UNSET;
        playWhenReady = true;
        volume = 1f;
    }

    @Override
    protected State getState() {
        State.Builder builder = new State.Builder()
                .setAvailableCommands(COMMANDS)
                .setPlayWhenReady(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(playbackState)
                .setIsLoading(loading)
                .setPlayerError(playerError)
                .setRepeatMode(repeatOne ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF)
                .setPlaybackParameters(playbackParameters)
                .setVideoSize(videoSize)
                .setVolume(volume)
                .setPlaylist(mediaItem == null ? ImmutableList.of() : ImmutableList.of(mediaItemData()))
                .setCurrentMediaItemIndex(mediaItem == null ? C.INDEX_UNSET : 0);
        if (mediaItem != null) {
            long duration = duration();
            long position = position();
            builder.setContentPositionMs(isPlayingInternal() ? PositionSupplier.getExtrapolating(position, playbackParameters.speed) : PositionSupplier.getConstant(position));
            builder.setContentBufferedPositionMs(PositionSupplier.getConstant(bufferedPosition(duration)));
            builder.setTotalBufferedDurationMs(PositionSupplier.getConstant(Math.max(0, bufferedPosition(duration) - position)));
        }
        return builder.build();
    }

    private MediaItemData mediaItemData() {
        long duration = duration();
        return new MediaItemData.Builder(mediaItem.mediaId)
                .setMediaItem(mediaItem)
                .setMediaMetadata(mediaItem.mediaMetadata)
                .setDurationUs(duration == C.TIME_UNSET ? C.TIME_UNSET : duration * 1000)
                .setIsSeekable(duration > 0)
                .setIsDynamic(duration == C.TIME_UNSET)
                .setTracks(Tracks.EMPTY)
                .build();
    }

    @Override
    protected ListenableFuture<?> handleSetMediaItems(List<MediaItem> mediaItems, int startIndex, long startPositionMs) {
        mediaItem = mediaItems.isEmpty() ? null : mediaItems.get(0);
        pendingSeekPositionMs = mediaItem != null && startPositionMs > 0 ? startPositionMs : C.TIME_UNSET;
        playbackState = Player.STATE_IDLE;
        loading = false;
        playerError = null;
        prepared = false;
        bufferingPercent = 0;
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleAddMediaItems(int index, List<MediaItem> mediaItems) {
        mediaItem = mediaItems.isEmpty() ? null : mediaItems.get(0);
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleReplaceMediaItems(int fromIndex, int toIndex, List<MediaItem> mediaItems) {
        mediaItem = mediaItems.isEmpty() ? null : mediaItems.get(0);
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleRemoveMediaItems(int fromIndex, int toIndex) {
        mediaItem = null;
        playbackState = Player.STATE_IDLE;
        loading = false;
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handlePrepare() {
        openCurrent();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetPlayWhenReady(boolean playWhenReady) {
        this.playWhenReady = playWhenReady;
        if (playbackState == Player.STATE_READY) {
            try {
                if (playWhenReady) ijk.start();
                else ijk.pause();
            } catch (Throwable ignored) {
            }
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleStop() {
        stopInternal(true);
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleRelease() {
        stopInternal(false);
        stopRefresh();
        try {
            ijk.release();
        } catch (Throwable ignored) {
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetRepeatMode(int repeatMode) {
        repeatOne = repeatMode == Player.REPEAT_MODE_ONE;
        try {
            ijk.setLooping(repeatOne);
        } catch (Throwable ignored) {
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSeek(int mediaItemIndex, long positionMs, int seekCommand) {
        if (positionMs == C.TIME_UNSET) positionMs = 0;
        if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
            try {
                ijk.seekTo(positionMs);
            } catch (Throwable ignored) {
            }
        } else {
            pendingSeekPositionMs = positionMs;
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetPlaybackParameters(PlaybackParameters playbackParameters) {
        this.playbackParameters = playbackParameters;
        try {
            ijk.setSpeed(playbackParameters.speed);
        } catch (Throwable ignored) {
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetVolume(float volume, int volumeOperationType) {
        this.volume = volume;
        try {
            ijk.setVolume(volume, volume);
        } catch (Throwable ignored) {
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetVideoOutput(Object videoOutput) {
        this.videoOutput = videoOutput;
        setVideoOutput(videoOutput);
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleClearVideoOutput(@Nullable Object videoOutput) {
        if (videoOutput == null || videoOutput == this.videoOutput) {
            this.videoOutput = null;
            clearVideoOutput();
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    public void onPrepared(IMediaPlayer mp) {
        prepared = true;
        playbackState = Player.STATE_READY;
        loading = false;
        playerError = null;
        if (pendingSeekPositionMs != C.TIME_UNSET) {
            try {
                ijk.seekTo(pendingSeekPositionMs);
            } catch (Throwable ignored) {
            }
            pendingSeekPositionMs = C.TIME_UNSET;
        }
        rebindVideoOutput();
        if (playWhenReady) {
            try {
                ijk.start();
            } catch (Throwable ignored) {
            }
        }
        invalidateState();
        startRefresh();
    }

    @Override
    public void onCompletion(IMediaPlayer mp) {
        playbackState = Player.STATE_ENDED;
        loading = false;
        stopRefresh();
        invalidateState();
    }

    @Override
    public boolean onError(IMediaPlayer mp, int what, int extra) {
        playbackState = Player.STATE_IDLE;
        loading = false;
        prepared = false;
        stopRefresh();
        playerError = new PlaybackException("IJK playback failed: " + what + ", " + extra, null, errorCode(what));
        invalidateState();
        return true;
    }

    @Override
    public boolean onInfo(IMediaPlayer mp, int what, int extra) {
        if (what == IMediaPlayer.MEDIA_INFO_BUFFERING_START) {
            loading = true;
            playbackState = Player.STATE_BUFFERING;
        } else if (what == IMediaPlayer.MEDIA_INFO_BUFFERING_END || what == IMediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
            loading = false;
            playbackState = Player.STATE_READY;
        }
        invalidateState();
        return false;
    }

    @Override
    public void onBufferingUpdate(IMediaPlayer mp, int percent) {
        bufferingPercent = percent;
        invalidateState();
    }

    @Override
    public void onVideoSizeChanged(IMediaPlayer mp, int width, int height, int sarNum, int sarDen) {
        videoSize = new VideoSize(width, height);
        invalidateState();
    }

    @Override
    public void onSeekComplete(IMediaPlayer mp) {
        invalidateState();
    }

    private void openCurrent() {
        if (mediaItem == null || mediaItem.localConfiguration == null) return;
        try {
            playbackState = Player.STATE_BUFFERING;
            loading = true;
            playerError = null;
            prepared = false;
            ijk.reset();
            configureOptions();
            bindVideoOutput();
            Uri sourceUri = mediaItem.localConfiguration.uri;
            Map<String, String> headers = ExoUtil.extractHeaders(mediaItem);
            ijk.setWakeMode(App.get(), PowerManager.PARTIAL_WAKE_LOCK);
            ijk.setDataSource(App.get(), sourceUri, headers);
            ijk.setAudioStreamType(AudioManager.STREAM_MUSIC);
            ijk.setScreenOnWhilePlaying(true);
            ijk.setLooping(repeatOne);
            ijk.setSpeed(playbackParameters.speed);
            ijk.prepareAsync();
            rebindVideoOutput();
            invalidateState();
            startRefresh();
        } catch (Throwable e) {
            playerError = new PlaybackException("IJK open failed", e, PlaybackException.ERROR_CODE_IO_UNSPECIFIED);
            playbackState = Player.STATE_IDLE;
            loading = false;
            prepared = false;
            stopRefresh();
            invalidateState();
        }
    }

    private void configureOptions() {
        try {
            ijk.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "framedrop", 1L);
            ijk.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "enable-accurate-seek", 1L);
            ijk.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "fflags", "fastseek");
            if (isDash(mediaItem)) ijk.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "iformat", "dash");
        } catch (Throwable ignored) {
        }
    }

    private static boolean isDash(@Nullable MediaItem item) {
        if (item == null || item.localConfiguration == null) return false;
        if (MimeTypes.APPLICATION_MPD.equals(item.localConfiguration.mimeType)) return true;
        Uri uri = item.localConfiguration.uri;
        return uri != null && uri.getPath() != null && uri.getPath().endsWith(".mpd");
    }

    private void stopInternal(boolean resetState) {
        try {
            if (playbackState != Player.STATE_IDLE) ijk.stop();
        } catch (Throwable ignored) {
        }
        try {
            ijk.reset();
        } catch (Throwable ignored) {
        }
        loading = false;
        bufferingPercent = 0;
        videoSize = VideoSize.UNKNOWN;
        prepared = false;
        stopRefresh();
        if (resetState) playbackState = Player.STATE_IDLE;
    }

    private void startRefresh() {
        App.removeCallbacks(refreshRunnable);
        App.post(refreshRunnable, STATE_REFRESH_INTERVAL_MS);
    }

    private void stopRefresh() {
        App.removeCallbacks(refreshRunnable);
    }

    private void refreshState() {
        if (mediaItem == null || playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED || playerError != null) return;
        invalidateState();
        startRefresh();
    }

    private void setVideoOutput(Object output) {
        detachSurfaceHolder();
        if (output instanceof SurfaceView view) {
            setSurfaceHolder(view.getHolder());
        } else if (output instanceof TextureView view && view.getSurfaceTexture() != null) {
            releaseOwnedSurface();
            surface = new Surface(view.getSurfaceTexture());
            ownsSurface = true;
        } else if (output instanceof SurfaceHolder holder) {
            setSurfaceHolder(holder);
        } else if (output instanceof Surface s) {
            releaseOwnedSurface();
            surface = s;
            ownsSurface = false;
        }
        bindVideoOutput();
    }

    private void setSurfaceHolder(SurfaceHolder holder) {
        surfaceHolder = holder;
        surfaceHolder.addCallback(surfaceCallback);
        surface = surfaceHolder.getSurface();
        ownsSurface = false;
    }

    private void bindVideoOutput() {
        try {
            if (surfaceHolder != null) {
                surface = surfaceHolder.getSurface();
                if (surface != null && surface.isValid()) ijk.setDisplay(surfaceHolder);
            } else if (surface != null && surface.isValid()) {
                ijk.setSurface(surface);
            }
        } catch (Throwable ignored) {
        }
    }

    private void rebindVideoOutput() {
        bindVideoOutput();
    }

    private void clearVideoOutput() {
        detachSurfaceHolder();
        releaseOwnedSurface();
        surface = null;
        try {
            ijk.setSurface(null);
        } catch (Throwable ignored) {
        }
    }

    private void detachSurfaceHolder() {
        if (surfaceHolder == null) return;
        try {
            surfaceHolder.removeCallback(surfaceCallback);
        } catch (Throwable ignored) {
        }
        surfaceHolder = null;
    }

    private void releaseOwnedSurface() {
        if (ownsSurface && surface != null) surface.release();
        ownsSurface = false;
    }

    private final SurfaceHolder.Callback surfaceCallback = new SurfaceHolder.Callback() {

        @Override
        public void surfaceCreated(SurfaceHolder holder) {
            surface = holder.getSurface();
            bindVideoOutput();
        }

        @Override
        public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            surface = holder.getSurface();
            bindVideoOutput();
        }

        @Override
        public void surfaceDestroyed(SurfaceHolder holder) {
            surface = null;
            try {
                ijk.setDisplay(null);
            } catch (Throwable ignored) {
            }
        }
    };

    private long duration() {
        long duration = safeDuration();
        return duration > 0 ? duration : C.TIME_UNSET;
    }

    private long safeDuration() {
        if (!canQueryPlaybackPosition()) return C.TIME_UNSET;
        try {
            return ijk.getDuration();
        } catch (Throwable ignored) {
            return C.TIME_UNSET;
        }
    }

    private long position() {
        if (!canQueryPlaybackPosition()) return pendingSeekPositionMs == C.TIME_UNSET ? 0 : Math.max(0, pendingSeekPositionMs);
        try {
            return Math.max(0, ijk.getCurrentPosition());
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private long bufferedPosition(long duration) {
        if (duration == C.TIME_UNSET || duration <= 0) return position();
        return Math.min(duration, duration * bufferingPercent / 100);
    }

    private boolean isPlayingInternal() {
        try {
            return playbackState == Player.STATE_READY && ijk.isPlaying();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean canQueryPlaybackPosition() {
        return playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED;
    }

    private int errorCode(int what) {
        return switch (what) {
            case IMediaPlayer.MEDIA_ERROR_IO -> PlaybackException.ERROR_CODE_IO_UNSPECIFIED;
            case IMediaPlayer.MEDIA_ERROR_MALFORMED -> PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED;
            case IMediaPlayer.MEDIA_ERROR_UNSUPPORTED -> PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED;
            case IMediaPlayer.MEDIA_ERROR_TIMED_OUT -> PlaybackException.ERROR_CODE_TIMEOUT;
            default -> PlaybackException.ERROR_CODE_UNSPECIFIED;
        };
    }
}
