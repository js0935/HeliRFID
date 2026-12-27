package com.helirfid;

import java.util.Locale;

/**
 * MIFARE Classic dump 檢視／解碼（純 Java，可單元測試）。
 * - block hex / ascii
 * - value block 解碼（value / ~value / value / addr / ~addr / addr / ~addr）
 * - sector trailer：keyA / access bits（C1 C2 C3，含補數檢查）/ GPB / keyB
 * - access bits → 權限文字（依 NXP MF1S50 資料手冊）
 */
public final class DumpView {

    private DumpView() {}

    // ── 位址換算 ────────────────────────────────────────

    public static int sectorBlockCount(int sector) {
        return sector < 32 ? 4 : 16;
    }

    public static int sectorFirstBlock(int sector) {
        return sector < 32 ? sector * 4 : 128 + (sector - 32) * 16;
    }

    public static int sectorTrailerBlock(int sector) {
        return sectorFirstBlock(sector) + sectorBlockCount(sector) - 1;
    }

    // ── hex / ascii ─────────────────────────────────────

    public static String hex(byte[] data, int off, int len) {
        if (data == null) return "";
        StringBuilder sb = new StringBuilder(len * 2);
        for (int i = 0; i < len && off + i < data.length; i++) {
            sb.append(String.format(Locale.US, "%02X", data[off + i] & 0xFF));
        }
        return sb.toString();
    }

