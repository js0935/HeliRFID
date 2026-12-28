package com.helirfid;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 方向 S：WriteActivity 寫入區塊背景流程的純邏輯（進度文字／結果文字） */
public class WriteUiTest {

    // ── formatProgress ────────────────────────────────

    @Test
    public void formatProgressNormalRange() {
        assertEquals("嘗試金鑰 1/100", WriteUi.formatProgress(1, 100));
        assertEquals("嘗試金鑰 37/605", WriteUi.formatProgress(37, 605));
        assertEquals("嘗試金鑰 100/100", WriteUi.formatProgress(100, 100));
        assertEquals("嘗試金鑰 0/10", WriteUi.formatProgress(0, 10));
    }

    @Test
    public void formatProgressClampsTriedAboveTotal() {
        assertEquals("嘗試金鑰 10/10", WriteUi.formatProgress(11, 10));
        assertEquals("嘗試金鑰 1/1", WriteUi.formatProgress(Integer.MAX_VALUE, 1));
    }

    @Test
    public void formatProgressClampsNegativeTried() {
        assertEquals("嘗試金鑰 0/20", WriteUi.formatProgress(-1, 20));
        assertEquals("嘗試金鑰 0/1", WriteUi.formatProgress(Integer.MIN_VALUE, 1));
    }

    @Test
    public void formatProgressZeroOrNegativeTotal() {
        assertEquals("嘗試金鑰中…", WriteUi.formatProgress(0, 0));
        assertEquals("嘗試金鑰中…", WriteUi.formatProgress(5, 0));
        assertEquals("嘗試金鑰中…", WriteUi.formatProgress(3, -7));
        assertEquals("嘗試金鑰中…", WriteUi.formatProgress(-1, -1));
    }

    // ── formatSteps ───────────────────────────────────

    @Test
    public void formatStepsNormalRange() {
        assertEquals("格式化頁面 5/40", WriteUi.formatSteps("格式化頁面", 5, 40));
        assertEquals("格式化頁面 0/40", WriteUi.formatSteps("格式化頁面", 0, 40));
        assertEquals("格式化頁面 40/40", WriteUi.formatSteps("格式化頁面", 40, 40));
    }

    @Test
    public void formatStepsClampsDoneAboveTotal() {
        assertEquals("格式化頁面 40/40", WriteUi.formatSteps("格式化頁面", 41, 40));
        assertEquals("進度 1/1", WriteUi.formatSteps("進度", Integer.MAX_VALUE, 1));
    }

    @Test
    public void formatStepsClampsNegativeDone() {
        assertEquals("格式化頁面 0/40", WriteUi.formatSteps("格式化頁面", -1, 40));
        assertEquals("格式化頁面 0/1", WriteUi.formatSteps("格式化頁面", Integer.MIN_VALUE, 1));
    }

    @Test
    public void formatStepsZeroOrNegativeTotal() {
        assertEquals("格式化頁面…", WriteUi.formatSteps("格式化頁面", 0, 0));
        assertEquals("格式化頁面…", WriteUi.formatSteps("格式化頁面", 5, 0));
        assertEquals("格式化頁面…", WriteUi.formatSteps("格式化頁面", 3, -7));
        assertEquals("進度…", WriteUi.formatSteps(null, 1, 0));
    }

    @Test
    public void formatStepsNullOrEmptyLabelUsesDefault() {
        assertEquals("進度 5/40", WriteUi.formatSteps(null, 5, 40));
        assertEquals("進度 5/40", WriteUi.formatSteps("", 5, 40));
        assertEquals("進度 5/40", WriteUi.formatSteps("   ", 5, 40));
        // 非空 label 保持原樣（不 trim）
        assertEquals("頁面 A 2/3", WriteUi.formatSteps("頁面 A", 2, 3));
    }

    // ── resultText ────────────────────────────────────

    @Test
    public void resultTextSuccessWithoutProfile() {
        assertEquals("區塊 5 寫入成功\n金鑰庫沒有這張卡（僅寫入）",
                WriteUi.resultText("區塊 5 寫入成功", 5, false, false));
        // profileUpdated 在沒有 profile 時不影響結果
        assertEquals("區塊 5 寫入成功\n金鑰庫沒有這張卡（僅寫入）",
                WriteUi.resultText("區塊 5 寫入成功", 5, false, true));
    }

    @Test
    public void resultTextSuccessWithProfileUpdated() {
        assertEquals("區塊 5 寫入成功\n已更新金鑰庫 dump",
                WriteUi.resultText("區塊 5 寫入成功", 5, true, true));
        assertEquals("區塊 0 寫入成功\n已更新金鑰庫 dump",
                WriteUi.resultText("區塊 0 寫入成功", 0, true, true));
    }

    @Test
    public void resultTextSuccessWithProfileNotUpdated() {
        assertEquals("區塊 5 寫入成功\n金鑰庫 dump 未更新（缺少 dump 或 block 超出範圍）",
                WriteUi.resultText("區塊 5 寫入成功", 5, true, false));
    }

    @Test
    public void resultTextNonSuccessReturnedAsIs() {
        assertEquals(WriteUi.CANCELLED, WriteUi.resultText("已取消（未寫入）", 5, true, true));
        assertEquals("無法認證磁區 1 (無可用金鑰)",
                WriteUi.resultText("無法認證磁區 1 (無可用金鑰)", 5, true, false));
        assertEquals("I/O 錯誤: timeout", WriteUi.resultText("I/O 錯誤: timeout", 5, false, false));
        assertEquals("不支援 MIFARE Classic", WriteUi.resultText("不支援 MIFARE Classic", 5, true, true));
    }

    @Test
    public void resultTextDifferentBlockSuccessIsNotSuccess() {
        // rawResult 必須與傳入的 block 相符才視為成功
        assertEquals("區塊 6 寫入成功", WriteUi.resultText("區塊 6 寫入成功", 5, true, true));
        assertEquals("區塊 5 寫入成功 (?", WriteUi.resultText("區塊 5 寫入成功 (?", 5, true, true));
    }

    @Test
    public void resultTextNullBecomesEmpty() {
        assertEquals("", WriteUi.resultText(null, 5, true, true));
        assertEquals("", WriteUi.resultText(null, 0, false, false));
    }
}
