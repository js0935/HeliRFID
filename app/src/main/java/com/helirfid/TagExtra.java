package com.helirfid;

import java.util.Locale;

/**
 * 標籤額外資訊（純邏輯，可單元測試，不依賴 Android 類別）：
 * - MifareUltralight / NTAG 卡型判斷（ATQA / SAK / MifareUltralight.getType()）
 * - 預估 page 數
 * - page 資料格式化（每 page 4 bytes）
 *
 * 注意：MifareUltralight.getType() 回傳 1 = TYPE_ULTRALIGHT、2 = TYPE_ULTRALIGHT_C、0 = TYPE_UNKNOWN。
 * NTAG21x 在 Android 上也會回 TYPE_ULTRALIGHT（相容），因此用 UID 長度（7 bytes）區分。
 */
public final class TagExtra {

    private TagExtra() {}

    // MifareUltralight.getType() 的數值（不 import android 以便單元測試）
    public static final int UL_TYPE_UNKNOWN = 0;
    public static final int UL_TYPE_ULTRALIGHT = 1;
    public static final int UL_TYPE_ULTRALIGHT_C = 2;

    // ATQA（以 NfcA.getAtqa() 的位元組順序組成：atqa = (b0<<8)|b1）
    public static final int ATQA_UL_4BYTE = 0x0400;   // bytes 04 00 → Ultralight（4 bytes UID）
    public static final int ATQA_UL_7BYTE = 0x4400;   // bytes 44 00 → NTAG21x / Ultralight（7 bytes UID）

    /** 回傳卡型文字（不會回 null） */
    public static String ultralightKind(int atqa, int sak, int ulType, int uidLen) {
        if (ulType == UL_TYPE_ULTRALIGHT_C) return "MIFARE Ultralight C";
        if (ulType == UL_TYPE_ULTRALIGHT) {
            if (uidLen >= 7) return "NTAG 系列 / Ultralight（7 bytes UID）";
            if (atqa == ATQA_UL_7BYTE) return "NTAG 系列 / Ultralight（7 bytes UID）";
            return "MIFARE Ultralight";
        }
        // ulType == UNKNOWN：用 ATQA / SAK 猜
        if (sak == 0 && atqa == ATQA_UL_7BYTE) return "可能是 NTAG / Ultralight（SAK=00，7 bytes UID）";
        if (sak == 0 && atqa == ATQA_UL_4BYTE) return "可能是 MIFARE Ultralight（SAK=00）";
        return "非 Ultralight";
    }

    /** 依卡型預估 page 數（實際讀取時仍以 readPages 成功與否為準） */
    public static int guessPageCount(int atqa, int sak, int ulType, int uidLen) {
        if (ulType == UL_TYPE_ULTRALIGHT_C) return 48;
        if (ulType == UL_TYPE_ULTRALIGHT || (sak == 0 && (atqa == ATQA_UL_7BYTE || atqa == ATQA_UL_4BYTE))) {
            return (uidLen >= 7 || atqa == ATQA_UL_7BYTE) ? 45 : 16;   // NTAG213 45 pages / Ultralight 16 pages
        }
        return 0;
    }

    /** 把 page 資料（每 page 4 bytes）格式化成一行一行："P00 : 04A1B2C3" */
    public static String formatPages(byte[] data, int firstPage) {
        if (data == null || data.length == 0) return "";
        StringBuilder sb = new StringBuilder();
        int pages = data.length / 4;
        for (int p = 0; p < pages; p++) {
            if (p > 0) sb.append('\n');
            sb.append(String.format(Locale.US, "P%02d : ", firstPage + p));
            for (int k = 0; k < 4; k++) {
                sb.append(String.format(Locale.US, "%02X", data[p * 4 + k] & 0xFF));
            }
        }
        return sb.toString();
    }

    /** 把 NfcA.getAtqa() 的位元組轉成整數（b0 在高位） */
    public static int atqaInt(byte[] atqa) {
        if (atqa == null || atqa.length < 2) return 0;
        return ((atqa[0] & 0xFF) << 8) | (atqa[1] & 0xFF);
    }
}
