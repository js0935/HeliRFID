package com.helirfid;

import java.util.Locale;

/** UID 格式轉換：hex / 10 碼十進位 / 8 碼 / Wiegand 26 / 34 */
public final class NfcUid {

    private NfcUid() {}

    public static String hex(byte[] d) {
        if (d == null) return "";
        StringBuilder sb = new StringBuilder(d.length * 2);
        for (byte b : d) sb.append(String.format(Locale.US, "%02X", b));
        return sb.toString();
    }

    public static byte[] fromHex(String s) {
        if (s == null) return new byte[0];
        s = s.replaceAll("[^0-9A-Fa-f]", "");
        if (s.length() % 2 != 0) s = "0" + s;
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /** 4-byte UID（小端）→ 10 碼十進位（台灣門禁常見） */
    public static String dec10(byte[] uid) {
        if (uid == null || uid.length < 4) return "-";
        long v = ((long) (uid[3] & 0xFF) << 24)
                | ((long) (uid[2] & 0xFF) << 16)
                | ((long) (uid[1] & 0xFF) << 8)
                | (uid[0] & 0xFF);
        return String.format(Locale.US, "%010d", v);
    }

    /** 8 碼（前 4 bytes 的 hex） */
    public static String hex8(byte[] uid) {
        if (uid == null || uid.length < 4) return "-";
        return String.format(Locale.US, "%02X%02X%02X%02X", uid[0], uid[1], uid[2], uid[3]);
    }

    /** 反轉位元組（有些系統用大端） */
    public static String reversedHex(byte[] uid) {
        if (uid == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = uid.length - 1; i >= 0; i--) sb.append(String.format(Locale.US, "%02X", uid[i]));
        return sb.toString();
    }

    /** 取 24-bit 資料（前 3 bytes） */
    private static int bits24(byte[] uid) {
        return ((uid[0] & 0xFF) << 16) | ((uid[1] & 0xFF) << 8) | (uid[2] & 0xFF);
    }

    /** Wiegand 26：1 個偶同位 + 24 bit 資料 + 1 個奇同位 */
    public static String wiegand26(byte[] uid) {
        if (uid == null || uid.length < 3) return "-";
        int d = bits24(uid);
        int high12 = (d >> 12) & 0xFFF;   // 前 12 bit
        int low12 = d & 0xFFF;            // 後 12 bit
        int p1 = Integer.bitCount(high12) % 2 == 0 ? 0 : 1;   // even parity
        int p2 = Integer.bitCount(low12) % 2 == 0 ? 1 : 0;    // odd parity
        long w = ((long) p1 << 25) | ((long) d << 1) | p2;
        return String.format(Locale.US, "%08d", w);
    }

    /** Wiegand 34：1 個偶同位 + 32 bit 資料 + 1 個奇同位 */
    public static String wiegand34(byte[] uid) {
        if (uid == null || uid.length < 4) return "-";
        long d = ((long) (uid[0] & 0xFF) << 24) | ((long) (uid[1] & 0xFF) << 16)
                | ((long) (uid[2] & 0xFF) << 8) | (uid[3] & 0xFF);
        int high16 = (int) ((d >> 16) & 0xFFFF);
        int low16 = (int) (d & 0xFFFF);
        int p1 = Integer.bitCount(high16) % 2 == 0 ? 0 : 1;
        int p2 = Integer.bitCount(low16) % 2 == 0 ? 1 : 0;
        long w = ((long) p1 << 33) | (d << 1) | p2;
        return String.format(Locale.US, "%010d", w);
    }

    /** 把整段 UID 轉成多種格式的文字 */
    public static String describe(byte[] uid) {
        if (uid == null || uid.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("UID (hex)      : ").append(hex(uid)).append('\n');
        sb.append("UID (reversed) : ").append(reversedHex(uid)).append('\n');
        sb.append("8 碼           : ").append(hex8(uid)).append('\n');
        sb.append("10 碼 (dec)    : ").append(dec10(uid)).append('\n');
        sb.append("Wiegand 26     : ").append(wiegand26(uid)).append('\n');
        sb.append("Wiegand 34     : ").append(wiegand34(uid)).append('\n');
        sb.append("位元組數       : ").append(uid.length).append('\n');
        return sb.toString();
    }
}
