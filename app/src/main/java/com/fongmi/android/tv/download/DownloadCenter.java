package com.fongmi.android.tv.download;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;
import android.text.TextUtils;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.offline.DownloadManager;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Download;
import com.fongmi.android.tv.bean.Episode;
import com.fongmi.android.tv.bean.History;
import com.fongmi.android.tv.setting.DownloadSetting;
import com.fongmi.android.tv.utils.Notify;
import com.github.catvod.utils.Task;
import com.google.gson.reflect.TypeToken;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.HttpUrl;

/**
 * 离线下载静态门面，供 UI / 路由层调用。
 *
 * <p>两份状态：Room 的 {@link Download} 表是 UI 看到的记录；Media3 自己的下载索引库是真正执行
 * 下载的状态。两者靠 {@link ProgressListener} 单向同步（Media3 -&gt; Room），删除、暂停、继续
 * 一律先走 Media3 再改 Room。</p>
 *
 * <p>注意：Room 的 {@link Download} 状态常量和 Media3
 * {@code androidx.media3.exoplayer.offline.Download} 的状态常量名字有重合但值不同
 *（例如 Room DOWNLOADING=1，Media3 DOWNLOADING=2），ProgressListener 里一律用 Media3 的
 * 全限定常量，不要混用。</p>
 */
@OptIn(markerClass = UnstableApi.class)
public final class DownloadCenter {

    /** 暂停用的 stopReason，和 OfflineDownloadManager.STOP_REASON_PAUSED 同值。 */
    public static final int STOP_REASON_PAUSED = 1;

    /**
     * resolvedUrl -&gt; 请求头的运行期表。Media3 的 DownloadRequest 不带 headers，
     * 下载请求真正发出去时由 {@link OfflineDownloadManager} 的 OkHttp 拦截器按 URL 查这张表补头。
     * 持久化在 {@link Download#headersJson}；App 重启后由 {@link #ensureHeadersRestored()} 从 Room 恢复。
     */
    private static final ConcurrentHashMap<String, Map<String, String>> HEADERS = new ConcurrentHashMap<>();
    private static final AtomicBoolean HEADERS_RESTORED = new AtomicBoolean(false);

    private DownloadCenter() {
    }

    public static Download find(String historyKey, String episodeUrl) {
        return Download.find(historyKey, episodeUrl);
    }

    public static Download findDone(String historyKey, String episodeUrl) {
        return Download.findDone(historyKey, episodeUrl);
    }

    public static boolean isDownloaded(String historyKey, String episodeUrl) {
        return Download.isDownloaded(historyKey, episodeUrl);
    }

    public static boolean isDownloading(String historyKey, String episodeUrl) {
        Download item = find(historyKey, episodeUrl);
        if (item == null) return false;
        if (item.isActive()) return true;
        // Room 可能滞后（listener 还没同步），再以 Media3 索引为准兜底。
        androidx.media3.exoplayer.offline.Download media3 = OfflineDownloadManager.getDownload(item.getId());
        return media3 != null && (media3.state == androidx.media3.exoplayer.offline.Download.STATE_QUEUED
                || media3.state == androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING);
    }

    public static DownloadEligibility.Result canDownload(String resolvedUrl, String format, boolean hasDrm, boolean isLive) {
        return DownloadEligibility.check(resolvedUrl, format, hasDrm, isLive);
    }

    public static String downloadId(String historyKey, String episodeUrl) {
        return Download.downloadId(historyKey, episodeUrl);
    }

    public static List<Download> getAll() {
        return Download.getAll();
    }

    /**
     * 入队下载。调用方必须是解析成功后的 VOD（非直播、非 DRM）——本方法签名里没有 hasDrm / isLive，
     * 这里只能对 resolvedUrl 和 format 做校验，直播 / DRM 由路由层在调本方法前拦住。
     */
    public static void enqueue(Context context, History history, Episode episode, String resolvedUrl, Map<String, String> headers, String format) {
        if (history == null || episode == null) return;
        DownloadEligibility.Result result = canDownload(resolvedUrl, format, false, false);
        if (result != DownloadEligibility.Result.SUPPORTED) {
            Notify.show(unsupportedString(result));
            return;
        }
        String historyKey = history.getKey();
        String episodeUrl = episode.getUrl();
        Download existing = find(historyKey, episodeUrl);
        if (existing != null && existing.isDone()) {
            Notify.show(R.string.download_exists);
            return;
        }
        if (isDownloading(historyKey, episodeUrl)) return;
        if (DownloadSetting.isWifiOnly() && !isWifiConnected(context)) {
            Notify.show(R.string.download_wifi_only);
            return;
        }
        Download item = existing != null ? existing : new Download();
        item.setId(downloadId(historyKey, episodeUrl));
        item.setHistoryKey(historyKey);
        item.setVodName(history.getVodName());
        item.setEpisodeName(episode.getName());
        item.setEpisodeUrl(episodeUrl);
        item.setResolvedUrl(resolvedUrl);
        item.setHeadersJson(headers == null || headers.isEmpty() ? "" : App.gson().toJson(headers));
        item.setLocalPath("");
        item.setTotalBytes(-1);
        item.setDownloadedBytes(0);
        item.setStatus(Download.QUEUED);
        item.setCreateTime(System.currentTimeMillis());
        item.saveAsync();
        OfflineDownloadManager.enqueue(item);
        Notify.show(R.string.download_add);
    }

