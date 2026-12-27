/*
 * HeliRFID - 智慧門禁管理系統
 * 禾秝軟體開發團隊 / 代碼：洪俊士 / 版本：4.3.1
 */
package com.helirfid;

import java.util.ArrayList;
import java.util.List;

/**
 * 工具箱分類目錄（純資料，不依賴 Android）。
 *
 * 只收錄目前要顯示的工具（5 類、34 個）。原本 ToolsActivity 的 84 個按鈕中，
 * 已依指示移除 5 個舊分類（NDEF 與 QR 工具／標籤讀寫／金融卡與識別／任務自動化／NFC 生活工具）共 50 個入口；
 * 對應的 Activity 與 manifest 宣告都還在，只是不從工具箱進入。
 */
public final class ToolCatalog {

    private ToolCatalog() {}

    /** 一個工具（標籤 + 目標 Activity 類別名稱） */
    public static final class Entry {
        public final String label;
        public final String activityClass;

        public Entry(String label, String activityClass) {
            this.label = label;
            this.activityClass = activityClass;
        }
    }

    /** 一個分類（id / 名稱 / 說明 / 工具清單） */
    public static final class Category {
        public final String id;
        public final String name;
        public final String desc;
        public final List<Entry> entries = new ArrayList<>();

        public Category(String id, String name, String desc) {
            this.id = id;
            this.name = name;
            this.desc = desc;
        }

        void add(String label, String activityClass) {
            entries.add(new Entry(label, activityClass));
        }
    }

    private static List<Category> categories;

    public static synchronized List<Category> categories() {
        if (categories == null) categories = build();
        return categories;
    }

    /** 依 id 找分類（找不到回 null） */
    public static Category findById(String id) {
        if (id == null) return null;
        for (Category c : categories()) if (id.equals(c.id)) return c;
        return null;
    }

    /** 目前顯示的工具總數 */
    public static int totalEntries() {
        int n = 0;
        for (Category c : categories()) n += c.entries.size();
        return n;
    }

    private static List<Category> build() {
        List<Category> list = new ArrayList<>();

        // ── 讀取／辨識 ──
        Category read = new Category("read", "讀取／辨識", "卡片指紋、記憶體地圖、訊號強度、掃描模式、存取條件解碼");
        read.add("卡片指紋辨識", "CardFingerprintActivity");
        read.add("記憶體地圖視覺化", "MemoryMapActivity");
        read.add("訊號強度偵測", "SignalStrengthActivity");
        read.add("NFC 輪詢模式", "NfcPollerActivity");
        read.add("Reader Mode 快速掃描", "ReaderModeActivity");
        read.add("UID 掃描日誌", "ScanLogActivity");
        read.add("標籤歷史記錄", "TagHistoryActivity");
        read.add("存取條件解碼器", "AccessDecoderActivity");
        list.add(read);

        // ── Dump／分析 ──
        Category dump = new Category("dump", "Dump／分析", "Dump 編輯、ASCII 檢視、高亮、匯出、比對");
        dump.add("Dump 編輯器", "DumpEditorActivity");
        dump.add("Dump ASCII 檢視器", "DumpAsciiActivity");
        dump.add("Dump 色彩高亮檢視", "DumpHighlightActivity");
        dump.add("Dump 匯出 (.nfc/.txt/.bin/.hex)", "DumpExportActivity");
        dump.add("Dump 比對工具", "DiffToolActivity");
        list.add(dump);

        // ── 金鑰／認證 ──
        Category key = new Category("key", "金鑰／認證", "金鑰管理、恢復、驗證地圖、魔術卡、NTAG 安全、保險庫");
        key.add("金鑰檔案管理", "KeyManagementActivity");
        key.add("進階金鑰檔案", "AdvancedKeyManagerActivity");
        key.add("金鑰恢復工具", "KeyRecoveryActivity");
        key.add("驗證地圖", "AuthMapActivity");
        key.add("魔術卡偵測與配置", "MagicCardActivity");
        key.add("NTAG 密碼保護與鎖定", "NtagPasswordActivity");
        key.add("NTAG 簽章驗證", "NtagSignatureActivity");
        key.add("NTAG 原廠檢查", "OriginalityCheckActivity");
        key.add("標籤安全檢查", "TamperCheckActivity");
        key.add("NFC 保險庫", "NfcSafeActivity");
        key.add("應用程式封鎖器", "NfcAppBlockerActivity");
        list.add(key);

        // ── 模擬／HCE ──
        Category hce = new Category("hce", "模擬／HCE", "HCE 標籤模擬、NDEF 模擬、Relay 中繼、PC Companion");
        hce.add("HCE 標籤模擬", "HceActivity");
        hce.add("NDEF HCE 模擬", "HceNdefEmulationActivity");
        hce.add("NFC Relay 中繼工具", "NfcRelayActivity");
        hce.add("PC Companion LAN 遠端控制", "PcCompanionActivity");
        list.add(hce);

        // ── 除錯／進階 ──
        Category debug = new Category("debug", "除錯／進階", "NFC 流量監聽、APDU 控制台、Proxmark3 trace、日誌、背景監控、ACR122U");
        debug.add("NFC 流量監聽", "NfcMonitorActivity");
        debug.add("APDU 命令控制台", "ApduConsoleActivity");
        debug.add("Proxmark3 Trace 檢視器", "TraceViewerActivity");
        debug.add("應用程式日誌", "LogViewerActivity");
        debug.add("背景 NFC 監控", "NfcBackgroundMonitorActivity");
        debug.add("ACR122U 外接讀卡器", "Acr122uActivity");
        list.add(debug);
        return list;
    }
}
