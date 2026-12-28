package com.helirfid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 自訂 APDU 腳本：每行 `指令前綴hex=回應hex`；行首或行尾 `#`／`//` 為註解。
 * 嚴格規則：只允許 hex 字元與空白／冒號 `:` 作為分隔；前綴需非空且偶數長度，回應可為空但需為偶數 hex。
 * 比對時用「最長前綴優先」；沒命中回 null（服務端回 6D00）。
 * 純 Java，可單元測試。
 */
public class ApduScript {

    public static class Entry {
        public final String prefixHex;     // 大寫、無空白
        public final String responseHex;   // 大寫、無空白
        public final int line;             // 1-based 原始行號；舊建構子為 0

        public Entry(String prefixHex, String responseHex) {
            this(prefixHex, responseHex, 0);
        }

        public Entry(String prefixHex, String responseHex, int line) {
            this.prefixHex = prefixHex;
            this.responseHex = responseHex;
            this.line = line;
        }
    }

    private static final class ParsedLine {
        final Entry entry;
        final String error;

        ParsedLine(Entry entry, String error) {
            this.entry = entry;
            this.error = error;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public ApduScript() {}

    public static ApduScript parse(String text) {
        ApduScript s = new ApduScript();
        if (text == null) return s;
        String[] lines = text.split("\\r?\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String content = stripComment(lines[i]).trim();
            if (content.isEmpty()) continue;
            ParsedLine p = parseContent(content, i + 1);
            if (p.entry != null) s.entries.add(p.entry);
        }
        return s;
    }

    /**
     * 驗證腳本：回傳每條錯誤一行「第 N 行：<原因>」；合法腳本／只有註解／空字串回空清單。
     * validate 通過的行數必定等於 parse(text).size()。
     */
    public static List<String> validate(String text) {
        List<String> errors = new ArrayList<>();
        if (text == null) return errors;
        String[] lines = text.split("\\r?\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String content = stripComment(lines[i]).trim();
            if (content.isEmpty()) continue;
            ParsedLine p = parseContent(content, i + 1);
            if (p.error != null) errors.add("第 " + (i + 1) + " 行：" + p.error);
        }
        return errors;
    }

    /** APDU hex 是否合法：移除空白與冒號後非空、只含 hex、長度為偶數 */
    public static boolean isValidApduHex(String hex) {
        if (hex == null) return false;
        String h = stripSeparators(hex);
        return !h.isEmpty() && isHex(h) && h.length() % 2 == 0;
    }

    /** 用目前腳本解釋一筆 APDU：格式錯誤／未命中／命中規則（含原始行號、前綴、回應） */
    public String explainHex(String apduHex) {
        if (!isValidApduHex(apduHex)) {
            return "APDU 格式錯誤（需為非空、偶數長度的 hex）";
        }
        Entry hit = findBest(stripSeparators(apduHex));
        if (hit == null) {
            return "未命中任何規則 → 服務會回 6D00";
        }
        String response = hit.responseHex.isEmpty() ? "（空，僅回狀態字）" : hit.responseHex;
        if (hit.line > 0) {
            return "命中第 " + hit.line + " 行規則（前綴 " + hit.prefixHex + "）→ 回應 " + response;
        }
        return "命中規則（前綴 " + hit.prefixHex + "）→ 回應 " + response;
    }

    public int size() {
        return entries.size();
    }

    public List<Entry> entries() {
        return entries;
    }

    /** 用 APDU（hex 或 bytes）比對；回傳回應 hex（可能為空字串代表只回 status word），沒命中回 null */
    public String matchHex(String apduHex) {
        Entry best = matchEntry(apduHex);
        return best == null ? null : best.responseHex;
    }

    /**
     * 與 matchHex 同一套最長前綴比對，但回傳命中的 Entry（含 line／prefixHex／responseHex）；
     * 沒命中回 null（方向 AC：實機命中紀錄用）。
     */
    public Entry matchEntry(String apduHex) {
        return findBest(clean(apduHex));
    }

    public byte[] match(byte[] apdu) {
        if (apdu == null) return null;
        String hit = matchHex(bytesToHex(apdu));
        if (hit == null) return null;
        return hexToBytes(hit);
    }

    public static String bytesToHex(byte[] b) {
        if (b == null) return "";
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(Locale.US, "%02X", x & 0xFF));
        return sb.toString();
    }

    public static byte[] hexToBytes(String hex) {
        String h = clean(hex);
        if (h.isEmpty() || h.length() % 2 != 0) return new byte[0];
        byte[] out = new byte[h.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private Entry findBest(String normalizedHex) {
        Entry best = null;
        for (Entry e : entries) {
            if (normalizedHex.startsWith(e.prefixHex)) {
                if (best == null || e.prefixHex.length() > best.prefixHex.length()) best = e;
            }
        }
        return best;
    }

    /** 切除第一個 # 或 // 之後的註解內容（保留註解前的原始文字） */
    private static String stripComment(String raw) {
        int hash = raw.indexOf('#');
        int slash = raw.indexOf("//");
        int cut = -1;
        if (hash >= 0) cut = hash;
        if (slash >= 0 && (cut < 0 || slash < cut)) cut = slash;
        return cut >= 0 ? raw.substring(0, cut) : raw;
    }

    /** 嚴格解析一行（已去註解與 trim）：parse 與 validate 共用同一套判斷 */
    private static ParsedLine parseContent(String content, int lineNo) {
        int eq = content.indexOf('=');
        if (eq < 0) return new ParsedLine(null, "缺少 '='");
        String prefix = stripSeparators(content.substring(0, eq));
        String response = stripSeparators(content.substring(eq + 1));
        if (prefix.isEmpty()) return new ParsedLine(null, "指令前綴為空");
        if (!isHex(prefix)) {
            return new ParsedLine(null, "指令前綴含非 hex 字元（只允許 hex、空白、冒號）");
        }
        if (prefix.length() % 2 != 0) return new ParsedLine(null, "指令前綴長度需為偶數");
        if (!response.isEmpty()) {
            if (!isHex(response)) {
                return new ParsedLine(null, "回應含非 hex 字元（只允許 hex、空白、冒號）");
            }
            if (response.length() % 2 != 0) return new ParsedLine(null, "回應長度需為偶數");
        }
        return new ParsedLine(new Entry(prefix, response, lineNo), null);
    }

    /** 只移除空白與冒號並轉大寫（其餘非法字元保留，讓嚴格驗證能抓到） */
    private static String stripSeparators(String s) {
        return s == null ? "" : s.replaceAll("[\\s:]", "").toUpperCase(Locale.US);
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
    }

    private static boolean isHex(String s) {
        return s.matches("[0-9A-F]+");
    }
}
