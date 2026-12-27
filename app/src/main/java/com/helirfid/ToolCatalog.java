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
 * ToolsActivity 依這份目錄產生 8 個分類按鈕；ToolsCategoryActivity 依分類列出原本的
 * 各工具按鈕（標籤與目標 Activity 都與舊版 ToolsActivity 完全相同，只改導覽入口）。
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

    /** 全部工具數（分類收納前 ToolsActivity 的按鈕數） */
    public static int totalEntries() {
        int n = 0;
        for (Category c : categories()) n += c.entries.size();
        return n;
    }

    private static List<Category> build() {
        List<Category> list = new ArrayList<>();

        // ── 讀取／辨識 ──
        Category read = new Category("read", "讀取／辨識", "標籤資訊、驗證、指紋、記憶體地圖、掃描模式");
        read.add("BCC/SAK/ATQA 驗證", "VerifyActivity");
        read.add("卡片指紋辨識", "CardFingerprintActivity");
        read.add("記憶體地圖視覺化", "MemoryMapActivity");
        read.add("MIFARE Plus / DESFire Light 識別", "TagIdentifierActivity");
        read.add("標籤 Benchmark 效能測試", "TagBenchmarkActivity");
        read.add("訊號強度偵測", "SignalStrengthActivity");
        read.add("NFC 輪詢模式", "NfcPollerActivity");
        read.add("Reader Mode 快速掃描", "ReaderModeActivity");
        read.add("UID 掃描日誌", "ScanLogActivity");
        read.add("標籤歷史記錄", "TagHistoryActivity");
        read.add("存取條件解碼器", "AccessDecoderActivity");
        read.add("標籤盤點", "TagInventoryActivity");
        read.add("標籤寫入週期", "TagCyclesActivity");
        list.add(read);

        // ── 寫入／備份 ──
        Category write = new Category("write", "寫入／備份", "寫入、格式化、鎖定、複製、備份、dump / NDEF 編輯與比對");
        write.add("Bulk 大量寫入工具", "BulkWriterActivity");
        write.add("分區選取寫入", "SectorSelectActivity");
        write.add("廠商區塊寫入", "WriteBlock0Activity");
        write.add("格式化標籤", "FormatTagActivity");
        write.add("永久鎖定標籤", "TagLockActivity");
        write.add("標籤複製 (Tag Clone)", "TagCloneActivity");
        write.add("標籤備份與還原", "TagBackupActivity");
        write.add("跨標籤檔案封存", "TagArchiverActivity");
        write.add("Dump 編輯器", "DumpEditorActivity");
        write.add("Dump ASCII 檢視器", "DumpAsciiActivity");
        write.add("Dump 色彩高亮檢視", "DumpHighlightActivity");
        write.add("Dump 匯出 (.nfc/.txt/.bin/.hex)", "DumpExportActivity");
        write.add("Dump 比對工具", "DiffToolActivity");
        write.add("NDEF 編輯器", "NdefEditorActivity");
        write.add("NDEF 合規性檢查", "NdefValidatorActivity");
        list.add(write);

        // ── 金鑰／認證 ──
        Category key = new Category("key", "金鑰／認證", "金鑰管理、恢復、驗證地圖、魔術卡、NTAG 安全");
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

        // ── 卡型專區 ──
        Category card = new Category("card", "卡型專區", "DESFire / FeliCa / NFC-V / ICODE / EMV / ePassport / NTAG");
        card.add("DESFire NDEF 讀取", "DesfireActivity");
        card.add("FeliCa 讀取", "FelicaActivity");
        card.add("ISO 15693 (NFC-V)", "NfcVActivity");
        card.add("ICODE SLIX2 操作", "IcodeSlixActivity");
        card.add("EMV 信用卡讀取", "EmvCardActivity");
        card.add("ePassport ICAO 9303 讀取", "EPassportActivity");
        card.add("NTAG 讀寫器", "NtagActivity");
        card.add("NTAG 424 DNA (AES 加密)", "Ntag424Activity");
        card.add("NTAG 進階設定", "NtagConfigActivity");
        card.add("Apple VAS / Smart Tap 讀取", "VasReaderActivity");
        list.add(card);

        // ── NFC 工具／自動化 ──
        Category auto = new Category("auto", "NFC 工具／自動化", "任務自動化、設定檔、捷徑、Webhook、QR、背景監控");
        auto.add("NFC 任務自動化", "TaskAutomationActivity");
        auto.add("智慧設定檔 (Smart Profile)", "SmartProfileActivity");
        auto.add("條件式任務區塊", "ConditionalTaskActivity");
        auto.add("任務變數與函數", "TaskVariablesActivity");
        auto.add("檔案操作任務", "FileOperationsTaskActivity");
        auto.add("Tap to Launch 自動啟動", "TapToLaunchActivity");
        auto.add("NFC 桌面捷徑", "NfcShortcutActivity");
        auto.add("預設設定檔管理", "PresetProfileActivity");
        auto.add("報表匯出", "ReportExportActivity");
        auto.add("Webhook HTTP 請求", "NfcWebhookActivity");
        auto.add("背景 NFC 監控", "NfcBackgroundMonitorActivity");
        auto.add("QR Code / Barcode 掃描", "QrScannerActivity");
        auto.add("QR Code NDEF 顯示", "QrCodeDisplayActivity");
        auto.add("NFC ↔ QR 互轉", "Nfc2QrActivity");
        auto.add("NFC 鬧鐘設定", "NfcAlarmActivity");
        auto.add("NFC 打卡工時", "NfcTimeTrackerActivity");
        list.add(auto);

        // ── 除錯／進階 ──
        Category debug = new Category("debug", "除錯／進階", "NFC 流量監聽、Proxmark3 trace、日誌、APDU 控制台、ACR122U");
        debug.add("NFC 流量監聽", "NfcMonitorActivity");
        debug.add("Proxmark3 Trace 檢視器", "TraceViewerActivity");
        debug.add("應用程式日誌", "LogViewerActivity");
        debug.add("APDU 命令控制台", "ApduConsoleActivity");
        debug.add("ACR122U 外接讀卡器", "Acr122uActivity");
        list.add(debug);

        // ── 其他 ──
        Category misc = new Category("misc", "其他", "資料轉換、數值區塊、UID 產生、分享、TTS、手電筒等");
        misc.add("資料轉換器", "DataConverterActivity");
        misc.add("數值區塊編解碼器", "ValueCodecActivity");
        misc.add("數值區塊增減", "ValueBlockActivity");
        misc.add("UID 隨機產生器", "UidGeneratorActivity");
        misc.add("分享功能", "ShareActivity");
        misc.add("語音朗讀 TTS", "TtsActivity");
        misc.add("手電筒控制", "FlashlightActivity");
        misc.add("媒體播放控制", "MediaControlActivity");
        misc.add("輔助功能快速開關", "AccessibleActionsActivity");
        misc.add("習慣追蹤器", "HabitTrackerActivity");
        list.add(misc);
        return list;
    }
}