    /** 暂停：Media3 侧 stopReason 置 1，同时把 Room 行乐观地置 PAUSED（listener 随后会再同步一次）。 */
    public static void pause(String downloadId) {
        if (TextUtils.isEmpty(downloadId)) return;
        OfflineDownloadManager.pause(downloadId);
        Task.executeSerial(() -> {
            Download item = Download.find(downloadId);
            if (item != null && item.isActive()) {
                item.setStatus(Download.PAUSED);
                item.save();
            }
        });
    }

    /**
     * 继续：PAUSED 的清 stopReason 从断点恢复；FAILED / CANCELLED 是终态，清 stopReason 没用，
     * 改走重新入队（Media3 会按缓存里的断点续传）。
     */
    public static void resume(String downloadId) {
        if (TextUtils.isEmpty(downloadId)) return;
        Download item = Download.find(downloadId);
        if (item == null) return;
        if (item.isFailed() || item.getStatus() == Download.CANCELLED) {
            item.setStatus(Download.QUEUED);
            item.setDownloadedBytes(0);
            item.setTotalBytes(-1);
            item.setCreateTime(System.currentTimeMillis());
            item.saveAsync();
            OfflineDownloadManager.enqueue(item);
            return;
        }
        if (item.isDone()) return;
        OfflineDownloadManager.resume(downloadId);
        Task.executeSerial(() -> {
            Download row = Download.find(downloadId);
            if (row != null && row.isPaused()) {
                row.setStatus(Download.QUEUED);
                row.save();
            }
        });
    }

    /**
     * 删除下载。默认（isAutoCleanup 开）从 Media3 移除（删缓存）并删 Room 行；
     * isAutoCleanup 关时只删 Room 行、保留 Media3 索引和已缓存的数据（之后重新入队可直接复用缓存），
     * 这是因为 Media3 的 removeDownload 删缓存是整体行为、没有“只删索引不删缓存”的接口。
     */
    public static void remove(String downloadId) {
        if (TextUtils.isEmpty(downloadId)) return;
        Download item = Download.find(downloadId);
        if (item != null) unregisterHeaders(item.getResolvedUrl());
        if (DownloadSetting.isAutoCleanup()) OfflineDownloadManager.remove(downloadId);
        Task.executeSerial(() -> {
            Download row = Download.find(downloadId);
            if (row != null) row.delete();
        });
    }

    public static void remove(Download item) {
        if (item == null) return;
        remove(item.getId());
    }

    // ------------------------- 请求头表（供 OfflineDownloadManager 的拦截器用） -------------------------

    static void registerHeaders(String resolvedUrl, Map<String, String> headers) {
        if (TextUtils.isEmpty(resolvedUrl) || headers == null || headers.isEmpty()) return;
        HEADERS.put(resolvedUrl, new LinkedHashMap<>(headers));
    }

    static void unregisterHeaders(String resolvedUrl) {
        if (!TextUtils.isEmpty(resolvedUrl)) HEADERS.remove(resolvedUrl);
    }

    /** 查某条请求 URL 该补的 headers：先精确匹配，再按 host 匹配（HLS 分片地址和 m3u8 不同 URL、同 host）。 */
    @Nullable
    static Map<String, String> headersFor(String url) {
        if (TextUtils.isEmpty(url)) return null;
        Map<String, String> headers = findHeaders(url);
        if (headers != null) return headers;
        ensureHeadersRestored();
        return findHeaders(url);
    }

    @Nullable
    private static Map<String, String> findHeaders(String url) {
        Map<String, String> exact = HEADERS.get(url);
        if (exact != null && !exact.isEmpty()) return exact;
        for (Map.Entry<String, Map<String, String>> entry : HEADERS.entrySet()) {
            if (!entry.getValue().isEmpty() && sameHost(entry.getKey(), url)) return entry.getValue();
        }
        return null;
    }

