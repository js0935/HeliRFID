package com.helirfid;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * 扇區候選金鑰純邏輯（方向 N，無 Android 相依，可單元測試）：
 * 金鑰庫同扇區 keyA／keyB → 金鑰庫其他扇區金鑰 → 上一扇區成功的 key → baseKeys
 * （605 常見金鑰＋內建字典＋auto_keys），全部正規化大寫並去重。
 */
public class KeyCandidates {

    /** 正規化金鑰：去前後空白轉大寫，必須是 12 碼 hex，否則回 null */
    public static String normalize(String key) {
        if (key == null) return null;
        String k = key.trim().toUpperCase(Locale.US);
        if (k.length() != 12) return null;
        for (int i = 0; i < 12; i++) {
            char c = k.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F');
            if (!hex) return null;
        }
        return k;
    }

    /** 12 碼 hex 金鑰 → 6 bytes；不合法回 null */
    public static byte[] hexToBytes(String key) {
        String k = normalize(key);
        if (k == null) return null;
        byte[] out = new byte[6];
        for (int i = 0; i < 6; i++) {
            out[i] = (byte) Integer.parseInt(k.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /** 金鑰 hex 清單 → byte[6] 清單（略過不合法的項目，保持順序） */
    public static List<byte[]> toByteKeys(List<String> hexKeys) {
        List<byte[]> out = new ArrayList<>();
        if (hexKeys == null) return out;
        for (String k : hexKeys) {
            byte[] b = hexToBytes(k);
            if (b != null) out.add(b);
        }
        return out;
    }

    /**
     * 某扇區候選金鑰順序（大寫去重）：
     * 1) profile 該扇區的 keyA[sector]、keyB[sector]
     * 2) profile 其他扇區的金鑰（依扇區順序 keyA → keyB）
     * 3) lastGoodKey（上一扇區成功的 key）
     * 4) baseKeys（605 常見＋builtin＋auto_keys）
     */
    public static List<String> forSector(CardProfile profile, int sector,
                                         String lastGoodKey, List<String> baseKeys) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (profile != null) {
            if (sector >= 0) {
                if (profile.keyA != null && sector < profile.keyA.length) add(out, profile.keyA[sector]);
                if (profile.keyB != null && sector < profile.keyB.length) add(out, profile.keyB[sector]);
            }
            if (profile.keyA != null) for (String k : profile.keyA) add(out, k);
            if (profile.keyB != null) for (String k : profile.keyB) add(out, k);
        }
        add(out, lastGoodKey);
        if (baseKeys != null) for (String k : baseKeys) add(out, k);
        return new ArrayList<>(out);
    }

    private static void add(LinkedHashSet<String> out, String key) {
        String k = normalize(key);
        if (k != null) out.add(k);
    }
}
