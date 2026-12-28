package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 方向 N 純邏輯：扇區候選金鑰順序（KeyCandidates）、profile dump 更新（CardProfile）、讀卡併入金鑰庫（DumpSync） */
public class KeyCandidatesTest {

    private static File tempDir() throws Exception {
        return Files.createTempDirectory("cc-keycand").toFile();
    }

    private static byte[] block(int fill) {
        byte[] b = new byte[16];
        Arrays.fill(b, (byte) fill);
        return b;
    }

    // ── KeyCandidates ─────────────────────────────────

    @Test
    public void candidateOrderProfileSameSectorOtherProfileLastGoodBase() {
        CardProfile p = new CardProfile("A0B1C2D3", 4, 16);
        p.putKey(0, "AAAAAAAAAAAA", null);
        p.putKey(1, "bbbbbbbbbbbb", "cccccccccccc");
        p.putKey(2, null, "DDDDDDDDDDDD");

        List<String> base = Arrays.asList("EEEEEEEEEEEE", "aaaaaaaaaaaa", "FFFFFFFFFFFF");
        List<String> out = KeyCandidates.forSector(p, 1, "eeeeeeeeeeee", base);

        // 同扇區 keyA/keyB → 其他 profile 金鑰（keyA 全掃→keyB 全掃）→ 上一扇區成功 key → base，去重
        assertEquals(Arrays.asList(
                "BBBBBBBBBBBB", "CCCCCCCCCCCC",   // 扇區 1 的 keyA／keyB
                "AAAAAAAAAAAA",                   // profile 其他：keyA[0]
                "DDDDDDDDDDDD",                   // profile 其他：keyB[2]
                "EEEEEEEEEEEE",                   // lastGood（與 base 重複只留一次）
                "FFFFFFFFFFFF"),                  // base（AAAAAAAAAAAA 已在前面）
                out);
    }

    @Test
    public void candidateNormalizesDedupsAndSkipsInvalid() {
        List<String> base = Arrays.asList(
                "  aabbccddeeff ", "AABBCCDDEEFF", "XYZ", "12345", "GGGGGGGGGGGG",
                null, "001122334455", "");
        List<String> out = KeyCandidates.forSector(null, 0, " aabbccddeeff ", base);
        assertEquals(Arrays.asList("AABBCCDDEEFF", "001122334455"), out);

        // 全空／null 安全
        assertTrue(KeyCandidates.forSector(null, 0, null, null).isEmpty());
    }

    @Test
    public void candidateSectorOutOfRangeUsesOtherProfileKeys() {
        CardProfile p = new CardProfile("A0B1C2D3", 1, 4);
        p.putKey(0, "A0A1A2A3A4A5", "B0B1B2B3B4B5");
        List<String> out = KeyCandidates.forSector(p, 9, null, null);
        assertEquals(Arrays.asList("A0A1A2A3A4A5", "B0B1B2B3B4B5"), out);
    }

