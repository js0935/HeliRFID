package com.helirfid;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 方向 AC：HCE 實機 APDU 命中紀錄（純 Java、不 import Android，可單元測試）。
 * 每次外部讀卡機／另一支手機打到 HceApduService，記錄時間、命中／未命中、規則行號、前綴、回應與 APDU。
 * hex 欄位一律大寫、去空白／冒號；儲存格式以 | 分隔（欄位只含數字與 hex，安全）。
 */
public class ApduHitLog {

    public static class Entry {
        public final long timeMillis;
        public final boolean matched;
        public final int ruleLine;
        public final String prefixHex;
        public final String responseHex;
        public final String apduHex;

        private Entry(long timeMillis, boolean matched, int ruleLine,
                      String prefixHex, String responseHex, String apduHex) {
            this.timeMillis = timeMillis;
            this.matched = matched;
            this.ruleLine = ruleLine;
            this.prefixHex = prefixHex;
            this.responseHex = responseHex;
            this.apduHex = apduHex;
        }
    }

    private static final TimeZone DEFAULT_TZ = null; // 佔位說明：tz 為 null 時用系統預設時區

    private ApduHitLog() {}

    /** 命中紀錄：正規化 hex（大寫、去空白／冒號／非 hex） */
    public static Entry matched(long timeMillis, String apduHex, int ruleLine,
                                String prefixHex, String responseHex) {
        return new Entry(timeMillis, true, ruleLine,
                normalizeHex(prefixHex), normalizeHex(responseHex), normalizeHex(apduHex));
    }

    /** 未命中紀錄：ruleLine=0、前綴／回應空字串 */
    public static Entry missed(long timeMillis, String apduHex) {
        return new Entry(timeMillis, false, 0, "", "", normalizeHex(apduHex));
    }

    /** 儲存格式：timeMillis|matched(1或0)|ruleLine|prefixHex|responseHex|apduHex */
    public static String toStorage(Entry e) {
        if (e == null) return "";
        return e.timeMillis + "|" + (e.matched ? "1" : "0") + "|" + e.ruleLine + "|"
                + normalizeHex(e.prefixHex) + "|" + normalizeHex(e.responseHex) + "|"
                + normalizeHex(e.apduHex);
    }

    /** 解析儲存格式；任何非法輸入一律回 null，不丟例外 */
    public static Entry fromStorage(String s) {
        if (s == null) return null;
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return null;
        String[] parts = trimmed.split("\\|", -1);
        if (parts.length != 6) return null;
        long timeMillis;
        int ruleLine;
        try {
            timeMillis = Long.parseLong(parts[0]);
            ruleLine = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            return null;
        }
        boolean matched;
        if ("1".equals(parts[1])) {
            matched = true;
        } else if ("0".equals(parts[1])) {
            matched = false;
        } else {
            return null;
        }
        String prefix = parts[3];
        String response = parts[4];
        String apdu = parts[5];
        if (!isStoredHex(prefix) || !isStoredHex(response) || !isStoredHex(apdu)) return null;
        return new Entry(timeMillis, matched, ruleLine,
                prefix.toUpperCase(Locale.US), response.toUpperCase(Locale.US),
                apdu.toUpperCase(Locale.US));
    }

    /** HH:mm:ss（tz 為 null 時用系統預設時區） */
    public static String formatTime(long timeMillis, TimeZone tz) {
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);
        fmt.setTimeZone(tz != null ? tz : TimeZone.getDefault());
        return fmt.format(new Date(timeMillis));
    }

    public static String formatTime(long timeMillis) {
        return formatTime(timeMillis, DEFAULT_TZ);
    }

    /** 顯示單筆紀錄：命中／未命中第一行，第二行 APDU <hex>；null 回「尚無實機 APDU 紀錄」 */
    public static String toDisplay(Entry e, TimeZone tz) {
        if (e == null) return "尚無實機 APDU 紀錄";
        String time = formatTime(e.timeMillis, tz);
        if (e.matched) {
            String where = e.ruleLine > 0 ? "第 " + e.ruleLine + " 行" : "";
            String response = (e.responseHex == null || e.responseHex.isEmpty())
                    ? "（空，僅回狀態字）" : e.responseHex;
            return time + " 命中" + where + "（前綴 " + e.prefixHex + "）→ 回應 " + response
                    + "\nAPDU " + e.apduHex;
        }
        return time + " 未命中（回 6D00）\nAPDU " + e.apduHex;
    }

    /** 摘要：計數＋最近一次；last 為 null 回「尚無實機 APDU 紀錄」 */
    public static String formatSummary(int matchedCount, int missedCount, Entry last, TimeZone tz) {
        if (last == null) return "尚無實機 APDU 紀錄";
        return "實機 APDU 紀錄：命中 " + matchedCount + " · 未命中 " + missedCount
                + "\n最近：" + toDisplay(last, tz);
    }

    private static String normalizeHex(String s) {
        if (s == null) return "";
        return s.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
    }

    private static boolean isStoredHex(String s) {
        return s != null && s.matches("[0-9A-Fa-f]*");
    }
}
