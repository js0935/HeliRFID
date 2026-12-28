package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** KeyDictionary（內建字典 / MCT .keys / M1T .mfd / auto_keys 檔名規則）單元測試 */
public class KeyDictionaryTest {

    @Test
    public void builtinHasAtLeast80Keys() {
        List<String> keys = KeyDictionary.builtin();
        assertTrue("內建字典應 >= 80 把，實際 " + keys.size(), keys.size() >= 80);
        assertTrue(keys.contains("FFFFFFFFFFFF"));
        assertTrue(keys.contains("A0A1A2A3A4A5"));
        assertTrue(keys.contains("D3F7D3F7D3F7"));
        // 去重
        assertEquals(keys.size(), new java.util.HashSet<>(keys).size());
        // 全部必須是 12 碼 hex（舊資料的 8 碼 "48454C49" 已移除）
        int bad = 0;
        for (String k : keys) if (k.length() != 12) bad++;
        assertEquals("非 12 碼的 key 應為 0，實際 " + bad, 0, bad);
    }

    @Test
    public void parseKeysTextMctFormat() {
        String text = "# MCT keys\n"
                + "FFFFFFFFFFFF\n"
                + "A0A1A2A3A4A5\n"
                + "  d3f7d3f7d3f7  \n"
                + "\n"
                + "// comment\n"
                + "not-a-key\n"
                + "1234\n"
                + "001122334455 66778899AABB\n";
        List<String> keys = KeyDictionary.parseKeysText(text);
        assertEquals(5, keys.size());
        assertEquals("FFFFFFFFFFFF", keys.get(0));
        assertEquals("A0A1A2A3A4A5", keys.get(1));
        assertEquals("D3F7D3F7D3F7", keys.get(2));   // 小寫 → 大寫
        assertEquals("001122334455", keys.get(3));
        assertEquals("66778899AABB", keys.get(4));   // 同一行多把
        assertEquals(0, KeyDictionary.parseKeysText(null).size());
        assertEquals(0, KeyDictionary.parseKeysText("").size());
    }

    @Test
    public void parseKeysTextStatsNormalizesDedupesAndCounts() {
        String text = "# MCT keys\n"
                + "ffffffffffff\n"
                + "A0A1A2A3A4A5\n"
                + "FFFFFFFFFFFF\n"
                + "  d3f7d3f7d3f7  \n"
                + "\n"
                + "// comment\n"
                + "not-a-key\n"
                + "1234\n"
                + "001122334455 66778899AABB\n"
                + "001122334455\n";
        KeyDictionary.ParseStats stats = KeyDictionary.parseKeysTextStats(text);
        assertEquals(5, stats.keys.size());
        assertEquals(7, stats.validCount);   // 5 把唯一 + 2 筆重複
        assertEquals(2, stats.invalidCount);
        assertEquals(2, stats.duplicateCount);
        assertEquals("FFFFFFFFFFFF", stats.keys.get(0));
        assertEquals("A0A1A2A3A4A5", stats.keys.get(1));
        assertEquals("D3F7D3F7D3F7", stats.keys.get(2));
        assertEquals("001122334455", stats.keys.get(3));
        assertEquals("66778899AABB", stats.keys.get(4));
    }

    @Test
    public void parseKeysTextStatsNullAndEmpty() {
        KeyDictionary.ParseStats a = KeyDictionary.parseKeysTextStats(null);
        assertTrue(a.keys.isEmpty());
        assertEquals(0, a.validCount);
        assertEquals(0, a.invalidCount);
        assertEquals(0, a.duplicateCount);
        KeyDictionary.ParseStats b = KeyDictionary.parseKeysTextStats("");
        assertTrue(b.keys.isEmpty());
        assertEquals(0, b.validCount + b.invalidCount + b.duplicateCount);
    }

    @Test
    public void parseKeysTextStatsResultUnmodifiable() {
        KeyDictionary.ParseStats stats = KeyDictionary.parseKeysTextStats("FFFFFFFFFFFF\n");
        try {
            stats.keys.add("000000000000");
            org.junit.Assert.fail("keys 應為不可修改");
        } catch (UnsupportedOperationException expected) {
        }
    }

