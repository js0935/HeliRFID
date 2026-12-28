package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** WriteBackFlow 純邏輯（扇區換算／確認訊息／trailer 二次確認／備份 profile／結果與還原判斷）單元測試 */
public class WriteBackFlowTest {

    @Test
    public void sectorsForBlocksOnly1KAnd4K() {
        assertEquals(16, WriteBackFlow.sectorsForBlocks(64));
        assertEquals(40, WriteBackFlow.sectorsForBlocks(256));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(0));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(-1));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(63));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(65));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(128));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(255));
        assertEquals(-1, WriteBackFlow.sectorsForBlocks(257));
    }

    @Test
    public void confirmMessageShowsCountExtraAndDiff() {
        String m1 = WriteBackFlow.buildConfirmMessage(5, 0, "差異A");
        assertEquals("會覆蓋卡片內容（共 5 個 block），無法復原。\n\n差異預覽：\n差異A", m1);
        assertFalse(m1.contains("含 trailer 會再加"));
        String m2 = WriteBackFlow.buildConfirmMessage(48, 16, "差異B");
        assertTrue(m2.startsWith("會覆蓋卡片內容（共 48 個 block），無法復原。\n（含 trailer 會再加 16 個 block）\n\n差異預覽：\n差異B"));
    }

    @Test
    public void trailerConfirmAcceptsUidOrTokenCaseInsensitive() {
        assertTrue(WriteBackFlow.trailerConfirmOk("A0B1C2D3", "A0B1C2D3"));
        assertTrue(WriteBackFlow.trailerConfirmOk("a0b1c2d3", "A0B1C2D3"));
        assertTrue(WriteBackFlow.trailerConfirmOk("  A0B1C2D3  ", "A0B1C2D3"));
        assertTrue(WriteBackFlow.trailerConfirmOk("WRITE TRAILER", "A0B1C2D3"));
        assertTrue(WriteBackFlow.trailerConfirmOk("write trailer", "A0B1C2D3"));
        assertTrue(WriteBackFlow.trailerConfirmOk(" write trailer ", null));
        assertFalse(WriteBackFlow.trailerConfirmOk("A0B1C2D4", "A0B1C2D3"));
        assertFalse(WriteBackFlow.trailerConfirmOk("WRITE", "A0B1C2D3"));
        assertFalse(WriteBackFlow.trailerConfirmOk("", "A0B1C2D3"));
        assertFalse(WriteBackFlow.trailerConfirmOk("A0B1C2D3", ""));
        assertFalse(WriteBackFlow.trailerConfirmOk(null, "A0B1C2D3"));
    }

    @Test
    public void diffPreviewAppendsSkippedSectorsNoteOnlyWhenReadSome() {
        byte[] dump = new byte[64 * 16];
        dump[0] = 0x11;
        String[] ka = new String[16];
        String[] kb = new String[16];
        ka[0] = "FFFFFFFFFFFF";
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, ka, kb, false);
        WriteDiff.Diff diff = WriteDiff.compute(new byte[64 * 16], plan);
        String text = WriteBackFlow.formatDiffPreview(diff, 3, 0);
        assertTrue(text.startsWith("會變動 1 個 block（不變 2 個）\n"));
        assertTrue(text.contains("B00  00000000000000000000000000000000 → 11000000000000000000000000000000"));
        assertFalse(text.contains("讀不到"));

        String withNote = WriteBackFlow.formatDiffPreview(diff, 3, 2);
        assertTrue(withNote.endsWith("\n（有 2 個扇區讀不到，其 block 差異可能不準）"));
        // 完全沒讀到（blocksRead = 0）不加提醒；沒跳過扇區也不加
        assertFalse(WriteBackFlow.formatDiffPreview(diff, 0, 2).contains("讀不到"));
    }

    @Test
    public void backupProfileCarriesDumpAndKeys() {
        String[] ka = new String[16];
        String[] kb = new String[16];
        ka[0] = "A0A1A2A3A4A5";
        kb[1] = "b0b1b2b3b4b5";
        byte[] backupDump = new byte[64 * 16];
        backupDump[5] = 0x7F;
        CardProfile bp = WriteBackFlow.backupProfile("a0b1c2d3", 16, 64, ka, kb, backupDump);
        assertEquals("A0B1C2D3", bp.uid);
        assertEquals(16, bp.sectorCount);
        assertEquals(64, bp.blockCount);
        assertEquals(64 * 16, bp.dump.length);
        assertEquals(0x7F, bp.dump[5] & 0xFF);
        assertEquals("A0A1A2A3A4A5", bp.keyA[0]);
        assertEquals("B0B1B2B3B4B5", bp.keyB[1]);
        assertTrue(bp.keyCount() == 2);

        // null 金鑰陣列不爆
        CardProfile bp2 = WriteBackFlow.backupProfile("A0B1C2D3", 16, 64, null, null, backupDump);
        assertEquals(0, bp2.keyCount());
    }

    @Test
    public void writeOutcomeAndRestoreOfferRules() {
        CardWriter.Backup bk = new CardWriter.Backup();
        bk.message = "已備份 16 個扇區（64 block）";
        bk.dump = new byte[64 * 16];
        bk.blocksRead = 64;
        CardWriter.Result ok = new CardWriter.Result();
        ok.ok = true;
        ok.code = "OK";
        ok.message = "寫入完成：已寫 48/48 block，驗證全部一致";
        assertEquals("已備份 16 個扇區（64 block）；寫入完成：已寫 48/48 block，驗證全部一致",
                WriteBackFlow.formatWriteOutcome(bk, ok));

        CardWriter.Result bad = new CardWriter.Result();
        bad.ok = false;
        bad.code = "VERIFY_MISMATCH";
        bad.message = "有 1 個 block 驗證不一致";
        assertEquals("寫入失敗（VERIFY_MISMATCH）：有 1 個 block 驗證不一致",
                WriteBackFlow.formatWriteOutcome(bk, bad));

        // 失敗、非取消、有備份 → 問還原
        assertTrue(WriteBackFlow.shouldOfferRestore(bad, bk));
        // 成功不問
        assertFalse(WriteBackFlow.shouldOfferRestore(ok, bk));
        // 取消不問
        bad.cancelled = true;
        assertFalse(WriteBackFlow.shouldOfferRestore(bad, bk));
        bad.cancelled = false;
        // 沒備份 / 沒讀到 block / null 不問
        CardWriter.Backup empty = new CardWriter.Backup();
        empty.dump = null;
        empty.blocksRead = 0;
        assertFalse(WriteBackFlow.shouldOfferRestore(bad, empty));
        bk.blocksRead = 0;
        assertFalse(WriteBackFlow.shouldOfferRestore(bad, bk));
        assertFalse(WriteBackFlow.shouldOfferRestore(null, bk));
        assertFalse(WriteBackFlow.shouldOfferRestore(bad, null));
    }

    @Test
    public void restorePromptAndOutcomeFormat() {
        CardWriter.Backup bk = new CardWriter.Backup();
        bk.message = "已備份 16 個扇區（64 block）";
        assertEquals("已備份 16 個扇區（64 block）\n\n會用備份的 block 寫回卡片（不含 trailer）",
                WriteBackFlow.restorePromptMessage(bk, false));
        assertEquals("已備份 16 個扇區（64 block）\n\n會用備份的 block 寫回卡片（含 trailer）",
                WriteBackFlow.restorePromptMessage(bk, true));

        CardWriter.Result ok = new CardWriter.Result();
        ok.ok = true;
        ok.message = "寫入完成：已寫 48/48 block，驗證全部一致";
        assertEquals("還原完成：" + ok.message, WriteBackFlow.formatRestoreOutcome(ok));

        CardWriter.Result bad = new CardWriter.Result();
        bad.ok = false;
        bad.code = "AUTH_FAILED";
        bad.message = "扇區 0 認證失敗";
        assertEquals("還原失敗（AUTH_FAILED）：扇區 0 認證失敗", WriteBackFlow.formatRestoreOutcome(bad));
    }
}
