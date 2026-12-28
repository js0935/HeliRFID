package com.helirfid;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 方向 AL 純邏輯：Memory Dump 讀取進度／摘要／失敗文字（DumpReadUi） */
public class DumpReadUiTest {

    // ── percent ─────────────────────────────────────

    @Test
    public void percentNonPositiveTotalOrDoneIsZero() {
        assertEquals(0, DumpReadUi.percent(5, 0));
        assertEquals(0, DumpReadUi.percent(5, -10));
        assertEquals(0, DumpReadUi.percent(0, 10));
        assertEquals(0, DumpReadUi.percent(-3, 10));
        assertEquals(0, DumpReadUi.percent(0, 0));
    }

    @Test
    public void percentBoundariesAndTruncation() {
        assertEquals(100, DumpReadUi.percent(10, 10));
        assertEquals(100, DumpReadUi.percent(15, 10));
        assertEquals(100, DumpReadUi.percent(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals(50, DumpReadUi.percent(1, 2));
        assertEquals(33, DumpReadUi.percent(1, 3));
        assertEquals(66, DumpReadUi.percent(2, 3));
        assertEquals(99, DumpReadUi.percent(999, 1000));
        assertEquals(1, DumpReadUi.percent(1, 100));
        assertEquals(0, DumpReadUi.percent(1, 101));
    }

    @Test
    public void percentLargeNumbersUseLongNoOverflow() {
        // int 乘法 1_000_000_000 * 100 會溢位；long 計算應為 50
        assertEquals(50, DumpReadUi.percent(1_000_000_000, 2_000_000_000));
        assertEquals(75, DumpReadUi.percent(750_000_000, 1_000_000_000));
        assertEquals(99, DumpReadUi.percent(1_999_999_999, 2_000_000_000));
        assertEquals(100, DumpReadUi.percent(2_000_000_000, 2_000_000_000));
    }

    // ── formatProgress ──────────────────────────────

    @Test
    public void formatProgressConvertsZeroBasedSector() {
        assertEquals("讀取 Sector 1/16 · 金鑰 0/161", DumpReadUi.formatProgress(0, 16, 0, 161));
        assertEquals("讀取 Sector 16/16 · 金鑰 8/161", DumpReadUi.formatProgress(15, 16, 8, 161));
        assertEquals("讀取 Sector 3/40 · 金鑰 12/136", DumpReadUi.formatProgress(2, 40, 12, 136));
    }

    @Test
    public void formatProgressNonPositiveSectorCountIsPreparing() {
        assertEquals("準備讀取…", DumpReadUi.formatProgress(0, 0, 0, 0));
        assertEquals("準備讀取…", DumpReadUi.formatProgress(5, -1, 10, 100));
        assertEquals("準備讀取…", DumpReadUi.formatProgress(-3, 0, -1, -5));
    }

    @Test
    public void formatProgressClampsSectorIndex() {
        assertEquals("讀取 Sector 1/16 · 金鑰 0/10", DumpReadUi.formatProgress(-5, 16, 0, 10));
        assertEquals("讀取 Sector 1/16 · 金鑰 0/10", DumpReadUi.formatProgress(-1, 16, 0, 10));
        assertEquals("讀取 Sector 16/16 · 金鑰 0/10", DumpReadUi.formatProgress(15, 16, 0, 10));
        assertEquals("讀取 Sector 16/16 · 金鑰 0/10", DumpReadUi.formatProgress(16, 16, 0, 10));
        assertEquals("讀取 Sector 16/16 · 金鑰 0/10", DumpReadUi.formatProgress(Integer.MAX_VALUE, 16, 0, 10));
    }

    @Test
    public void formatProgressClampsKeyTriedAndNegativeKeyTotal() {
        assertEquals("讀取 Sector 1/16 · 金鑰 0/10", DumpReadUi.formatProgress(0, 16, -7, 10));
        assertEquals("讀取 Sector 1/16 · 金鑰 10/10", DumpReadUi.formatProgress(0, 16, 99, 10));
        assertEquals("讀取 Sector 1/16 · 金鑰 0/0", DumpReadUi.formatProgress(0, 16, -1, -5));
        assertEquals("讀取 Sector 1/16 · 金鑰 0/0", DumpReadUi.formatProgress(0, 16, 5, -5));
        assertEquals("讀取 Sector 1/16 · 金鑰 0/0", DumpReadUi.formatProgress(0, 16, 0, 0));
    }

    // ── formatSummary ───────────────────────────────

    @Test
    public void formatSummaryCompletedWithoutSaved() {
        assertEquals("讀取完成：成功 16/16 扇區（keyA 15 · keyB 1）",
                DumpReadUi.formatSummary(false, 16, 16, 15, 1, false));
        assertEquals("讀取完成：成功 0/16 扇區（keyA 0 · keyB 0）",
                DumpReadUi.formatSummary(false, 0, 16, 0, 0, false));
    }

    @Test
    public void formatSummaryCompletedWithSaved() {
        assertEquals("讀取完成：成功 16/16 扇區（keyA 16 · keyB 0） · 已更新金鑰庫",
                DumpReadUi.formatSummary(false, 16, 16, 16, 0, true));
        assertEquals("讀取完成：成功 3/40 扇區（keyA 2 · keyB 1） · 已更新金鑰庫",
                DumpReadUi.formatSummary(false, 3, 40, 2, 1, true));
    }

    @Test
    public void formatSummaryCancelledWithoutSaved() {
        assertEquals("已取消：成功 4/16 扇區（keyA 3 · keyB 1）",
                DumpReadUi.formatSummary(true, 4, 16, 3, 1, false));
        assertEquals("已取消：成功 0/16 扇區（keyA 0 · keyB 0）",
                DumpReadUi.formatSummary(true, 0, 16, 0, 0, false));
    }

    @Test
    public void formatSummaryCancelledWithSaved() {
        assertEquals("已取消：成功 4/16 扇區（keyA 3 · keyB 1） · 已更新金鑰庫",
                DumpReadUi.formatSummary(true, 4, 16, 3, 1, true));
    }

    // ── formatFailure ───────────────────────────────

    @Test
    public void formatFailureNullIsUnknown() {
        assertEquals("讀取失敗: 未知錯誤", DumpReadUi.formatFailure(null));
    }

    @Test
    public void formatFailureBlankIsUnknown() {
        assertEquals("讀取失敗: 未知錯誤", DumpReadUi.formatFailure(""));
        assertEquals("讀取失敗: 未知錯誤", DumpReadUi.formatFailure("   "));
        assertEquals("讀取失敗: 未知錯誤", DumpReadUi.formatFailure("\t\n "));
    }

    @Test
    public void formatFailureTrimsMessage() {
        assertEquals("讀取失敗: Tag was lost", DumpReadUi.formatFailure("  Tag was lost  "));
        assertEquals("讀取失敗: IO error", DumpReadUi.formatFailure("\tIO error\n"));
    }

    @Test
    public void formatFailureNormalMessage() {
        assertEquals("讀取失敗: Transceive failed", DumpReadUi.formatFailure("Transceive failed"));
        assertEquals("讀取失敗: 連線中斷", DumpReadUi.formatFailure("連線中斷"));
    }
}