    @Test
    public void hexToBytesAndByteKeys() {
        assertArrayEquals(new byte[]{(byte) 0xA0, (byte) 0xB1, (byte) 0xC2, (byte) 0xD3, (byte) 0xE4, (byte) 0xF5},
                KeyCandidates.hexToBytes("a0b1c2d3e4f5"));
        assertNull(KeyCandidates.hexToBytes("A0B1C2"));
        assertNull(KeyCandidates.hexToBytes("A0B1C2D3E4F5AA"));
        assertNull(KeyCandidates.hexToBytes("GGGGGGGGGGGG"));
        assertNull(KeyCandidates.hexToBytes(null));
        assertEquals("A0B1C2D3E4F5", KeyCandidates.normalize("  a0b1c2d3e4f5 "));

        List<byte[]> keys = KeyCandidates.toByteKeys(Arrays.asList("FFFFFFFFFFFF", "bad", null, "000000000000"));
        assertEquals(2, keys.size());
        assertArrayEquals(new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF}, keys.get(0));
        assertArrayEquals(new byte[6], keys.get(1));
        assertTrue(KeyCandidates.toByteKeys(null).isEmpty());
    }

    // ── CardProfile.updateProfileBlock ────────────────

    @Test
    public void updateProfileBlockSuccessAndBoundaries() {
        CardProfile p = new CardProfile("A0B1C2D3", 1, 4);
        Arrays.fill(p.dump, (byte) 0x11);
        byte[] data = block(0x22);

        assertTrue(CardProfile.updateProfileBlock(p, 2, data));
        for (int i = 0; i < 16; i++) {
            assertEquals(0x22, p.dump[32 + i] & 0xFF);
        }
        assertEquals(0x11, p.dump[31] & 0xFF);
        assertEquals(0x11, p.dump[48] & 0xFF);

        // data 不是 16 bytes
        assertFalse(CardProfile.updateProfileBlock(p, 0, new byte[15]));
        assertFalse(CardProfile.updateProfileBlock(p, 0, new byte[17]));
        assertFalse(CardProfile.updateProfileBlock(p, 0, null));
        // block 越界／負數
        assertFalse(CardProfile.updateProfileBlock(p, 4, data));
        assertFalse(CardProfile.updateProfileBlock(p, -1, data));
        // p / dump 為 null
        assertFalse(CardProfile.updateProfileBlock(null, 0, data));
        CardProfile noDump = new CardProfile("A0B1C2D3", 1, 4);
        noDump.dump = null;
        assertFalse(CardProfile.updateProfileBlock(noDump, 0, data));
        CardProfile shortDump = new CardProfile("A0B1C2D3", 1, 4);
        shortDump.dump = new byte[16];   // 只有 block 0
        assertTrue(CardProfile.updateProfileBlock(shortDump, 0, data));
        assertFalse(CardProfile.updateProfileBlock(shortDump, 1, data));
    }

    // ── DumpSync ──────────────────────────────────────

    @Test
    public void dumpSyncFullReadCreatesProfileWithCompleteDumpAndKeys() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        rr.sectorCount = 16;
        rr.totalBlocks = 64;
        rr.keyA = new String[16];
        rr.keyB = new String[16];
        for (int s = 0; s < 16; s++) {
            rr.completeSectors.add(s);
            rr.keyA[s] = "FFFFFFFFFFFF";
            for (int b = 0; b < 4; b++) {
                int idx = s * 4 + b;
                byte[] d = block(idx & 0xFF);
                rr.readBlocks.put(idx, d);
            }
        }
        rr.keyB[15] = "B0B1B2B3B4B5";

        assertTrue(DumpSync.isComplete(rr));
        CardProfile saved = DumpSync.apply(store, "a0b1c2d3", rr);
        assertNotNull(saved);
        assertEquals("A0B1C2D3", saved.uid);
        assertEquals(16, saved.sectorCount);
        assertEquals(64, saved.blockCount);
        assertEquals(64 * 16, saved.dump.length);
        for (int idx = 0; idx < 64; idx++) {
            assertEquals(idx & 0xFF, saved.dump[idx * 16] & 0xFF);
            assertEquals(idx & 0xFF, saved.dump[idx * 16 + 15] & 0xFF);
        }
        assertEquals("FFFFFFFFFFFF", saved.keyA[0]);
        assertEquals("FFFFFFFFFFFF", saved.keyA[15]);
        assertEquals("B0B1B2B3B4B5", saved.keyB[15]);
        assertNull(saved.keyB[0]);

        CardProfile reloaded = store.load("A0B1C2D3");
        assertNotNull(reloaded);
        assertArrayEquals(saved.dump, reloaded.dump);
        assertEquals("B0B1B2B3B4B5", reloaded.keyB[15]);
    }

    @Test
    public void dumpSyncFullReadOverwritesExistingDump() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile old = new CardProfile("A0B1C2D3", 16, 64);
        old.putDump(block(0xAA));   // 只有 block 0 = 0xAA，其餘 0
        old.putKey(0, "111111111111", null);
        assertTrue(store.save(old));

        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        rr.sectorCount = 16;
        rr.totalBlocks = 64;
        rr.keyA = new String[16];
        rr.keyB = new String[16];
        for (int s = 0; s < 16; s++) {
            rr.completeSectors.add(s);
            rr.keyA[s] = "222222222222";
            for (int b = 0; b < 4; b++) rr.readBlocks.put(s * 4 + b, block(0x33));
        }
        CardProfile saved = DumpSync.apply(store, "A0B1C2D3", rr);
        assertNotNull(saved);
        // 完整 dump 覆蓋舊內容（block 0 不再是 0xAA）
        for (int i = 0; i < 64 * 16; i++) assertEquals(0x33, saved.dump[i] & 0xFF);
        assertEquals(64 * 16, saved.dump.length);
        assertEquals(16, saved.keyCount());
    }

    @Test
    public void dumpSyncPartialReadUpdatesKeysAndOnlyReadBlocksOfExistingDump() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile existing = new CardProfile("A0B1C2D3", 16, 64);
        Arrays.fill(existing.dump, (byte) 0xAA);
        existing.putKey(0, "AAAAAAAAAAAA", "BBBBBBBBBBBB");
        assertTrue(store.save(existing));

        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        rr.sectorCount = 16;
        rr.totalBlocks = 64;
        rr.keyA = new String[16];
        rr.keyB = new String[16];
        rr.keyA[0] = "CCCCCCCCCCCC";   // 扇區 0 讀到（完整）
        rr.completeSectors.add(0);
        rr.readBlocks.put(0, block(0x01));
        rr.readBlocks.put(1, block(0x02));
        rr.keyB[5] = "DDDDDDDDDDDD";    // 扇區 5 認證成功但只讀到 block 21
        rr.readBlocks.put(21, block(0x05));

        assertFalse(DumpSync.isComplete(rr));
        CardProfile saved = DumpSync.apply(store, "A0B1C2D3", rr);
        assertNotNull(saved);
        assertEquals(16, saved.sectorCount);
        assertEquals(64, saved.blockCount);
        assertEquals(64 * 16, saved.dump.length);
        // 已讀到的 block 更新
        for (int i = 0; i < 16; i++) {
            assertEquals(0x01, saved.dump[i] & 0xFF);
            assertEquals(0x02, saved.dump[16 + i] & 0xFF);
            assertEquals(0x05, saved.dump[21 * 16 + i] & 0xFF);
        }
        // 未讀到的 block 維持既有內容，不被殘缺 dump 覆蓋
        for (int i = 0; i < 16; i++) {
            assertEquals(0xAA, saved.dump[2 * 16 + i] & 0xFF);
            assertEquals(0xAA, saved.dump[22 * 16 + i] & 0xFF);
            assertEquals(0xAA, saved.dump[63 * 16 + i] & 0xFF);
        }
        // 只更新讀到的金鑰，其餘既有金鑰保留
        assertEquals("CCCCCCCCCCCC", saved.keyA[0]);
        assertEquals("BBBBBBBBBBBB", saved.keyB[0]);
        assertEquals("DDDDDDDDDDDD", saved.keyB[5]);
        assertNull(saved.keyA[5]);
        assertNull(saved.keyA[3]);
        // 存檔確實寫入
        CardProfile reloaded = store.load("A0B1C2D3");
        assertNotNull(reloaded);
        assertEquals(0x05, reloaded.dump[21 * 16] & 0xFF);
        assertEquals(0xAA, reloaded.dump[2 * 16] & 0xFF);
        assertEquals("DDDDDDDDDDDD", reloaded.keyB[5]);
    }

    @Test
    public void dumpSyncPartialReadWithoutExistingProfileDoesNotWritePartialDump() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        rr.sectorCount = 16;
        rr.totalBlocks = 64;
        rr.keyA = new String[16];
        rr.keyB = new String[16];
        rr.keyA[2] = "22AA22AA22AA";
        rr.completeSectors.add(2);
        for (int b = 0; b < 4; b++) rr.readBlocks.put(8 + b, block(0x77));

        CardProfile saved = DumpSync.apply(store, "A0B1C2D3", rr);
        assertNotNull(saved);
        assertEquals(16, saved.sectorCount);
        assertEquals(64, saved.blockCount);
        assertEquals("22AA22AA22AA", saved.keyA[2]);
        assertNull(saved.keyB[2]);
        assertEquals(1, saved.keyCount());
        // 殘缺 dump 不寫入：全新 profile 的 dump 保持空（不留零填充的假 dump）
        assertEquals(0, saved.dump.length);
        CardProfile reloaded = store.load("A0B1C2D3");
        assertNotNull(reloaded);
        assertEquals(0, reloaded.dump.length);
        assertEquals("22AA22AA22AA", reloaded.keyA[2]);
    }

    @Test
    public void dumpSyncNothingReadDoesNotCreateOrTouchProfile() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        rr.sectorCount = 16;
        rr.totalBlocks = 64;
        rr.keyA = new String[16];
        rr.keyB = new String[16];
        rr.readBlocks.put(0, block(0x11));   // 有讀到 block 但沒有任何金鑰命中（理論上不會發生）

        assertNull(DumpSync.apply(store, "A0B1C2D3", rr));
        assertNull(store.load("A0B1C2D3"));
        assertEquals(0, store.count());

        // 參數不合法也回 null
        assertNull(DumpSync.apply(null, "A0B1C2D3", rr));
        assertNull(DumpSync.apply(store, "", rr));
        assertNull(DumpSync.apply(store, "A0B1C2D3", null));
        DumpSync.ReadResult empty = new DumpSync.ReadResult();
        assertNull(DumpSync.apply(store, "A0B1C2D3", empty));
    }

    @Test
    public void dumpSyncExpandsExistingSmallProfileForLargerCard() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile small = new CardProfile("A0B1C2D3", 1, 4);
        small.putKey(0, "A0A1A2A3A4A5", null);
        Arrays.fill(small.dump, (byte) 0x5A);
        assertTrue(store.save(small));

        // 同一 UID 讀到 4K（40 扇區 / 256 blocks），部分讀到扇區 32
        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        rr.sectorCount = 40;
        rr.totalBlocks = 256;
        rr.keyA = new String[40];
        rr.keyB = new String[40];
        rr.keyA[32] = "323232323232";
        rr.completeSectors.add(32);
        byte[] d = block(0x99);
        for (int b = 0; b < 16; b++) rr.readBlocks.put(128 + b, d);

        CardProfile saved = DumpSync.apply(store, "a0b1c2d3", rr);
        assertNotNull(saved);
        assertEquals("A0B1C2D3", saved.uid);
        assertEquals(40, saved.sectorCount);
        assertEquals(256, saved.blockCount);
        assertEquals(256 * 16, saved.dump.length);
        // 舊有 block 0..3 內容保留，新讀到的 block 128..143 更新
        assertEquals(0x5A, saved.dump[0] & 0xFF);
        assertEquals(0x99, saved.dump[128 * 16] & 0xFF);
        assertEquals("A0A1A2A3A4A5", saved.keyA[0]);
        // 尺寸已擴為 40 扇區，keyA[32] 寫入成功
        assertEquals("323232323232", saved.keyA[32]);
    }
}
