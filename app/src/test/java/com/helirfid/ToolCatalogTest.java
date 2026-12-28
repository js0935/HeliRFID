package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 方向 T：工具箱目錄（5 類 28 項）與 App 內使用說明基本結構 */
public class ToolCatalogTest {

    private static File helpLayout() {
        String[] candidates = {
                "src/main/res/layout/activity_help.xml",
                "app/src/main/res/layout/activity_help.xml",
                "../app/src/main/res/layout/activity_help.xml"
        };
        for (String c : candidates) {
            File f = new File(c);
            if (f.isFile()) return f;
        }
        throw new AssertionError("找不到 activity_help.xml（工作目錄 " + new File(".").getAbsolutePath() + "）");
    }

    private static String read(File f) throws Exception {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    @Test
    public void catalogHasFiveCategoriesAnd28Entries() {
        List<ToolCatalog.Category> cats = ToolCatalog.categories();
        assertEquals(5, cats.size());
        assertEquals(6, cats.get(0).entries.size());
        assertEquals(5, cats.get(1).entries.size());
        assertEquals(9, cats.get(2).entries.size());
        assertEquals(3, cats.get(3).entries.size());
        assertEquals(5, cats.get(4).entries.size());
        assertEquals(28, ToolCatalog.totalEntries());

        assertEquals("讀取／辨識", cats.get(0).name);
        assertEquals("Dump／分析", cats.get(1).name);
        assertEquals("金鑰／認證", cats.get(2).name);
        assertEquals("模擬／HCE", cats.get(3).name);
        assertEquals("除錯／進階", cats.get(4).name);
    }

    @Test
    public void categoryDescriptionsReflectCurrentFeatures() {
        for (ToolCatalog.Category c : ToolCatalog.categories()) {
            assertNotNull(c.id);
            assertFalse(c.id.isEmpty());
            assertNotNull(c.name);
            assertFalse(c.name.isEmpty());
            assertNotNull(c.desc);
            assertFalse(c.desc.isEmpty());
        }
        assertTrue(ToolCatalog.findById("read").desc.contains("Reader Mode"));
        String dump = ToolCatalog.findById("dump").desc;
        assertTrue(dump.contains("Dump 編輯"));
        assertTrue(dump.contains("金鑰庫"));
        String key = ToolCatalog.findById("key").desc;
        assertTrue(key.contains("字典測試"));
        assertTrue(key.contains("金鑰庫"));
        assertTrue(key.contains("寫回卡片"));
        assertTrue(key.contains("nested"));
        String hce = ToolCatalog.findById("hce").desc;
        assertTrue(hce.contains("NDEF"));
        assertTrue(hce.contains("APDU"));
        assertTrue(hce.contains("0xD6"));
        String debug = ToolCatalog.findById("debug").desc;
        assertTrue(debug.contains("ACR122U"));
        assertTrue(debug.contains("Proxmark3"));
    }

    @Test
    public void entriesHaveUniqueNonEmptyLabelsAndActivities() {
        Set<String> labels = new HashSet<>();
        Set<String> activities = new HashSet<>();
        for (ToolCatalog.Category c : ToolCatalog.categories()) {
            for (ToolCatalog.Entry e : c.entries) {
                assertNotNull(e.label);
                assertFalse(e.label.isEmpty());
                assertNotNull(e.activityClass);
                assertFalse(e.activityClass.isEmpty());
                assertTrue("重複工具標籤：" + e.label, labels.add(e.label));
                assertTrue("重複 Activity：" + e.activityClass, activities.add(e.activityClass));
            }
        }
        assertEquals(28, labels.size());
        assertEquals(28, activities.size());
    }

    @Test
    public void findByIdHandlesUnknownAndNull() {
        assertNotNull(ToolCatalog.findById("key"));
        assertNull(ToolCatalog.findById("nope"));
        assertNull(ToolCatalog.findById(null));
    }

    @Test
    public void helpLayoutUsesDynamicVersionAndListsCatalogAndModules() throws Exception {
        String xml = read(helpLayout());

        // 版本字樣不可寫死，改由 HelpActivity 以 BuildConfig.VERSION_NAME 填入
        assertFalse("activity_help.xml 不可再寫死 v4.1.0", xml.contains("v4.1.0"));
        assertTrue(xml.contains("@+id/txtHelpTitle"));
        assertTrue(xml.contains("@+id/txtHelpFooter"));

        // 5 大類 28 項工具標籤全部列在說明中
        for (ToolCatalog.Category c : ToolCatalog.categories()) {
            for (ToolCatalog.Entry e : c.entries) {
                assertTrue("說明缺少工具箱項目：" + e.label, xml.contains(e.label));
            }
        }
        assertTrue(xml.contains("5 大類 28 項"));
        assertTrue(xml.contains("v4.4.0 起"));

        // 各主要章節／功能關鍵字
        String[] keywords = {
                "複製風險分析", "金鑰測試", "Memory Dump", "NFC 寫入", "進階標籤資訊",
                "keyA／keyB", "keyA 命中", "金鑰庫",
                "字典測試", "605", "83", "auto_keys", "快速模式", "取消字典測試",
                "KeyRecoveryActivity", "AuthMapActivity", "AdvancedKeyManagerActivity",
                "sector trailer", "WRITE TRAILER", "差異預覽", "寫前備份", "讀回驗證",
                "Dump 編輯器", "從金鑰庫載入", "存回金鑰庫", "DumpStore",
                "HCE 標籤模擬", "0xD6", "A0000002471001", "6D00", "D2760000850101",
                "chosen Nr", "parity 約 1/16", "無法模擬 MIFARE Classic UID", "EV1",
                "法律免責聲明",
                // 方向 AQ：十章完整說明（快速上手／金鑰恢復細節／hardnested 樣本格式／APDU 範本／快速排錯）
                "使用前須知與快速上手", "缺漏扇區", "候選字典", "建議下一步",
                "hardnested 樣本檔格式", "auth=nt:ntEnc:par", "A0000000031010",
                "A0000006472F0001", "F001020304050607", "免責", "快速排錯"
        };
        for (String k : keywords) {
            assertTrue("說明缺少關鍵字：" + k, xml.contains(k));
        }
    }
}
