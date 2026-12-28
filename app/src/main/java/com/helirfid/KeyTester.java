package com.helirfid;

import android.nfc.Tag;
import android.nfc.tech.MifareClassic;

import java.util.ArrayList;
import java.util.List;

public class KeyTester {

    private static final String[][] KEY_ENTRIES = {
        {"工廠預設 (全 FF)",              "FFFFFFFFFFFF"},
        {"全零",                          "000000000000"},
        {"NXP 測試",                      "A0A1A2A3A4A5"},
        {"NDEF 預設",                     "D3F7D3F7D3F7"},
        {"順序 ABCDEF",                   "A0B0C0D0E0F0"},
        {"順序 B0B1B2",                   "B0B1B2B3B4B5"},
        {"順序 A1B2C3",                   "A1B2C3D4E5F6"},
        {"順序 C0C1C2",                   "C0C1C2C3C4C5"},
        {"Mifare 1K 運輸",               "4D3A99C351DD"},
        {"Mifare 4K 運輸",               "1A982C7E45EA"},
        {"Legic 運輸",                    "714C5C886E97"},
        {"NXP 半導體",                    "587EE4F9A8B3"},
        {"NXP 工程",                      "A18EEDCEA4F6"},
        {"NXP 測試 B",                    "506050605060"},
        {"VingCard 飯店 A",               "44454D4F414D"},
        {"VingCard 飯店 B",               "434144454D4F"},
        {"VingCard 飯店 C",               "56494E474341"},
        {"VingCard 飯店 D",               "56494E474344"},
        {"飯店 SALTON",                   "53414C544F4E"},
        {"飯店 hotel1",                   "686F74656C31"},
        {"飯店 hotel2",                   "686F74656C32"},
        {"飯店 hotel3",                   "686F74656C33"},
        {"荷蘭 OV-Chipkaart",             "4B0B20104B0B"},
        {"瑞典 Västtrafiken",             "828384858687"},
        {"iCopy-X 預設",                  "4A49434F5059"},
        {"iCopy-X 備用",                  "49434F505958"},
        {"RKF 莫斯科地鐵",                 "50494B2B3752"},
        {"基輔地鐵 A",                     "8E0C99CCCCC0"},
        {"基輔地鐵 B",                     "81BD43176684"},
        {"基輔地鐵 C",                     "FD452B2C1122"},
        {"XXT 停車卡",                     "931A4499C3D7"},
        {"俄羅斯 Troika",                  "8D540A123456"},
        {"英國 Oyster",                    "000000000001"},
        {"香港八達通 A",                   "A234B456C789"},
        {"1 重複",                         "111111111111"},
        {"2 重複",                         "222222222222"},
        {"3 重複",                         "333333333333"},
        {"4 重複",                         "444444444444"},
        {"5 重複",                         "555555555555"},
        {"6 重複",                         "666666666666"},
        {"7 重複",                         "777777777777"},
        {"8 重複",                         "888888888888"},
        {"9 重複",                         "999999999999"},
        {"A 重複",                         "AAAAAAAAAAAA"},
        {"B 重複",                         "BBBBBBBBBBBB"},
        {"C 重複",                         "CCCCCCCCCCCC"},
        {"D 重複",                         "DDDDDDDDDDDD"},
        {"E 重複",                         "EEEEEEEEEEEE"},
        {"順序 01-06",                     "010203040506"},
        {"順序 0A-0F",                     "0A0B0C0D0E0F"},
        {"順序 11-16",                     "112233445566"},
        {"順序 12-17",                     "123456789ABC"},
        {"順序 12-10",                     "1234567890AB"},
        {"順序 21-09",                     "2143658709AB"},
        {"順序 34-3E",                     "3456789ABCDE"},
        {"順序 40-45",                     "404142434445"},
        {"順序 61-66 (abcdef)",           "616263646566"},
        {"順序 67-6C (ghijkl)",           "6768696A6B6C"},
        {"A122 測試",                      "A12233445566"},
        {"ABAB 測試",                      "ABABABABABAB"},
        {"ABCD 測試",                      "ABCDEFABCDEF"},
        {"AB0C 測試",                      "AB0CD0EF0AB0"},
        {"ABCD-01 測試",                   "ABCD01020304"},
        {"ACB1 測試",                      "ACB1230FEDCB"},
        {"AABB 測試",                      "AABBCCDDEEFF"},
        {"01 重複",                        "010101010101"},
        {"02 重複",                        "020202020202"},
        {"03 重複",                        "030303030303"},
        {"04 重複",                        "040404040404"},
        {"05 重複",                        "050505050505"},
        {"06 重複",                        "060606060606"},
        {"07 重複",                        "070707070707"},
        {"08 重複",                        "080808080808"},
        {"09 重複",                        "090909090909"},
        {"0A 重複",                        "0A0A0A0A0A0A"},
        {"0B 重複",                        "0B0B0B0B0B0B"},
        {"0C 重複",                        "0C0C0C0C0C0C"},
        {"0D 重複",                        "0D0D0D0D0D0D"},
        {"0E 重複",                        "0E0E0E0E0E0E"},
        {"0F 重複",                        "0F0F0F0F0F0F"},
        {"0F01 循環",                      "0F010F010F01"},
        {"F0 重複",                        "F0F0F0F0F0F0"},
        {"F1-F6 順序",                     "F1F2F3F4F5F6"},
        {"3E-00 系列",                     "3E0000000000"},
        {"4D-00 系列",                     "4D0000000000"},
        {"4E-00 系列",                     "4E0000000000"},
        {"50-00 系列",                     "500000000000"},
        {"51-00 系列",                     "510000000000"},
        {"52-00 系列",                     "520000000000"},
        {"53-00 系列",                     "530000000000"},
        {"54-00 系列",                     "540000000000"},
        {"55-00 系列",                     "550000000000"},
        {"56-00 系列",                     "560000000000"},
        {"57-00 系列",                     "570000000000"},
        {"58-00 系列",                     "580000000000"},
        {"59-00 系列",                     "590000000000"},
        {"12 重複",                        "121212121212"},
        {"13 重複",                        "131313131313"},
        {"14 重複",                        "141414141414"},
        {"15 重複",                        "151515151515"},
        {"16 重複",                        "161616161616"},
        {"17 重複",                        "171717171717"},
        {"18 重複",                        "181818181818"},
        {"19 重複",                        "191919191919"},
        {"1A 重複",                        "1A1A1A1A1A1A"},
        {"1B 重複",                        "1B1B1B1B1B1B"},
        {"1C 重複",                        "1C1C1C1C1C1C"},
        {"1D 重複",                        "1D1D1D1D1D1D"},
        {"1E 重複",                        "1E1E1E1E1E1E"},
        {"1F 重複",                        "1F1F1F1F1F1F"},
        {"20 重複",                        "202020202020"},
        {"21 重複",                        "212121212121"},
        {"23 重複",                        "232323232323"},
        {"24 重複",                        "242424242424"},
        {"25 重複",                        "252525252525"},
        {"26 重複",                        "262626262626"},
        {"27 重複",                        "272727272727"},
        {"28 重複",                        "282828282828"},
        {"29 重複",                        "292929292929"},
        {"2A 重複",                        "2A2A2A2A2A2A"},
        {"2B 重複",                        "2B2B2B2B2B2B"},
        {"2C 重複",                        "2C2C2C2C2C2C"},
        {"2D 重複",                        "2D2D2D2D2D2D"},
        {"2E 重複",                        "2E2E2E2E2E2E"},
        {"2F 重複",                        "2F2F2F2F2F2F"},
        {"30 重複",                        "303030303030"},
        {"31 重複",                        "313131313131"},
        {"32 重複",                        "323232323232"},
        {"41 重複",                        "414141414141"},
        {"42 重複",                        "424242424242"},
        {"43 重複",                        "434343434343"},
        {"46 重複",                        "464646464646"},
        {"47 重複",                        "474747474747"},
        {"48 重複",                        "484848484848"},
        {"49 重複",                        "494949494949"},
        {"4A 重複",                        "4A4A4A4A4A4A"},
        {"4B 重複",                        "4B4B4B4B4B4B"},
        {"4C 重複",                        "4C4C4C4C4C4C"},
        {"4D 重複",                        "4D4D4D4D4D4D"},
        {"4E 重複",                        "4E4E4E4E4E4E"},
        {"6F (ooo) 重複",                  "6F6F6F6F6F6F"},
        {"70 (ppp) 重複",                  "707070707070"},
        {"71 (qqq) 重複",                  "717171717171"},
        {"73 (sss) 重複",                  "737373737373"},
        {"74 (ttt) 重複",                  "747474747474"},
        {"75 (uuu) 重複",                  "757575757575"},
        {"76 (vvv) 重複",                  "767676767676"},
        {"78 (xxx) 重複",                  "787878787878"},
        {"79 (yyy) 重複",                  "797979797979"},
        {"7A (zzz) 重複",                  "7A7A7A7A7A7A"},
        {"3C (<<) 重複",                   "3C3C3C3C3C3C"},
        {"3E (>>) 重複",                   "3E3E3E3E3E3E"},
        {"3F (??) 重複",                   "3F3F3F3F3F3F"},
        {"secret 字串",                    "736563726574"},
        {"univer 字串",                    "756E69766572"},
        {"ledyor 字串",                    "6C6564796F72"},
        {"cardpass 字串",                  "636172647061"},
        {"nokia 字串",                     "6E6F6B696120"},
        {"icopy 字串",                     "69636F707961"},
        {"FFFF-0000",                      "FFFFFF000000"},
        {"0000-FFFF",                      "000000FFFFFF"},
    };

