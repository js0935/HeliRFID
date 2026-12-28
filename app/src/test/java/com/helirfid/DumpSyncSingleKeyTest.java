package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/** 方向 AJ 純邏輯：單把金鑰寫回金鑰庫（trailer block 對應、DumpSync.singleKeyResult） */
public class DumpSyncSingleKeyTest {

    private static File tempDir() throws Exception {
        return Files.createTempDirectory("cc-dumpsync-single").toFile();
    }

    private static byte[] block(int fill) {
        byte[] b = new byte[16];
        Arrays.fill(b, (byte) fill);
        return b;
    }

    // ── trailerBlockIndex ─────────────────────────────

    @Test
    public void trailerBlockIndexBoundaries() {
        assertEquals(3, DumpSync.trailerBlockIndex(0));
        assertEquals(7, DumpSync.trailerBlockIndex(1));
        assertEquals(63, DumpSync.trailerBlockIndex(15));
        assertEquals(127, DumpSync.trailerBlockIndex(31));
        assertEquals(143, DumpSync.trailerBlockIndex(32));
        assertEquals(255, DumpSync.trailerBlockIndex(39));
        assertEquals(-1, DumpSync.trailerBlockIndex(-1));
        assertEquals(-1, DumpSync.trailerBlockIndex(40));
        assertEquals(-1, DumpSync.trailerBlockIndex(Integer.MIN_VALUE));
        assertEquals(-1, DumpSync.trailerBlockIndex(Integer.MAX_VALUE));
    }

    // ── singleKeyResult ───────────────────────────────

    @Test
    public void singleKeyResultKeyASetsOnlyKeyAAndStoresTrailer() {
        byte[] trailer = block(0x5A);
        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 2, " aabbccddeeff ", true, trailer);

        assertNotNull(rr);
        assertEquals(16, rr.sectorCount);
        assertEquals(64, rr.totalBlocks);
        assertEquals(16, rr.keyA.length);
        assertEquals(16, rr.keyB.length);
        assertEquals("AABBCCDDEEFF", rr.keyA[2]);
        assertNull(rr.keyB[2]);
        assertNull(rr.keyA[0]);
        assertNull(rr.keyB[0]);