    private static boolean sameHost(String a, String b) {
        try {
            HttpUrl urlA = HttpUrl.parse(a);
            HttpUrl urlB = HttpUrl.parse(b);
            if (urlA == null || urlB == null) return false;
            return urlA.host().equals(urlB.host()) && urlA.port() == urlB.port();
        } catch (Exception e) {
            return false;
        }
    }

    /** 把 Room 里所有带 headersJson 的记录恢复到头表（只恢复一次；App 重启后续传用）。 */
    static void ensureHeadersRestored() {
        if (!HEADERS_RESTORED.compareAndSet(false, true)) return;
        for (Download item : Download.getAll()) {
            registerHeaders(item.getResolvedUrl(), parseHeaders(item.getHeadersJson()));
        }
    }

    /** 解析 Download.headersJson，非法 / 为空返回空表。 */
    static Map<String, String> parseHeaders(String headersJson) {
        if (TextUtils.isEmpty(headersJson)) return Collections.emptyMap();
        try {
            Map<String, String> map = App.gson().fromJson(headersJson, new TypeToken<Map<String, String>>() {
            }.getType());
            return map == null ? Collections.emptyMap() : map;
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    // ------------------------- 内部 -------------------------

    private static int unsupportedString(DownloadEligibility.Result result) {
        switch (result) {
            case LIVE:
                return R.string.download_unsupported_live;
            case DRM:
                return R.string.download_unsupported_drm;
            case UNSUPPORTED_FORMAT:
                return R.string.download_unsupported_format;
            case EMPTY_URL:
            case UNSUPPORTED_SCHEME:
            default:
                return R.string.download_unsupported;
        }
    }

    /** 仅 WiFi 开关用：当前是否连着 WiFi。注意有线（以太网）不算 WiFi，开了开关的电视有线用户会下不了。 */
    private static boolean isWifiConnected(Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) return false;
            Network network = manager.getActiveNetwork();
            if (network == null) return false;
            NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
            return capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Media3 -&gt; Room 进度同步。回调跑在创建 DownloadManager 的线程（主线程），
     * Room 写一律走 Task.executeSerial。
     * 进行中的进度 1 秒最多同步一次（onDownloadChanged 下发很频繁），终态（完成 / 失败）立即同步。
     */
    @OptIn(markerClass = UnstableApi.class)
    public static final class ProgressListener implements DownloadManager.Listener {

        private static final long SYNC_THROTTLE_MS = 1000;

        private final ConcurrentHashMap<String, Long> lastSyncMs = new ConcurrentHashMap<>();

        @Override
        public void onDownloadChanged(DownloadManager manager, androidx.media3.exoplayer.offline.Download download, @Nullable Exception finalException) {
            syncDownload(download);
        }

        @Override
        public void onDownloadRemoved(DownloadManager manager, androidx.media3.exoplayer.offline.Download download) {
            Task.executeSerial(() -> {
                Download item = Download.find(download.request.id);
                if (item != null) item.delete();
            });
        }

        private void syncDownload(androidx.media3.exoplayer.offline.Download download) {
            String id = download.request.id;
            boolean terminal = download.state == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
                    || download.state == androidx.media3.exoplayer.offline.Download.STATE_FAILED;
            if (!terminal) {
                long now = SystemClock.uptimeMillis();
                Long last = lastSyncMs.get(id);
                if (last != null && now - last < SYNC_THROTTLE_MS) return;
                lastSyncMs.put(id, now);
            } else {
                lastSyncMs.remove(id);
            }
            Task.executeSerial(() -> {
                Download item = Download.find(id);
                if (item == null) return;
                item.setDownloadedBytes(download.getBytesDownloaded());
                item.setTotalBytes(download.contentLength);
                switch (download.state) {
                    case androidx.media3.exoplayer.offline.Download.STATE_QUEUED:
                        item.setStatus(Download.QUEUED);
                        break;
                    case androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING:
                        item.setStatus(Download.DOWNLOADING);
                        break;
                    case androidx.media3.exoplayer.offline.Download.STATE_STOPPED:
                        // stopReason != 0 是我们主动 pause 的，否则视为排队等待。
                        item.setStatus(download.stopReason != androidx.media3.exoplayer.offline.Download.STOP_REASON_NONE ? Download.PAUSED : Download.QUEUED);
                        break;
                    case androidx.media3.exoplayer.offline.Download.STATE_COMPLETED:
                        item.setStatus(Download.DONE);
                        if (item.getTotalBytes() > 0) item.setDownloadedBytes(item.getTotalBytes());
                        break;
                    case androidx.media3.exoplayer.offline.Download.STATE_FAILED:
                        item.setStatus(Download.FAILED);
                        break;
                    default:
                        // STATE_REMOVING / STATE_RESTARTING：不动，等 remove / 重建。
                        return;
                }
                item.save();
            });
        }
    }
}