    private static byte[] hexToBytes(String s) {
        byte[] data = new byte[s.length() / 2];
        for (int i = 0; i < s.length(); i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }

    public static String testKeys(Tag tag) {
        MifareClassic mifare = MifareClassic.get(tag);

        if (mifare == null) {
            return "不支援 Mifare Classic 卡片";
        }

        StringBuilder result = new StringBuilder();
        result.append("金鑰測試結果:\n");
        int foundCount = 0;

        try {
            mifare.connect();

            for (String[] entry : KEY_ENTRIES) {
                if (testSector0Key(mifare, hexToBytes(entry[1]))) {
                    result.append("✓ ").append(entry[0]).append(": ");
                    result.append(entry[1]).append("\n");
                    foundCount++;
                }
            }

            mifare.close();

            if (foundCount == 0) {
                result.append("無可用金鑰");
            } else {
                result.append("\n共找到 ").append(foundCount).append(" 組可用金鑰 (共 ")
                      .append(KEY_ENTRIES.length).append(" 組字典)");
            }

        } catch (Exception e) {
            return "測試失敗: " + e.getMessage();
        }

        return result.toString();
    }

    public static String testKeysAllSectors(Tag tag) {
        MifareClassic mifare = MifareClassic.get(tag);

        if (mifare == null) {
            return "不支援 Mifare Classic 卡片";
        }

        StringBuilder result = new StringBuilder();
        result.append("跨磁區金鑰測試 (").append(KEY_ENTRIES.length).append(" 組字典):\n");

        try {
            mifare.connect();
            int sectorCount = mifare.getSectorCount();
            int totalFound = 0;

            for (int s = 0; s < sectorCount; s++) {
                boolean sectorOk = false;
                for (String[] entry : KEY_ENTRIES) {
                    try {
                        if (mifare.authenticateSectorWithKeyA(s, hexToBytes(entry[1]))) {
                            result.append("S").append(s).append(": ✓ ")
                                  .append(entry[0]).append("\n");
                            sectorOk = true;
                            totalFound++;
                            break;
                        }
                    } catch (Exception e) {
                    }
                }
                if (!sectorOk) {
                    result.append("S").append(s).append(": ✗ 無可用金鑰\n");
                }
            }

            mifare.close();

            result.append("\n總計 ").append(totalFound).append("/")
                  .append(sectorCount).append(" 磁區可存取");

        } catch (Exception e) {
            return "測試失敗: " + e.getMessage();
        }

        return result.toString();
    }

    private static boolean testSector0Key(MifareClassic mifare, byte[] key) {
        try {
            mifare.authenticateSectorWithKeyA(0, key);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String getKeyByKeyName(String keyName) {
        for (String[] entry : KEY_ENTRIES) {
            if (entry[0].equals(keyName)) {
                return entry[1];
            }
        }
        return null;
    }

    public static byte[] getKeyByKeyIndex(int index) {
        if (index >= 0 && index < KEY_ENTRIES.length) {
            return hexToBytes(KEY_ENTRIES[index][1]);
        }
        return null;
    }

    public static int getKeyCount() {
        return KEY_ENTRIES.length;
    }

    public static String getAllKeys() {
        StringBuilder sb = new StringBuilder();
        sb.append("MIFARE Classic 金鑰字典 (").append(KEY_ENTRIES.length).append(" 組):\n\n");
        for (int i = 0; i < KEY_ENTRIES.length; i++) {
            sb.append(String.format("%3d. %-24s %s\n", i + 1, KEY_ENTRIES[i][0], KEY_ENTRIES[i][1]));
        }
        return sb.toString();
    }

    public static String[][] getKeyEntries() {
        return KEY_ENTRIES;
    }

    public static String getKeyHexByIndex(int index) {
        if (index >= 0 && index < KEY_ENTRIES.length) {
            return KEY_ENTRIES[index][1];
        }
        return null;
    }

    public static String getKeyNameByIndex(int index) {
        if (index >= 0 && index < KEY_ENTRIES.length) {
            return KEY_ENTRIES[index][0];
        }
        return null;
    }

    // ── 新版 API（自 revamp-v5 移植，方向 A）：逐扇區字典測試 + 讀 dump ──────

    public static class Found {
        public int sector;
        public String keyA;
        public String keyB;
    }

    public static class Result {
        public boolean isMifareClassic;
        public boolean cancelled;
        public String uid;
        public int sectorCount;
        public int blockCount;
        public List<Found> found = new ArrayList<>();
        public byte[] dump;
        public int triedKeys;
        public int verifiedSectors;
        public long elapsedMs;
    }

    public interface Progress { void onProgress(String msg); }

    /** 快速模式只試前 N 把常見金鑰（＋上一扇區成功的 key） */
    public static final int QUICK_LIMIT = 20;

    /**
     * 組出某扇區的候選順序（純邏輯，可單元測試）：
     * 1) 上一扇區成功的 key（lastGoodKey）最優先
     * 2) 已找到的金鑰快取（cache，最近找到的排前面）
     * 3) 完整字典（quickMode = true 時只取前 QUICK_LIMIT 把）
     * 全部去重（大寫）。
     */
    public static List<String> buildCandidates(List<String> keys, String lastGoodKey,
                                               List<String> cache, boolean quickMode) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        if (lastGoodKey != null && !lastGoodKey.isEmpty()) {
            out.add(lastGoodKey.toUpperCase(java.util.Locale.US));
        }
        if (cache != null) {
            for (String k : cache) {
                if (k != null && !k.isEmpty()) out.add(k.toUpperCase(java.util.Locale.US));
            }
        }
        if (keys != null) {
            int limit = quickMode ? Math.min(QUICK_LIMIT, keys.size()) : keys.size();
            for (int i = 0; i < limit; i++) {
                String k = keys.get(i);
                if (k != null && k.length() == 12) out.add(k.toUpperCase(java.util.Locale.US));
            }
        }
        return new ArrayList<>(out);
    }

    /** 進度文字（含「本扇區已試」）：sector x/y · 本扇區 N 把 · 累計 M 把 · 找到 K */
    public static String progressLineDetail(int sector, int totalSectors, int sectorTried,
                                            int totalTried, int foundSectors) {
        return "sector " + sector + "/" + totalSectors
                + " · 本扇區 " + sectorTried + " 把 · 累計 " + totalTried + " 把 · 找到 " + foundSectors;
    }

    /** 嘗試一把候選 key：回傳 0=沒中、1=keyA 命中、2=keyB 命中 */
    public interface CandidateTrier {
        int tryKey(String keyHex);
    }

    /** 候選嘗試進度回呼（tried = 本次已試把數，含這一把；total = 候選總數） */
    public interface StepListener {
        void onStep(int tried, int total);
    }

    /** runCandidates 的結果（純資料） */
    public static class CandidateRun {
        public int tried;
        public boolean cancelled;
        public String matchedKey;
        public int hit;   // 0=沒中、1=keyA、2=keyB
    }

    /**
     * 候選清單逐一嘗試（純邏輯，可單元測試）：
     * 每次嘗試前先檢查 cancel（已取消就不試）、命中或取消即停。
     * listener 可為 null。
     */
    public static CandidateRun runCandidates(List<String> candidates,
                                             java.util.concurrent.atomic.AtomicBoolean cancel,
                                             CandidateTrier trier, StepListener listener) {
        CandidateRun run = new CandidateRun();
        if (candidates == null) return run;
        for (String k : candidates) {
            if (cancel != null && cancel.get()) { run.cancelled = true; break; }
            run.tried++;
            if (listener != null) listener.onStep(run.tried, candidates.size());
            int hit = trier == null ? 0 : trier.tryKey(k);
            if (hit != 0) { run.hit = hit; run.matchedKey = k; break; }
        }
        return run;
    }

    /** 把成功命中的 key 移到快取最前面（最近找到的優先，大寫去重） */
    public static void promoteKey(List<String> cache, String keyHex) {
        if (cache == null || keyHex == null || keyHex.isEmpty()) return;
        String k = keyHex.toUpperCase(java.util.Locale.US);
        cache.remove(k);
        cache.add(0, k);
    }

    /** 逐扇區試字典（key A / key B），找到就讀該扇區進 dump */
    public static Result test(Tag tag, List<String> keys, Progress p) {
        return test(tag, keys, p, null, false);
    }

    /** 同上，額外支援取消（AtomicBoolean cancel） */
    public static Result test(Tag tag, List<String> keys, Progress p,
                              java.util.concurrent.atomic.AtomicBoolean cancel) {
        return test(tag, keys, p, cancel, false);
    }

    /**
     * 字典測試主流程（方向 K：加速）
     * - 每扇區先試「上一扇區成功的 key」（keyA／keyB 各自記）
     * - 再試「已找到金鑰快取」→ 完整字典（quickMode 只試前 QUICK_LIMIT 把）
     * - 支援 cancel 與進度（含本扇區／累計已試數量）
     */
    public static Result test(Tag tag, List<String> keys, Progress p,
                              java.util.concurrent.atomic.AtomicBoolean cancel, boolean quickMode) {
        Result r = new Result();
        r.uid = NfcUid.hex(tag.getId());
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null) { r.isMifareClassic = false; return r; }
        r.isMifareClassic = true;
        long t0 = System.currentTimeMillis();
        final List<String> foundCache = new ArrayList<>();   // 已找到的金鑰（最近找到的排前面）
        String lastGoodA = null, lastGoodB = null;           // 上一扇區成功的 keyA / keyB
        try {
            mfc.connect();
            r.sectorCount = mfc.getSectorCount();
            r.blockCount = mfc.getBlockCount();
            r.dump = new byte[r.blockCount * 16];

            for (int s = 0; s < r.sectorCount; s++) {
                if (cancel != null && cancel.get()) { r.cancelled = true; break; }
                Found f = new Found();
                f.sector = s;
                int sectorTried = 0;

                // 1) 先試上一扇區成功的 key（keyA / keyB 各自記）
                if (lastGoodA != null) {
                    sectorTried++;
                    r.triedKeys++;
                    try {
                        if (mfc.authenticateSectorWithKeyA(s, NfcUid.fromHex(lastGoodA))) f.keyA = lastGoodA;
                    } catch (Exception ignored) {}
                }
                if (f.keyA == null && lastGoodB != null) {
                    sectorTried++;
                    r.triedKeys++;
                    try {
                        if (mfc.authenticateSectorWithKeyB(s, NfcUid.fromHex(lastGoodB))) f.keyB = lastGoodB;
                    } catch (Exception ignored) {}
                }

                // 2) 候選清單（快取優先 → 完整字典／快速模式前 20 把）
                if (f.keyA == null && f.keyB == null) {
                    final int sector = s;
                    final int baseTried = sectorTried;
                    List<String> all = buildCandidates(keys, null, foundCache, quickMode);
                    List<String> cands = new ArrayList<>();
                    for (String kHex : all) {
                        if (kHex.equals(lastGoodA) || kHex.equals(lastGoodB)) continue;   // 已試過
                        cands.add(kHex);
                    }
                    CandidateRun run = runCandidates(cands, cancel, kHex -> {
                        byte[] k = NfcUid.fromHex(kHex);
                        if (k == null || k.length != 6) return 0;
                        try {
                            if (mfc.authenticateSectorWithKeyA(sector, k)) return 1;
                        } catch (Exception ignored) {}
                        try {
                            if (mfc.authenticateSectorWithKeyB(sector, k)) return 2;
                        } catch (Exception ignored) {}
                        return 0;
                    }, (tried, total) -> {
                        // 節流：每 16 把更新一次進度，避免 UI 被洗版
                        if (p != null && (tried == 1 || tried % 16 == 0)) {
                            p.onProgress(progressLineDetail(sector + 1, r.sectorCount,
                                    baseTried + tried, r.triedKeys + tried, r.found.size()));
                        }
                    });
                    sectorTried += run.tried;
                    r.triedKeys += run.tried;
                    if (run.cancelled) { r.cancelled = true; break; }
                    if (run.hit == 1) f.keyA = run.matchedKey;
                    else if (run.hit == 2) f.keyB = run.matchedKey;
                }
                if (r.cancelled) break;
                if (f.keyA != null || f.keyB != null) {
                    r.found.add(f);
                    if (f.keyA != null) {
                        lastGoodA = f.keyA;
                        promoteKey(foundCache, f.keyA);
                    }
                    if (f.keyB != null) {
                        lastGoodB = f.keyB;
                        promoteKey(foundCache, f.keyB);
                    }
                    try {
                        int first = mfc.sectorToBlock(s);
                        int blocks = mfc.getBlockCountInSector(s);
                        for (int i = 0; i < blocks; i++) {
                            int b = first + i;
                            byte[] data = mfc.readBlock(b);
                            if (data != null && data.length == 16 && (b + 1) * 16 <= r.dump.length) {
                                System.arraycopy(data, 0, r.dump, b * 16, 16);
                            }
                        }
                    } catch (Exception ignored) {}
                }
                if (p != null) {
                    p.onProgress(progressLineDetail(s + 1, r.sectorCount, sectorTried, r.triedKeys, r.found.size()));
                }
                r.verifiedSectors++;
            }
        } catch (Exception ignored) {
        } finally {
            try { mfc.close(); } catch (Exception ignored) {}
        }
        r.elapsedMs = System.currentTimeMillis() - t0;
        return r;
    }

    /**
     * 字典測試結果摘要（純邏輯，可單元測試）：
     * - 取消時第一行加「已取消（已驗證 N 扇區 · 找到 K 扇區 · 試 M 次 · T ms）」
     * - 完成時格式與原本相同（UID 行 → 找到/試/ms 行 → 依扇區排序結果 → 提示 → 金鑰庫）
     */
    public static String buildResultSummary(Result r, boolean quick, String saved) {
        StringBuilder sb = new StringBuilder();
        if (r.cancelled) {
            sb.append("已取消（已驗證 ").append(r.verifiedSectors).append(" 扇區 · 找到 ")
                    .append(r.found.size()).append(" 扇區 · 試 ").append(r.triedKeys).append(" 次 · ")
                    .append(r.elapsedMs).append(" ms）\n");
        }
        sb.append("UID ").append(r.uid).append(" · ").append(r.sectorCount).append(" 扇區 / ")
                .append(r.blockCount).append(" block")
                .append(quick ? "（快速模式）" : "").append('\n');
        sb.append("找到 ").append(r.found.size()).append("/").append(r.sectorCount)
                .append(" 扇區 · 試 ").append(r.triedKeys).append(" 次 · ").append(r.elapsedMs).append(" ms\n");
        // 依扇區排序後顯示，標出 keyA／keyB 命中
        List<Found> sorted = new ArrayList<>(r.found);
        sorted.sort((x, y) -> Integer.compare(x.sector, y.sector));
        for (Found f : sorted) {
            sb.append(String.format(java.util.Locale.US, "S%02d ", f.sector));
            if (f.keyA != null) sb.append("A=").append(f.keyA).append("（keyA 命中）").append(' ');
            if (f.keyB != null) sb.append("B=").append(f.keyB).append("（keyB 命中）");
            sb.append('\n');
        }
        if (r.found.isEmpty()) sb.append("（字典沒中；可載入自訂 .keys / .mfd，或關閉快速模式再試）\n");
        if (saved != null && !saved.isEmpty()) sb.append(saved).append('\n');
        return sb.toString();
    }

    /** 字典測試的進度文字（純邏輯，方便單元測試與 UI 重用） */
    public static String progressLine(int sector, int totalSectors, int triedKeys, int foundSectors) {
        return "sector " + sector + "/" + totalSectors
                + " · 已試 " + triedKeys + " 把金鑰 · 找到 " + foundSectors;
    }

    /** 用指定金鑰讀一個扇區並寫進 dump（nested / darkside / hardnested 成功後用） */    public static boolean readSectorWithKey(Tag tag, int sector, byte[] key, boolean keyA, byte[] dump) {
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null || dump == null) return false;
        try {
            mfc.connect();
            boolean ok = keyA
                    ? mfc.authenticateSectorWithKeyA(sector, key)
                    : mfc.authenticateSectorWithKeyB(sector, key);
            if (!ok) return false;
            int first = mfc.sectorToBlock(sector);
            int blocks = mfc.getBlockCountInSector(sector);
            for (int i = 0; i < blocks; i++) {
                int b = first + i;
                byte[] d = mfc.readBlock(b);
                if (d != null && d.length == 16 && (b + 1) * 16 <= dump.length) {
                    System.arraycopy(d, 0, dump, b * 16, 16);
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { mfc.close(); } catch (Exception ignored) {}
        }
    }
}
