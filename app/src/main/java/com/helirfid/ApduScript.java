package com.helirfid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 自訂 APDU 腳本：每行 `指令前綴hex=回應hex`（# 開頭為註解）。
 * 比對時用「最長前綴優先」；沒命中回 null（服務端回 6D00）。
 * 純 Java，可單元測試。
 */
public class ApduScript {

    public static class Entry {
        public final String prefixHex;     // 大寫、無空白
        public final String responseHex;   // 大寫、無空白

        public Entry(String prefixHex, String responseHex) {
            this.prefixHex = prefixHex;
            this.responseHex = responseHex;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public ApduScript() {}

    public static ApduScript parse(String text) {
        ApduScript s = new ApduScript();
        if (text == null) return s;
        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String left = clean(line.substring(0, eq));
            String right = clean(line.substring(eq + 1));
            if (left.isEmpty() || left.length() % 2 != 0) continue;
            if (!isHex(left)) continue;
            if (!right.isEmpty() && (!isHex(right) || right.length() % 2 != 0)) continue;
            s.entries.add(new Entry(left, right));
        }
        return s;
    }

    public int size() {
        return entries.size();
    }

    public List<Entry> entries() {
        return entries;
    }

    /** 用 APDU（hex 或 bytes）比對；回傳回應 hex（可能為空字串代表只回 status word），沒命中回 null */
    public String matchHex(String apduHex) {
        String a = clean(apduHex);
        Entry best = null;
        for (Entry e : entries) {
            if (a.startsWith(e.prefixHex)) {
                if (best == null || e.prefixHex.length() > best.prefixHex.length()) best = e;
            }
        }
        return best == null ? null : best.responseHex;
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

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
    }

    private static boolean isHex(String s) {
        return s.matches("[0-9A-F]+");
    }
}
