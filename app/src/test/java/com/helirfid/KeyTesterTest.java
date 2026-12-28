package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.Test;

/** KeyTester 純邏輯部分（候選排序 / 快速模式 / 取消 / 進度文字 / 舊字典表）單元測試；NFC I/O 需真卡 */
public class KeyTesterTest {

    private static List<String> dict(int n) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(String.format("%012X", i));
        return out;
    }

    @Test
    public void progressLineFormat() {
        assertEquals("sector 1/16 · 已試 12 把金鑰 · 找到 0",
                KeyTester.progressLine(1, 16, 12, 0));
        assertEquals("sector 16/16 · 已試 1200 把金鑰 · 找到 3",
                KeyTester.progressLine(16, 16, 1200, 3));
        assertEquals("sector 0/0 · 已試 0 把金鑰 · 找到 0",
                KeyTester.progressLine(0, 0, 0, 0));
        assertTrue(KeyTester.progressLine(2, 40, 5, 1).contains("2/40"));
    }

    @Test
    public void legacyDictionaryTableIntact() {
        // 舊版 KEY_ENTRIES 仍保留（160 組左右），且每把都是 12 碼 hex
        String[][] entries = KeyTester.getKeyEntries();
        assertTrue("KEY_ENTRIES 應 >= 100 組，實際 " + entries.length, entries.length >= 100);
        assertEquals(entries.length, KeyTester.getKeyCount());
        for (String[] e : entries) {
            assertEquals("key 需 12 碼 hex：" + e[0] + " = " + e[1], 12, e[1].length());
            assertTrue(e[1].matches("[0-9A-F]{12}"));
        }
        assertEquals("FFFFFFFFFFFF", KeyTester.getKeyByKeyName("工廠預設 (全 FF)"));
        assertEquals("FFFFFFFFFFFF", KeyTester.getKeyHexByIndex(0));
        assertTrue(KeyTester.getAllKeys().contains("FFFFFFFFFFFF"));
        assertEquals(6, KeyTester.getKeyByKeyIndex(0).length);
    }

    // ── 方向 K：候選排序 / 快取 / 快速模式 / 取消 ─────────────────────

    @Test
    public void buildCandidatesOrdersLastGoodThenCacheThenDict() {
        List<String> dict = Arrays.asList(
                "FFFFFFFFFFFF", "A0A1A2A3A4A5", "D3F7D3F7D3F7", "000000000000");
        List<String> cache = Arrays.asList("a0a1a2a3a4a5");   // 小寫，測試轉大寫＋去重

        List<String> c = KeyTester.buildCandidates(dict, "d3f7d3f7d3f7", cache, false);
        // 上一扇區成功的 key 最前面
        assertEquals("D3F7D3F7D3F7", c.get(0));
        // 快取次之
        assertEquals("A0A1A2A3A4A5", c.get(1));
        // 再來完整字典（不重複）
        assertEquals("FFFFFFFFFFFF", c.get(2));
        assertEquals("000000000000", c.get(3));
        assertEquals(4, c.size());

        // 沒有 lastGood / cache 時就是原字典順序
        List<String> plain = KeyTester.buildCandidates(dict, null, null, false);
        assertEquals(dict, plain);
    }

    @Test
    public void buildCandidatesQuickModeOnlyFirst20() {
        List<String> dict = dict(60);
        List<String> quick = KeyTester.buildCandidates(dict, "0000000000FF", null, true);
        // lastGood + 前 20 把（lastGood 不在前 20 內 → 21 筆）
        assertEquals(KeyTester.QUICK_LIMIT + 1, quick.size());
        assertEquals("0000000000FF", quick.get(0));
        assertEquals("000000000000", quick.get(1));
        assertEquals(String.format("%012X", 19), quick.get(20));
        // 完整模式是 60 筆
        assertEquals(60, KeyTester.buildCandidates(dict, null, null, false).size());
        // lastGood 若也在前 20 內 → 去重後只有 20 筆
        List<String> quick2 = KeyTester.buildCandidates(dict, "000000000000", null, true);
        assertEquals(KeyTester.QUICK_LIMIT, quick2.size());
        assertEquals("000000000000", quick2.get(0));
        // 字典小於 20 把時不會爆
        List<String> small = Arrays.asList("AAAAAAAAAAAA", "BBBBBBBBBBBB", "CCCCCCCCCCCC");
        assertEquals(3, KeyTester.buildCandidates(small, null, null, true).size());
        assertEquals(0, KeyTester.buildCandidates(null, null, null, false).size());
        // 長度不對的 key 會被略過（只收 12 碼）
        assertEquals(0, KeyTester.buildCandidates(Arrays.asList("A", "B", "C"), null, null, true).size());
    }

    @Test
    public void promoteKeyMovesFoundKeyToFrontWithoutDuplicates() {
        List<String> cache = new ArrayList<>();
        KeyTester.promoteKey(cache, "aaaaaaaaaaaa");
        assertEquals(Arrays.asList("AAAAAAAAAAAA"), cache);
        KeyTester.promoteKey(cache, "BBBBBBBBBBBB");
        assertEquals(Arrays.asList("BBBBBBBBBBBB", "AAAAAAAAAAAA"), cache);
        // 再次找到 A → 移到最前、不重複
        KeyTester.promoteKey(cache, "AAAAAAAAAAAA");
        assertEquals(Arrays.asList("AAAAAAAAAAAA", "BBBBBBBBBBBB"), cache);
        // null / 空字串安全
        KeyTester.promoteKey(cache, null);
        KeyTester.promoteKey(cache, "");
        KeyTester.promoteKey(null, "AAAAAAAAAAAA");
        assertEquals(2, cache.size());

        // 模擬跨扇區：扇區 0 找到 A0A1… → 快取；下一扇區候選清單最前面就是它（即使字典排在很後面）
        List<String> small = Arrays.asList("FFFFFFFFFFFF", "000000000000", "A0A1A2A3A4A5");
        List<String> cacheA = new ArrayList<>();
        KeyTester.promoteKey(cacheA, "A0A1A2A3A4A5");
        List<String> c = KeyTester.buildCandidates(small, null, cacheA, false);
        assertEquals("A0A1A2A3A4A5", c.get(0));
        assertEquals("FFFFFFFFFFFF", c.get(1));
        // 走完扇區 0 的「找到 → promote → 下一扇區 lastGood」流程
        List<String> next = KeyTester.buildCandidates(small, "A0A1A2A3A4A5", cacheA, false);
        assertEquals("A0A1A2A3A4A5", next.get(0));
        assertEquals(3, next.size());   // 去重後不重複
    }

    @Test
    public void progressLineDetailFormat() {
        assertEquals("sector 3/16 · 本扇區 12 把 · 累計 812 把 · 找到 1",
                KeyTester.progressLineDetail(3, 16, 12, 812, 1));
        assertTrue(KeyTester.progressLineDetail(16, 16, 0, 0, 0).startsWith("sector 16/16"));
    }

    @Test
    public void runCandidatesStopsAtFirstHitAndReportsKeyAOrKeyB() {
        List<String> cands = Arrays.asList("AAAAAAAAAAAA", "BBBBBBBBBBBB", "CCCCCCCCCCCC");

        // keyA 命中：只試到第 2 把就停
        final List<String> tried = new ArrayList<>();
        KeyTester.CandidateRun a = KeyTester.runCandidates(cands, null, k -> {
            tried.add(k);
            return "BBBBBBBBBBBB".equals(k) ? 1 : 0;
        }, null);
        assertEquals(2, a.tried);
        assertFalse(a.cancelled);
        assertEquals(1, a.hit);
        assertEquals("BBBBBBBBBBBB", a.matchedKey);
        assertEquals(Arrays.asList("AAAAAAAAAAAA", "BBBBBBBBBBBB"), tried);

        // keyB 命中（回傳 2）
        KeyTester.CandidateRun b = KeyTester.runCandidates(cands, null,
                k -> "CCCCCCCCCCCC".equals(k) ? 2 : 0, null);
        assertEquals(3, b.tried);
        assertEquals(2, b.hit);
        assertEquals("CCCCCCCCCCCC", b.matchedKey);

        // 全部沒中：試完 3 把、沒有 matchedKey
        KeyTester.CandidateRun none = KeyTester.runCandidates(cands, null, k -> 0, null);
        assertEquals(3, none.tried);
        assertEquals(0, none.hit);
        assertNull(none.matchedKey);
        assertFalse(none.cancelled);

        // null 清單安全
        assertEquals(0, KeyTester.runCandidates(null, null, k -> 1, null).tried);
    }

    @Test
    public void runCandidatesHonorsCancelBeforeAndMidLoop() {
        List<String> cands = dict(100);   // 100 把候選

        // 1) 開始前就已取消 → 一把都不試
        AtomicBoolean cancel0 = new AtomicBoolean(true);
        final int[] calls0 = {0};
        KeyTester.CandidateRun r0 = KeyTester.runCandidates(cands, cancel0, k -> {
            calls0[0]++;
            return 0;
        }, null);
        assertTrue(r0.cancelled);
        assertEquals(0, r0.tried);
        assertEquals(0, calls0[0]);

        // 2) 試到第 5 把後取消 → 第 6 把前停止，tried = 5
        AtomicBoolean cancel = new AtomicBoolean(false);
        final int[] calls = {0};
        KeyTester.CandidateRun r1 = KeyTester.runCandidates(cands, cancel, k -> {
            calls[0]++;
            if (calls[0] == 5) cancel.set(true);   // 模擬使用者按取消
            return 0;
        }, null);
        assertTrue(r1.cancelled);
        assertEquals(5, r1.tried);
        assertEquals(5, calls[0]);
        assertEquals(0, r1.hit);
        assertNull(r1.matchedKey);
    }

    @Test
    public void runCandidatesStepListenerSeesEveryAttempt() {
        List<String> cands = dict(10);
        List<Integer> steps = new ArrayList<>();
        KeyTester.CandidateRun r = KeyTester.runCandidates(cands, null,
                k -> k.equals(String.format("%012X", 3)) ? 1 : 0,
                (tried, total) -> {
                    assertEquals(10, total);
                    steps.add(tried);
                });
        assertEquals(4, r.tried);
        assertEquals(1, r.hit);
        // listener 在每次嘗試前回呼：1,2,3,4（第 4 把命中即停）
        assertEquals(Arrays.asList(1, 2, 3, 4), steps);
        // 進度文字可由 listener 的 tried 組出「本扇區／累計」
        String line = KeyTester.progressLineDetail(2, 16, steps.get(3), 500 + steps.get(3), 1);
        assertEquals("sector 2/16 · 本扇區 4 把 · 累計 504 把 · 找到 1", line);
    }

    // ── 方向 P：字典測試取消／結果摘要純邏輯 ─────────────────────

    private static KeyTester.Result sampleResult(boolean cancelled, int verified) {
        KeyTester.Result r = new KeyTester.Result();
        r.isMifareClassic = true;
        r.cancelled = cancelled;
        r.uid = "A0B1C2D3";
        r.sectorCount = 16;
        r.blockCount = 64;
        r.triedKeys = 42;
        r.elapsedMs = 123;
        r.verifiedSectors = verified;
        KeyTester.Found f5 = new KeyTester.Found();
        f5.sector = 5;
        f5.keyB = "BBBBBBBBBBBB";
        KeyTester.Found f1 = new KeyTester.Found();
        f1.sector = 1;
        f1.keyA = "AAAAAAAAAAAA";
        r.found.add(f5);   // 故意不照扇區順序
        r.found.add(f1);
        return r;
    }

    @Test
    public void resultSummaryCompletedFormatUnchanged() {
        KeyTester.Result r = sampleResult(false, 16);
        String out = KeyTester.buildResultSummary(r, false,
                "已存金鑰庫（A0B1C2D3，金鑰 2 把）");
        assertEquals("UID A0B1C2D3 · 16 扇區 / 64 block\n"
                + "找到 2/16 扇區 · 試 42 次 · 123 ms\n"
                + "S01 A=AAAAAAAAAAAA（keyA 命中） \n"
                + "S05 B=BBBBBBBBBBBB（keyB 命中）\n"
                + "已存金鑰庫（A0B1C2D3，金鑰 2 把）\n", out);
        assertFalse(out.startsWith("已取消"));

        // 快速模式標記
        String quick = KeyTester.buildResultSummary(r, true, "");
        assertTrue(quick.startsWith("UID A0B1C2D3 · 16 扇區 / 64 block（快速模式）\n"));
        assertFalse(quick.contains("已存金鑰庫"));
    }

    @Test
    public void resultSummaryCancelledStartsWithCancelAndKeepsSortedHits() {
        KeyTester.Result r = sampleResult(true, 7);
        String out = KeyTester.buildResultSummary(r, false, "");
        assertTrue(out.startsWith("已取消（已驗證 7 扇區 · 找到 2 扇區 · 試 42 次 · 123 ms）\n"));
        assertTrue(out.contains("UID A0B1C2D3 · 16 扇區 / 64 block\n"));
        int i1 = out.indexOf("S01 A=AAAAAAAAAAAA（keyA 命中）");
        int i5 = out.indexOf("S05 B=BBBBBBBBBBBB（keyB 命中）");
        assertTrue(i1 > 0 && i5 > i1);
        // 有找到金鑰時照樣顯示已存金鑰庫
        String withSaved = KeyTester.buildResultSummary(r, false, "已存金鑰庫（A0B1C2D3，金鑰 2 把）");
        assertTrue(withSaved.endsWith("已存金鑰庫（A0B1C2D3，金鑰 2 把）\n"));
    }

    @Test
    public void resultSummaryCancelledWithNoHits() {
        KeyTester.Result r = sampleResult(true, 3);
        r.found.clear();
        r.triedKeys = 10;
        r.elapsedMs = 5;
        String out = KeyTester.buildResultSummary(r, false, "");
        assertTrue(out.startsWith("已取消（已驗證 3 扇區 · 找到 0 扇區 · 試 10 次 · 5 ms）\n"));
        assertTrue(out.contains("找到 0/16 扇區 · 試 10 次 · 5 ms\n"));
        assertTrue(out.contains("（字典沒中；可載入自訂 .keys / .mfd，或關閉快速模式再試）\n"));
        assertFalse(out.contains("已存金鑰庫"));
    }

    @Test
    public void legacyDictionaryEntriesHaveNames() {
        String[][] entries = KeyTester.getKeyEntries();
        for (int i = 0; i < entries.length; i++) {
            assertTrue("第 " + i + " 筆沒有名稱", entries[i][0] != null && !entries[i][0].isEmpty());
            assertEquals(entries[i][0], KeyTester.getKeyNameByIndex(i));
        }
        assertEquals(null, KeyTester.getKeyHexByIndex(-1));
        assertEquals(null, KeyTester.getKeyHexByIndex(99999));
        assertEquals(null, KeyTester.getKeyByKeyName("不存在的名字"));
    }
}
