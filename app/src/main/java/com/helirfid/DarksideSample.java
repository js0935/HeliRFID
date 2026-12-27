package com.helirfid;

import java.util.Locale;

/**
 * Darkside 離線樣本（外部工具如 mfcuk/PN532 抓到的 chosen Nr + NACK keystream）。
 *
 * 純文字格式（KEY=VALUE）：
 * <pre>
 * # HeliRFID darkside sample v1
 * uid=A0B1C2D3
 * sector=0
 * block=0
 * nt=11223344
 * nr=00000000
 * ar=FACECAFE
 * ks=04080F0507010702
 * par=0102030F141A1113
 * note=...
 * source=...
 * </pre>
 */
public class DarksideSample {

    public static final String MAGIC = "# HeliRFID darkside sample v1";

    public String uid = "";
    public int sector = 0;
    public int block = -1;
    public int nt = 0;
    public int nr = 0;
    public int ar = 0;
    public int[] ks = new int[8];
    public int[][] par = new int[8][8];
    public String note = "";
    public String source = "";

    public DarksideSample() {}

    /** UID 最後 4 bytes（big-endian） */
    public int uidInt() {
        String h = uid.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
        if (h.length() < 8) throw new IllegalArgumentException("uid 太短");
        return (int) Long.parseLong(h.substring(h.length() - 8), 16);
    }

    /** common prefix 的 29-bit 前綴（mfcuk: spoofNrEnc & 0xFFFFFF1F） */
    public int pfx() {
        return nr & 0xFFFFFF1F;
    }

    /** reader response（mfcuk: spoofArEnc） */
    public int rr() {
        return ar;
    }

    public static DarksideSample parse(String text) {
        if (text == null) throw new IllegalArgumentException("樣本內容為空");
        DarksideSample s = new DarksideSample();
        String ksHex = null, parHex = null;
        boolean hasUid = false;

        for (String raw : text.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue;
            int eq = line.indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException("無法解析行：" + line);
            String k = line.substring(0, eq).trim().toLowerCase(Locale.US);
            String v = line.substring(eq + 1).trim();
            switch (k) {
                case "uid": s.uid = v; hasUid = true; break;
                case "sector": s.sector = parseInt(v, "sector"); break;
                case "block": s.block = parseInt(v, "block"); break;
                case "nt": s.nt = parseHex32(v, "nt"); break;
                case "nr": s.nr = parseHex32(v, "nr"); break;
                case "ar": s.ar = parseHex32(v, "ar"); break;
                case "ks": ksHex = v; break;
                case "par": parHex = v; break;
                case "note": s.note = v; break;
                case "source": s.source = v; break;
                default: break;   // 忽略未知欄位
            }
        }

        if (!hasUid) throw new IllegalArgumentException("缺少 uid");
        String uidHex = s.uid.replaceAll("[^0-9A-Fa-f]", "");
        if (uidHex.length() < 8 || uidHex.length() > 16 || uidHex.length() % 2 != 0) {
            throw new IllegalArgumentException("uid 格式錯誤（需 4~8 bytes hex）");
        }
        s.uid = uidHex.toUpperCase(Locale.US);

        if (ksHex == null) throw new IllegalArgumentException("缺少 ks");
        String ksClean = ksHex.replaceAll("[^0-9A-Fa-f]", "");
        if (ksClean.length() != 16) throw new IllegalArgumentException("ks 需 8 bytes（16 個 hex）");
        for (int i = 0; i < 8; i++) {
            s.ks[i] = Integer.parseInt(ksClean.substring(i * 2, i * 2 + 2), 16);
        }

        if (parHex == null) throw new IllegalArgumentException("缺少 par");
        String parClean = parHex.replaceAll("[^0-9A-Fa-f]", "");
        if (parClean.length() != 16) throw new IllegalArgumentException("par 需 8×8 bits（16 個 hex）");
        for (int c = 0; c < 8; c++) {
            int row = Integer.parseInt(parClean.substring(c * 2, c * 2 + 2), 16);
            for (int j = 0; j < 8; j++) s.par[c][j] = (row >>> (7 - j)) & 1;
        }

        if (s.sector < 0) throw new IllegalArgumentException("sector 不可為負");
        if (s.block < 0) s.block = s.sector * 4 + 3;   // 沒給 block 就用該扇區 trailer
        return s;
    }

    public String serialize() {
        StringBuilder sb = new StringBuilder();
        sb.append(MAGIC).append('\n');
        sb.append("uid=").append(uid == null ? "" : uid.toUpperCase(Locale.US)).append('\n');
        sb.append("sector=").append(sector).append('\n');
        sb.append("block=").append(block).append('\n');
        sb.append("nt=").append(hex32(nt)).append('\n');
        sb.append("nr=").append(hex32(nr)).append('\n');
        sb.append("ar=").append(hex32(ar)).append('\n');
        sb.append("ks=");
        for (int i = 0; i < 8; i++) sb.append(String.format(Locale.US, "%02X", ks[i] & 0xFF));
        sb.append('\n');
        sb.append("par=");
        for (int c = 0; c < 8; c++) {
            int row = 0;
            for (int j = 0; j < 8; j++) row = (row << 1) | (par[c][j] & 1);
            sb.append(String.format(Locale.US, "%02X", row));
        }
        sb.append('\n');
        if (note != null && !note.isEmpty()) sb.append("note=").append(note).append('\n');
        if (source != null && !source.isEmpty()) sb.append("source=").append(source).append('\n');
        return sb.toString();
    }

    private static int parseInt(String v, String name) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(name + " 不是整數：" + v);
        }
    }

    private static int parseHex32(String v, String name) {
        String h = v.replaceAll("[^0-9A-Fa-f]", "");
        if (h.length() != 8) throw new IllegalArgumentException(name + " 需 8 個 hex（4 bytes）");
        return (int) Long.parseLong(h, 16);
    }

    private static String hex32(int v) {
        return String.format(Locale.US, "%08X", v);
    }
}
