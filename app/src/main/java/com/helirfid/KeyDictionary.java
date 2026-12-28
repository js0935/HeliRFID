package com.helirfid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 金鑰字典：內建常用金鑰 + 讀取 MCT .keys / M1T .mfd 檔 */
public final class KeyDictionary {

    private KeyDictionary() {}

    /** 內建常用金鑰（hex 12 碼） */
    public static final String[] BUILTIN = {
            "FFFFFFFFFFFF", "000000000000", "A0A1A2A3A4A5", "D3F7D3F7D3F7",
            "A0B0C0D0E0F0", "B0B1B2B3B4B5", "A1B2C3D4E5F6", "C0C1C2C3C4C5",
            "4D3A99C351DD", "1A982C7E45EA", "714C5C886E97", "587EE4F9A8B3",
            "A18EEDCEA4F6", "506050605060", "44454D4F414D", "434144454D4F",
            "56494E474341", "56494E474344", "53414C544F4E", "686F74656C31",
            "686F74656C32", "686F74656C33", "4B0B20104B0B", "828384858687",
            "4A49434F5059", "49434F505958", "50494B2B3752", "8E0C99CCCCC0",
            "81BD43176684", "FD452B2C1122", "931A4499C3D7", "8D540A123456",
            "000000000001", "A234B456C789",
            "111111111111", "222222222222", "333333333333", "444444444444",
            "555555555555", "666666666666", "777777777777", "888888888888",
            "999999999999", "AAAAAAAAAAAA", "BBBBBBBBBBBB", "CCCCCCCCCCCC",
            "DDDDDDDDDDDD", "EEEEEEEEEEEE", "010203040506", "0A0B0C0D0E0F",
            "112233445566", "123456789ABC", "1234567890AB", "2143658709AB",
            "3456789ABCDE", "404142434445", "616263646566", "6768696A6B6C",
            "A12233445566", "ABABABABABAB", "ABCDEFABCDEF", "AB0CD0EF0AB0",
            "ABCD01020304", "ACB1230FEDCB", "AABBCCDDEEFF", "010101010101",
            "020202020202", "030303030303", "040404040404", "050505050505",
            "060606060606", "070707070707", "080808080808", "090909090909",
            "0A0A0A0A0A0A", "0B0B0B0B0B0B", "0C0C0C0C0C0C", "0D0D0D0D0D0D",
            "0E0E0E0E0E0E", "0F0F0F0F0F0F", "101010101010", "202020202020",
            "303030303030",
    };

    public static List<String> builtin() {
        Set<String> s = new LinkedHashSet<>();
        for (String k : BUILTIN) s.add(k);
        return new ArrayList<>(s);
    }

    /** MCT .keys 檔：每行一把 12 碼 hex（可含註解 / 空白） */
    public static List<String> parseKeysText(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\\r?\\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#") || t.startsWith("//")) continue;
            String[] parts = t.split("[\\s,;]+");
            for (String p : parts) {
                String h = p.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
                if (h.length() == 12) out.add(h);
            }
        }
        return out;
    }

    /** 方向 AP：字典檔案解析統計（keys 為大寫去重、保留首次出現順序） */
    public static class ParseStats {
        public final List<String> keys;
        public final int validCount;
        public final int invalidCount;
        public final int duplicateCount;

        public ParseStats(List<String> keys, int validCount, int invalidCount, int duplicateCount) {
            this.keys = Collections.unmodifiableList(new ArrayList<>(keys));
            this.validCount = validCount;
            this.invalidCount = invalidCount;
            this.duplicateCount = duplicateCount;
        }
    }

    /**
     * 方向 AP：解析 MCT .keys／字典文字並統計重複與無效 token。
     * 規則與 {@link #parseKeysText(String)} 相同（`#`／`//` 註解、空白逗號分號分隔、
     * 取 hex 後需 12 碼），但金鑰大寫去重、保留首次出現順序。
     * 無效 token：解析後 hex 長度不為 12；合法重複：正規化後已出現過。
     */
    public static ParseStats parseKeysTextStats(String text) {
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        int valid = 0;
        int invalid = 0;
        int duplicates = 0;
        if (text != null) {
            for (String line : text.split("\\r?\\n")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#") || t.startsWith("//")) continue;
                String[] parts = t.split("[\\s,;]+");
                for (String p : parts) {
                    if (p.isEmpty()) continue;
                    String h = p.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.US);
                    if (h.length() != 12) {
                        invalid++;
                        continue;
                    }
                    valid++;
                    if (!unique.add(h)) duplicates++;
                }
            }
        }
        return new ParseStats(new ArrayList<>(unique), valid, invalid, duplicates);
    }

    /** M1T key.mfd / dump：從 sector trailer 抓 key A / B（1K=1024、4K=4096） */
    public static List<String> parseMfd(byte[] dump) {
        List<String> out = new ArrayList<>();
        if (dump == null) return out;
        int sectors;
        if (dump.length >= 4096) sectors = 40;
        else if (dump.length >= 1024) sectors = 16;
        else return out;

        for (int s = 0; s < sectors; s++) {
            int trailerBlock = sectorTrailerBlock(s);
            int off = trailerBlock * 16;
            if (off + 16 > dump.length) break;
            out.add(NfcUid.hex(slice(dump, off, 6)));
            out.add(NfcUid.hex(slice(dump, off + 10, 6)));
        }
        return out;
    }

    public static int sectorTrailerBlock(int sector) {
        if (sector < 32) return sector * 4 + 3;
        return 128 + (sector - 32) * 16 + 15;
    }

    /**
     * M1T auto_keys 規則：檔名以卡片 UID（小寫）開頭、副檔名 .key.mfd（例 a0b1c2d3.key.mfd）。
     * 比對時不分大小寫。
     */
    public static boolean matchesAutoKeyName(String fileName, String uidHex) {
        if (fileName == null || uidHex == null) return false;
        String f = fileName.trim().toLowerCase(Locale.US);
        String u = uidHex.replaceAll("[^0-9A-Fa-f]", "").toLowerCase(Locale.US);
        if (u.isEmpty()) return false;
        if (!f.endsWith(".key.mfd")) return false;
        return f.startsWith(u);
    }

    private static byte[] slice(byte[] src, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(src, off, out, 0, len);
        return out;
    }
}
