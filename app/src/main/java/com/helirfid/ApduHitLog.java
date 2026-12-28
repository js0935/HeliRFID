package com.helirfid;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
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

    /** 方向 AE：實機歷史預設保留筆數（最新在前） */
    public static final int DEFAULT_HISTORY_LIMIT = 10;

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

    /** 摘要：計數＋最近一次；last 為 null 回「尚無實機 APDU 紀錄」（保留「最近：」格式） */
    public static String formatSummary(int matchedCount, int missedCount, Entry last, TimeZone tz) {
        if (last == null) return "尚無實機 APDU 紀錄";
        return "實機 APDU 紀錄：命中 " + matchedCount + " · 未命中 " + missedCount
                + "\n最近：" + toDisplay(last, tz);
    }

    // ── 方向 AE：最近 N 筆歷史（環狀佇列，最新在 index 0） ──

    /**
     * 把 e 推到歷史最前面（最新在 index 0），回傳新清單、不改動傳入清單。
     * history 為 null 視為空；e 為 null 時不新增（仍套用 limit）；limit <= 0 回空清單；超過 limit 截掉最舊。
     */
    public static List<Entry> pushEntry(List<Entry> history, Entry e, int limit) {
        List<Entry> out = new ArrayList<>();
        if (limit <= 0) return out;
        if (e != null) out.add(e);
        if (history != null) {
            for (Entry old : history) {
                if (out.size() >= limit) break;
                if (old != null) out.add(old);
            }
        }
        return out;
    }

    /** 把清單（最新在前）以 \n 連接 toStorage(entry)；null／空清單回空字串，略過 null entry */
    public static String encodeHistory(List<Entry> entries) {
        if (entries == null || entries.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            if (e == null) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(toStorage(e));
        }
        return sb.toString();
    }

    /**
     * 以 \r?\n 切行、逐行 fromStorage；非法／空行略過，維持原順序（最新在前）。
     * limit > 0 只取前 limit 筆；limit <= 0 不截；null／空字串回空清單，不丟例外。
     */
    public static List<Entry> decodeHistory(String text, int limit) {
        List<Entry> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        String[] lines = text.split("\\r?\\n", -1);
        for (String line : lines) {
            if (limit > 0 && out.size() >= limit) break;
            Entry e = fromStorage(line);
            if (e != null) out.add(e);
        }
        return out;
    }

    /**
     * 把清單（最新在前）格式化為 "#1 " + toDisplay(...) 等以 \n 連接；跳過 null entry，編號依實際顯示順序從 1 起算。
     * max > 0 最多顯示 max 筆；清單空或全 null 回「尚無實機 APDU 紀錄」。
     */
    public static String toDisplayList(List<Entry> entries, TimeZone tz, int max) {
        if (entries == null || entries.isEmpty()) return "尚無實機 APDU 紀錄";
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (Entry e : entries) {
            if (e == null) continue;
            if (max > 0 && shown >= max) break;
            if (shown > 0) sb.append('\n');
            shown++;
            sb.append('#').append(shown).append(' ').append(toDisplay(e, tz));
        }
        return shown == 0 ? "尚無實機 APDU 紀錄" : sb.toString();
    }

    /** 摘要（多筆歷史）：entries 空或全 null 回「尚無實機 APDU 紀錄」；否則計數行＋最近 10 筆編號清單 */
    public static String formatSummary(int matchedCount, int missedCount, List<Entry> entries, TimeZone tz) {
        if (entries == null || entries.isEmpty()) return "尚無實機 APDU 紀錄";
        boolean hasEntry = false;
        for (Entry e : entries) {
            if (e != null) {
                hasEntry = true;
                break;
            }
        }
        if (!hasEntry) return "尚無實機 APDU 紀錄";
        return "實機 APDU 紀錄：命中 " + matchedCount + " · 未命中 " + missedCount
                + "\n" + toDisplayList(entries, tz, DEFAULT_HISTORY_LIMIT);
    }

    private static String normalizeHex(String s) {
        if (s == null) return "";
        return s.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
    }

    private static boolean isStoredHex(String s) {
        return s != null && s.matches("[0-9A-Fa-f]*");
    }
}