        // 扇區 2 的 trailer block = 2*4+3 = 11；放進 readBlocks 但不算完整扇區
        assertEquals(1, rr.readBlocks.size());
        assertArrayEquals(trailer, rr.readBlocks.get(11));
        assertTrue(rr.completeSectors.isEmpty());
        assertFalse(DumpSync.isComplete(rr));
    }

    @Test
    public void singleKeyResultKeyBSetsOnlyKeyB() {
        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 1, "001122334455", false, null);

        assertNotNull(rr);
        assertNull(rr.keyA[1]);
        assertEquals("001122334455", rr.keyB[1]);
        assertNull(rr.keyA[0]);
        assertNull(rr.keyB[0]);
        assertTrue(rr.readBlocks.isEmpty());
        assertTrue(rr.completeSectors.isEmpty());
    }

    @Test
    public void singleKeyResultClonesTrailerBytes() {
        byte[] trailer = block(0x11);
        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 0, "FFFFFFFFFFFF", true, trailer);
        assertNotNull(rr);

        byte[] stored = rr.readBlocks.get(3);
        assertNotNull(stored);
        assertNotSame(trailer, stored);
        assertArrayEquals(block(0x11), stored);

        // 改原陣列不影響結果，改結果也不影響原陣列
        trailer[0] = 0x77;
        assertEquals(0x11, stored[0] & 0xFF);
        stored[1] = 0x66;
        assertEquals(0x11, trailer[1] & 0xFF);
    }

    @Test
    public void singleKeyResultIgnoresNullOrWrongLengthTrailer() {
        byte[][] bad = {null, new byte[0], new byte[15], new byte[17]};
        for (byte[] trailer : bad) {
            DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 3, "FFFFFFFFFFFF", true, trailer);
            assertNotNull(rr);
            assertEquals("FFFFFFFFFFFF", rr.keyA[3]);
            assertTrue(rr.readBlocks.isEmpty());
            assertTrue(rr.completeSectors.isEmpty());
        }
    }

    @Test
    public void singleKeyResultRejectsInvalidArguments() {
        assertNull(DumpSync.singleKeyResult(0, 64, 0, "FFFFFFFFFFFF", true, null));
        assertNull(DumpSync.singleKeyResult(-1, 64, 0, "FFFFFFFFFFFF", false, null));
        assertNull(DumpSync.singleKeyResult(16, 64, -1, "FFFFFFFFFFFF", true, null));
        assertNull(DumpSync.singleKeyResult(16, 64, 16, "FFFFFFFFFFFF", true, null));
        assertNull(DumpSync.singleKeyResult(16, 64, 99, "FFFFFFFFFFFF", false, null));

        String[] badKeys = {null, "", "AABBCC", "12345", "FFFFFFFFFFFF0", "GGGGGGGGGGGG", "12345678901G"};
        for (String k : badKeys) {
            assertNull("key=" + k, DumpSync.singleKeyResult(16, 64, 0, k, true, block(0x11)));
        }
    }

    @Test
    public void singleKeyResultSupports4KSectorTrailer() {
        DumpSync.ReadResult rr = DumpSync.singleKeyResult(40, 256, 32, "A0A1A2A3A4A5", false, block(0x32));
        assertNotNull(rr);
        assertEquals(40, rr.keyA.length);
        assertEquals(40, rr.keyB.length);
        assertEquals("A0A1A2A3A4A5", rr.keyB[32]);
        assertNull(rr.keyA[32]);
        assertArrayEquals(block(0x32), rr.readBlocks.get(143));
        assertTrue(rr.completeSectors.isEmpty());

        DumpSync.ReadResult rr39 = DumpSync.singleKeyResult(40, 256, 39, "a0a1a2a3a4a5", true, block(0x39));
        assertNotNull(rr39);
        assertEquals("A0A1A2A3A4A5", rr39.keyA[39]);
        assertNull(rr39.keyB[39]);
        assertArrayEquals(block(0x39), rr39.readBlocks.get(255));
    }

    // ── DumpSync.apply 搭配 singleKeyResult ───────────

    @Test
    public void applySingleKeyFreshProfileKeepsDumpEmpty() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 2, "aabbccddeeff", true, block(0x22));

        CardProfile saved = DumpSync.apply(store, "a0b1c2d3", rr);
        assertNotNull(saved);
        assertEquals("A0B1C2D3", saved.uid);
        assertEquals(16, saved.sectorCount);
        assertEquals(64, saved.blockCount);
        assertEquals("AABBCCDDEEFF", saved.keyA[2]);
        assertNull(saved.keyB[2]);
        assertEquals(1, saved.keyCount());
        // 全新 profile 只讀到部分內容：不留下零填充假 dump
        assertEquals(0, saved.dump.length);

        CardProfile reloaded = store.load("A0B1C2D3");
        assertNotNull(reloaded);
        assertEquals(0, reloaded.dump.length);
        assertEquals("AABBCCDDEEFF", reloaded.keyA[2]);
        assertNull(reloaded.keyB[2]);
    }

    @Test
    public void applySingleKeyExistingProfileUpdatesOnlyTrailerBlock() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile existing = new CardProfile("A0B1C2D3", 16, 64);
        Arrays.fill(existing.dump, (byte) 0xAA);
        existing.putKey(2, "111111111111", "222222222222");
        assertTrue(store.save(existing));

        byte[] trailer = block(0x5C);
        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 2, "333333333333", true, trailer);
        CardProfile saved = DumpSync.apply(store, "A0B1C2D3", rr);
        assertNotNull(saved);

        assertEquals(64 * 16, saved.dump.length);
        // 扇區 2 的 trailer block 11 更新，其餘 block 維持原本 0xAA
        for (int b = 0; b < 64; b++) {
            int expect = (b == 11) ? 0x5C : 0xAA;
            assertEquals("block " + b + " first", expect, saved.dump[b * 16] & 0xFF);
            assertEquals("block " + b + " last", expect, saved.dump[b * 16 + 15] & 0xFF);
        }
        // 金鑰只更新單邊，另一邊與其他扇區保留
        assertEquals("333333333333", saved.keyA[2]);
        assertEquals("222222222222", saved.keyB[2]);
        assertNull(saved.keyA[0]);

        CardProfile reloaded = store.load("A0B1C2D3");
        assertNotNull(reloaded);
        assertEquals(0x5C, reloaded.dump[11 * 16] & 0xFF);
        assertEquals(0xAA, reloaded.dump[12 * 16] & 0xFF);
        assertEquals("333333333333", reloaded.keyA[2]);
        assertEquals("222222222222", reloaded.keyB[2]);
    }

    @Test
    public void applySingleKeyBDoesNotOverwriteExistingKeyA() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile existing = new CardProfile("A0B1C2D3", 16, 64);
        existing.putKey(1, "AAAAAAAAAAAA", "BBBBBBBBBBBB");
        assertTrue(store.save(existing));

        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 1, "CCCCCCCCCCCC", false, block(0x44));
        CardProfile saved = DumpSync.apply(store, "A0B1C2D3", rr);
        assertNotNull(saved);
        assertEquals("AAAAAAAAAAAA", saved.keyA[1]);
        assertEquals("CCCCCCCCCCCC", saved.keyB[1]);
        assertEquals(0x44, saved.dump[7 * 16] & 0xFF);
        assertEquals(0, saved.dump[8 * 16] & 0xFF);   // 既有 dump 其他 block 不因單次寫入被填滿
    }

    @Test
    public void applySingleKeyAKeepsExistingKeyB() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile existing = new CardProfile("A0B1C2D3", 16, 64);
        existing.putKey(3, "AAAAAAAAAAAA", "BBBBBBBBBBBB");
        assertTrue(store.save(existing));

        DumpSync.ReadResult rr = DumpSync.singleKeyResult(16, 64, 3, "DDDDDDDDDDDD", true, null);
        CardProfile saved = DumpSync.apply(store, "A0B1C2D3", rr);
        assertNotNull(saved);
        assertEquals("DDDDDDDDDDDD", saved.keyA[3]);
        assertEquals("BBBBBBBBBBBB", saved.keyB[3]);
        // 沒讀到 trailer：既有 dump 完全不動
        for (int i = 0; i < saved.dump.length; i++) {
            assertEquals(0, saved.dump[i]);
        }
    }
}
