package com.fongmi.android.tv.download;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * 下载可行性判断（纯逻辑）。
 *
 * <p>只能在拿到解析后的最终直链之后调用（PlayerManager.onParseSuccess 之后），
 * 不要拿未解析的 episodeUrl 来判断——解析型源的 episodeUrl 本来就不是直链。</p>
 * <p>v1 只支持 MP4 等 progressive 直链和 HLS m3u8：</p>
 * <ul>
 *   <li>直播、DRM、非 http(s) 协议（thunder://、tvbus://、push:// 等）→ 不支持；</li>
 *   <li>DASH (.mpd) → v1 不支持；</li>
 *   <li>加密 HLS（EXT-X-KEY）→ Media3 下载器会尝试下载密钥，成败取决于密钥地址是否可达，失败时状态置 FAILED。</li>
 * </ul>
 */
public final class DownloadEligibility {

    public enum Result {
        SUPPORTED,
        EMPTY_URL,
        LIVE,
        DRM,
        UNSUPPORTED_SCHEME,
        UNSUPPORTED_FORMAT
    }

    private DownloadEligibility() {
    }

    public static Result check(@Nullable String url, @Nullable String format, boolean hasDrm, boolean isLive) {
        if (isLive) return Result.LIVE;
        if (hasDrm) return Result.DRM;
        if (TextUtils.isEmpty(url)) return Result.EMPTY_URL;
        String lower = url.toLowerCase();
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return Result.UNSUPPORTED_SCHEME;
        if (lower.contains(".m3u8")) return Result.SUPPORTED;
        String formatLower = format == null ? "" : format.toLowerCase();
        if (formatLower.contains("m3u8") || formatLower.contains("hls")) return Result.SUPPORTED;
        if (lower.contains(".mp4") || lower.contains(".mkv") || lower.contains(".mov") || lower.contains(".flv") || lower.contains(".ts") || lower.contains(".webm")) return Result.SUPPORTED;
        if (formatLower.contains("mp4") || formatLower.contains("matroska")) return Result.SUPPORTED;
        return Result.UNSUPPORTED_FORMAT;
    }

    public static boolean isHls(@Nullable String url, @Nullable String format) {
        if (url != null && url.toLowerCase().contains(".m3u8")) return true;
        return format != null && (format.toLowerCase().contains("m3u8") || format.toLowerCase().contains("hls"));
    }

    @NonNull
    public static String reasonKey(Result result) {
        switch (result) {
            case LIVE:
                return "live";
            case DRM:
                return "drm";
            case EMPTY_URL:
                return "empty";
            case UNSUPPORTED_SCHEME:
                return "scheme";
            case UNSUPPORTED_FORMAT:
            default:
                return "format";
        }
    }
}
