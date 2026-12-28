package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 方向 AP 純邏輯：金鑰恢復字典合併統計、缺漏扇區與下一步建議（KeyRecoveryPlanner） */
public class KeyRecoveryPlannerTest {

    @Test
    public void mergeNullInputsReturnsEmpty() {
        KeyRecoveryPlanner.DictionaryMerge m = KeyRecoveryPlanner.merge(null, null);
        assertTrue(m.keys.isEmpty());
        assertTrue(m.sources.isEmpty());
        assertEquals(0, m.total);
        assertEquals(0, m.unique);
        assertEquals(0, m.invalid);
        assertEquals(0, m.duplicates);
    }

    @Test
    public void mergeNormalizesDedupesAndKeepsFirstLabel() {
        List<String> keys = Arrays.asList(
                "ffffffffffff", " A0A1A2A3A4A5 ", "FFFFFFFFFFFF", "ffffffffffff", "ffffffffffff");
        List<String> labels = Arrays.asList("l1", "l2", "l3", "", "l5");
        KeyRecoveryPlanner.DictionaryMerge m = KeyRecoveryPlanner.merge(keys, labels);
        assertEquals(5, m.total);
        assertEquals(2, m.unique);
        assertEquals(3, m.duplicates);
        assertEquals(0, m.invalid);
        assertEquals(Arrays.asList("FFFFFFFFFFFF", "A0A1A2A3A4A5"), m.keys);
        assertEquals("l1", m.sources.get("FFFFFFFFFFFF"));
        assertEquals("l2", m.sources.get("A0A1A2A3A4A5"));
    }

    @Test
    public void mergeCountsInvalidAndHandlesShortOrNullLabels() {
        List<String> keys = Arrays.asList(
                null, "", "   ", "1234", "GGGGGGGGGGGG", "A0A1A2A3A4A5", "D3F7D3F7D3F7");
        List<String> labels = Arrays.asList("a", "b", "c", "d", "e", "x", null);
        KeyRecoveryPlanner.DictionaryMerge m = KeyRecoveryPlanner.merge(keys, labels);
        assertEquals(7, m.total);
        assertEquals(2, m.unique);
        assertEquals(5, m.invalid);
        assertEquals(0, m.duplicates);
        assertEquals("x", m.sources.get("A0A1A2A3A4A5"));
        assertEquals("", m.sources.get("D3F7D3F7D3F7"));
        // labels 長度不足時，缺少的用 ""；labels 為 null 亦同
        KeyRecoveryPlanner.DictionaryMerge shortLabels = KeyRecoveryPlanner.merge(
                Arrays.asList("A0A1A2A3A4A5", "D3F7D3F7D3F7"), Collections.singletonList("x"));
        assertEquals("x", shortLabels.sources.get("A0A1A2A3A4A5"));
        assertEquals("", shortLabels.sources.get("D3F7D3F7D3F7"));
        KeyRecoveryPlanner.DictionaryMerge nullLabels = KeyRecoveryPlanner.merge(
                Collections.singletonList("A0A1A2A3A4A5"), null);
        assertEquals("", nullLabels.sources.get("A0A1A2A3A4A5"));
    }

    @Test
    public void mergeDoesNotMutateInputsAndReturnsUnmodifiableResult() {
        List<String> keys = new ArrayList<>(Arrays.asList("ffffffffffff"));
        List<String> labels = new ArrayList<>(Collections.singletonList("l1"));
        KeyRecoveryPlanner.DictionaryMerge m = KeyRecoveryPlanner.merge(keys, labels);
        assertEquals(1, keys.size());
        assertEquals(1, labels.size());
        try {
            m.keys.add("000000000000");
            fail("keys 應為不可修改");
        } catch (UnsupportedOperationException expected) {
        }
        try {
            m.sources.put("000000000000", "x");
            fail("sources 應為不可修改");
        } catch (UnsupportedOperationException expected) {
        }
    }

    @Test
    public void mergeKeepsEmptyFirstLabelOnDuplicate() {
        KeyRecoveryPlanner.DictionaryMerge m = KeyRecoveryPlanner.merge(
                Arrays.asList("ffffffffffff", "FFFFFFFFFFFF"),
                Arrays.asList("", "later"));
        assertEquals(1, m.unique);
        assertEquals(1, m.duplicates);
        assertEquals("", m.sources.get("FFFFFFFFFFFF"));
    }

    @Test
    public void missingSectorsBasicAndBounds() {
        assertEquals(Arrays.asList(1, 3), KeyRecoveryPlanner.missingSectors(4, Arrays.asList(0, 2)));
        assertEquals(Arrays.asList(0, 1, 2), KeyRecoveryPlanner.missingSectors(3, null));
        assertEquals(Arrays.asList(0, 1), KeyRecoveryPlanner.missingSectors(3, Collections.singletonList(2)));
        // 超出範圍與負數的 found 不影響結果；sectorCount <= 0 回空清單
        assertEquals(Arrays.asList(0, 1, 2, 3), KeyRecoveryPlanner.missingSectors(4, Arrays.asList(-1, 4, 99)));
        assertTrue(KeyRecoveryPlanner.missingSectors(0, Collections.singletonList(0)).isEmpty());
        assertTrue(KeyRecoveryPlanner.missingSectors(-5, Collections.singletonList(0)).isEmpty());
        // null 元素安全
        List<Integer> withNull = new ArrayList<>();
        withNull.add(null);
        withNull.add(0);
        assertEquals(Arrays.asList(1, 2), KeyRecoveryPlanner.missingSectors(3, withNull));
    }