    public static String ascii(byte[] data, int off, int len) {
        if (data == null) return "";
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len && off + i < data.length; i++) {
            int c = data[off + i] & 0xFF;
            sb.append(c >= 0x20 && c < 0x7F ? (char) c : '.');
        }
        return sb.toString();
    }

    public static String blockHex(byte[] dump, int block) {
        if (dump == null || block * 16 + 16 > dump.length) return "";
        return hex(dump, block * 16, 16);
    }

    public static String blockAscii(byte[] dump, int block) {
        if (dump == null || block * 16 + 16 > dump.length) return "";
        return ascii(dump, block * 16, 16);
    }

    /** 把 32 個 hex 字元寫進 dump 的某個 block；長度或字元不對回 false */
    public static boolean setBlockHex(byte[] dump, int block, String hex16) {
        if (dump == null || hex16 == null) return false;
        String h = hex16.replaceAll("[\\s:]", "");
        if (h.length() != 32) return false;
        if (!h.matches("[0-9A-Fa-f]{32}")) return false;
        if (block < 0 || block * 16 + 16 > dump.length) return false;
        for (int i = 0; i < 16; i++) {
            dump[block * 16 + i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        }
        return true;
    }

    // ── value block ─────────────────────────────────────

    public static class ValueBlock {
        public boolean valid;
        public int value;
        public int addr;
        public String note = "";
    }

    private static int le32(byte[] d, int off) {
        return (d[off] & 0xFF) | ((d[off + 1] & 0xFF) << 8) | ((d[off + 2] & 0xFF) << 16) | ((d[off + 3] & 0xFF) << 24);
    }

    /** 解碼 value block（16 bytes） */
    public static ValueBlock decodeValueBlock(byte[] block16) {
        ValueBlock v = new ValueBlock();
        if (block16 == null || block16.length < 16) {
            v.note = "長度不足";
            return v;
        }
        int val1 = le32(block16, 0);
        int val2 = le32(block16, 4);
        int val3 = le32(block16, 8);
        int addr1 = block16[12] & 0xFF;
        int addr2 = block16[13] & 0xFF;
        int addr3 = block16[14] & 0xFF;
        int addr4 = block16[15] & 0xFF;

        boolean okVal = (val1 == val3) && ((~val1) == val2);
        boolean okAddr = (addr1 == addr3) && (addr2 == (~addr1 & 0xFF)) && (addr4 == addr2);
        v.valid = okVal && okAddr;
        v.value = val1;
        v.addr = addr1;
        if (v.valid) v.note = "value=" + val1 + " addr=" + addr1;
        else v.note = "不是標準 value block（value 或 addr 不一致）";
        return v;
    }

    /** 判斷這個 block 看起來是不是 value block */
    public static boolean looksLikeValueBlock(byte[] dump, int block) {
        if (dump == null || block * 16 + 16 > dump.length) return false;
        byte[] b = new byte[16];
        System.arraycopy(dump, block * 16, b, 0, 16);
        return decodeValueBlock(b).valid;
    }

    // ── access bits ─────────────────────────────────────

    public static class Access {
        public int c1, c2, c3;
        public boolean valid;      // 補數位元一致
    }

    public static class Trailer {
        public String keyA = "";
        public String keyB = "";
        public String accessHex = "";
        public int gpb;
        public boolean bitsValid = true;
        public Access[] access = new Access[0];
        public String[] dataPerm = new String[0];   // 每個 block 的資料權限文字（trailer 用 trailerPerm）
        public String trailerPerm = "";
    }

    /** 解碼扇區 trailer（讀 dump 裡該扇區的 trailer block） */
    public static Trailer decodeTrailer(byte[] dump, int sector) {
        Trailer t = new Trailer();
        int tb = sectorTrailerBlock(sector);
        if (dump == null || tb * 16 + 16 > dump.length) {
            t.bitsValid = false;
            return t;
        }
        int off = tb * 16;
        t.keyA = hex(dump, off, 6);
        t.accessHex = hex(dump, off + 6, 3);
        t.gpb = dump[off + 9] & 0xFF;
        t.keyB = hex(dump, off + 10, 6);

        int b6 = dump[off + 6] & 0xFF;   // ~C2(hi) ~C1(lo)
        int b7 = dump[off + 7] & 0xFF;   // C1(hi) ~C3(lo)
        int b8 = dump[off + 8] & 0xFF;   // C3(hi) C2(lo)

        int n = sectorBlockCount(sector);
        t.access = new Access[n];
        t.dataPerm = new String[n];
        for (int i = 0; i < n; i++) {
            Access a = new Access();
            a.c1 = (b7 >>> (4 + i)) & 1;
            a.c2 = (b8 >>> i) & 1;
            a.c3 = (b8 >>> (4 + i)) & 1;
            int nc1 = (b6 >>> i) & 1;
            int nc2 = (b6 >>> (4 + i)) & 1;
            int nc3 = (b7 >>> i) & 1;
            a.valid = (nc1 == (a.c1 ^ 1)) && (nc2 == (a.c2 ^ 1)) && (nc3 == (a.c3 ^ 1));
            if (!a.valid) t.bitsValid = false;
            t.access[i] = a;
            t.dataPerm[i] = dataBlockPerm(a.c1, a.c2, a.c3);
        }
        Access ta = t.access[n - 1];
        t.trailerPerm = trailerBlockPerm(ta.c1, ta.c2, ta.c3);
        return t;
    }

    /** 資料 block 權限（NXP MF1S50 Table 8） */
    public static String dataBlockPerm(int c1, int c2, int c3) {
        int v = (c1 << 2) | (c2 << 1) | c3;
        switch (v) {
            case 0: return "讀 AB / 寫 AB / 加值 AB / 減值·轉移·還原 AB";
            case 2: return "讀 AB / 寫 不可 / 加值 不可 / 減值·轉移·還原 AB";
            case 4: return "讀 AB / 寫 B / 加值 不可 / 減值·轉移·還原 不可";
            case 6: return "讀 AB / 寫 B / 加值 B / 減值·轉移·還原 AB";
            case 1: return "讀 AB / 寫 不可 / 加值 不可 / 減值·轉移·還原 AB（value block）";
            case 3: return "讀 B / 寫 B / 加值 不可 / 減值·轉移·還原 不可";
            case 5: return "讀 B / 寫 不可 / 加值 不可 / 減值·轉移·還原 不可";
            default: return "讀 不可 / 寫 不可 / 加值 不可 / 減值·轉移·還原 不可";
        }
    }

    /** sector trailer 權限（NXP MF1S50 Table 7） */
    public static String trailerBlockPerm(int c1, int c2, int c3) {
        int v = (c1 << 2) | (c2 << 1) | c3;
        switch (v) {
            case 0: return "KeyA: 寫 不可 / Access bits: 讀 AB·寫 不可 / KeyB: 讀 AB·寫 AB";
            case 2: return "KeyA: 寫 不可 / Access bits: 讀 AB·寫 不可 / KeyB: 讀 不可·寫 不可";
            case 4: return "KeyA: 寫 B / Access bits: 讀 AB·寫 不可 / KeyB: 讀 不可·寫 B";
            case 6: return "KeyA: 寫 不可 / Access bits: 讀 AB·寫 B / KeyB: 讀 不可·寫 不可";
            case 1: return "KeyA: 寫 不可 / Access bits: 讀 AB·寫 不可 / KeyB: 讀 AB·寫 B";
            case 3: return "KeyA: 寫 B / Access bits: 讀 AB·寫 B / KeyB: 讀 不可·寫 B";
            case 5: return "KeyA: 寫 不可 / Access bits: 讀 AB·寫 不可 / KeyB: 讀 不可·寫 不可";
            default: return "KeyA: 寫 不可 / Access bits: 讀 AB·寫 不可 / KeyB: 讀 不可·寫 不可";
        }
    }

    // ── 文字輸出（UI 用）────────────────────────────────

    public static String describeBlock(byte[] dump, int block) {
        if (dump == null || block * 16 + 16 > dump.length) return "B" + block + "  （超出範圍）";
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "B%02d  %s  |%s|", block, blockHex(dump, block), blockAscii(dump, block)));
        if (looksLikeValueBlock(dump, block)) {
            ValueBlock v = decodeValueBlock(slice(dump, block));
            sb.append("\n      value=").append(v.value).append(" addr=").append(v.addr);
        }
        return sb.toString();
    }

    public static String describeSector(byte[] dump, int sector) {
        StringBuilder sb = new StringBuilder();
        int first = sectorFirstBlock(sector);
        int n = sectorBlockCount(sector);
        int trailer = first + n - 1;
        sb.append("扇區 ").append(sector).append("（block ").append(first).append("–").append(trailer).append("）\n");
        Trailer t = decodeTrailer(dump, sector);
        sb.append("Key A  ").append(t.keyA).append("   GPB ").append(String.format(Locale.US, "%02X", t.gpb))
                .append("   Key B  ").append(t.keyB).append('\n');
        sb.append("Access ").append(t.accessHex).append(t.bitsValid ? "" : "（補數不一致！）").append('\n');
        sb.append("  trailer 權限：").append(t.trailerPerm).append('\n');
        for (int i = 0; i < n; i++) {
            int b = first + i;
            sb.append(describeBlock(dump, b)).append('\n');
            if (i == n - 1) {
                sb.append("      [trailer] ").append(t.trailerPerm).append('\n');
            } else {
                Access a = t.access[i];
                sb.append("      C1C2C3=").append(a.c1).append(a.c2).append(a.c3)
                        .append(a.valid ? "" : "（補數不一致）").append("  ").append(t.dataPerm[i]).append('\n');
            }
        }
        return sb.toString();
    }

    private static byte[] slice(byte[] dump, int block) {
        byte[] b = new byte[16];
        System.arraycopy(dump, block * 16, b, 0, 16);
        return b;
    }
}