    @Test
    public void parseMfd1k() {
        byte[] dump = new byte[1024];
        // sector 0 trailer = block 3 → offset 48；keyA at +0..5、keyB at +10..15
        put(dump, 48, "A0A1A2A3A4A5");
        put(dump, 58, "D3F7D3F7D3F7");
        // sector 1 trailer = block 7 → offset 112
        put(dump, 112, "FFFFFFFFFFFF");
        put(dump, 122, "000000000000");

        List<String> keys = KeyDictionary.parseMfd(dump);
        assertEquals(16 * 2, keys.size());     // 16 扇區 × (keyA + keyB)
        assertEquals("A0A1A2A3A4A5", keys.get(0));
        assertEquals("D3F7D3F7D3F7", keys.get(1));
        assertEquals("FFFFFFFFFFFF", keys.get(2));
        assertEquals("000000000000", keys.get(3));
        assertEquals(0, KeyDictionary.parseMfd(new byte[512]).size());   // 太小 → 空
        assertEquals(0, KeyDictionary.parseMfd(null).size());
    }

    @Test
    public void parseMfd4k() {
        byte[] dump = new byte[4096];
        // 4K：sector 0 trailer offset 48；sector 32 trailer = block 128+15=143 → offset 2288
        put(dump, 48, "111111111111");
        put(dump, 58, "222222222222");
        put(dump, 143 * 16, "333333333333");
        put(dump, 143 * 16 + 10, "444444444444");
        List<String> keys = KeyDictionary.parseMfd(dump);
        assertEquals(40 * 2, keys.size());
        assertTrue(keys.contains("333333333333"));
        assertTrue(keys.contains("444444444444"));
    }

    @Test
    public void sectorTrailerBlockLayout() {
        assertEquals(3, KeyDictionary.sectorTrailerBlock(0));
        assertEquals(7, KeyDictionary.sectorTrailerBlock(1));
        assertEquals(127, KeyDictionary.sectorTrailerBlock(31));
        assertEquals(143, KeyDictionary.sectorTrailerBlock(32));   // 4K 第一顆大扇區
        assertEquals(128 + 7 * 16 + 15, KeyDictionary.sectorTrailerBlock(39));
    }

    @Test
    public void autoKeyNameRule() {
        assertTrue(KeyDictionary.matchesAutoKeyName("a0b1c2d3.key.mfd", "A0B1C2D3"));
        assertTrue(KeyDictionary.matchesAutoKeyName("A0B1C2D3.key.mfd", "a0b1c2d3"));
        assertTrue(KeyDictionary.matchesAutoKeyName("a0b1c2d3.key.mfd", "a0b1c2d3"));
        assertFalse(KeyDictionary.matchesAutoKeyName("a0b1c2d4.key.mfd", "A0B1C2D3"));
        assertFalse(KeyDictionary.matchesAutoKeyName("a0b1c2d3.mfd", "A0B1C2D3"));
        assertFalse(KeyDictionary.matchesAutoKeyName("a0b1c2d3.key.mfd", null));
        assertFalse(KeyDictionary.matchesAutoKeyName(null, "A0B1C2D3"));
        assertFalse(KeyDictionary.matchesAutoKeyName("a0b1c2d3.key.mfd", ""));
    }

    @Test
    public void knownKeysResource() throws Exception {
        java.io.File f = new java.io.File("src/main/res/raw/keys_known.txt");
        assertTrue("找不到 keys_known.txt", f.isFile());
        String text = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8");
        List<String> keys = KeyDictionary.parseKeysText(text);
        assertTrue("常見金鑰應 >= 500 把，實際 " + keys.size(), keys.size() >= 500);
        assertEquals(keys.size(), new java.util.HashSet<>(keys).size());
        for (String k : keys) assertEquals("key 需為 12 碼 hex：" + k, 12, k.length());
        assertTrue(keys.contains("FFFFFFFFFFFF"));
        assertTrue(keys.contains("A0A1A2A3A4A5"));
    }

    private static void put(byte[] dst, int off, String hex) {
        for (int i = 0; i < hex.length() / 2; i++) {
            dst[off + i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
    }
}
