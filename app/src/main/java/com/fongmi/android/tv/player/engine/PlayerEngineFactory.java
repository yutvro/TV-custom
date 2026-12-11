package com.fongmi.android.tv.player.engine;

import static com.fongmi.android.tv.player.engine.PlayerEngine.Type.EXO;
import static com.fongmi.android.tv.player.engine.PlayerEngine.Type.IJK;
import static com.fongmi.android.tv.player.engine.PlayerEngine.Type.MPV;
import static com.fongmi.android.tv.player.engine.PlayerEngine.Type.SYSTEM;

import androidx.media3.common.Player;
import androidx.media3.exoplayer.hls.CmgConfiguration;
import androidx.media3.mpvplayer.MpvPlayer;

import com.fongmi.android.tv.player.exo.ExoPlayerEngine;
import com.fongmi.android.tv.player.ijk.IjkPlayerEngine;
import com.fongmi.android.tv.player.media.MediaItemFactory;
import com.fongmi.android.tv.player.media.PlaySpec;
import com.fongmi.android.tv.player.mpv.MpvPlayerEngine;
import com.fongmi.android.tv.player.system.SystemPlayerEngine;
import com.fongmi.android.tv.setting.PlayerSetting;
import com.github.catvod.utils.UriUtil;

public final class PlayerEngineFactory {

    public static PlayerEngine create(Player.Listener listener) {
        return create(resolve(), listener);
    }

    public static PlayerEngine create(PlaySpec spec, Player.Listener listener) {
        return create(resolve(spec), listener);
    }

    public static PlayerEngine create(PlayerEngine.Type type, Player.Listener listener) {
        return switch (type) {
            case EXO -> new ExoPlayerEngine(listener);
            case MPV -> new MpvPlayerEngine(listener);
            case SYSTEM -> new SystemPlayerEngine(listener);
            case IJK -> new IjkPlayerEngine(listener);
        };
    }

    public static boolean matches(PlayerEngine engine, PlaySpec spec) {
        return engine != null && engine.getType() == resolve(spec) && !engine.needsRebuild();
    }

    public static boolean canPreload(PlayerEngine engine, PlaySpec spec) {
        return !isCmg(spec) && engine.getType() == resolve(spec) && engine.canReuseForPreload();
    }

    private static PlayerEngine.Type resolve(PlaySpec spec) {
        return requiresExo(spec) ? EXO : resolve();
    }

    private static PlayerEngine.Type resolve() {
        if (PlayerSetting.isSystem()) return SYSTEM;
        if (isMpvReady()) return MPV;
        if (isIjkReady()) return IJK;
        return EXO;
    }

    static boolean requiresExo(PlaySpec spec) {
        // 离线播放强制 Exo：MPV 读不了 Media3 的 SimpleCache，不切引擎会重新联网拉流。
        // 只针对本次带 offline 标记的播放，不改 PlayerSetting 里的全局默认引擎。
        // SYSTEM / IJK 同样读不了缓存、播不了 DRM 和 smb，DRM 只有在 MPV 能处理时才不强制 Exo。
        return spec.isOffline() || isCmg(spec) || "smb".equals(UriUtil.scheme(spec.getUrl())) || (spec.getDrm() != null && !(PlayerSetting.isMpv() && MpvPlayer.supportsDrm(MediaItemFactory.from(spec))));
    }

    private static boolean isCmg(PlaySpec spec) {
        return CmgConfiguration.fromMediaUri(spec.getUri()) != null;
    }

    private static boolean isMpvReady() {
        return PlayerSetting.isMpv() && MpvPlayerEngine.isAvailable();
    }

    private static boolean isIjkReady() {
        return PlayerSetting.isIjk() && IjkPlayerEngine.isAvailable();
    }
}
