package com.helirfid;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Hardnested 離線樣本（方向 E 第一階段：資料層，不含演算法）。
 *
 * 每筆認證樣本：nt（卡片 nonce，4 bytes）、ntEnc（加密後的 nonce，4 bytes）、
 * par（1 byte：bit7..bit4 = nonce byte 0..3 的 parity bits（bit7 = byte 0），bit3..bit0 保留 0），可選 note。
 *
 * 純文字格式（KEY=VALUE 多行，每筆樣本一行）：
 * <pre>
 * # HeliRFID hardnested sample v1
 * uid=A0B1C2D3
 * sector=0
 * block=3
 * auth=11223344:55667788:FF
 * auth=11223344:99AABBCC:0F|第二筆的備註
 * source=PN532
 * </pre>
 *
 * 規則：
 * - 忽略空行、`#` 與 `//` 開頭註解
 * - 未知欄位忽略
 * - uid 需 4~8 bytes hex（8~16 個 hex）
 * - auth 每行一筆，最多 {@link #MAX_SAMPLES} 筆；可為 0 筆（空樣本）
 * - nt / ntEnc 各 8 個 hex（4 bytes），par 2 個 hex（1 byte）
 */
public class HardnestedSample {

    public static final String MAGIC = "# HeliRFID hardnested sample v1";
    public static final int MAX_SAMPLES = 512;

    /** 單筆認證樣本 */
    public static class Auth {
        public int nt;        // 卡片 nonce（4 bytes）
        public int ntEnc;     // 加密後的 nonce（4 bytes）
        public int par;       // 8 個 parity bits（bit7 = byte 0）
        public String note = "";

        public Auth() {}

        public Auth(int nt, int ntEnc, int par) {
            this.nt = nt;
            this.ntEnc = ntEnc;
            this.par = par;
        }

        /** nt 的 4 bytes（big-endian） */
        public byte[] ntBytes() {
            return intToBytes(nt);
        }

        /** ntEnc 的 4 bytes（big-endian） */
        public byte[] ntEncBytes() {
            return intToBytes(ntEnc);
        }

        /** byte index（0..7）的 parity bit */
        public int parBit(int index) {
            if (index < 0 || index > 7) throw new IllegalArgumentException("parity index 需 0..7");
            return (par >>> (7 - index)) & 1;
        }

        /** 8 個 parity bits 的字串（例如 "11001010"） */
        public String parString() {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) sb.append(parBit(i));
            return sb.toString();
        }

        /** 4 個 parity bits（bit7..bit4，對應 nonce byte 0..3） */
        public int parNibble() {
            return par & 0xF0;
        }

        public String key() {
            return String.format(Locale.US, "%08X:%08X:%02X", nt, ntEnc, par & 0xFF);
        }

        @Override
        public String toString() {
            return key() + (note == null || note.isEmpty() ? "" : "|" + note);
        }
    }

    /** 統計結果 */
    public static class Stats {
        public int count = 0;              // 樣本數
        public int distinctNt = 0;         // 不同 nt 數
        public int parityOnes = 0;         // 全部 parity bit 中 1 的數量
        public int parityZeros = 0;        // 全部 parity bit 中 0 的數量
        public int[] parityOnesPerBit = new int[8];   // 每個 byte 位置（0..7）的 1 數量
    }

    public String uid = "";
    public int sector = 0;
    public int block = -1;
    public final List<Auth> auths = new ArrayList<>();
    public String source = "";

    public HardnestedSample() {}

    // ── parse ─────────────────────────────────────────────

    public static HardnestedSample parse(String text) {
        if (text == null) throw new IllegalArgumentException("樣本內容為空");
        HardnestedSample s = new HardnestedSample();
        boolean hasUid = false;
        boolean hasBlock = false;

        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException("無法解析行：" + line);
            String k = line.substring(0, eq).trim().toLowerCase(Locale.US);
            String v = line.substring(eq + 1).trim();
            switch (k) {
                case "uid":
                    s.uid = v;
                    hasUid = true;
                    break;
                case "sector":
                    s.sector = parseInt(v, "sector");
                    break;
                case "block":
                    s.block = parseInt(v, "block");
                    hasBlock = true;
                    break;
                case "auth":
                    if (s.auths.size() >= MAX_SAMPLES) {
                        throw new IllegalArgumentException("樣本數超過上限（" + MAX_SAMPLES + "）");
                    }
                    s.auths.add(parseAuth(v));
                    break;
                case "source":
                    s.source = v;
                    break;
                default:
                    break;   // 忽略未知欄位
            }
        }

        if (!hasUid) throw new IllegalArgumentException("缺少 uid");
        String uidHex = cleanHex(s.uid, "uid");
        if (uidHex.length() < 8 || uidHex.length() > 16) {
            throw new IllegalArgumentException("uid 格式錯誤（需 4~8 bytes hex）");
        }
        s.uid = uidHex.toUpperCase(Locale.US);

        if (s.sector < 0) throw new IllegalArgumentException("sector 不可為負");
        if (!hasBlock) s.block = s.sector * 4 + 3;     // 沒給 block → 該扇區 trailer
        if (s.block < 0) throw new IllegalArgumentException("block 不可為負");
        return s;
    }

    private static Auth parseAuth(String v) {
        String main = v;
        String note = "";
        int bar = v.indexOf('|');
        if (bar >= 0) {
            main = v.substring(0, bar);
            note = v.substring(bar + 1).trim();
        }
        String[] p = main.split(":", -1);
        if (p.length != 3) {
            throw new IllegalArgumentException("auth 需 nt:ntEnc:par（3 段）：" + v);
        }
        String ntHex = cleanHex(p[0], "nt");
        String encHex = cleanHex(p[1], "ntEnc");
        String parHex = cleanHex(p[2], "par");
        if (ntHex.length() != 8) throw new IllegalArgumentException("nt 需 4 bytes（8 個 hex）：" + p[0]);
        if (encHex.length() != 8) throw new IllegalArgumentException("ntEnc 需 4 bytes（8 個 hex）：" + p[1]);
        if (parHex.length() != 2) throw new IllegalArgumentException("par 需 1 byte（2 個 hex）：" + p[2]);
        Auth a = new Auth();
        a.nt = (int) Long.parseLong(ntHex, 16);
        a.ntEnc = (int) Long.parseLong(encHex, 16);
        a.par = Integer.parseInt(parHex, 16);
        a.note = note;
        return a;
    }

    /** 去掉空白後檢查是否全為 hex（不合法就丟例外） */
    private static String cleanHex(String v, String name) {
        if (v == null) throw new IllegalArgumentException(name + " 不可為空");
        String h = v.replaceAll("\\s|_", "");
        if (h.isEmpty()) throw new IllegalArgumentException(name + " 不可為空");
        if (!h.matches("[0-9A-Fa-f]+")) {
            throw new IllegalArgumentException(name + " 含非 hex 字元：" + v);
        }
        return h;
    }

    private static int parseInt(String v, String name) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(name + " 不是整數：" + v);
        }
    }

    // ── serialize ─────────────────────────────────────────

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append(MAGIC).append('\n');
        sb.append("uid=").append(uid == null ? "" : uid.toUpperCase(Locale.US)).append('\n');
        sb.append("sector=").append(sector).append('\n');
        sb.append("block=").append(block).append('\n');
        for (Auth a : auths) {
            sb.append("auth=").append(String.format(Locale.US, "%08X:%08X:%02X",
                    a.nt, a.ntEnc, a.par & 0xFF));
            if (a.note != null && !a.note.isEmpty()) sb.append('|').append(a.note);
            sb.append('\n');
        }
        if (source != null && !source.isEmpty()) sb.append("source=").append(source).append('\n');
        return sb.toString();
    }

    // ── 統計 ─────────────────────────────────────────────

    public Stats stats() {
        Stats st = new Stats();
        st.count = auths.size();
        Set<Integer> nts = new HashSet<>();
        for (Auth a : auths) {
            nts.add(a.nt);
            for (int i = 0; i < 8; i++) {
                int bit = a.parBit(i);
                if (bit == 1) {
                    st.parityOnes++;
                    st.parityOnesPerBit[i]++;
                } else {
                    st.parityZeros++;
                }
            }
        }
        st.distinctNt = nts.size();
        return st;
    }

    /** UID 最後 4 bytes（big-endian，對應 mfoc 的 authuid）；不足 4 bytes 回 0 */
    public int uidWord() {
        return HardnestedCore.uidWord(uid);
    }

    /** 方便測試／UI 的一行摘要 */
    public String summary() {
        Stats st = stats();
        StringBuilder sb = new StringBuilder();
        sb.append("樣本 ").append(st.count).append(" 筆（不同 nt ").append(st.distinctNt).append(" 個）");
        sb.append(" · parity 1/0 = ").append(st.parityOnes).append("/").append(st.parityZeros);
        return sb.toString();
    }

    // ── 工具 ─────────────────────────────────────────────

    public static byte[] intToBytes(int v) {
        return new byte[]{(byte) (v >>> 24), (byte) (v >>> 16), (byte) (v >>> 8), (byte) v};
    }

    public static int bytesToInt(byte[] b, int off) {
        if (b == null || off + 4 > b.length) throw new IllegalArgumentException("需要 4 bytes");
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    /** parity byte 的 bit 計算：bit i（MSB 起算） */
    public static int parityBit(int par, int index) {
        return (par >>> (7 - index)) & 1;
    }
}
