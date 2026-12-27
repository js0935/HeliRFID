package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** KeyTester 純邏輯部分（進度文字 / 舊字典表）單元測試；NFC I/O 需真卡 */
public class KeyTesterTest {

    @Test
    public void progressLineFormat() {
        assertEquals("sector 1/16 · 已試 12 把金鑰 · 找到 0",
                KeyTester.progressLine(1, 16, 12, 0));
        assertEquals("sector 16/16 · 已試 1200 把金鑰 · 找到 3",
                KeyTester.progressLine(16, 16, 1200, 3));
        assertEquals("sector 0/0 · 已試 0 把金鑰 · 找到 0",
                KeyTester.progressLine(0, 0, 0, 0));
        assertTrue(KeyTester.progressLine(2, 40, 5, 1).contains("2/40"));
    }

    @Test
    public void legacyDictionaryTableIntact() {
        // 舊版 KEY_ENTRIES 仍保留（160 組左右），且每把都是 12 碼 hex
        String[][] entries = KeyTester.getKeyEntries();
        assertTrue("KEY_ENTRIES 應 >= 100 組，實際 " + entries.length, entries.length >= 100);
        assertEquals(entries.length, KeyTester.getKeyCount());
        for (String[] e : entries) {
            assertEquals("key 需 12 碼 hex：" + e[0] + " = " + e[1], 12, e[1].length());
            assertTrue(e[1].matches("[0-9A-F]{12}"));
        }
        assertEquals("FFFFFFFFFFFF", KeyTester.getKeyByKeyName("工廠預設 (全 FF)"));
        assertEquals("FFFFFFFFFFFF", KeyTester.getKeyHexByIndex(0));
        assertTrue(KeyTester.getAllKeys().contains("FFFFFFFFFFFF"));
        assertEquals(6, KeyTester.getKeyByKeyIndex(0).length);
    }

    @Test
    public void legacyDictionaryEntriesHaveNames() {
        String[][] entries = KeyTester.getKeyEntries();
        for (int i = 0; i < entries.length; i++) {
            assertTrue("第 " + i + " 筆沒有名稱", entries[i][0] != null && !entries[i][0].isEmpty());
            assertEquals(entries[i][0], KeyTester.getKeyNameByIndex(i));
        }
        assertEquals(null, KeyTester.getKeyHexByIndex(-1));
        assertEquals(null, KeyTester.getKeyHexByIndex(99999));
        assertEquals(null, KeyTester.getKeyByKeyName("不存在的名字"));
    }
}