    @Test
    public void missingSectorsWorksFor4K() {
        List<Integer> found = new ArrayList<>();
        for (int s = 0; s < 32; s++) found.add(s);
        List<Integer> missing = KeyRecoveryPlanner.missingSectors(40, found);
        assertEquals(8, missing.size());
        assertEquals(Integer.valueOf(32), missing.get(0));
        assertEquals(Integer.valueOf(39), missing.get(7));
    }

    @Test
    public void formatSectorListCompressesRuns() {
        assertEquals("無", KeyRecoveryPlanner.formatSectorList(null));
        assertEquals("無", KeyRecoveryPlanner.formatSectorList(Collections.<Integer>emptyList()));
        assertEquals("無", KeyRecoveryPlanner.formatSectorList(Arrays.asList(-1, null)));
        assertEquals("5", KeyRecoveryPlanner.formatSectorList(Collections.singletonList(5)));
        assertEquals("7, 8", KeyRecoveryPlanner.formatSectorList(Arrays.asList(7, 8)));
        assertEquals("0–2", KeyRecoveryPlanner.formatSectorList(Arrays.asList(0, 1, 2)));
        assertEquals("0–2, 5, 7, 8", KeyRecoveryPlanner.formatSectorList(Arrays.asList(0, 1, 2, 5, 7, 8)));
        assertEquals("0–2, 5, 7–9, 12", KeyRecoveryPlanner.formatSectorList(Arrays.asList(12, 9, 7, 8, 2, 5, 0, 1)));
    }

    @Test
    public void formatSectorListHandlesDuplicatesAndIgnoresNegatives() {
        assertEquals("3–5", KeyRecoveryPlanner.formatSectorList(Arrays.asList(4, 3, 5, 4, 3, -2)));
        assertEquals("0–2", KeyRecoveryPlanner.formatSectorList(Arrays.asList(0, 0, 1, 2, 2)));
    }

    @Test
    public void missingSummaryStates() {
        assertEquals("尚未取得扇區數（請貼卡掃描）", KeyRecoveryPlanner.missingSummary(0, Collections.singletonList(0)));
        assertEquals("尚未取得扇區數（請貼卡掃描）", KeyRecoveryPlanner.missingSummary(-3, null));
        assertEquals("全部 16 個扇區已找到金鑰", KeyRecoveryPlanner.missingSummary(16, range(0, 15)));
        assertEquals("全部 1 個扇區已找到金鑰", KeyRecoveryPlanner.missingSummary(1, Collections.singletonList(0)));
        assertEquals("已找到 0/16 扇區 · 尚缺 16 個：0–15", KeyRecoveryPlanner.missingSummary(16, null));
        assertEquals("已找到 12/16 扇區 · 尚缺 4 個：1, 3–5",
                KeyRecoveryPlanner.missingSummary(16, Arrays.asList(0, 2, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)));
    }

    @Test
    public void missingSummaryFor4KPartial() {
        List<Integer> found = range(0, 31);
        assertEquals("已找到 32/40 扇區 · 尚缺 8 個：32–39", KeyRecoveryPlanner.missingSummary(40, found));
    }

    @Test
    public void nextStepZeroSectorCount() {
        assertEquals("請先貼卡掃描 MIFARE Classic 卡片", KeyRecoveryPlanner.nextStep(0, 0));
        assertEquals("請先貼卡掃描 MIFARE Classic 卡片", KeyRecoveryPlanner.nextStep(-1, 5));
    }

    @Test
    public void nextStepNoKeyFound() {
        String s = KeyRecoveryPlanner.nextStep(16, 0);
        assertTrue(s.contains("尚未找到金鑰"));
        assertTrue(s.contains("Darkside"));
        assertTrue(s.contains("hardnested"));
        // 負數視同 0
        assertEquals(s, KeyRecoveryPlanner.nextStep(16, -5));
    }

    @Test
    public void nextStepPartialSuggestsNestedAndHardnested() {
        String s = KeyRecoveryPlanner.nextStep(16, 5);
        assertTrue(s.contains("尚有 11 個扇區未找到"));
        assertTrue(s.contains("Nested"));
        assertTrue(s.contains("hardnested"));
    }

    @Test
    public void nextStepAllFoundAndClampsOverCount() {
        String done = KeyRecoveryPlanner.nextStep(16, 16);
        assertTrue(done.contains("全部扇區已找到金鑰"));
        assertEquals(done, KeyRecoveryPlanner.nextStep(16, 20));
        assertTrue(done.contains("寫回金鑰庫"));
        assertFalse(done.contains("Nested"));
    }

    @Test
    public void nextStepWorksFor4K() {
        String s = KeyRecoveryPlanner.nextStep(40, 39);
        assertTrue(s.contains("尚有 1 個扇區未找到"));
    }

    private static List<Integer> range(int from, int to) {
        List<Integer> out = new ArrayList<>();
        for (int i = from; i <= to; i++) out.add(i);
        return out;
    }
}
