package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;

/** WriteDiff（寫卡前差異預覽）單元測試（純邏輯） */
public class WriteDiffTest {

    private static byte[] dump1k() {
        byte[] d = new byte[64 * 16];
        for (int i = 0; i < d.length; i++) d[i] = (byte) (i * 7 + 3);
        return d;
    }

    private static String[] keys(int sectors, int... idx) {
        String[] k = new String[sectors];
        for (int i : idx) k[i] = "FFFFFFFFFFFF";
        return k;
    }

    @Test
    public void identicalDumpHasNoChanges() {
        byte[] dump = dump1k();
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0, 2), null, false);
        assertEquals(6, plan.ops.size());

        WriteDiff.Diff d = WriteDiff.compute(dump.clone(), plan);
        assertTrue(d.comparable);
        assertEquals(0, d.changed.size());
        assertEquals(6, d.unchanged);
        assertEquals(6, d.compared);
        assertTrue(WriteDiff.describe(d, 20).contains("會變動 0 個 block（不變 6 個）"));
    }

    @Test
    public void detectsChangedBlocksWithOldAndNewData() {
        byte[] dump = dump1k();
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0), null, false);

        byte[] current = dump.clone();
        current[1 * 16 + 3] ^= (byte) 0xFF;      // block 1 不同
        current[2 * 16 + 15] = 0x7E;             // block 2 不同
        current[3 * 16] ^= 0x01;                 // block 3 是 trailer（不在計畫內）→ 不算

        WriteDiff.Diff d = WriteDiff.compute(current, plan);
        assertTrue(d.comparable);
        assertEquals(2, d.changed.size());
        assertEquals(1, d.unchanged);
        assertEquals(Integer.valueOf(1), Integer.valueOf(d.changed.get(0).block));
        assertEquals(Integer.valueOf(2), Integer.valueOf(d.changed.get(1).block));

        // oldData 是「目前卡上的內容」，newData 是「要寫入的內容」
        assertEquals((byte) (dump[1 * 16 + 3] ^ 0xFF), d.changed.get(0).oldData[3]);
        assertEquals(dump[1 * 16 + 3], d.changed.get(0).newData[3]);

        String text = WriteDiff.describe(d, 20);
        assertTrue(text.contains("會變動 2 個 block（不變 1 個）"));
        assertTrue(text.contains("B01"));
        assertTrue(text.contains("B02"));
        assertFalse(text.contains("B03"));
    }

    @Test
    public void trailerComparedWhenIncludedInPlan() {
        byte[] dump = dump1k();
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0), null, true);
        assertEquals(4, plan.ops.size());

        byte[] current = dump.clone();
        current[3 * 16 + 6] ^= 0x55;             // 改 trailer
        WriteDiff.Diff d = WriteDiff.compute(current, plan);
        assertEquals(1, d.changed.size());
        assertEquals(3, d.changed.get(0).block);
        assertEquals(3, d.unchanged);
    }

    @Test
    public void nullCurrentIsNotComparable() {
        byte[] dump = dump1k();
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0), null, false);
        WriteDiff.Diff d = WriteDiff.compute(null, plan);
        assertFalse(d.comparable);
        assertTrue(d.changed.isEmpty());
        assertEquals(0, d.compared);
        assertEquals("無法比較（讀不到卡片內容）", WriteDiff.describe(d, 20));
        assertEquals("無法比較（讀不到卡片內容）", WriteDiff.describe(null, 20));
    }

    @Test
    public void shortCurrentMarksMissingBlocks() {
        byte[] dump = dump1k();
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0), null, false);
        // 目前卡內容只有 block 0（16 bytes）→ block 1、2 無法比較
        byte[] current = new byte[16];
        System.arraycopy(dump, 0, current, 0, 16);

        WriteDiff.Diff d = WriteDiff.compute(current, plan);
        assertFalse(d.comparable);
        assertEquals(1, d.compared);
        assertEquals(1, d.unchanged);
        assertEquals(0, d.changed.size());
        assertTrue(d.note.contains("長度不足"));
        assertTrue(d.note.contains("2"));
        String text = WriteDiff.describe(d, 20);
        assertTrue(text.contains("會變動 0 個 block"));
        assertTrue(text.contains("長度不足"));
    }

    @Test
    public void emptyOrNullPlan() {
        byte[] dump = dump1k();
        WriteDiff.Diff d1 = WriteDiff.compute(dump, null);
        assertTrue(d1.comparable);
        assertEquals(0, d1.changed.size());
        assertEquals(0, d1.compared);
        assertTrue(WriteDiff.describe(d1, 20).contains("沒有要寫的 block"));

        WritePlan.Plan empty = new WritePlan.Plan();
        WriteDiff.Diff d2 = WriteDiff.compute(dump, empty);
        assertEquals(0, d2.compared);
        assertTrue(d2.comparable);
    }

    @Test
    public void describeLimitsLines() {
        byte[] dump = new byte[64 * 16];
        // 全部 0 的 dump → 把 currently 設成不同內容，讓 4 個 block 都變動
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0), null, true);
        byte[] current = new byte[64 * 16];
        for (int i = 0; i < current.length; i++) current[i] = (byte) 0xAA;

        WriteDiff.Diff d = WriteDiff.compute(current, plan);
        assertEquals(4, d.changed.size());
        String text = WriteDiff.describe(d, 2);
        assertTrue(text.contains("會變動 4 個 block（不變 0 個）"));
        assertTrue(text.contains("B00"));
        assertTrue(text.contains("B01"));
        assertFalse(text.contains("B02"));
        assertTrue(text.contains("還有 2 個"));
        assertNotNull(text);
    }

    @Test
    public void changeHoldsFull16Bytes() {
        byte[] dump = dump1k();
        WritePlan.Plan plan = WritePlan.build(dump, 16, 64, keys(16, 0), null, false);
        byte[] current = dump.clone();
        current[0] ^= 0x0F;

        WriteDiff.Diff d = WriteDiff.compute(current, plan);
        WriteDiff.Change c = d.changed.get(0);
        assertEquals(16, c.oldData.length);
        assertEquals(16, c.newData.length);
        assertEquals(current[0], c.oldData[0]);
        assertEquals(dump[0], c.newData[0]);
        // 其餘 15 bytes 相同
        for (int i = 1; i < 16; i++) {
            assertEquals(c.oldData[i], c.newData[i]);
        }
        // 沒有意外改到 change 物件本身
        assertTrue(new ArrayList<>(d.changed).size() == 1);
    }
}
