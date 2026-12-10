package com.fongmi.android.tv.playback.vod;

import androidx.media3.common.C;

import com.fongmi.android.tv.bean.History;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.bean.SkipSegment;
import com.fongmi.android.tv.download.ResumePolicy;

final class VodSkipPolicy {

    private VodSkipPolicy() {
    }

    static long startPositionMs(History history, Result result, long resumePositionMs) {
        long opening = history == null ? C.TIME_UNSET : history.getOpening();
        boolean autoSkip = History.isAutoSkip(opening);
        // 续播位置先归一化：<5 秒、超总时长、剩余 <10 秒、已播 95% 以上都从头播。
        // 归一化后为 TIME_UNSET 时，下面仍会叠加片头跳过（opening / skip segment）。
        long resume = ResumePolicy.normalizeResume(resumePositionMs, history == null ? C.TIME_UNSET : history.getDuration());
        long position = Math.max(autoSkip ? C.TIME_UNSET : opening, resume);
        if (result.hasPosition()) position = Math.max(position, result.getPosition());
        if (!autoSkip) return position;
        for (SkipSegment segment : result.getSkipSegments()) if (segment != null && segment.isOpening() && segment.isValid() && segment.getStart() == 0) position = Math.max(position, segment.getEnd());
        return position;
    }

    static SkipSegment activeSegment(History history, Result result, long positionMs) {
        if (positionMs < 0) return null;
        long opening = history == null ? C.TIME_UNSET : history.getOpening();
        long ending = history == null ? C.TIME_UNSET : history.getEnding();
        for (SkipSegment segment : result.getSkipSegments()) {
            if (segment == null || !segment.contains(positionMs)) continue;
            if (segment.isMiddle()) return segment;
            if (segment.isOpening() && History.isAutoSkip(opening)) return segment;
            if (segment.isEnding() && History.isAutoSkip(ending)) return segment;
        }
        return null;
    }
}
