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
import java.util.List;

/** 金鑰庫（CardProfile / ProfileStore / MiniJson / Base64）單元測試 */
public class ProfileStoreTest {

    private static File tempDir() throws Exception {
        return Files.createTempDirectory("cc-profiles").toFile();
    }

    @Test
    public void profileJsonRoundTrip() {
        CardProfile p = new CardProfile("a0b1c2d3", 16, 64);
        p.putKey(0, "FFFFFFFFFFFF", "A0A1A2A3A4A5");
        p.putKey(3, null, "D3F7D3F7D3F7");
        byte[] dump = new byte[64 * 16];
        for (int i = 0; i < dump.length; i++) dump[i] = (byte) (i * 7 + 3);
        p.putDump(dump);
        p.createdAt = 1700000000000L;
        p.updatedAt = 1700000001234L;

        String json = p.toJson();
        assertTrue(json.contains("\"uid\":\"A0B1C2D3\""));
        assertTrue(json.contains("\"cardType\":\"1K\""));

        CardProfile q = CardProfile.fromJson(json);
        assertEquals("A0B1C2D3", q.uid);
        assertEquals("1K", q.cardType);
        assertEquals(16, q.sectorCount);
        assertEquals(64, q.blockCount);
        assertEquals("FFFFFFFFFFFF", q.keyA[0]);
        assertEquals("A0A1A2A3A4A5", q.keyB[0]);
        assertNull(q.keyA[3]);
        assertEquals("D3F7D3F7D3F7", q.keyB[3]);
        assertArrayEquals(dump, q.dump);
        assertEquals(1700000000000L, q.createdAt);
        assertEquals(1700000001234L, q.updatedAt);
        assertEquals(3, q.keyCount());
    }

    @Test
    public void profile4kType() {
        CardProfile p = new CardProfile("00112233", 40, 256);
        assertEquals("4K", p.cardType);
        assertEquals(40, p.keyA.length);
    }

    @Test
    public void base64RoundTrip() {
        for (int n = 0; n < 40; n++) {
            byte[] in = new byte[n];
            for (int i = 0; i < n; i++) in[i] = (byte) (i * 37 + n);
            String enc = CardProfile.encodeBase64(in);
            byte[] dec = CardProfile.decodeBase64(enc);
            assertArrayEquals("len=" + n, in, dec);
        }
        byte[] big = new byte[4096];
        for (int i = 0; i < big.length; i++) big[i] = (byte) i;
        assertArrayEquals(big, CardProfile.decodeBase64(CardProfile.encodeBase64(big)));
    }

    @Test
    public void storeSaveLoadListDelete() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        assertEquals(0, store.count());
        assertNull(store.load("A0B1C2D3"));

        CardProfile a = new CardProfile("A0B1C2D3", 16, 64);
        a.putKey(0, "FFFFFFFFFFFF", null);
        assertTrue(store.save(a));
        assertEquals(1, store.count());

        CardProfile loaded = store.load("A0B1C2D3");
        assertNotNull(loaded);
        assertEquals("A0B1C2D3", loaded.uid);
        assertEquals("FFFFFFFFFFFF", loaded.keyA[0]);
        assertTrue(loaded.createdAt > 0);
        assertTrue(loaded.updatedAt > 0);

        CardProfile b = new CardProfile("11223344", 16, 64);
        b.putKey(1, null, "000000000000");
        assertTrue(store.save(b));
        assertEquals(2, store.count());

        List<CardProfile> all = store.list();
        assertEquals(2, all.size());

        // 更新（同 UID 覆蓋）
        loaded.putKey(2, "123456789ABC", null);
        assertTrue(store.save(loaded));
        assertEquals(2, store.count());
        assertEquals("123456789ABC", store.load("A0B1C2D3").keyA[2]);

