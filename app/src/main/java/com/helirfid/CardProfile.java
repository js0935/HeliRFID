package com.helirfid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 每張卡一個 profile：UID → 每扇區金鑰（A/B）→ dump（.mfd bytes）→ 時間戳。
 * JSON 序列化用 MiniJson（純 Java），base64 自行實作（minSdk 23 沒有 java.util.Base64）。
 */
public class CardProfile {

    public String uid = "";
    public String cardType = "UNKNOWN";   // 1K / 4K / UNKNOWN
    public int sectorCount = 0;
    public int blockCount = 0;
    public String[] keyA = new String[0];
    public String[] keyB = new String[0];
    public byte[] dump = new byte[0];
    public long createdAt = 0;
    public long updatedAt = 0;
    public boolean backup = false;
    public long backupAt = 0;

    public CardProfile() {}

    public CardProfile(String uid, int sectorCount, int blockCount) {
        this.uid = uid == null ? "" : uid.toUpperCase(Locale.US);
        this.sectorCount = sectorCount;
        this.blockCount = blockCount;
        this.cardType = sectorCount > 16 ? "4K" : (sectorCount > 0 ? "1K" : "UNKNOWN");
        this.keyA = new String[sectorCount];
        this.keyB = new String[sectorCount];
        this.dump = new byte[blockCount * 16];
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
    }

    public void ensureSize() {
        if (keyA == null || keyA.length < sectorCount) {
            String[] n = new String[sectorCount];
            if (keyA != null) System.arraycopy(keyA, 0, n, 0, Math.min(keyA.length, sectorCount));
            keyA = n;
        }
        if (keyB == null || keyB.length < sectorCount) {
            String[] n = new String[sectorCount];
            if (keyB != null) System.arraycopy(keyB, 0, n, 0, Math.min(keyB.length, sectorCount));
            keyB = n;
        }
        if (dump == null) dump = new byte[0];
        if (blockCount > 0 && dump.length < blockCount * 16) {
            byte[] n = new byte[blockCount * 16];
            System.arraycopy(dump, 0, n, 0, dump.length);
            dump = n;
        }
    }

    public void putKey(int sector, String a, String b) {
        ensureSize();
        if (sector < 0 || sector >= sectorCount) return;
        if (a != null && !a.isEmpty()) keyA[sector] = a.toUpperCase(Locale.US);
        if (b != null && !b.isEmpty()) keyB[sector] = b.toUpperCase(Locale.US);
    }

    public void putDump(byte[] data) {
        if (data == null) return;
        if (dump == null || dump.length < data.length) dump = new byte[data.length];
        System.arraycopy(data, 0, dump, 0, Math.min(data.length, dump.length));
    }

    /**
     * 更新 profile dump 的單一 block（純邏輯，方向 N）：
     * dump 為 null、長度不足、block < 0 或 data 不是 16 bytes 時回 false 且不改動。
     */
    public static boolean updateProfileBlock(CardProfile p, int block, byte[] data) {
        if (p == null || data == null || data.length != 16 || block < 0) return false;
        if (p.dump == null || (block + 1) * 16 > p.dump.length) return false;
        System.arraycopy(data, 0, p.dump, block * 16, 16);
        return true;
    }

    public int keyCount() {
        int n = 0;
        if (keyA != null) for (String s : keyA) if (s != null && !s.isEmpty()) n++;
        if (keyB != null) for (String s : keyB) if (s != null && !s.isEmpty()) n++;
        return n;
    }

    public List<String> allKeys() {
        List<String> out = new ArrayList<>();
        if (keyA != null) for (String s : keyA) if (s != null && !s.isEmpty()) out.add(s);
        if (keyB != null) for (String s : keyB) if (s != null && !s.isEmpty()) out.add(s);
        return out;
    }

    // ── JSON ────────────────────────────────────────────

    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("uid", uid);
        m.put("cardType", cardType);
        m.put("sectorCount", (long) sectorCount);
        m.put("blockCount", (long) blockCount);
        m.put("keyA", keyA == null ? new String[0] : keyA);
        m.put("keyB", keyB == null ? new String[0] : keyB);
        m.put("dump", encodeBase64(dump == null ? new byte[0] : dump));
        m.put("createdAt", createdAt);
        m.put("updatedAt", updatedAt);
        if (backup) {
            m.put("backup", Boolean.TRUE);
            m.put("backupAt", backupAt);
        }
        return MiniJson.stringify(m);
    }

    @SuppressWarnings("unchecked")
    public static CardProfile fromJson(String json) {
        Object root = MiniJson.parse(json);
        if (!(root instanceof Map)) throw new IllegalArgumentException("profile JSON 根需物件");
        Map<String, Object> m = (Map<String, Object>) root;
        CardProfile p = new CardProfile();
        p.uid = str(m.get("uid"));
        p.cardType = str(m.get("cardType"));
        if (p.cardType.isEmpty()) p.cardType = "UNKNOWN";
        p.sectorCount = (int) num(m.get("sectorCount"));
        p.blockCount = (int) num(m.get("blockCount"));
        p.keyA = toArr(m.get("keyA"), p.sectorCount);
        p.keyB = toArr(m.get("keyB"), p.sectorCount);
        p.dump = decodeBase64(str(m.get("dump")));
        p.createdAt = num(m.get("createdAt"));
        p.updatedAt = num(m.get("updatedAt"));
        p.backup = Boolean.TRUE.equals(m.get("backup"));
        p.backupAt = num(m.get("backupAt"));
        return p;
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static long num(Object o) {
        if (o instanceof Number) return ((Number) o).longValue();
        return 0;
    }

    private static String[] toArr(Object o, int size) {
        int n = Math.max(size, 0);
        String[] out = new String[n];
        if (o instanceof List) {
            List<Object> l = (List<Object>) o;
            for (int i = 0; i < Math.min(l.size(), n); i++) {
                Object v = l.get(i);
                out[i] = v == null ? null : String.valueOf(v);
            }
        }
        return out;
    }

    // ── Base64（純 Java）────────────────────────────────

    private static final String B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

    public static String encodeBase64(byte[] data) {
        if (data == null || data.length == 0) return "";
        StringBuilder sb = new StringBuilder((data.length * 4 + 2) / 3);
        int i = 0;
        while (i < data.length) {
            int b0 = data[i++] & 0xFF;
            int b1 = i < data.length ? (data[i++] & 0xFF) : -1;
            int b2 = i < data.length ? (data[i++] & 0xFF) : -1;
            sb.append(B64.charAt(b0 >> 2));
            sb.append(B64.charAt(((b0 & 3) << 4) | (b1 < 0 ? 0 : (b1 >> 4))));
            sb.append(b1 < 0 ? '=' : B64.charAt(((b1 & 0xF) << 2) | (b2 < 0 ? 0 : (b2 >> 6))));
            sb.append(b2 < 0 ? '=' : B64.charAt(b2 & 0x3F));
        }
        return sb.toString();
    }

    public static byte[] decodeBase64(String s) {
        if (s == null || s.isEmpty()) return new byte[0];
        int chars = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '=' && B64.indexOf(c) >= 0) chars++;
        }
        byte[] out = new byte[chars * 6 / 8];
        int oi = 0, acc = 0, bits = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '=') break;
            int v = B64.indexOf(c);
            if (v < 0) continue;
            acc = (acc << 6) | v;
            bits += 6;
            if (bits >= 8) {
                bits -= 8;
                if (oi < out.length) out[oi++] = (byte) ((acc >> bits) & 0xFF);
            }
        }
        return out;
    }
}
