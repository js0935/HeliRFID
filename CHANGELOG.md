# 變更日誌 (Changelog)

查看所有重要的專案變更。

本專案採用 [語義化版本](https://semver.org/lang/zh-TW/)。

**格式說明：**
- `✅ 新增` - 新功能
- `🔧 變更` - 對現有功能的變更
- `🐛 修復` - Bug 修復
- `❌ 移除` - 已移除的功能

---

## 📅 版本歷史

### [5.4.0] - 2026-12-28 - 讀卡號增強（NDEF / Ultralight）與 hardnested 樣本資料層

#### 新增

- **NDEF 解析（`NdefDecode`）**：掃到有 NDEF 的卡 → 讀出記錄並顯示：文字（語言碼＋內容，UTF-8／UTF-16）、網址（URI 前綴表還原）、電話／簡訊（`tel:`／`sms:`）、其他 TNF 顯示 hex；壞資料不丟例外
- **Ultralight / NTAG（`TagExtra`）**：卡型判斷（ATQA／SAK／`MifareUltralight.getType()`）、預估 page 數、讀取前 16 pages（每 page 4 bytes hex，讀失敗自動停）
- **讀卡號 UI**：`UidFragment` 結果區新增 NDEF 與 Ultralight 區塊；其他 tag（ISO-DEP 等）只顯示技術清單，不 crash；reader mode 移除 `SKIP_NDEF_CHECK` 讓 NDEF tech 可用
- **hardnested 離線樣本資料層（`HardnestedSample`）**：`uid/sector/block` ＋多筆 `auth=nt:ntEnc:par`（可附 `|note`）parse／serialize、欄位驗證（hex 長度、uid 4–8 bytes、筆數上限 512）、統計（樣本數／不同 nt／parity 1-0 分佈）；本版僅資料層，演算法下一階段
- **測試**：`NdefDecodeTest`（12）、`TagExtraTest`（7）、`HardnestedSampleTest`（14）→ 合計 109 tests

---

### [5.3.0] - 2026-12-28 - 寫卡前差異預覽與真機驗收清單

#### 新增

- **寫卡前差異預覽**：`WriteDiff`（純邏輯）比對「目前卡片內容（寫前讀回的備份 dump）」與 `WritePlan` 內要寫的 block → 變動清單（block 編號、舊 16 bytes、新 16 bytes）、不變數量、無法比較（null／長度不足）；trailer 若在計畫內也比
- **確認對話框顯示差異**：`KeyFragment` 按「寫回卡片」後先背景讀一次卡片內容（同時作為寫前備份，不重讀）→ 對話框顯示「會變動 N 個 block（不變 M 個）」＋最多 20 筆 `Bxx 舊hex → 新hex`；讀不到顯示「無法比較（讀不到卡片內容）」；有扇區讀不到會附註
- **真機驗收清單**：`docs/TESTING.md`（繁體中文，四個模組可勾選步驟、預期結果、已知限制、驗收回報格式）；README 測試章節與專案結構加上連結
- **測試**：`WriteDiffTest`（8）→ 合計 76 tests

---

### [5.2.0] - 2026-12-28 - 寫回卡片與安全機制

#### 新增

- **寫回卡片**：`WritePlan`（寫卡計畫：哪些 block、trailer 排除、驗證比對）＋ `CardWriter`（NFC I/O：逐扇區認證 → `writeBlock` → 讀回驗證，每 block 進度、可取消）
- **寫卡 UI**：`KeyFragment`「寫回卡片」按鈕：確認對話框（顯示 block 數）→ 寫前備份 → 寫入 → 驗證；錯誤碼 `NOT_CLASSIC`／`NO_UID`／`NO_OPS`／`AUTH_FAILED`／`WRITE_FAILED`／`VERIFY_MISMATCH`／`CANCELLED`
- **寫前備份**：`CardWriter.backup()` 讀回可讀扇區（含 trailer）→ `ProfileStore.saveBackup()`（`<uid>.backup.json`、`backup=true`＋`backupAt`）；`loadBackup`／`hasBackup`／`deleteBackup`；`list()`／`count()`／整庫 zip 排除備份檔
- **trailer 二次確認**：勾「含 sector trailer」後需再輸入卡片 UID 或 `WRITE TRAILER` 才能寫入
- **失敗自動還原**：`VERIFY_MISMATCH`／`WRITE_FAILED` 且備份存在 → 詢問「要用備份還原嗎？」→ 用備份 dump 再寫一次（trailer 設定沿用原計畫）
- **測試**：`WritePlanTest`（10）＋備份／還原計畫、`ProfileStoreTest` 備份槽 → 合計 68 tests

---

### [5.1.0] - 2026-12-28 - 卡片模擬擴充（多筆 NDEF / HCE 寫入 / 自訂 APDU）

#### 新增

- **多筆 NDEF 記錄**：`NdefItem` + `NdefCodec`（文字 TNF_WELL_KNOWN + RTD_TEXT 含語言碼、網址／電話／簡訊用 RTD_URI 前綴表）；`SimFragment` 可新增／刪除／上下調整順序，存 SharedPreferences（`sim_items`）
- **HCE 外部寫入**：`HceNdefService` 處理 `0xD6` UPDATE BINARY，把寫入的 NDEF 解析回記錄清單並存回（`sim_written_at` 記錄時間，SimFragment 顯示「已被外部寫入」）
- **自訂 AID / APDU 腳本**：`ApduScript`（每行 `前綴hex=回應hex`，最長前綴優先、未命中回 `6D00`）＋ `HceApduService`（`apduservice_custom.xml`，預設 AID `A0000002471001`）；SimFragment 可儲存 AID 與腳本，並嘗試 `CardEmulation.registerAidsForService()` 動態註冊
- **測試**：`NdefCodecTest`（10）、`ApduScriptTest`（7）→ 合計 55 tests

#### 修正

- 文字 NDEF payload 多寫了一個語言長度 byte（status byte 已含語言長度）
- `NdefCodec.decodeMessage` 把第二筆記錄誤判為結束（移除錯誤的 MB 檢查）
- `prefToItems` 未略過空值行（`123\t` 會被當成記錄）
- `ApduScript` 無法解析空回應（`00A4=`）

---

### [5.0.0] - 2026-12-28 - v5 大改版（只做三件事）

#### 新增

- **只留三個模組**：讀卡號 / 金鑰 / 卡片模擬（其餘 50+ 功能移除，舊版在 master）
- **讀卡號**：UID hex／反轉／8 碼／10 碼十進位／Wiegand 26／Wiegand 34、ATQA／SAK、技術清單、記憶體大小
- **金鑰**：80+ 內建字典（可載入 MCT `.keys` / M1T `.mfd`）、逐扇區 key A/B 測試、讀扇區進 dump
- **Crapto1 移植**：Crypto1 LFSR（create / crypto1Word / getLfsr / prngSuccessor / rollback / `lfsrRecovery32` / `lfsrRecovery64` / `lfsrPrefixKs` / `lfsrCommonPrefix`）
- **NestedAttack**：已知金鑰推其他扇區；候選分批 24 把驗證、可取消、進度回報、金鑰快取
- **DarksideAttack**：mfcuk 風格（nonce 收集 → chosen Nr / NACK → common prefix → 候選驗證）；Android 拿不到 NACK 時回 `RAW_UNSUPPORTED`
- **DarksideSample + attackOffline**：離線樣本（uid/sector/block/nt/nr/ar/ks/par/note/source）parse / serialize / 驗證，離線跑還原
- **金鑰庫**：`CardProfile` + `ProfileStore`（`filesDir/profiles/<uid>.json`）、`MiniJson`、金鑰庫 UI（列表／載入／長按刪除）
- **整庫匯出／匯入**：`ProfileArchive` zip（`<uid>.json` + `<uid>.mfd`），同名覆蓋、壞檔略過、防 zip-slip
- **Dump 檢視／編輯**：`DumpView`（block hex/ascii、value block、sector trailer keyA/access bits C1C2C3/GPB/keyB、權限文字）
- **卡片模擬**：HCE NDEF Type 4（AID `D2760000850101`）文字／網址／電話／簡訊
- **單元測試**：Crapto1Test / DarksideAttackTest / ProfileStoreTest / ProfileArchiveTest / DumpViewTest（38 tests）

#### 變更

- Gradle 8.9 / AGP 8.7.3 / compileSdk 35 / minSdk 23 / Java 17
- Release 簽章讀 `keystore.properties`（不進版本控制），沒有就 fallback debug 簽章
- `.gradle/` 從版本控制移除

#### 已知限制

- Android NFC 無法控制 parity/CRC → nested 的加密 auth 指令只有約 1/16 成功率（失敗回 `RAW_UNSUPPORTED`）
- Android 無法送 chosen Nr / 讀 4-bit NACK → darkside 通常無法在機上完成（改用離線樣本重播）
- Android HCE 無法模擬 MIFARE Classic UID（需 PN532 / ACR122U）
- EV1 卡（PRNG 已修正）不適用 nested / darkside（需 hardnested）

---

### [4.3.1] - 2026-06-21 - HCE 標籤模擬修復版

#### ✅ 新增

- HCE NDEF 模擬 (HceNdefEmulationActivity) - 支援文字/網址/電話/簡訊四種 NDEF 內容模擬
- HCE NDEF 資料修復 - 自動還原上次儲存的 NDEF 資料，支援多種 NDEF Record 類型辨識
- FC/CC 檔案模擬 - 完整實作 NDEF Type 4 Tag 的 CC (Capability Container) 與 FCI (File Control Information) 回應
- 掃描 NFC 標籤儲存為模擬設定檔 - 支援儲存多筆設定檔 (上限 10 筆)，可選取刪除
- 多筆設定檔儲存 - 索引鍵值對格式 (profile_0_id, profile_0_name 等)，完全避免逗號/分隔符衝突
- NFC 背景監控 (NfcBackgroundMonitorActivity + NfcBackgroundService) - Foreground Service 持續監控 + CSV 日誌
- 桌面小工具 (NfcWidgetProvider) - AppWidgetProvider NFC 快速小工具
- TaskExecutor 擴充 200→280 - 80 個新動作常數
- PlaceholderEngine 佔位符系統 - 支援 %TIME%/%DATE%/%UID%/%COUNT%/%RND%/%UUID%/%BATTERY%/%WEEKDAY%/%NL% 等
- TTS 語音朗讀 (TtsActivity) - 客製文字語音朗讀，支援 NFC 觸發
- 手電筒控制 (FlashlightActivity) - NFC 掃描觸發開關
- 媒體控制 (MediaControlActivity) - NFC 播放/暫停/上下一首
- NFC 保險庫 (NfcSafeActivity) - 以 NFC 感應寫入/讀取加密金鑰值
- 標籤盤點 (TagInventoryActivity) - 掃描次數統計與重置
- 標籤週期計數器 (TagCyclesActivity) - 每 UID 寫入次數記錄
- NFC Webhook (NfcWebhookActivity) - 感應標籤發送 HTTP GET/POST
- NFC 鬧鐘 (NfcAlarmActivity) - NFC 觸發設定單次/工作日鬧鐘
- NFC 打卡工時 (NfcTimeTrackerActivity) - 上班/下班打卡 + 工時報表
- NFC2QR (Nfc2QrActivity) - NFC 轉 QR Code / QR 掃描寫入標籤
- 輔助使用快速切換 (AccessibleActionsActivity) - 色彩反轉/高對比/閱讀模式/減少動畫/深色模式
- App 封鎖 (NfcAppBlockerActivity) - NFC 感應封鎖/解除封鎖/關閉 App
- 預設設定檔管理 (PresetProfileActivity) - 儲存/載入/刪除/列出 JSON 任務設定檔
- 報告匯出 (ReportExportActivity) - CSV 匯入/匯出/工時報告
- ICODE SLIX 操作 (IcodeSlixActivity) - 讀取/寫入 AFI、讀取 DSFID、鎖定 AFI (ISO 15693)
- 原廠簽章檢查 (OriginalityCheckActivity) - NTAG ECC 簽章讀取 + MIFARE 晶片辨識
- 工具箱重新分類 - 9 大類 (NDEF/QR/標籤讀寫/安全/金融/分析/自動化/模擬/監控/生活工具)
- 批次寫入強化 (BatchWriterActivity) - CSV 匯出 + PlaceholderEngine 佔位符解析

#### 🐛 修復

- **掃描真卡修復**：`BaseNfcActivity.useReaderMode` 預設改回 `false`，全面使用 Foreground Dispatch 取代 Reader Mode（Reader Mode 在全域範圍無法使用，導致部分 Activity 無法掃描實體卡片）
- **HCE FCI 回應修復**：`HceSimulationService.buildFci()` 在 SELECT AID 指令的 P2=0x0C 時正確回傳完整 FCI (6F/84/A5/06/5F55)，符合 ISO 7816-4 標準
- **READ BINARY 狀態碼修正**：修正三種邊界情況 — offset 大於檔案長度回傳 `6B00`、offset 等於檔案長度回傳 `6282`、讀取資料不足回傳 `6282`
- **NDEF 訊息快取修復**：`saveNdefMessage()` 改為實際寫入 SharedPreferences，`onCreate()` 載入快取，確保重新啟動後自動還原
- **儲存卡片修復**：`techTypes` 改用空格分隔修正，`loadProfiles()` 後呼叫 `refreshList()` 正確更新 UI
- **跳回工具箱崩潰修復**：補上 `VIBRATE` 權限宣告，`vibrate()` 包 try-catch 處理 `SecurityException`
- **ListView 在 ScrollView 內 Bug 修復**：ListView 移出 ScrollView 至頂層 LinearLayout，修正 ListView 永遠只顯示 1 筆的問題
- **多筆設定檔永久儲存修復**：從逗號分隔改為索引鍵值對格式 (profile_0_id, profile_0_name 等各欄位獨立儲存)，完全避免逗號/分隔符衝突
- **清除所有卡片改為選取刪除**：移除 btnHceClear 改為 btnHceDelete「刪除選取卡片」，單擊清單選取後啟用刪除按鈕

#### 🔧 變更

- `BaseNfcActivity.useReaderMode` 預設值從 `true` 改回 `false`，Foreground Dispatch 為預設 NFC 分派模式
- 新增 `enableNfcDispatch()` / `disableNfcDispatch()` 統一處理兩種 NFC 分派模式的啟用/停用
- profile 儲存上限為 10 筆，超過時自動刪除最舊
- HCE 佈局簡化：移除 ScrollView，所有元件直接在頂層 LinearLayout 排版，ListView 使用 layout_weight=1
- `HceCardProfile` 所有欄位標為 `final`（不可變物件）
- 版本號：versionCode 12, versionName "4.3.1"

#### ✨ 優化

- **HceActivity**：刪除未用 `currentTag`；`deleteSelectedCard()` 獨立方法；`indexOf()` 取代手動迴圈；`loadActiveSimState()` early return 減少巢狀；`saveProfileList()` 用 `String[]` suffixes 取代 7 行重複 `remove()`；移除除錯 Toast
- **HceSimulationService**：`matchApdu()` / `getStatusWord()` / `buildNdefTextRecord()` 標為 `static`；`hexToBytes()` 委託 `Converter.hexToBytes()`；`onStartCommand()` 合併 null 檢查；移除未使用匯入與 `loadCustomNdef()` dead code
- **BaseNfcActivity**：`vibrate()` early return 減少巢狀；三元運算子簡化 `onResume()` / `onPause()` / `enableNfcDispatch()` / `disableNfcDispatch()`

### [4.3.0] - 2026-06-21 - EMV & Advanced NTAG Edition

#### ✅ 新增 5 項功能

- ✅ EMV 信用卡讀取 (EmvCardActivity) - 讀取感應式信用卡公開資訊：PAN、AID、到期日、持卡人姓名，支援 Visa/Mastercard/Amex/JCB/Discover/UnionPay
- ✅ NTAG 進階工具 (NtagActivity 重構) - 新增：計數器讀取 (READ_CNT)、計數器遞增 (INCR_CNT)、PWD 驗證 (PWD_AUTH)、ECC 簽名讀取 (READ_SIG)、Lock Bits 顯示、頁面寫入、格式化
- ✅ 廠商區塊寫入 (WriteBlock0Activity) - 輸入 UID/SAK/ATQA 建構 Block 0，支援寫入特殊 MIFARE Classic 卡片
- ✅ NFC 流量監聽器 (NfcMonitorActivity) - 持續監控 NFC 卡片，記錄 UID/ATQA/SAK/技術/GetVersion 等詳細資訊，支援匯出
- ✅ 卡片指紋辨識 (CardFingerprintActivity) - 比對 MIFARE Classic dump 與內建 M1T 指紋模板（Oyster/RATP/SKGT），逐磁區顯示匹配率

#### 🔧 變更

- ToolsActivity 新增 4 個導航按鈕（EMV 信用卡、廠商區塊寫入、NFC 流量監聽、卡片指紋辨識）
- 版本號：versionCode 11, versionName "4.3.0"
- 建立 BaseNfcActivity 基底類別，18 個 Activity 改為繼承 BaseNfcActivity，全面保護 NFC 前台調度
- 專案規模：60 Java 檔案, 41 Activities, 34 工具箱按鈕
- README.md / CHANGELOG.md 更新

### [4.2.0] - 2026-06-21 - Complete Toolkit Edition (完整工具包版)

#### ✅ 新增 8 項功能

- ✅ 存取條件解碼器 (AccessDecoderActivity) - 載入 Dump 檔案自動解碼所有 Sector 的存取條件，顯示 C1/C2/C3 權限表格
- ✅ Dump ASCII 檢視器 (DumpAsciiActivity) - HEX + ASCII 對照顯示，支援 .mfd/.bin 檔案
- ✅ Dump 色彩高亮檢視 (DumpHighlightActivity) - 依區塊類型著色：製造商=金、資料=綠、Trailer=紅
- ✅ 數值區塊編解碼器 (ValueCodecActivity) - 整數 ↔ Value Block 編解碼，含預設值按鈕
- ✅ NTAG 讀寫器 (NtagActivity) - 讀取 NTAG 21x / Ultralight 資訊、GetVersion、頁面資料
- ✅ 標籤格式化工具 (TagFormatActivity) - 將 MIFARE Classic 恢復出廠狀態（重置金鑰 + 存取條件）
- ✅ 驗證地圖 (AuthMapActivity) - 以 10 組常見金鑰測試所有 Sector 的可存取性
- ✅ NFC 輪詢模式 (NfcPollerActivity) - 持續偵測標籤，記錄時間/UID/技術類型

#### 🔧 變更
- 版本號提升至 4.2.0 (versionCode 10)
- ToolsActivity 按鈕從 22 個擴充至 30 個
- AndroidManifest.xml 註冊 35 個 Activity
- 專案 Java 檔案從 48 個增加至 56 個

---

### [4.1.0] - 2026-06-21 - Professional Toolbox Edition (工具箱專業版)

#### ✅ 新增 (Added)

**15 項 Batch-2 工具箱功能**
- ✅ 魔術卡偵測與配置 (MagicCardActivity) - Gen1~4 偵測、UID 寫入
- ✅ Dump 編輯器 (DumpEditorActivity) - Hex 編輯、BIN/MFD/EML 匯入匯出
- ✅ UID 隨機產生器 (UidGeneratorActivity) - 4/7/10 byte UID + BCC
- ✅ 分享功能 (ShareActivity) - Dump/金鑰/日誌分享 via FileProvider
- ✅ ISO 15693 NFC-V (NfcVActivity) - 系統資訊、區塊讀取
- ✅ 資料轉換器 (DataConverterActivity) - Hex ↔ ASCII ↔ Binary
- ✅ UID 掃描日誌 (ScanLogActivity) - 持久化記錄、匯出
- ✅ 數值區塊增減 (ValueBlockActivity) - Increment/Decrement/Read/Write
- ✅ 進階金鑰檔案 (AdvancedKeyManagerActivity) - 16/40 金鑰模板
- ✅ BCC/SAK/ATQA 驗證 (VerifyActivity) - 手動 + NFC 掃描驗證
- ✅ HCE 標籤模擬 (HceActivity) - 可設定 UID/資料
- ✅ DESFire NDEF 讀取 (DesfireActivity) - GetVersion/GetApplications/NDEF
- ✅ FeliCa 讀取 (FelicaActivity) - IDm/PMm 顯示、Polling
- ✅ 分區選取寫入 (SectorSelectActivity) - Sector 勾選讀寫
- ✅ APDU 命令控制台 (ApduConsoleActivity) - 原始 APDU 發送

**ACR122U 外接讀卡器支援**
- ✅ Acr122uManager - USB CCID 原生協定實作
- ✅ Acr122uActivity - 完整 UI（連接/UID/讀寫/Dump/格式化）
- ✅ USB 裝置過濾器 (device_filter.xml)

**M1T 工具分析整合**
- ✅ MFD 檔案格式支援（原始二進位 dump，相容 libnfc/mfcuk/mfoc）
- ✅ UID 前綴自動金鑰查詢 (KeyManager.findKeysByUid)
- ✅ Proxmark3 Trace 檢視器 (TraceViewerActivity) - 顏色區分 Reader/Tag/CRC
- ✅ 金鑰恢復工具 (KeyRecoveryActivity) - 字典+金鑰檔案+??暴力破解

**增強功能**
- ✅ DumpStore 重構（setDumpData/getDumpData/dumpToBytes）
- ✅ 金鑰管理器新增 findKeysByUid/getUidPrefixFiles
- ✅ 內建 30 組常用 MIFARE 金鑰字典
- ✅ ?? 部分暴力破解模式（最多 2 未知 byte）
- ✅ Dump 編輯器檔案選擇器支援 (BIN/MFD/EML)
- ✅ 詳細使用說明 (HelpActivity 全面更新 21 項工具說明)

#### 🔧 變更 (Changed)
- 版本號提升至 4.1.0
- ToolsActivity 按鈕從 3 個擴充至 22 個
- AndroidManifest.xml 註冊 27 個 Activity
- 專案 Java 檔案從 15 個增加至 48 個

---

### [4.0.1] - 2025-03-14 - Complete Edition (完整版)

#### ✅ 新增 (Added)

**歷史功能整合**
- ✅ 還原並整合 CloneAnalyzer 複製風險分析功能（原 v2.0.0 功能）
  - CloneAnalyzer.java - 複製卡風險偵測
  - 偵測 UID 模式並評估複製風險等級
  - 回報風險類型和防護建議
- ✅ 還原並整合 KeyTester 金鑰測試功能（原 v3.0.0 功能）
  - KeyTester.java - Mifare Classic 金鑰測試
  - 測試 5 種常見金鑰：工廠預設、Madroid、NXP、Uncommon、Public
  - 即時顯示測試成功的金鑰資訊和區塊存取權限
- ✅ 還原手動 UID 輸入功能（原 v1.0.0 功能）
  - EditText 手動輸入欄位和轉換按鈕
  - 支援多種 UID 格式輸入
- ✅ 還原清除歷史記錄 Toast 提示（原 v1.1.0 功能）
  - 清除記錄後顯示確認訊息
- ✅ 還原 100 筆歷史記錄限制邏輯（原 v1.0.0 功能）
  - HistoryManager 自動維護記錄數量上限

**使用者介面**
- ✅ 複製風險分析區塊
  - 顯示風險等級、風險類型、防護建議
  - "分析複製風險" 按鈕
- ✅ 金鑰測試區塊
  - 顯示測試成功的金鑰
  - "測試金鑰" 按鈕
  - 自動關聯當前掃描的標籤

#### 🐛 修復 (Fixed)

- 🔧 修復啟動畫面版本號顯示
  - 從 "v3.0" 更新為 "v4.0.1"
- 🔧 修復啟動畫面標題顯示
  - 從 "HeliRFID Ultimate" 更新為 "HeliRFID 專業版"
- 🔧 修復 CSV 匯出功能
  - 支援 Android 10+ (API 29+) 使用 MediaStore API
  - 保留舊的檔案寫入方法以支援 Android 9 以下
  - 改進資源管理，使用 try-with-resources 確保正確關閉資源
  - 新增異常處理和堆疊追蹤輸出

#### 🔧 技術改進

- MainActivity.java 完整功能整合
  - 新增 txtAnalysis、txtKeyTest 視圖
  - 新增 btnAnalyze、btnTestKeys 事件處理
  - 整合 CloneAnalyzer 和 KeyTester 到主流程
- activity_main.xml 佈局更新
  - 新增複製風險分析 CardView 區塊
  - 新增金鑰測試 CardView 區塊
  - 新增手動輸入 EditText 和轉換按鈕

#### 🔧 技術實作

- 實現 `exportWithMediaStore()` 方法
  - 使用 ContentResolver 和 MediaStore API
  - 支援 `MediaStore.Downloads.RELATIVE_PATH` 和 `DISPLAY_NAME` 設置
  - 支援 MIME 類型設置為 `text/csv`
- 實現 `exportLegacy()` 方法
  - 使用傳統的 File IO
  - 相容 Android 9 以下版本
- 根據 `Build.VERSION.SDK_INT` 自動選擇適當的匯出方法

#### 📦 版本特點

**v4.0.1 Complete Edition (完整版)** 整合了所有歷代版本功能：
- ✅ v1.0.0: 手動輸入、10 位數卡號、歷史記錄
- ✅ v1.1.0: 100 筆限制、清除記錄 Toast、自動補零
- ✅ v2.0.0: Wiegand26/34、CloneAnalyzer、CSV 匯出、多種卡片格式
- ✅ v3.0.0: KeyTester 五種常見金鑰測試
- ✅ v4.0.0: Memory Dump 可視化、Android 14 支援
- ✅ v4.0.1: 版本顯示修復、CSV 匯出 Android 10+ 支援

#### 📦 依賴

- Android 10+ (API 29): MediaStore API
- Android 9 以下 (API 28-): 傳統 External Storage API

---

### [4.0.0] - 2025-03-14 - 專業版發布

#### ✅ 新增 (Added)

**核心功能**
- ✅ Memory Dump 可視化
  - RecyclerView 表格顯示記憶體傾印數據
  - DumpAdapter.java - RecyclerView 表格適配器
  - DumpItem.java - 扇區/區塊/資料/描述資料模型
- ✅ 專業版品牌
  - "HeliRFID 專業版" 標示和品牌識別
  - activity_memory_dump.xml - Memory Dump 專用 Activity 佈局
  - dump_item.xml - RecyclerView 單一項目卡片佈局

**技術實作**
- ✅ RecyclerView 依賴
  - 添加 androidx.recyclerview:recyclerview:1.3.2
- ✅ MemoryDumpActivity
  - 專業的記憶體傾印檢視介面
- ✅ 區塊化資訊顯示
  - 扇區、區塊、資料、描述四欄位

**使用者介面**
- ✅ 專業版標題
  - activity_main.xml 更新為 "HeliRFID 專業版"
- ✅ 表格化資訊呈現
  - 清晰的表格顯示記憶體內容
- ✅ 精美卡片設計
  - dump_item 優美卡片佈局
- ✅ 專業版品牌
  - AndroidManifest.xml 應用程式標籤更新

#### 🔧 變更 (Changed)

**套件重構**
- 套件名稱重構：`com.helirfid.ultimate` → `com.helirfid`
- 所有 Java 檔案套件名更新至 com.helirfid
- 移除 Ultimate 版本專用功能模組

**程式碼簡化**
- 專注於核心 NFC 讀取功能體驗
- 移除不必要的分析功能

**版本資訊**
- 版本號更新：versionCode 7，versionName "4.0.0"
- AndroidManifest.xml 更新應用程式標籤為 "HeliRFID 專業版"
- build.gradle 更新版本和新增 RecyclerView 依賴

**使用者介面**
- MainActivity 標題更新為專業版
- 啟動畫面更新為專業版品牌識別
- 統一品牌配色和設計語言

#### ❌ 移除 (Removed)

- ❌ CloneAnalyzer.java - 複製風險分析模組
- ❌ DumpReader.java - 舊版記憶體傾印功能（替換為 DumpAdapter/DumpItem）
- ❌ KeyTester.java - 金鑰測試功能
- ❌ com.helirfid.ultimate 套件 - Ultimate 版本套件結構

#### ✨ 優化 (Optimized)

- 簡化功能列表，專注於核心 NFC 讀取體驗
- 優化 Memory Dump 介面設計，使用 RecyclerView 提升效能
- 專業版 UI/UX 統一設計
- 清晰的表格化資訊呈現

#### 📦 依賴

- compileSdk: 34 (Android 14)
- targetSdk: 34 (Android 14)
- 增加：androidx.recyclerview:recyclerview:1.3.2

---

### [3.0.0] - 2025-03-14 - Ultimate Edition

#### ✅ 新增 (Added)

**核心功能**
- ✅ Memory Dump 功能
  - 讀取 Mifare Classic 卡片的記憶體區塊
- ✅ 增強型金鑰測試
  - 測試 5 個常見金鑰集
  - 工廠預設、Madroid、NXP、Uncommon、Public
- ✅ 金鑰測試結果顯示
  - 即時顯示測試成功的金鑰資訊
- ✅ 匯出 CSV 按鈕功能
  - 將歷史記錄匯出為 CSV 檔案

**程式碼模組**
- ✅ DumpReader.java - Mifare Classic 記憶體傾印功能
- ✅ KeyTester.java (增強版) - 5 個金鑰集測試功能

#### 🔧 變更 (Changed)

**技術改進**
- MainActivity 和 SplashActivity 從 AppCompatActivity 改為 Activity
- 版本號更新：versionCode 3，versionName "3.0"
- 應用程式標籤更新為 "HeliRFID Ultimate v3"
- 整合 DumpReader 和 KeyTester 到 MainActivity
- 新增 Memory Dump 按鈕功能
- 新增 txtKey 視圖用於顯示測試結果
- 更新啟動畫面為 v3.0 版本品牌識別

**使用者介面**
- 新增金鑰測試結果顯示欄位
- 新增 Memory Dump 和匯出按鈕佈局
- 更新 splash.xml 顯示 "HeliRFID Ultimate v3.0"
- 按鈕群組優化（Dump、Clear、Export）

**金鑰測試功能**
- 測試工廠預設金鑰：`FF FF FF FF FF FF`
- 測試 Madroid 金鑰：`A0 A1 A2 A3 A4 A5`
- 測試 NXP 金鑰：`D3 F7 D3 F7 D3 F7`
- 測試 Uncommon 金鑰：`4D 3A 99 CB 34 0B`
- 測試 Public 金鑰：`1A 98 2C 7E 45 9A`

#### 🐛 修復 (Fixed)

- 修正 MainActivity 中 TextView ID 對應問題
- 修正呼叫 Converter 和 CardAnalyzer 的方法名稱

#### 📦 依賴

- targetSdk 更新至 34 (Android 14)
- compileSdk 更新至 34

---

### [2.0.0] - 2025-03-14 - Ultimate Edition

#### ✅ 新增 (Added)

**核心功能**
- ✅ NFC 卡片自動讀取
- ✅ UID 雙重轉換格式（HEX / 10碼 / 8碼）
- ✅ Wiegand 通訊協定轉換（Wiegand26）
- ✅ 卡片類型識別
  - MIFARE Classic / Ultralight / ISO 14443-4
- ✅ 複製風險分析（Clone Analyzer）
- ✅ 50+ 種門禁設備演算法框架

**使用者介面**
- ✅ Material3 設計風格
- ✅ MaterialCardView 卡片佈局
- ✅ Scrollable 介面支援長內容
- ✅ 深藍色主題配色 (#1A237E)
- ✅ 升級版 HR Logo（Vector Drawable）
- ✅ 深色模式支援（自動）

**技術實作**
- ✅ 完整包名重構：`com.helirfid.ultimate`
- ✅ Android X 相容性完整支援
- ✅ Min SDK 23 (Android 6.0)
- ✅ Target SDK 34 (Android 14)
- ✅ Theme.Material3.DayNight.NoActionBar

**程式碼模組**
- ✅ NFCReader.java - NFC UID 讀取
- ✅ Wiegand.java - Wiegand26/34 通訊協定轉換
- ✅ CloneAnalyzer.java - 複製風險偵測
- ✅ CardAnalyzer.java - 卡片類型識別
- ✅ CsvExporter.java - CSV 匯出功能

**專案結構**
- ✅ 完整的 README 說明文檔
- ✅ 貢獻指南 (CONTRIBUTING.md)
- ✅ 變更日誌 (CHANGELOG.md)
- ✅ 開發者指南 (DEVELOPMENT.md)
- ✅ MIT 授權檔案

#### 🔧 變更 (Changed)

**套件重構**
- 從 com.helirfid.app 重構為 com.helirfid.ultimate
- 所有 Java 檔案套件名更新

**依賴更新**
- Material Design：更新至 1.11.0
- compileSdk：更新至 34
- targetSdk：更新至 34

#### ✨ 優化

- 改進 UI 回應速度
- 優化 NFC 讀取穩定性
- 改進錯誤處理

---

### [1.1.0] - 2025-03-14

#### ✅ 新增 (Added)

**功能增強**
- ✅ 卡號自動補滿 10 碼
  - 不足時在前面補零
- ✅ 清除歷史紀錄按鈕
- ✅ 清除歷史記錄後 Toast 提示
- ✅ HistoryManager 清除方法

**使用者介面改進**
- ✅ Material Design 風格優化
- ✅ 美化主畫面佈局
- ✅ 藍色標題文字 (#1565C0)
- ✅ 灰色副標題文字 (#666)
- ✅ 淺灰色背景 (#F5F5F5)
- ✅ 結果顯示區白色背景卡片
- ✅ 結果卡片陰影效果 (elevation="3dp")
- ✅ 清除歷史紀錄按鈕紅色配色 (#E53935)
- ✅ 按鈕文字更改：「轉換」→「轉換卡號」
- ✅ 更好的間距和排版

#### 🔧 變更 (Changed)

**轉換邏輯**
- 卡號現在始終為固定 10 碼（之前可能少於 10 碼）
- 使用前面補零的方式確保固定長度

**使用者介面**
- 按鈕寬度從 `wrap_content` 改為 `match_parent`
- 增加按鈕間距和內邊距
- 歷史紀錄標題改為「歷史紀錄」

#### ✨ 優化

- 改進 UID 轉換算法（補零邏輯）
- HistoryManager 新增 `clear()` 方法
- MainActivity 新增清除按鈕處理邏輯

---

### [1.0.0] - 2025-03-14

#### ✅ 新增 (Added)

初次正式發布 v1.0.0

**核心功能**
- ✅ NFC 卡片自動讀取
- ✅ UID 原始值顯示（16 進制格式）
- ✅ UID 轉門禁卡號功能（後 10 碼）
- ✅ 手動輸入 UID 轉換功能
- ✅ 卡號歷史記錄管理（最多 100 筆）

**使用者介面**
- ✅ 啟動動畫畫面（2 秒延遲）
- ✅ 主畫面佈局 (LinearLayout)
- ✅ 品牌標示顯示："HeliRFID" 和 "禾秝軟體開發團隊"
- ✅ 掃描結果顯示區域
- ✅ 手動輸入欄位
- ✅ 卡號歷史列表

**圖示與設計**
- ✅ HR 品牌圖示（Vector Drawable）
- ✅ 藍色背景設計 (#1565C0)
- ✅ 適配圖示 (Adaptive Icon) 支援
- ✅ 啟動圖示

**技術實作**
- ✅ Android NFC API 整合
- ✅ SharedPreferences 歷史記錄儲存
- ✅ BigInteger 大數運算支援
- ✅ Android X 相容性
- ✅ Min SDK 24 (Android 7.0)
- ✅ Target SDK 33 (Android 13)

**專案結構**
- ✅ Gradle 構建系統
- ✅ 模組化程式碼架構
- ✅ 完整的 README 說明文檔
- ✅ .gitignore 配置
- ✅ MIT 授權檔案
- ✅ 貢獻指南 (CONTRIBUTING.md)
- ✅ 變更日誌 (CHANGELOG.md)

#### 📦 依賴

- androidx.appcompat:appcompat:1.6.1

#### 🐛 修復 (Fixed)

- 修正 Android 12+ 適配問題
  - 添加 `android:exported` 屬性

---

## 📋 版本說明

### 版本編號格式

遵循語義化版本：`MAJOR.MINOR.PATCH`

- **MAJOR**：不相容的 API 變更
- **MINOR**：向下相容的功能性新增
- **PATCH**：向下相容的問題修正

### 變更類型

- **✅ 新增**: 新功能
- **🔧 變更**: 對現有功能的變更
- **🐛 修復**: Bug 修復
- **❌ 移除**: 已移除的功能
- **✨ 優化**: 改進或優化

---

## 🗓 未發布版本

### 計劃中 (Planned)

#### 功能增強
- [ ] 支援更多 NFC 卡片類型（MIFARE Classic 等）
- [ ] 卡號複製到剪貼板
- [ ] 歷史記錄匯出/匯入功能
- [ ] 卡號搜尋功能
- [ ] 卡片分類/標籤管理
- [ ] 卡號備註功能

#### 改進
- [ ] 深色模式支援
- [ ] 多語言支援（繁體中文、簡體中文、英文）
- [ ] 掃描速度優化
- [ ] 錯誤處理改善
- [ ] 使用者介面優化（Material Design 3）
- [ ] 動畫效果優化

#### 技術改進
- [ ]單元測試覆蓋
- [ ] 代碼品質檢查（SonarQube）
- [ ] CI/CD 自動化
- [ ] Release APK 簽名
- [ ] Google Play 商店上架

#### 文件改進
- [ ] API 文檔
- [ ] 開發者指南 (DEVELOPMENT.md)
- [ ] 故障排除指南 (TROUBLESHOOTING.md)
- [ ] 更多使用範例

---

## 👥 貢獻者

### v1.0.0
- js0935 - 初始開發

---

## 🔗 相關連結

- [HeliRFID GitHub](https://github.com/js0935/HeliRFID)
- [問題追踪](https://github.com/js0935/HeliRFID/issues)
- [貢獻指南](CONTRIBUTING.md)
- [開發者指南](DEVELOPMENT.md)
