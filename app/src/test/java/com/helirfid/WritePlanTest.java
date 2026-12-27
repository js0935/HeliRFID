package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** WritePlan（寫卡計畫／驗證比對）單元測試（純邏輯；NFC I/O 在 CardWriter，需真卡） */
public class WritePlanTest {

    private static byte[] dump1k() {
        byte[] d = new byte[64 * 16];
        for (int i = 0; i < d.length; i++) d[i] = (byte) (i * 13 + 7);
        return d;
    }

    private static String[] keysWith(int sectors, int... idx) {
        String[] k = new String[sectors];
        for (int i : idx) k[i] = "FFFFFFFFFFFF";
        return k;
    }

    @Test
    public void buildSkipsTrailerByDefault() {
        byte[] dump = dump1k();
        String[] ka = keysWith(16, 0, 3);
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, null, false);

        assertEquals(6, p.ops.size());          // 扇區 0：3 block + 扇區 3：3 block
        assertEquals(14, p.skippedNoKey.size());
        assertEquals(2, p.skippedTrailer.size());
        assertTrue(p.skippedTrailer.contains(3));
        assertTrue(p.skippedTrailer.contains(15));
        for (WritePlan.BlockOp op : p.ops) assertFalse(op.trailer);

        // 扇區 0 的 block 0,1,2
        assertEquals(0, p.ops.get(0).block);
        assertEquals(1, p.ops.get(1).block);
        assertEquals(2, p.ops.get(2).block);
        // 扇區 3 的 block 12,13,14
        assertEquals(12, p.ops.get(3).block);
        assertEquals(14, p.ops.get(5).block);
    }

    @Test
    public void buildWithTrailerIncludesTrailerBlocks() {
        byte[] dump = dump1k();
        String[] ka = keysWith(16, 0);
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, null, true);
        assertEquals(4, p.ops.size());
        assertTrue(p.skippedTrailer.isEmpty());
        assertTrue(p.ops.get(3).trailer);
        assertEquals(3, p.ops.get(3).block);
        assertEquals(1, p.trailerBlocks);
    }

    @Test
    public void buildFallsBackToKeyB() {
        byte[] dump = dump1k();
        String[] ka = new String[16];
        String[] kb = new String[16];
        kb[2] = "a0a1a2a3a4a5";
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, kb, false);
        assertEquals(3, p.ops.size());
        for (WritePlan.BlockOp op : p.ops) {
            assertEquals(2, op.sector);
            assertFalse(op.keyA);
            assertEquals("A0A1A2A3A4A5", op.keyHex);   // 轉大寫
        }
    }

    @Test
    public void buildPrefersKeyA() {
        byte[] dump = dump1k();
        String[] ka = new String[16];
        String[] kb = new String[16];
        ka[1] = "FFFFFFFFFFFF";
        kb[1] = "000000000000";
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, kb, false);
        assertTrue(p.ops.get(0).keyA);
        assertEquals("FFFFFFFFFFFF", p.ops.get(0).keyHex);
    }

    @Test
    public void opsCarryDumpData() {
        byte[] dump = dump1k();
        String[] ka = keysWith(16, 0);
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, null, false);
        for (WritePlan.BlockOp op : p.ops) {
            assertArrayEquals(java.util.Arrays.copyOfRange(dump, op.block * 16, op.block * 16 + 16), op.data);
        }
    }

    @Test
    public void build4kSectorLayout() {
        byte[] dump = new byte[256 * 16];
        String[] ka = new String[40];
        ka[32] = "FFFFFFFFFFFF";
        WritePlan.Plan p = WritePlan.build(dump, 40, 256, ka, null, false);
        assertEquals(15, p.ops.size());          // 4K 扇區 32 有 16 block，扣掉 trailer
        assertEquals(128, p.ops.get(0).block);
        assertEquals(142, p.ops.get(14).block);
        assertTrue(p.skippedTrailer.contains(143));
    }

    @Test
    public void verifyMatchesAndMismatches() {
        byte[] dump = dump1k();
        String[] ka = keysWith(16, 0);
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, null, false);

        byte[] actual = dump.clone();
        assertTrue(WritePlan.verify(dump, actual, p).isEmpty());

        actual[1 * 16 + 5] ^= 0x01;    // 改壞 block 1
        List<Integer> bad = WritePlan.verify(dump, actual, p);
        assertEquals(1, bad.size());
        assertEquals(Integer.valueOf(1), bad.get(0));

        // 不在計畫內的 block 被改 → 不算 mismatch
        actual[3 * 16] ^= 0x01;        // block 3 是 trailer（被跳過）
        bad = WritePlan.verify(dump, actual, p);
        assertEquals(1, bad.size());
    }

    @Test
    public void verifyHandlesShortActual() {
        byte[] dump = dump1k();
        String[] ka = keysWith(16, 0);
        WritePlan.Plan p = WritePlan.build(dump, 16, 64, ka, null, false);
        byte[] actual = new byte[16];    // 只有 block 0（且內容全 0 ≠ dump）
        List<Integer> bad = WritePlan.verify(dump, actual, p);
        // block 0 內容不符 + block 1、2 超出範圍
        assertEquals(3, bad.size());
    }

    @Test
    public void sameBlockHelper() {
        byte[] a = new byte[32];
        byte[] b = new byte[32];
        a[0] = 1;
        b[0] = 1;
        assertTrue(WritePlan.sameBlock(a, 0, b, 0));
        b[15] = 2;
        assertFalse(WritePlan.sameBlock(a, 0, b, 0));
        assertFalse(WritePlan.sameBlock(a, 0, b, 16));    // b[16..] 全 0 vs a[0..] 有 1
        assertFalse(WritePlan.sameBlock(null, 0, b, 0));
    }

    @Test
    public void backupPlanSkipsTrailerAndUsesOnlyKeyedSectors() {
        byte[] dump = dump1k();
        String[] ka = keysWith(16, 0, 5);
        String[] kb = new String[16];
        kb[7] = "D3F7D3F7D3F7";

        WritePlan.Plan p = WritePlan.buildBackup(dump, 16, 64, ka, kb);
        // 扇區 0、5（keyA）＋ 扇區 7（keyB），每個 3 block（不含 trailer）
        assertEquals(9, p.ops.size());
        for (WritePlan.BlockOp op : p.ops) assertFalse("備份計畫不應含 trailer", op.trailer);
        assertEquals(3, p.skippedTrailer.size());
        assertEquals(13, p.skippedNoKey.size());
        // 扇區 7 用 keyB
        boolean sawKeyB = false;
        for (WritePlan.BlockOp op : p.ops) {
            if (op.sector == 7) {
                sawKeyB = true;
                assertFalse(op.keyA);
                assertEquals("D3F7D3F7D3F7", op.keyHex);
            }
        }
        assertTrue(sawKeyB);
    }

    @Test
    public void restorePlanWritesBackupBlocks() {
        byte[] backup = dump1k();
        // 讓備份內容與「目前卡片」不同，確認 restore 用的是備份資料
        byte[] current = dump1k();
        current[0] ^= (byte) 0xFF;

        String[] ka = keysWith(16, 0);
        WritePlan.Plan restore = WritePlan.buildRestore(backup, 16, 64, ka, null, false);
        assertEquals(3, restore.ops.size());
        assertArrayEquals(java.util.Arrays.copyOfRange(backup, 0, 16), restore.ops.get(0).data);
        assertFalse(java.util.Arrays.equals(
                java.util.Arrays.copyOfRange(current, 0, 16), restore.ops.get(0).data));

        // 含 trailer 的還原計畫
        WritePlan.Plan restoreTrailer = WritePlan.buildRestore(backup, 16, 64, ka, null, true);
        assertEquals(4, restoreTrailer.ops.size());
        assertTrue(restoreTrailer.ops.get(3).trailer);
    }

    @Test
    public void emptyInputs() {
        assertEquals(0, WritePlan.build(null, 16, 64, null, null, false).ops.size());
        assertEquals(0, WritePlan.build(dump1k(), 0, 64, null, null, false).ops.size());
        String[] noKeys = new String[16];
        assertEquals(0, WritePlan.build(dump1k(), 16, 64, noKeys, noKeys, false).ops.size());
        assertTrue(WritePlan.verify(null, null, null).isEmpty());
    }
}