        // 刪除
        assertTrue(store.delete("11223344"));
        assertEquals(1, store.count());
        assertNull(store.load("11223344"));
    }

    @Test
    public void backupSaveLoadAndExcludedFromList() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile a = new CardProfile("A0B1C2D3", 16, 64);
        a.putKey(0, "FFFFFFFFFFFF", null);
        assertTrue(store.save(a));
        assertEquals(1, store.list().size());
        assertFalse(store.hasBackup("A0B1C2D3"));

        CardProfile bak = new CardProfile("A0B1C2D3", 16, 64);
        bak.putDump(new byte[64 * 16]);
        bak.dump[0] = 0x42;
        assertTrue(store.saveBackup(bak));
        assertTrue(store.hasBackup("A0B1C2D3"));

        CardProfile loaded = store.loadBackup("A0B1C2D3");
        assertNotNull(loaded);
        assertTrue(loaded.backup);
        assertTrue(loaded.backupAt > 0);
        assertEquals(0x42, loaded.dump[0]);

        // 備份檔不算 profile，list 仍只有 1 張
        assertEquals(1, store.list().size());
        assertEquals(1, store.count());   // count() 也不含 .backup.json

        assertTrue(store.deleteBackup("A0B1C2D3"));
        assertFalse(store.hasBackup("A0B1C2D3"));
        assertNull(store.loadBackup("A0B1C2D3"));
    }

    @Test
    public void storeHandlesCorruptFile() throws Exception {
        File dir = tempDir();
        ProfileStore store = new ProfileStore(dir);
        Files.write(new File(dir, "BAD.json").toPath(), "{not json".getBytes("UTF-8"));
        assertNull(store.load("BAD"));
        // list 要忽略壞檔，不丟例外
        assertEquals(0, store.list().size());
        assertTrue(store.count() >= 1);
    }

    // ── 方向 R：Dump 編輯器「從金鑰庫載入」清單純邏輯 ──────────

    @Test
    public void profilesWithDumpKeepsOnlyDumpAtLeast16BytesInOrder() {
        CardProfile none = new CardProfile("00000001", 16, 64);
        none.dump = null;
        CardProfile empty = new CardProfile("00000002", 16, 64);
        empty.dump = new byte[0];
        CardProfile shortDump = new CardProfile("00000003", 16, 64);
        shortDump.dump = new byte[15];
        CardProfile minDump = new CardProfile("00000004", 16, 64);
        minDump.dump = new byte[16];
        CardProfile full = new CardProfile("00000005", 16, 64);
        full.dump = new byte[64 * 16];

        List<CardProfile> all = new java.util.ArrayList<>();
        all.add(null);
        all.add(none);
        all.add(full);
        all.add(shortDump);
        all.add(minDump);
        all.add(empty);

        List<CardProfile> out = ProfileStore.profilesWithDump(all);
        assertEquals(2, out.size());
        assertEquals("00000005", out.get(0).uid);
        assertEquals("00000004", out.get(1).uid);
        assertTrue(ProfileStore.profilesWithDump(null).isEmpty());
        assertTrue(ProfileStore.profilesWithDump(new java.util.ArrayList<>()).isEmpty());
    }

    @Test
    public void formatDumpProfileLabelShowsAllFields() {
        CardProfile p = new CardProfile("a0b1c2d3", 16, 64);
        p.putKey(0, "FFFFFFFFFFFF", "A0A1A2A3A4A5");
        p.putKey(3, null, "D3F7D3F7D3F7");
        p.dump = new byte[64 * 16];
        p.updatedAt = 1700000000000L;
        String expectedTime = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                .format(new java.util.Date(1700000000000L));
        assertEquals("A0B1C2D3 · 1K · 16 扇區 · 3 把金鑰 · dump 1024 bytes · " + expectedTime,
                ProfileStore.formatDumpProfileLabel(p));

        // 4K / 沒有更新時間 / null 防護
        CardProfile p4k = new CardProfile("11223344", 40, 256);
        p4k.dump = new byte[256 * 16];
        p4k.cardType = "4K";
        p4k.updatedAt = 0;
        assertEquals("11223344 · 4K · 40 扇區 · 0 把金鑰 · dump 4096 bytes · 未更新",
                ProfileStore.formatDumpProfileLabel(p4k));

        CardProfile odd = new CardProfile("55667788", 0, 0);
        odd.cardType = null;
        odd.dump = null;
        odd.updatedAt = -5;
        assertEquals("55667788 · UNKNOWN · 0 扇區 · 0 把金鑰 · dump 0 bytes · 未更新",
                ProfileStore.formatDumpProfileLabel(odd));
        assertEquals("", ProfileStore.formatDumpProfileLabel(null));
    }

    @Test
    public void formatUpdatedAtHandlesNonPositive() {
        assertEquals("未更新", ProfileStore.formatUpdatedAt(0));
        assertEquals("未更新", ProfileStore.formatUpdatedAt(-1));
        String t = ProfileStore.formatUpdatedAt(1700000000000L);
        assertTrue(t.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}"));
    }

    @Test
    public void saveBackToProfileReplacesDumpAndBumpsUpdatedAt() throws Exception {
        ProfileStore store = new ProfileStore(tempDir());
        CardProfile p = new CardProfile("A0B1C2D3", 16, 64);
        p.putKey(0, "FFFFFFFFFFFF", null);
        p.dump = new byte[64 * 16];
        p.updatedAt = 1000L;
        assertTrue(store.save(p));

        byte[] edited = new byte[64 * 16];
        for (int i = 0; i < edited.length; i++) edited[i] = (byte) (i * 3 + 1);
        CardProfile loaded = store.load("A0B1C2D3");
        assertNotNull(loaded);
        loaded.putDump(edited);
        loaded.updatedAt = System.currentTimeMillis();
        assertTrue(store.save(loaded));

        CardProfile reloaded = store.load("A0B1C2D3");
        assertNotNull(reloaded);
        assertArrayEquals(edited, reloaded.dump);
        assertTrue(reloaded.updatedAt > 1000L);
        assertEquals("FFFFFFFFFFFF", reloaded.keyA[0]);   // 金鑰保留
    }
}
