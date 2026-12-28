# HeliRFID - NFC 全功能工具箱

<div align="center">

**禾秝軟體開發團隊**

一款 Android NFC／RFID 工具箱應用程式：門禁卡讀取與格式轉換、MIFARE Classic 金鑰字典測試／金鑰庫、金鑰恢復（nested / darkside / hardnested）、寫回卡片安全流程、Dump 編輯器、HCE 標籤模擬（多筆 NDEF／自訂 AID・APDU）

[![Version](https://img.shields.io/badge/version-v4.17.0-blue.svg)](https://github.com/js0935/HeliRFID/releases/latest)
[![License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
[![Android](https://img.shields.io/badge/android-6.0%2B-green.svg)](https://developer.android.com/)

</div>

---

## 什麼是 HeliRFID？

HeliRFID 是一款為 Android 設計的 NFC／RFID 工具箱，主打 **門禁卡讀取與格式轉換、MIFARE Classic 金鑰模組與金鑰庫、安全寫回卡片流程、Dump 編輯器與 HCE 標籤模擬**；所有資料只儲存在手機本機。

### 核心功能一覽

- **門禁卡讀取**：UID、8 碼／10 碼十進位、Wiegand 26/34（另顯示 32/37/40）、複製風險分析、金鑰測試（單扇區／跨磁區）、歷史記錄與匯出 CSV
- **工具箱 5 大類 28 項**：讀取／辨識 6、Dump／分析 5、金鑰／認證 9、模擬／HCE 3、除錯／進階 5；上方 4 張快速工具卡（Access Conditions／Value Block／BCC／Hex+ASCII）＋貼卡快速選單 5 項（詳見「工具箱功能分類」）
- **金鑰模組**：字典測試（605 常見金鑰＋83 內建＋M1T auto_keys＋自訂 `.keys`/`.mfd`；加速、快速模式前 20 把、取消鈕、自動存金鑰庫）、金鑰庫（列表／載入／刪除／整庫 zip 匯出匯入）、金鑰恢復（字典掃描接金鑰庫／keyB／auto_keys／暴力；Nested／Darkside／hardnested 統一 DumpSync 寫回＋trailer 更新；缺漏扇區摘要與下一步建議、字典去重統計）、驗證地圖、進階金鑰檔案（Std／Extended／Hotel 模板）
- **寫回卡片的安全流程**：差異預覽 → 確認（含 trailer 需二次確認 UID／`WRITE TRAILER`）→ 寫前備份 → 寫入＋讀回驗證 → 失敗還原；由金鑰檔案管理與 Dump 編輯器共用
- **Dump 編輯器**：block hex＋ASCII、value block／sector trailer 解碼與權限文字、編輯 32 hex、**從金鑰庫載入**／**存回金鑰庫**、匯入匯出與寫回卡片（1K／4K）；可匯入外部原始二進位 `.bin` 與標準 `.eml`（裸 32 碼 hex 行；空／無效檔提示失敗且不清掉目前資料）
- **Memory Dump／NFC 寫入金鑰庫整合**：同 UID profile 金鑰優先（keyA 再 keyB）、Memory Dump 背景讀取＋進度列／狀態文字／取消鈕（保留已讀 block 與已命中金鑰、離開畫面自動取消），完成後更新金鑰庫 dump；**匯出 `.bin` 為原始二進位**（16 bytes/block、block 對齊、失敗／跳號補 00、不輸出失敗文字列）、**`.eml` 為標準文字格式**（`+Sector:` 標頭＋每 block 一行 32 碼 hex，可被 Dump 編輯器重新匯入）；NFC 寫入 block 成功後更新同 UID profile dump；WriteActivity 所有寫入動作（Classic 區塊／NDEF／UL 頁面／UID clone／Block 0／NTAG 密碼・解除・鎖定・格式化）都在背景執行並共用進度列／取消鈕
- **HCE 標籤模擬**：將手機模擬為 NDEF Type 4 Tag（**多筆**文字／網址／電話／簡訊、外部 0xD6 寫入回寫清單）；自訂 AID／APDU 腳本（預設 `A0000002471001`，未命中回 `6D00`；行首／行尾 `#`、`//` 註解、儲存前驗證錯誤行、App 內即時測試 APDU、實機 APDU 命中紀錄與清除、四組預設 AID／APDU 範本（NDEF Type 4／EMV Visa／ISO 7816／門禁自訂，載入只填入編輯區、不自動儲存））
- **標籤資訊與安全**：進階標籤資訊（TagInfo）、NTAG 密碼／簽章／原廠檢查、魔術卡偵測、標籤安全檢查
- **App 內使用說明**：主頁「說明」依目前版本動態顯示，共十章：使用前須知與快速上手、基本操作、主畫面功能、工具箱 5 大類 28 項、金鑰模組（含多字典統計／缺漏扇區／下一步建議／hardnested 樣本格式）、寫回卡片、Dump 編輯器、HCE（含 4 個 APDU 範本與腳本規格）、已知限制、注意事項與法律免責、快速排錯；金鑰模組附完整 hardnested 樣本範例

### 本次更新亮點（v4.17.0）

- **HCE APDU 範本（方向 AO）**：HCE 自訂 AID／APDU 腳本新增「載入範本」，內建 4 個可直接使用的範本（NDEF Type 4 基本、EMV 支付 Visa AID、ISO 7816 通用選卡、門禁自訂 AID 起手式）；選取只填入編輯區，按「儲存 APDU 腳本」才驗證並註冊 AID。
- **金鑰恢復徹底化（方向 AP）**：結果區顯示候選字典去重統計、缺漏扇區摘要（連續 3 個以上壓縮為 a–b）與下一步建議；多個 `.keys` 檔載入時統計重複／無效 token；新增純邏輯 `KeyRecoveryPlanner` 與 16 個單元測試。
- **軟體說明全面擴充（方向 AQ）**：App 內說明改寫為十章並新增「快速排錯」、hardnested 樣本格式完整說明與 4 個 APDU 範本清單；README、CHANGELOG、GitHub Release 說明同步詳細撰寫。

---

## 下載與安裝

### 系統需求

| 項目 | 需求 |
|------|------|
| 作業系統 | Android 6.0 (API 23) 或更高版本 |
| NFC | 必須支援 NFC 功能 |
| 儲存空間 | 約 10 MB |

### 下載 APK

**最新版本：v4.17.0** (2026-12-28)

[📥 下載 v4.17.0 Release APK](https://github.com/js0935/HeliRFID/releases/tag/v4.17.0)（asset：`app-release.apk`）

> 從 v4.16.0 升級可直接覆蓋安裝（相同簽章）；版本序號 26，支援 Android 6.0 以上。

### 安裝步驟

1. 下載 APK 檔案
2. 在手機上開啟 APK
3. 允許「來源不明應用程式」安裝
4. 完成安裝並開啟

---

## 快速開始

1. **開啟 NFC**：前往設定 → NFC → 開啟
2. **掃描卡片**：將 NFC 卡片靠近手機背面 (1-3 公分)
3. **查看結果**：UID、10碼、8碼、Wiegand 等多格式顯示
4. **探索工具箱**：從主畫面點擊「工具箱」進入 5 大類 28 項工具（上方另有 4 張快速工具卡）

---

## HCE 標籤模擬使用說明

HeliRFID 支援 **Host Card Emulation (HCE)**，可將手機模擬為 **NDEF Type 4 Tag**，讓其他 NFC 讀取器讀取您自訂的文字、網址、電話或簡訊內容。

### 使用步驟

1. 從主頁點「HCE 標籤模擬」（`HceActivity`）或工具箱「模擬／HCE → NDEF HCE 模擬」（`HceNdefEmulationActivity`）
2. **設定模擬內容**：選擇類型（文字/網址/電話/簡訊）並填入內容
3. **多筆 NDEF 記錄（v4.5.0）**：按「新增記錄」可加多筆，用 `↑ ↓ ✕` 調順序／刪除
4. **開啟模擬**：按「啟動模擬」，手機即開始模擬 NFC 標籤
5. **將手機靠近讀取器**：另一台 NFC 裝置或讀卡器靠近手機背面即可讀取
6. **外部寫入（0xD6 UPDATE BINARY）**：讀卡器寫入後，回到模擬頁會顯示「已被外部寫入（時間）」並更新記錄清單

### 自訂 AID / APDU 腳本（v4.5.0；v4.14.0 強化）

在 `HceActivity` 下方「自訂 AID / APDU 腳本」：

```
# 每行 指令前綴hex=回應hex；行首或行尾 #、// 為註解
00A4040007A0000002471001=6F0A9000
00A40400=9000 # select
00CA9F7F=9F7F029000 // get data
```

- 最長前綴優先；未命中回 `6D00`
- **行內註解**：每行先切除第一個 `#` 或 `//` 之後的內容；行尾註解不會被吃進回應（`00A40400=9000 # select` → 回應 `9000`）
- **嚴格解析**：只允許 hex 字元與空白／冒號 `:` 作為分隔；前綴需非空、偶數長度，回應可為空但需為偶數 hex
- **儲存前驗證**：錯誤行會以「第 N 行：原因」列出（最多 10 行，超過加「…其餘 K 行」），可選「仍要儲存」（狀態列加註「已略過 N 行錯誤」）或「取消」
- **載入範本（v4.17.0，方向 AO）**：按「載入範本」提供 4 個可直接用的預設範本——NDEF Type 4 基本（`D2760000850101`）、EMV 支付（Visa AID，`A0000000031010`）、ISO 7816 通用選卡（`A0000006472F0001`）、門禁自訂 AID 起手式（`F001020304050607`）；選取只填入 AID 與腳本編輯區（狀態列顯示「已載入範本…（尚未儲存，請確認後按儲存 APDU 腳本）」、清空測試結果），不自動儲存、不註冊 AID、不動實機紀錄／統計；可再自行修改指令與回應，確認後按「儲存 APDU 腳本」才會驗證並註冊 AID。
- **App 內即時測試**：在編輯區下方輸入 APDU 按「測試 APDU（用上方目前腳本）」，直接以編輯區目前內容（不必先儲存）顯示「命中第 N 行規則（前綴 …）→ 回應 …」、「未命中任何規則 → 服務會回 6D00」或「APDU 格式錯誤（需為非空、偶數長度的 hex）」
- **AID 驗證**：需 5–16 bytes 的 hex（10–32 碼，可含空白／冒號）；留空使用預設 `A0000002471001`；輸入其他 AID 按儲存會嘗試 `CardEmulation.registerAidsForService()`，失敗會提示只能用預設 AID
- **實機 APDU 命中紀錄**：`HceApduService` 每次被外部讀卡機／另一支手機打到都會記錄命中／未命中（時間、命中第 N 行、前綴、回應、APDU，存於 `hce_v5` 的 `apdu_last_hit`／`apdu_hit_count`／`apdu_miss_count`／`apdu_history`／`apdu_rule_stats`）；`HceSimulationService` 保留最近 10 筆歷史（`recordApduHit` 同步 push、`getApduHistory` 讀取）與規則命中統計（僅命中計入、`ApduRuleStats.bump` 上限 20 條前綴、`getApduRuleStats` 讀取），`clearApduHitStats` 一併清除歷史、計數與統計；`HceActivity` 下方顯示「實機 APDU 紀錄：命中 X · 未命中 Y」＋編號清單 `#1`～`#10`（最新在上）＋「熱門規則（前 5）：」規則命中統計排行（依命中次數排序、同次數依前綴字母升冪，`onCreate`／`onResume` 更新，不必看 logcat），按「清除實機紀錄」清除歷史、計數與規則統計

### 功能特點

- **多筆 NDEF 記錄**：`NdefCodec`（文字含語言碼、URI 前綴表、電話／簡訊）
- **外部寫入解析**：`HceSimulationService.handleUpdateBinary` 解回記錄清單並記時間
- **多筆設定檔管理**：支援儲存最多 10 筆模擬設定檔（`HceCardProfile`），可選取刪除
- **FCI/CC 完整模擬**：符合 ISO 7816-4 標準的 File Control Information 與 Capability Container 回應
- **Foreground Dispatch**：使用標準 NFC 前台分派系統，相容性最高

### 技術細節

| 項目 | 說明 |
|------|------|
| 模擬標準 | ISO 14443-4 / NDEF Type 4 Tag |
| AID | `D2760000850101`（NDEF）＋ `A0000002471001`（自訂 APDU 腳本，`HceApduService`） |
| CC 檔案 | `00 0E 20 FF FF 04 06 E1 04 [size] 00 FF 00` (14 bytes) |
| FCI 結構 | 6F 13 84 07 D2760000850101 A5 08 06 02 20 FF 5F55 01 FE |
| 最大 NDEF 大小 | 動態計算，依據 CC 檔案宣告 |
| 寫入 | 支援 `0xD6` UPDATE BINARY（offset 0）→ 解回記錄清單 |

---

## 金鑰模組（v4.17.0）

| 工具 | 說明 |
|---|---|
| 字典測試（`KeyManagementActivity`） | 常見金鑰 **605 把**（`res/raw/keys_known.txt`）＋內建 83 把＋M1T `auto_keys/<uid>.key.mfd`＋自訂 MCT `.keys`／M1T `.mfd`；**測完自動存金鑰庫**、掃到同 UID 卡自動載入金鑰庫金鑰；結果匯出 `.mfd`、`.keys`；**加速**：每扇區先試上一扇區成功的 keyA／keyB → 已找到金鑰快取 → 字典，可勾「快速模式（只試常見前 20 把＋上一扇區成功的 key）」；進度顯示 `sector x/y · 本扇區 N 把 · 累計 M 把 · 找到 K`，結果依扇區排序並標「keyA 命中／keyB 命中」；**取消鈕**：等待貼卡與測試進行中皆可取消，取消後保留已找到金鑰（狀態列開頭「已取消（已驗證 N 扇區 · 找到 K 扇區 · 試 M 次 · T ms）」），有命中照常存金鑰庫 |
| 金鑰庫（`CardProfile`／`ProfileStore`／`ProfileArchive`） | `filesDir/profiles/<uid>.json`（UID・卡型・扇區數・keyA/keyB・dump・時間戳）；「金鑰庫」列表（點載入／長按刪除）、「匯出庫」「匯入庫」整庫 zip（FileProvider 分享；同名覆蓋、壞檔略過、防 zip-slip） |
| 驗證地圖（`AuthMapActivity`） | 逐扇區顯示 `S00 ✓ A=… B=…`（`KeyTester.test`）；**進度條＋取消鈕**，掃描中鎖按鈕 |
| 金鑰恢復（`KeyRecoveryActivity`） | 字典掃描候選順序：**金鑰庫同扇區 keyA／keyB → 金鑰庫其他扇區 → 上一扇區成功金鑰 → 常見／內建／檔案金鑰 → MIFARE 自動金鑰（`auto_keys`）→ 自訂暴力破解（`??`，排最後）**；每把先試 keyA 失敗再試 keyB，結果標示來源與「命中方式：keyA／keyB」；進度：`sector x/y · 已試 N 把金鑰 · 找到 M`；掃描結果以 `DumpSync` 寫回金鑰庫（更新 `keyA`／`keyB` 與已讀 trailer block、不覆蓋其他既有 dump、全新卡片不留零填充假 dump）→ **Nested 攻擊**／**Darkside 攻擊**／**hardnested 樣本**（選檔 → `HardnestedCore.solve` → 顯示 key，貼卡時驗證）；**Nested／Darkside／hardnested 找到的金鑰統一由 `DumpSync` 寫回金鑰庫**（Nested／Darkside 嘗試讀取該扇區 trailer 更新既有 dump 的 trailer block，讀不到只更新金鑰；hardnested 貼卡由驗證 dump 取 trailer、離線樣本以 `sample.uid` 寫入；keyB 只更新 keyB 不覆蓋既有 keyA、全新 profile 不留零填充假 dump）；**進度條＋取消鈕**（取消顯示「已取消（已驗證 N）」）；方向 AP：多個 `.keys` 檔以 `KeyDictionary.parseKeysTextStats` 解析並統計重複／無效 token，字典候選以 `KeyRecoveryPlanner.merge` 去重統計（結果顯示「候選字典：T 把 · 去重後 U 把 · 無效 I 已略過」），掃描／Nested／Darkside／hardnested（已掃描目前卡片時）結果附缺漏扇區摘要（如「已找到 12/16 扇區 · 尚缺 4 個：1, 3–5」，連續 3 個以上壓縮為 a–b）與下一步建議（全部→可寫回金鑰庫或儲存；部分→Nested／hardnested；0 把→Darkside／hardnested）；找到的 key 自動寫入金鑰庫 |
| 進階金鑰檔案（`AdvancedKeyManagerActivity`） | 建立 Std/Extended/Hotel 模板 `.keys`；**從檔案載入 `.mfd`/`.keys`**（顯示金鑰數）並匯出 `.keys` |
| **寫回卡片**（`WritePlan`／`CardWriter`／`WriteDiff`／`WriteBackFlow`） | `KeyManagementActivity` 按「寫回卡片（金鑰庫 dump）」、`DumpEditorActivity` 按「寫回卡片」（用目前編輯中的 dump，1K／4K；同 UID 金鑰庫帶入 keyA／keyB）：差異預覽（前 20 筆 block 舊→新 hex）→ 確認 →（勾 trailer 需再輸入 UID 或 `WRITE TRAILER`）→ **寫前備份**（存 `ProfileStore` 備份槽）→ 逐 block 寫入（進度＋取消）→ **讀回驗證** → 失敗問「要用備份還原嗎？」；**預設跳過 sector trailer** |
| **Dump 檢視／編輯**（`DumpView`） | `DumpEditorActivity` 每個 block 顯示 hex＋ASCII，下方解碼：value block（value／addr）、trailer（Key A／Access bits＋補數／GPB／Key B）、`C1C2C3` 與 MF1S50 權限文字；點 block 可編輯（驗證 32 hex）；可把編輯後的 dump **寫回卡片**（等待貼卡可取消、金鑰取自金鑰庫同 UID profile）；**從金鑰庫載入**（列 dump ≥ 16 bytes 的 profile：UID · 卡型 · 扇區數 · 金鑰數 · dump bytes · 更新時間）並可**存回金鑰庫**（更新原 profile dump；外部匯入／清除後解除綁定）；匯入外部 `.bin` 原始二進位或標準 `.eml`（裸 32 碼 hex 行、`+Sector:` 標頭、舊 `Block: HEX`／`0: HEX` 皆可解析；空／無效 `.eml` 提示「匯入失敗: 檔案沒有可解析的區塊」且不清掉目前資料） |
| 核心 | `Crapto1`（Crypto1 / LFSR recovery 32·64 / rollback）、`NestedAttack`、`DarksideAttack`+`DarksideCore`+`DarksideSample`、`HardnestedSample`+`HardnestedCore`、`KeyDictionary`、`KeyTester`（含 cancel 重載）、`NfcUid` |

**字典來源優先序**：常見金鑰（raw）→ `KeyDictionary.builtin()` → `auto_keys/<uid>.key.mfd`（`Downloads/HeliRFID/auto_keys` 或 `Downloads/auto_keys`）→ 使用者自訂（`.keys` 一行一把 / `.mfd` 讀 sector trailer 的 keyA・keyB）→ `Downloads/HeliRFID/keys/*.keys`

**已知限制（Android 標準 NFC 堆疊）**：無法控制 parity/CRC、無法送 chosen Nr／讀 4-bit NACK → nested／darkside 成功率低，會回 `RAW_UNSUPPORTED`／`NOT_VULNERABLE`（hardnested 可離線吃樣本）；EV1 卡（PRNG 修正）nested/darkside 不適用。

### 寫回卡片的安全機制（v4.7.0）

1. **差異預覽**：先讀目前卡內容（同一次讀取也當寫前備份），比對 `WritePlan` 內要寫的 block →「會變動 N 個 block（不變 M 個）」＋最多 20 筆 `Bxx 舊hex → 新hex`；讀不到卡內容顯示「無法比較（讀不到卡片內容）」
2. **sector trailer 預設不寫**：只有勾「含 sector trailer（key / access bits，風險高）」才會寫，且**必須再輸入卡片 UID 或 `WRITE TRAILER`** 才能繼續
3. **寫前備份**：`CardWriter.backup()` 讀回可讀扇區 → `ProfileStore.saveBackup()`（`filesDir/profiles/<uid>.backup.json`，單一槽）
4. **讀回驗證**：全部寫完後逐 block 讀回比對，不一致列 block 編號（`VERIFY_MISMATCH`）
5. **失敗還原**：`VERIFY_MISMATCH`／`WRITE_FAILED` 且備份存在 → 跳「要用備份還原嗎？」→ 用備份 dump 再寫一次
6. **可取消**：每 block 檢查 `AtomicBoolean`，取消回 `CANCELLED`（訊息含已寫數量）；讀卡計算差異時也可取消
7. **共用流程**：`WriteBackFlow` 收斂差異預覽／確認框／trailer 二次確認／備份／寫入／還原，`KeyManagementActivity` 與 `DumpEditorActivity` 共用（Dump 編輯器只支援 1K 64 block／4K 256 block，其餘拒絕）

---

## 工具箱功能分類（v4.4.0 起）

工具箱（`ToolsActivity`）改為「上方 4 張快速工具卡 + 下方分類按鈕」，分類目錄由 `ToolCatalog` 提供，
點分類進 `ToolsCategoryActivity`（第二層）列出該分類的工具；**按鈕標籤與目標 Activity 與舊版相同**。

**快速工具卡（留在工具箱最上方）**：Access Conditions 解碼 / Value Block 解編碼 / BCC 計算器 / Hex+ASCII

| 分類 | 數量 | 內容 |
|---|---|---|
| 讀取／辨識 | 6 | 卡片指紋辨識、訊號強度偵測、NFC 輪詢模式、Reader Mode 快速掃描、UID 掃描日誌、標籤歷史記錄 |
| Dump／分析 | 5 | Dump 編輯器、ASCII 檢視器、色彩高亮、Dump 匯出、Dump 比對 |
| 金鑰／認證 | 9 | 金鑰檔案管理、進階金鑰檔案、金鑰恢復、驗證地圖、魔術卡、NTAG 密碼、NTAG 簽章、原廠檢查、標籤安全檢查 |
| 模擬／HCE | 3 | HCE 標籤模擬、NDEF HCE 模擬、NFC Relay |
| 除錯／進階 | 5 | NFC 流量監聽、APDU 命令控制台、Proxmark3 Trace、應用程式日誌、ACR122U |

**貼卡快速選單（`showNfcToolDialog`，5 項）**：標籤資訊 / 記憶體 Dump / 卡片指紋辨識 / NFC 流量監聽 / 金鑰檔案管理

**主頁入口（`MainActivity`，不受影響）**：讀取、寫入（`WriteActivity`）、記憶體 Dump、標籤資訊、工具、說明

**金鑰庫整合（Memory Dump／NFC 寫入）**：`MemoryDumpActivity` 背景讀卡（按鈕停用防重入；進度列＋狀態文字「讀取 Sector x/y · 金鑰 a/b」＋取消鈕，取消顯示「已取消：成功 …」並保留已讀 block 與已命中金鑰、已命中金鑰仍寫回金鑰庫，onDestroy 自動取消），候選金鑰順序為金鑰庫同扇區 keyA／keyB → 其他金鑰庫金鑰 → 上一扇區成功 key → 605 常見＋內建＋auto_keys（每把先試 keyA 再試 keyB、標「keyA／keyB 命中」）；全扇區讀到寫完整 dump 進金鑰庫，部分讀到只更新金鑰／既有 dump 已讀 block。匯出 `.bin` 為原始二進位（`DumpExport.toBin`，每 block 16 bytes、維持 block 對齊，失敗／跳號補 00、不輸出失敗文字列），`.eml` 為標準文字（`+Sector:` 標頭＋每 block 一行 32 碼 hex，`DumpExport.toEml`）可被 `DumpEditorActivity` 匯入互通；無有效 block 時擋下並提示「沒有可匯出的有效區塊」。`WriteActivity` 寫 block 使用同套候選金鑰（keyA 再 keyB），成功後更新同 UID profile dump 並註明「已更新金鑰庫 dump」；偵測卡片時顯示金鑰庫 UID／金鑰數／dump 大小

**v4.4.0 起不從工具箱進入（Activity 與 manifest 都保留，可從程式或其他入口開啟）**

- 舊分類整批移除（50 個入口）：NDEF 與 QR 工具、標籤讀寫、金融卡與識別（含 EMV 信用卡讀取）、任務自動化（280 種動作）、NFC 生活工具（鬧鐘／打卡工時／保險庫／手電筒／媒體控制／TTS 等）
- 再隱藏（6 個）：NFC 保險庫、應用程式封鎖器、PC Companion、記憶體地圖、背景 NFC 監控、存取條件解碼器（與快速工具卡重複）

---

## 版本資訊

### v4.17.0 (2026-12-28) - HCE APDU 範本、金鑰恢復徹底化與使用說明全面擴充

- **HCE 自訂 AID／APDU 腳本加入「載入範本」（方向 AO）**：新增純邏輯 `ApduTemplates`（純 Java、不 import Android，可單元測試）：`Template`（`name`／`note`／`aidHex`／`script`）、`all()`（不可修改清單，提供 4 個可直接用範本：**NDEF Type 4 基本** `D2760000850101`（選 NDEF App、選 CC E103、讀 CC）、**EMV 支付（Visa AID）** `A0000000031010`（選 AID、GET PROCESSING OPTIONS 示範）、**ISO 7816 通用選卡** `A0000006472F0001`（選卡、讀取二進位範例）、**門禁自訂 AID 起手式** `F001020304050607`（選自訂 AID、自訂指令 `8050000004` 範例）；每個 script 通過 `ApduScript.validate` 且含 `00A40400` 選 AID 規則）、`findByName(name)`（名稱完全相符，null／找不到回 null）；`activity_hce.xml` 新增 `btnHceApduTemplate`「載入範本」；`HceActivity.showTemplatePicker()` 以 AlertDialog 標題「APDU 範本」列出 4 個「name — note」選項與取消鈕，`applyTemplate(t)` 只填入 AID／腳本編輯區、狀態列顯示「已載入範本「name」（尚未儲存，請確認後按儲存 APDU 腳本）」、清空測試 APDU 結果，不自動儲存／不註冊 AID／不動實機紀錄與統計；新增 `ApduTemplatesTest`（11）
- **金鑰恢復徹底化（方向 AP）**：新增純邏輯 `KeyRecoveryPlanner`（不 import Android）：`DictionaryMerge`／`merge(hexKeys, labels)`（`KeyCandidates.normalize` 正規化大寫、去重、保留首次出現與首個來源標籤（首次為空也不覆蓋）、統計 `total`／`unique`／`invalid`／`duplicates`、回傳不可修改清單與 map、不改動傳入清單）、`missingSectors(sectorCount, found)`（0..sectorCount-1 缺漏扇區升冪，found 超界／負數／null 安全、sectorCount <= 0 回空清單）、`formatSectorList`（排序去重、連續 ≥3 壓縮 `a–b`、2 個以逗號分隔、空或全負數回「無」）、`missingSummary`（「已找到 x/y 扇區 · 尚缺 N 個：…」／「全部 y 個扇區已找到金鑰」／sectorCount <= 0「尚未取得扇區數（請貼卡掃描）」）、`nextStep`（0 扇區→先掃卡；0 把→Darkside／hardnested；部分→Nested／hardnested；全部→可寫回金鑰庫或儲存；foundCount 夾在 0..sectorCount）；`KeyDictionary.ParseStats`／`parseKeysTextStats`（解析 `.keys` 文字統計 `validCount`／`invalidCount`／`duplicateCount`，大寫去重保留首次順序、回傳不可修改清單）；`KeyManager.loadKeysStats`（UTF-8 讀檔，`loadKeys` 改走同一解析）；`KeyRecoveryActivity`：載入多個 `.keys` 統計重複／無效並顯示於狀態列、字典候選以 `KeyRecoveryPlanner.merge` 去重統計並於結果顯示「候選字典：T 把 · 去重後 U 把 · 無效 I 已略過」、掃描／Nested／Darkside／hardnested（已掃描目前卡片時）結果附缺漏扇區摘要與建議下一步、Nested／Darkside 完成狀態列附缺漏摘要；`KeyDictionaryTest` 7 → 10、新增 `KeyRecoveryPlannerTest`（16）
- **App 內使用說明全面擴充（方向 AQ）**：`activity_help.xml` 擴充為十章——新增「使用前須知與快速上手」（版本動態顯示、首次使用步驟、建議金鑰恢復流程、安全前提）；金鑰模組補自訂字典檔位置與格式、多字典載入統計、缺漏扇區摘要與下一步建議、Nested／Darkside／hardnested 流程與結果寫回規則，並新增「hardnested 樣本檔格式（KEY=VALUE）」卡片（範例、`auth=nt:ntEnc:par` 欄位定義、512 筆上限、2 筆不同 nt 才易收斂、外部工具輸出需轉檔）；HCE 章節改為條列並詳列 4 個 APDU 範本的 AID／指令／示範回應與載入規則；已知限制補 hardnested 格式限制、CPU 求解、HCE 0xD6 offset 0、APDU 靜態回應、本機資料備份提醒；新增「十、快速排錯」涵蓋貼卡、字典、Nested／Darkside、hardnested 匯入、金鑰庫、HCE、APDU 未命中、Dump 匯入、寫回失敗與金鑰庫備份
- **GitHub 說明與文件（方向 AQ）**：`README.md` 更新版本徽章／最新版本／下載連結與「本次更新亮點（v4.17.0）」，金鑰模組與 HCE 段落更新，版本資訊改為正式 v4.17.0 條目，測試章節維持 312 tests（`KeyDictionaryTest` 10、`KeyRecoveryPlannerTest` 16、`ApduTemplatesTest` 11）、專案規模 Java 161 個／測試檔 24 個；`CHANGELOG.md` 新增 4.17.0 詳細條目；`docs/TESTING.md` 更新版本 v4.17.0（versionCode 26）、App 版號範例（`v4.17.0 (26)`）與說明頁十章節驗收；GitHub Release 說明詳細列出功能、檔案、測試與驗證資訊
- **測試**：`KeyDictionaryTest` 7 → 10、`KeyRecoveryPlannerTest`（16）、`ApduTemplatesTest`（11），合計 **312 tests**（24 個測試檔）
- **版本與發佈**：versionName 4.16.0 → **4.17.0**、versionCode 25 → **26**；`./gradlew test`（312 tests, 0 failures）、`assembleDebug`／`assembleRelease` BUILD SUCCESSFUL；Release APK 上傳至 GitHub Releases（asset：`app-release.apk`）

### v4.16.0 (2026-12-28) - Memory Dump 讀取進度取消與匯出匯入互通

- **MemoryDumpActivity 讀卡加入進度列、狀態文字與取消鈕（方向 AL）**：新增純邏輯 `DumpReadUi`（不 import Android）：`percent(done, total)`（total <= 0 或 done <= 0 → 0、done >= total → 100、其餘以 long 計算避免溢位）、`formatProgress(sectorIndex, sectorCount, keyTried, keyTotal)`（sectorCount <= 0 →「準備讀取…」；扇區 1 起算並夾在 1..sectorCount、keyTried 夾在 0..keyTotal、keyTotal 負數視 0；格式「讀取 Sector x/y · 金鑰 a/b」）、`formatSummary(cancelled, okSectors, sectorCount, keyAHits, keyBHits, saved)`（「已取消：成功 x/y 扇區（keyA a · keyB b）」／「讀取完成：成功 x/y 扇區（keyA a · keyB b）」，saved 時尾接「 · 已更新金鑰庫」）、`formatFailure(message)`（null／空白 →「讀取失敗: 未知錯誤」，其餘 trim 後「讀取失敗: 」＋訊息）；`activity_memory_dump.xml` 新增 `pbDumpRead`（水平進度列、預設 max 100、預設隱藏）、`txtDumpReadStatus`（12sp monospace 多行、預設「準備讀取…」、預設隱藏）、`btnDumpReadCancel`（「取消」、預設隱藏）；`MemoryDumpActivity` 的 `startRead` 重設 `cancelRead` 並在背景以 `ProgressListener` 回呼（UI 執行緒且 `!isFinishing() && !isDestroyed() && reading.get()` 才更新；進度列 max 為扇區數、progress 為已完成扇區數），節流於每扇區開始（0/N）、`tried == 1`／`tried == candidates.size()`／`tried % 8 == 0` 與命中時；取消鈕按下後設 `cancelRead`、停用按鈕並顯示「取消中…」；扇區開始前、每把認證前、每 block 讀取前檢查取消（被取消扇區不加入 `completeSectors`）；取消後仍保留已讀 block 與已命中金鑰並照常 `DumpSync.apply` 寫回金鑰庫，摘要為「已取消：成功 x/y 扇區（keyA a · keyB b）」（有寫入時加「 · 已更新金鑰庫」）；例外改用 `DumpReadUi.formatFailure`（「不支援 MIFARE Classic」與 mfc == null 文案不變）；背景 `finally` 收尾 `reading`、完成回 UI 前檢查 `isFinishing() || isDestroyed()`，`onDestroy` 設定 `cancelRead` 自動取消；新增 `DumpReadUiTest`（15）→ 測試 251 → **266 tests**
- **文件**：`activity_help.xml` Memory Dump 章節補進度列／「讀取 Sector x/y · 金鑰 a/b」／取消（保留已讀 block 與已命中金鑰、已取消摘要、離開畫面自動取消）；`README.md` 核心功能與金鑰庫整合段補進度列／取消鈕；`docs/TESTING.md` 1.2 Memory Dump 手動驗收與測試數 266 同步；Java 157 → 158 個、測試檔 20 → 21 個（方向 AL）
- **Memory Dump 匯出格式修正與 Dump 編輯器匯入互通（方向 AM）**：新增純邏輯 `DumpExport`（不 import Android）：`parseHexBlock(data)`（移除空白與冒號後須為 32 碼 hex，大小寫皆可，否則 null）、`toBin(items)`（只取 sector >= 0／block >= 0／合法 16 bytes hex 的項目，以 block 索引定位，長度 (最大有效 block + 1) × 16，失敗／跳號位置補 0x00，重複 block 後者覆蓋，全無效回 0 bytes）、`toEml(items)`（有效 block 依扇區分組、block 升冪，每扇區 `+Sector: n`＋空行＋每個 block 一行 32 碼大寫 hex，一般扇區 4 行、4K 扇區 32–39 16 行，失敗／跳號位置補 32 個 0，扇區間空行）、`parseEml(content)`（容錯解析：略過空行、`+`／`#` 行與失敗文字；裸 hex 行去除空白後須為長度 >= 2 的偶數合法 hex；舊 `Block: HEX`／`0: HEX` 冒號後緊接空白者取後段 hex；非 hex／奇數略過；依序串接 bytes）、`hasExportableData(items)`；`MemoryDumpActivity.exportDump` 先以 `hasExportableData` 擋只有失敗列的情況（Toast「沒有可匯出的有效區塊」），`.bin` 改寫真正二進位（`toBin`，成功訊息加註「原始二進位 N bytes」）、`.eml` 改寫標準文字（`toEml`，UTF-8，成功訊息加註「標準 EML」），移除原手寫文字行迴圈；`DumpEditorActivity.importDumpFile` 的 .eml 分支改用 `DumpExport.parseEml`，解析為 0 bytes 時 Toast「匯入失敗: 檔案沒有可解析的區塊」且不清掉目前資料，非 .eml 維持 `loadDump(fileBytes)`；新增 `DumpExportTest`（16）→ 測試 266 → **282 tests**
- **文件與規模（方向 AM）**：`activity_help.xml` Memory Dump 章節補 .bin 原始二進位／失敗補 00／不輸出失敗列、.eml 標準格式與 Dump 編輯器匯入互通，Dump 編輯器章節補匯入格式與空檔提示；`README.md` Dump 編輯器／Memory Dump／金鑰庫整合段落與測試章節（282 tests、`DumpExportTest`（16））更新；`docs/TESTING.md` 1.2 Memory Dump 手動驗收（完整卡 .bin 1024／4096 bytes、.eml 匯入 block 數一致、部分失敗補 0、無有效 block 擋下）與 4 Dump 編輯器（外部標準 .eml、空／無效 .eml 不清資料）更新；版本 4.15.0 → **4.16.0**（versionCode 24 → **25**）；Java 157 → 159 個、測試檔 20 → 22 個；合計 **282 tests**

### v4.15.0 (2026-12-28) - 金鑰恢復整合金鑰庫、keyB 與 DumpSync

- **KeyRecoveryActivity 字典掃描對齊方向 N（方向 AI）**：`KeyCandidates` 新增 `sourceMap(hexKeys, labels)`（合法金鑰正規化 → 第一個來源標籤；非法／null 略過；labels 不足或 null 用 `""`；不改動傳入清單）與 `labelFor(sources, candidateHex, fallback)`（命中且非空白回該 label，否則回 fallback，fallback null → `""`）；`KeyRecoveryActivity.recoverKeys` 在 UI 執行緒先讀 `editPattern` 並建構候選：既有 `knownKeys`（內建＋605 常見＋檔案金鑰）＋`KeyManager.loadAutoKeys`（非法值略過，來源「MIFARE 自動金鑰」）＋暴力金鑰（來源「自訂暴力破解」，排最後），以 `sourceMap` 建來源表；每扇區用 `KeyCandidates.forSector(profile, sector, lastGoodKeyHex, base)`（金鑰庫同扇區 keyA／keyB → 金鑰庫其他扇區 → 上一扇區成功金鑰 → 常見／內建／檔案 → 自動金鑰 → 暴力），每把先 `authenticateSectorWithKeyA` 失敗再 `authenticateSectorWithKeyB`，成功才讀 trailer 並標示來源與「命中方式：keyA／keyB」、更新 `lastGoodKeyHex`；掃描結束以 `DumpSync.apply` 寫回金鑰庫（`rr.keyA`／`rr.keyB` 取自 trailer、只把已讀 trailer 放進 `readBlocks`、不加入 `completeSectors`；既有 dump 僅更新已讀 trailer block、全新 profile dump 保持 0 bytes、不產生零填充假 dump），完成狀態加「已更新金鑰庫」；`KeyCandidatesTest` 11 → 18（sourceMap／labelFor 7 個新測試）
- **KeyRecoveryActivity Nested／Darkside／hardnested 統一走 DumpSync（方向 AJ）**：`DumpSync` 新增 `trailerBlockIndex(sector)`（0–31 → `sector * 4 + 3`、32–39 → `128 + (sector - 32) * 16 + 15`、超出回 -1）與 `singleKeyResult(sectorCount, totalBlocks, sector, keyHex, isKeyA, trailerBytes)`（`KeyCandidates.normalize`；只設 keyA 或 keyB 單邊、不覆蓋既有另一側金鑰；trailer 16 bytes clone 進 `readBlocks`、不加入 `completeSectors`；非法參數回 null）；`KeyRecoveryActivity.recordKey(uid, sector, keyHex, isKeyA, trailerBytes)` 改用 `DumpSync.singleKeyResult`＋`DumpSync.apply` 寫回金鑰庫（成功時結果附加「（已更新金鑰庫）」；uid 空或寫入失敗仍更新畫面），移除舊 `saveProfileKey`；Nested／Darkside 以 `KeyTester.readSectorWithKey` 讀扇區取出 trailer block（讀不到只更新金鑰、不影響結果）；hardnested 貼卡驗證成功直接由驗證 dump 取 trailer、離線樣本以 `sample.uid` 寫入；既有 profile 只更新該扇區 trailer block 與單側金鑰、全新 profile 不產生零填充假 dump；新增 `DumpSyncSingleKeyTest`（11）
- **文件與測試（AI＋AJ）**：`activity_help.xml` 金鑰恢復段落（候選順序、keyA／keyB、來源與命中方式、`DumpSync` 寫回、Nested／Darkside／hardnested 統一寫回、trailer 更新、離線 `sample.uid`）、`README.md` 金鑰模組／金鑰恢復列與版本資訊、`docs/TESTING.md` 3.7 金鑰恢復手動驗收同步；版本 4.14.0（versionCode 23）→ **4.15.0（versionCode 24）**；`KeyCandidatesTest` 11 → 18、新增 `DumpSyncSingleKeyTest`（11）；測試 233 → 240（AI）→ **251 tests**（AJ）；Java 主檔 157 個、測試檔 19 → 20 個

### v4.14.0 (2026-12-28) - HCE 實機紀錄歷史與規則命中統計

- **HCE 實機紀錄擴充為最近 10 筆（方向 AE）**：`ApduHitLog` 新增 `DEFAULT_HISTORY_LIMIT = 10`、`pushEntry`（回傳新清單不改動傳入清單、最新在 index 0、超過 limit 截掉最舊、`limit <= 0` 回空、`e == null` 仍套用 limit）、`encodeHistory`（`\n` 連接 `toStorage`、略過 null／空清單回空字串）、`decodeHistory`（`\r?\n` 切行、非法／空行略過、維持最新在前、`limit > 0` 只取前 limit 筆）、`toDisplayList`（`#N` 編號＋`toDisplay`、跳過 null 且編號連續、`max > 0` 截斷、空清單「尚無實機 APDU 紀錄」）、多筆 `formatSummary(int, int, List<Entry>, TimeZone)`（計數行＋`#1` 最新清單、最多顯示 10 筆）；既有單筆 `formatSummary` 保留「最近：」格式；`HceSimulationService` 新增 `KEY_APDU_HISTORY = "apdu_history"`、`recordApduHit` 同步 push 歷史、`getApduHistory`、`clearApduHitStats` 一併移除歷史；`HceActivity` 實機紀錄改顯示最近 10 筆（`txtHceApduLastHit` 可多行，`onCreate`／`onResume` 刷新），清除鈕同時清歷史與計數
- **APDU 規則命中統計（方向 AG）**：新純邏輯 `ApduRuleStats`（key 為大寫正規化前綴 hex、value 為命中次數）——`bump`（回傳新 `LinkedHashMap` 不改動傳入 map、前綴去空白／冒號轉大寫、非法前綴原樣回新 map、既有 key +1（null 視 0）、新 key 為 1、`maxRules > 0` 超過上限先淘汰次數最少者（同次數取最早加入者）再放入新 key、既有 key 遞增不觸發淘汰、`maxRules <= 0` 不限制）、`encode`（`前綴=次數` 依次數 desc、同次數前綴 asc，略過 null／空 key 或非正數）、`decode`（`\r?\n` 切行、前綴正規化、次數需正整數、重複前綴相加、非法行略過、不丟例外）、`formatTop`（`1. 前綴 · N 次` 排名、`max` 截斷、空 map「尚無規則命中統計」）、`totalHits`（總和、null／負數視 0）；`HceSimulationService` 新增 `KEY_APDU_RULE_STATS = "apdu_rule_stats"`、`DEFAULT_RULE_STATS_LIMIT = 20`，`recordApduHit`（synchronized）僅在命中時更新統計、新增 `getApduRuleStats`、`clearApduHitStats` 一併移除規則統計；`HceActivity`／`activity_hce.xml` 新增 `txtHceApduRuleStats`（小字 monospace、多行、`maxLines=12`、預設「尚無規則命中統計」），`refreshApduHitStatus` 顯示「熱門規則（前 5）：」＋`formatTop(stats, 5)`，清除鈕同時清規則統計
- **文件**：`activity_help.xml` HCE 章節、`docs/TESTING.md` 5.3 手動驗收與版本更新（v4.14.0／versionCode 23）同步（最近 10 筆歷史、熱門規則前 5、清除範圍）
- **測試**：`ApduHitLogTest` 13 → 25、`ApduRuleStatsTest`（21）→ 合計 **233 tests**

### v4.13.0 (2026-12-28) - APDU 腳本模擬專精與實機命中紀錄

- **APDU 腳本模擬專精（方向 AA）**：`ApduScript` 行尾 `#`／`//` 註解不再被吃進回應；嚴格解析只允許 hex、空白、冒號；`validate` 以「第 N 行：原因」列出錯誤行（解析與驗證共用同一套規則）、`isValidApduHex`、`explainHex`（命中行號／前綴／回應、空回應、未命中 6D00、格式錯誤）、`Entry.line`（1-based 原始行號，舊建構子保留 line=0）；`HceActivity` 新增 APDU 即時測試（用編輯區目前腳本，不必先儲存）與儲存前錯誤行 `AlertDialog`（最多列 10 行＋「…其餘 K 行」，可「仍要儲存」或「取消」）；AID 嚴格驗證需 5–16 bytes hex（10–32 碼，可含空白／冒號）；`activity_help.xml` HCE 章節與 `docs/TESTING.md` 同步
- **HCE 實機除錯：APDU 命中紀錄（方向 AC）**：`ApduScript.matchEntry`（與 `matchHex` 同一套最長前綴比對，回傳命中 `Entry` 含 `line`／`prefixHex`／`responseHex`，沒命中回 null；`matchHex` 改用它）；新純邏輯 `ApduHitLog`（`Entry`、`matched`／`missed`、`toStorage`／`fromStorage`（`timeMillis|matched|ruleLine|prefixHex|responseHex|apduHex`，非法輸入回 null 不丟例外）、`formatTime`、`toDisplay`（命中行號／前綴／回應、空回應、未命中 6D00、null「尚無實機 APDU 紀錄」）、`formatSummary`）；`HceSimulationService` 於 `PREF="hce_v5"` 記錄 `apdu_last_hit`／命中數／未命中數（`recordApduHit`／`getLastApduHit`／`getApduHitCount`／`getApduMissCount`／`clearApduHitStats`）；`HceApduService` 每次 `processCommandApdu` 以 try/catch 記錄（記錄失敗不影響回應）；`HceActivity` 新增 `txtHceApduLastHit`（`onCreate`／`onResume` 更新）與「清除實機紀錄」鈕（`btnHceApduClearHit`）
- **文件**：`activity_help.xml` HCE 章節、說明頁與 `docs/TESTING.md` 5.3 手動驗收同步（行內註解、錯誤行提示「仍要儲存」／「取消」、App 內測試 APDU、AID 5–16 bytes 驗證、實機 APDU 紀錄與清除）
- **測試**：`ApduScriptTest` 7 → 26、`ApduHitLogTest`（13）→ 合計 **200 tests**

### v4.12.0 (2026-12-28) - WriteActivity 全流程背景化與可取消寫入

- **WriteActivity 寫入區塊背景化＋進度＋取消（方向 S）**：`NFCWriter` 新增 `KeyAttemptListener` 與可取消重載 `writeMifareBlock(..., AtomicBoolean cancel, KeyAttemptListener)`（每把 key 前、keyA→keyB 間、認證成功 `writeBlock` 前檢查取消，取消回「已取消（未寫入）」）；`activity_write.xml` 新增 `pbWriteBlock`／`txtWriteBlockStatus`／`btnWriteBlockCancel`；`WriteActivity` 寫入區塊改背景執行緒＋進度「嘗試金鑰 N/M」（節流第 1／每 5／最後一把）＋取消鈕「取消中…」＋成功才更新金鑰庫 dump；`WriteUi`（`formatProgress`／`resultText`）＋`WriteUiTest` 10
- **WriteActivity 全流程共用背景 runner（方向 X）**：`startWriteTask(initialStatus, Callable<String>, longToast)`（防重入「寫入進行中，請稍候」、進行中停用 9 顆寫入鈕、共用進度／狀態／取消、完成恢復、`Throwable` 轉「寫入失敗: …」、`onDestroy` 取消）；NDEF／UL 頁面／UID clone／Block 0／NTAG 設定密碼・解除密碼・鎖定・格式化 8 流程全部背景化；`NFCWriter.writeManufacturerBlock` 可取消重載；`NfcUltralightUtils.formatUltralight` 可取消重載（逐頁檢查、部分寫入時回「已取消（已部分寫入 N 頁，請重新讀取確認）」）；`WriteUi.formatSteps`；`WriteUiTest` 10 → 15
- **文件**：`docs/TESTING.md` 驗收項擴充（所有寫入動作背景執行、共用進度與取消、進行中停用按鈕）；版本更新至 v4.12.0（versionCode 21）
- **測試**：合計 **168 tests**

### v4.11.0 (2026-12-28) - 金鑰庫整合收尾與說明更新

- **Memory Dump／NFC 寫入接金鑰庫（方向 N）**：`KeyCandidates`（候選金鑰順序：profile 同扇區 keyA／keyB → 其他 profile 金鑰 → 上一扇區成功 key → 605 常見＋內建＋auto_keys，大寫去重）、`DumpSync`（全扇區讀到寫完整 dump；部分讀到只更新金鑰與既有 dump 已讀 block；全新 profile 不留假 dump）、`CardProfile.updateProfileBlock`；`MemoryDumpActivity` 背景讀取＋按鈕停用＋每列「keyA／keyB 命中」＋讀完同步金鑰庫；`NFCWriter.writeMifareBlock` 候選金鑰重載（舊簽章 fallback 內建清單）；`WriteActivity` 以金鑰庫／常見金鑰候選寫入 block、成功更新同 UID profile dump（「已更新金鑰庫 dump」／「金鑰庫沒有這張卡（僅寫入）」）、偵測卡片顯示金鑰庫 UID／金鑰數／dump 大小
- **Dump 編輯器金鑰庫入口（方向 R）**：`btnLoadProfileDump`「從金鑰庫載入」（列 dump ≥ 16 bytes 的 profile：UID／卡型／扇區數／金鑰數／dump bytes／更新時間）、`btnSaveToProfile`「存回金鑰庫」（`putDump`＋更新 `updatedAt`＋`save`）；外部匯入／清除後解除綁定；`ProfileStore.profilesWithDump`／`formatDumpProfileLabel`／`formatUpdatedAt`；`ProfileStoreTest` 6 → 10
- **App 內使用說明與 GitHub 說明同步（方向 T）**：`HelpActivity` 說明頁版本改由 `BuildConfig.VERSION_NAME` 動態顯示（不再寫死 v4.1.0）；`activity_help.xml` 全面改寫符合現況（基本操作、主畫面功能、工具箱 5 大類 28 項＋4 張快速工具卡＋5 項貼卡快速選單、金鑰模組、寫回卡片安全流程、Dump 編輯器、HCE、已知限制、法律免責）；`ToolCatalog` 分類說明更新（工具清單／數量不變）；`README.md` 核心功能與快速開始改為現況；GitHub About description／topics 更新；`docs/TESTING.md` 補說明頁與 GitHub 一致性驗收項；`ToolCatalogTest`（5）；`app/build.gradle` 開啟 `buildFeatures.buildConfig true`
- **測試**：`KeyCandidatesTest`（11）、`ProfileStoreTest` 6 → 10、`ToolCatalogTest`（5）→ 合計 **153 tests**

### v4.10.0 (2026-12-28) - 字典測試取消鈕與 Dump 編輯器寫回

- **字典測試取消鈕**：`KeyManagementActivity` 加「取消字典測試」鈕（`btnDictCancel`）——等待貼卡時即可取消（顯示「已取消等待貼卡」）；測試中按取消 →「取消中…」防連按；結束一律收起並恢復掃描鈕；取消仍保留已找到金鑰並顯示「已取消（已驗證 N 扇區 · 找到 K 扇區 · 試 M 次 · T ms）」，有命中照常存金鑰庫
- **`KeyTester`**：`Result.verifiedSectors`、純函式 `buildResultSummary()`；`KeyTesterTest` 10 → 13
- **`WriteBackFlow` 共用元件**：差異預覽 → 確認框（含 trailer 勾選）→ trailer 二次確認（UID／`WRITE TRAILER`）→ 寫前備份 → 寫入＋讀回驗證 → 失敗問備份還原；`KeyManagementActivity` 與 `DumpEditorActivity` 共用；`WriteBackFlowTest`（7）
- **`DumpEditorActivity` 寫回卡片**：`onNewIntent` 收卡、只支援 1K／4K、金鑰取自金鑰庫同 UID profile、等待貼卡與寫入皆可取消、進度條＋狀態列
- **測試**：合計 **133 tests**

### v4.9.0 (2026-12-28) - 字典測試加速

- **`KeyTester` 加速**：`buildCandidates()`（上一扇區成功 key → 已找到金鑰快取 → 完整字典／快速模式前 20 把，大寫去重）、`promoteKey()`、`runCandidates()`（cancel 檢查、keyA／keyB 命中即停、進度回呼）、`QUICK_LIMIT = 20`；`test()` 新增 5 參數 `quickMode` 重載（保留 3／4 參數），每扇區先試上一扇區成功的 keyA／keyB，再試快取＋字典，每 16 把節流回報進度
- **`KeyManagementActivity`**：新增「快速模式（只試常見前 20 把＋上一扇區成功的 key）」勾選；進度顯示 `sector x/y · 本扇區 N 把 · 累計 M 把 · 找到 K`；完成結果依扇區排序並標「keyA 命中／keyB 命中」
- **測試**：`KeyTesterTest` 3 → 10 → 合計 **123 tests**
- **文件**：`docs/TESTING.md` 補字典測試加速／快速模式、寫回卡片、Dump 檢視編輯章節（勾選項 82 → 105）；README 同步

### v4.8.0 (2026-12-28) - Dump 檢視強化

- **`DumpView` 移植**：block hex／ASCII、`setBlockHex`、value block 解碼（補數檢查）、sector trailer 解碼（keyA／access bits C1C2C3＋補數／GPB／keyB）、權限文字（MF1S50 Table 7/8）、1K/4K 扇區版面、`describeBlock`／`describeSector`
- **`DumpEditorActivity`**：每個 block 顯示 hex＋ASCII，下面多一行解碼——
  - trailer：`Key A / GPB / Key B`、`Access xxxxxx`（補數不一致會標註）、`trailer 權限`，並列出本扇區各資料 block 的 `C1C2C3 + 權限`
  - value block：`value=… addr=…`
  - 一般資料 block：`C1C2C3 + 權限文字`
  - trailer 高亮改用 `sectorTrailerBlock()`（支援 4K 版面）；編輯對話框保留並驗證 32 hex、同步 `DumpStore`
- **測試**：`DumpViewTest`(9) → 合計 **116 tests**

### v4.7.0 (2026-12-28) - 寫回卡片與安全機制

- **寫回卡片**：`WritePlan`（寫卡計畫：哪些 block、trailer 排除、驗證比對、備份／還原計畫）、`CardWriter`（NFC I/O：寫前備份、逐扇區認證→`writeBlock`、讀回驗證、進度／取消）、`WriteDiff`（差異預覽）
- **UI**：`KeyManagementActivity` 加「寫回卡片（金鑰庫 dump）」——差異預覽確認框、勾 trailer 需輸入 UID／`WRITE TRAILER` 二次確認、寫前備份存 `ProfileStore` 備份槽、進度條＋取消、失敗問「要用備份還原嗎？」
- **測試**：`WritePlanTest`(12)、`WriteDiffTest`(8) → 合計 **107 tests**

### v4.6.0 (2026-12-28) - 金鑰庫與操作體驗收尾

- **金鑰庫**：`CardProfile`／`ProfileStore`／`MiniJson`／`ProfileArchive`（`filesDir/profiles/<uid>.json`、整庫 zip 匯出／匯入、備份槽）；`KeyManagementActivity` 字典測試自動存、同 UID 自動載入、「金鑰庫」列表（點載入／長按刪除）、「匯出庫」「匯入庫」；`KeyRecoveryActivity` nested／darkside／hardnested 成功也寫入
- **操作體驗**：`KeyRecoveryActivity`／`AuthMapActivity` 進度條＋取消鈕（「已取消（已驗證 N）」）＋執行中 disable 按鈕；字典掃描進度（`sector x/y · 已試 N 把金鑰 · 找到 M`）；`KeyTester.test()` 加 `AtomicBoolean cancel` 重載與 `progressLine()`
- **`AdvancedKeyManagerActivity`**：可從檔案載入 `.mfd`／`.keys`（顯示金鑰數）並匯出 `.keys`
- **文件**：新增 `docs/TESTING.md` 真機驗收清單（主頁／工具箱 5 類 28 個／金鑰／HCE／已知限制）
- **測試**：新增 `KeyTesterTest`(3)、`ProfileStoreTest`(6)、`ProfileArchiveTest`(6) → 合計 **87 tests**
- 修正 `KEY_ENTRIES` 一筆長度錯誤（14 碼）的舊金鑰

### v4.5.0 (2026-12-28) - 金鑰核心 + 卡片模擬專精

- **金鑰核心移植**：`Crapto1`、`NestedAttack`、`DarksideAttack`/`DarksideCore`/`DarksideSample`、`HardnestedSample`/`HardnestedCore`、`KeyDictionary`、`NfcUid`；`KeyTester` 併入新版 API（逐扇區字典測試＋讀 dump）
- **UI 接線**：`KeyRecoveryActivity`（Nested／Darkside／hardnested 樣本）、`KeyManagementActivity`（字典測試＋載入 `.keys`/`.mfd`＋M1T `auto_keys`＋匯出 `.mfd`/`.keys`）、`AuthMapActivity`（逐扇區 Key A/B）
- **卡片模擬**：`NdefItem`/`NdefCodec`（多筆 NDEF）、`HceSimulationService` 0xD6 外部寫入解析回記錄清單、`ApduScript`+`HceApduService`（自訂 AID `A0000002471001`／APDU 腳本，未命中 `6D00`）
- **常見金鑰字典**：`res/raw/keys_known.txt` 605 把（＋內建 83 把）
- 測試：`Crapto1Test`／`DarksideAttackTest`／`HardnestedCoreTest`／`HardnestedSampleTest`／`KeyDictionaryTest`／`NdefCodecTest`／`ApduScriptTest`，共 **72 tests**

### v4.4.0 (2026-12-28) - 工具箱分類收納

- **工具箱改為分類收納**：`ToolsActivity` 上方保留 4 張快速工具卡（Access Conditions／Value Block／BCC／Hex+ASCII），下方改為分類按鈕
- 新增 `ToolCatalog`（分類目錄）與 `ToolsCategoryActivity`（第二層清單），**84 個原有按鈕的標籤與目標 Activity 不變**
- 移除 5 個舊分類（50 個入口）：NDEF 與 QR 工具、標籤讀寫、金融卡與識別、任務自動化、NFC 生活工具
- 再隱藏 6 個：NFC 保險庫、應用程式封鎖器、PC Companion、記憶體地圖、背景 NFC 監控、存取條件解碼器（與快速工具卡重複）
- 貼卡快速選單由 10 項縮為 5 項（標籤資訊／記憶體 Dump／卡片指紋／NFC 流量監聽／金鑰管理）
- 最終工具箱：**5 類 28 個工具**；所有 Activity 與 manifest 宣告都保留（未刪任何功能）
- 建置：JDK 17（`JAVA_HOME=temurin17`）可同時跑 `assembleDebug` 與 `assembleRelease`；release 簽章讀 `keystore.properties`（不進版控）

### v4.3.1 (2026-06-21) - NFC 全功能工具箱版

**16+ 項新功能：**
- HCE NDEF 模擬 (文字/網址/電話/簡訊)
- NFC 背景監控 + CSV 日誌 + 桌面小工具
- TaskExecutor 擴充 200→280 動作
- PlaceholderEngine 佔位符系統
- TTS/手電筒/媒體控制/NFC 保險庫/標籤盤點/週期計數
- NFC Webhook/鬧鐘/打卡工時/NFC2QR
- 輔助使用切換/App 封鎖/設定檔管理/報告匯出
- ICODE SLIX (ISO 15693) / 原廠簽章檢查
- 批次寫入強化 (CSV + PlaceholderEngine)
- 工具箱 9 大類重新分類
- BaseNfcActivity Reader Mode 根除系統對話框

### v4.3.0 - EMV & Advanced NTAG Edition
EMV 信用卡、NTAG 進階工具、廠商區塊寫入、NFC 流量監聽

查看完整變更：[CHANGELOG.md](CHANGELOG.md)

---

## 從原始碼編譯

```bash
git clone https://github.com/js0935/HeliRFID.git
cd HeliRFID
# 需要 JDK 17（JDK 21 與 Gradle 8.0 不相容）
export JAVA_HOME=<JDK 17 路徑>
./gradlew assembleDebug     # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # APK: app/build/outputs/apk/release/app-release.apk（需 keystore.properties）
```

### 簽章（Release）

`app/build.gradle` 的 `signingConfigs.release` 會讀專案根目錄的 `keystore.properties`（**不進版本控制**）：

```properties
storeFile=keystore/helirfid-release.jks
storePassword=***
keyAlias=helirfid
keyPassword=***
```

沒有 `keystore.properties` 時 release 會用 debug 簽章或編譯失敗，請自備 keystore。
`app/proguard-rules.pro` 有 `-keep class com.helirfid.*Activity`（工具箱用 `Class.forName` 動態啟動 Activity）。

詳細開發資訊請參閱 [DEVELOPMENT.md](DEVELOPMENT.md)

---

## 技術資訊

| 技術 | 版本 |
|------|------|
| 開發語言 | Java 8 |
| 最低 SDK | Android 6.0 (API 23) |
| 目標 SDK | Android 14 (API 34) |
| Gradle | 8.0 |
| AGP | 8.1.0 |
| Material Design | 1.11.0 |

### 專案規模

- Java 檔案：161 個（另 24 個單元測試檔）
- Activities：96 個（manifest 宣告 95 個）
- Services：5 個
- Receivers/Providers：2 個（1＋1）
- 工具箱功能：28 項（5 大分類）

---

## 測試

**真機驗收清單**（每項可勾選、預期結果、已知限制）：**[docs/TESTING.md](docs/TESTING.md)**

```bash
export JAVA_HOME=<JDK 17>
./gradlew test     # 312 tests（Crapto1 / DarksideAttack / HardnestedCore / HardnestedSample /
                   #   KeyDictionary / KeyRecoveryPlanner / KeyTester / KeyCandidates / DumpSyncSingleKey / DumpReadUi / DumpExport / NdefCodec / ApduScript / ApduTemplates / ApduHitLog / ApduRuleStats / ProfileStore /
                   #   ProfileArchive / WritePlan / WriteDiff / WriteBackFlow / DumpView / ToolCatalog / WriteUi）
```

| 測試類別 | 內容 |
|---|---|
| `Crapto1Test`（9） | Crypto1 / LFSR recovery 32·64 / rollback（C 版向量比對） |
| `DarksideAttackTest`（9） | DarksideCore 候選與金鑰推導、DarksideSample parse/serialize、attackOffline |
| `HardnestedCoreTest`（16） | hardnested 核心（C 版向量）：keystream、候選數、parity 過濾、候選→key、多樣本交集 |
| `HardnestedSampleTest`（14） | 樣本 parse/serialize round-trip、壞輸入、統計 |
| `KeyDictionaryTest`（10） | 內建字典、MCT `.keys`、M1T `.mfd`（1K/4K）、auto_keys 檔名規則、`res/raw/keys_known.txt`；方向 AP `parseKeysTextStats`（正規化大寫去重保留首次順序、`validCount`／`invalidCount`／`duplicateCount` 統計、null／空字串回空、結果不可修改） |
| `KeyRecoveryPlannerTest`（16） | 方向 AP 金鑰恢復純邏輯：`merge`（null 輸入回空、正規化大寫去重保留首次標籤、非法計數、labels 不足／null 用 `""`、首個空標籤不被覆蓋、不改動輸入、結果不可修改）、`missingSectors`（一般／null（含 null 元素）／超界／負數／sectorCount <= 0、4K 40 扇區）、`formatSectorList`（空與全負數回「無」、單一／2 個逗號分隔／3 個以上壓縮 `a–b`／混合／未排序與重複／忽略負數）、`missingSummary`（尚未取得扇區數／全部找到／0 找到／部分／4K）、`nextStep`（0 扇區、0 把、部分、全部、超過與負數夾住、4K） |
| `KeyTesterTest`（13） | 進度文字、舊 `KEY_ENTRIES` 表完整性；候選排序（上一扇區 key→快取→字典）、快速模式前 20 把、`promoteKey`、`runCandidates`（keyA/keyB 命中、取消、進度回呼）、`buildResultSummary`（完成／取消摘要、排序與 keyA/keyB 標記） |
| `KeyCandidatesTest`（18） | `KeyCandidates.forSector`（金鑰庫同扇區→其他→上一扇區→base 順序、大寫去重、非法金鑰略過、hex→bytes）、方向 AI `sourceMap`（正規化並保留第一個 label、重複金鑰即使首個 label 為空也不覆蓋、非法／null 略過、labels 不足或 null 用 `""`、不改動傳入清單）、`labelFor`（命中／fallback／非法 hex／空白 label／null sources 或 fallback）、`CardProfile.updateProfileBlock` 邊界、`DumpSync`（完整 dump 建立／覆蓋、部分讀取只更新已讀 block 與金鑰、不覆蓋殘缺 dump、無金鑰不建檔、小 profile 擴充 4K） |
| `DumpSyncSingleKeyTest`（11） | 方向 AJ 單把金鑰寫回：`trailerBlockIndex` 邊界（0→3、1→7、15→63、31→127、32→143、39→255、-1／40／極值越界→-1）、`singleKeyResult`（keyA／keyB 只設單邊、trailer clone 進 `readBlocks` 且不加入 `completeSectors`、trailer null／長度非 16 不進 readBlocks、非法 sector／sectorCount／keyHex 回 null、4K 扇區 trailer）、`DumpSync.apply` 搭配（全新 profile dump 保持 0 bytes、既有 profile 只更新 trailer block、keyB 不覆蓋既有 keyA、keyA 保留既有 keyB） |
| `DumpReadUiTest`（15） | 方向 AL Memory Dump 讀卡進度純邏輯：`percent`（total <= 0／done <= 0 → 0、done >= total → 100、部分截斷、大數以 long 不溢位）、`formatProgress`（0 起算轉 1 起算、sectorCount <= 0「準備讀取…」、sectorIndex 越界夾住、keyTried 負數／超過 keyTotal 夾住、keyTotal 負數視 0）、`formatSummary`（完成／取消 × saved true／false 後綴「 · 已更新金鑰庫」）、`formatFailure`（null／空白 →「讀取失敗: 未知錯誤」、前後空白 trim、正常訊息） |
| `DumpExportTest`（16） | 方向 AM Memory Dump 匯出／匯入純邏輯：`parseHexBlock`（大小寫、空白／冒號分隔可解析；null／空／長度不對／奇數／非 hex／中文失敗列／全形字元回 null）、`toBin`（null／空清單與全失敗列回 0 bytes、2 扇區 32 block 完整 dump 512 bytes 且 offset 正確、失敗列／缺失 block 補 0 且後續 offset 不變、sector／block < 0 略過、重複 block 後者覆蓋）、`toEml`（空清單／全失敗回空字串、2 扇區完整 dump 的 `+Sector: 0／1`＋空行＋每扇區 4 行 32 碼 hex＋換行格式、失敗／缺失 block 補 32 個 `0` 且行數不變、4K 扇區 32 輸出 16 行）、`parseEml`（null／空／空白回 0 bytes、`parseEml(toEml(items))` 與 `toBin(items)` round trip（含部分失敗）、裸 hex 小寫／含空白分組可解析、舊 `Block: HEX`／`0: HEX` 可解析、`+Sector:`／`#`／空行／失敗文字／非 hex／奇數略過）、`hasExportableData`（null／空／全失敗／非法 sector 為 false；有有效 block 為 true） |
| `NdefCodecTest`（10） | NDEF 多筆編解碼（TNF、語言碼、URI 前綴表）、prefs 往返 |
| `ApduScriptTest`（26） | APDU 腳本解析、最長前綴、未命中 null、hex 工具；行尾 `#`／`//` 註解不進回應；`validate` 六類錯誤原因與行號（缺少 `=`／空前綴／前綴非 hex／前綴奇數／回應非 hex／回應奇數）、多行行號、合法腳本與 parse 行數一致；嚴格分隔（只允許空白／冒號）；`isValidApduHex`；`explainHex`（命中行號／前綴／回應、空回應、無行號舊 Entry、未命中 6D00、格式錯誤）；`Entry.line` 原始行號與舊建構子 line=0；`matchEntry`（最長前綴命中 Entry 的 line／prefix／response、短前綴、未命中／空腳本／null 回 null）
| `ApduTemplatesTest`（11） | 方向 AO HCE APDU 預設範本純邏輯：`all()` 非 null／至少 4 個且含 4 個指定範本、跨次呼叫內容一致、清單不可修改（add／remove 丟 `UnsupportedOperationException`）、各範本欄位非 null 非空且名稱不重複、`aidHex` 只含 hex／大寫／偶數長度 5–16 bytes、`ApduScript.validate(script)` 無錯誤、解析至少 1 條規則且含 `00A40400` 開頭並含該 AID 的選卡規則（回應 9000）、以實際 AID 長度組出的 SELECT APDU 可命中回 9000、`findByName` 4 個名稱各自命中、未知／前後空白／大小寫不同回 null、null／空字串／空白回 null |
| `ApduHitLogTest`（25） | 實機 APDU 命中紀錄純邏輯：matched／missed 儲存往返與 hex 正規化（小寫／空白／冒號轉大寫去分隔）、`fromStorage` 非法輸入（null／空／欄位不足或過多／數字格式錯／matched 非 0／1／hex 欄位非法）回 null、小寫 hex 正規化、`toStorage(null)` 空字串、`toDisplay`（命中含時間／行號／前綴／回應＋第二行 APDU、空回應「（空，僅回狀態字）」、line≤0 省略行號、未命中 6D00、null「尚無實機 APDU 紀錄」）、`formatSummary`（無紀錄／計數＋最近）、`formatTime`（指定 GMT+8／GMT 與預設時區）；方向 AE 最近 10 筆歷史：`pushEntry`（最新在 index 0、不改動傳入清單、limit 截斷最舊、`limit <= 0` 回空、`e == null` 原樣套 limit、略過 null）、`encodeHistory`／`decodeHistory`（多筆順序往返、非法／空行略過、limit 截斷、null／空字串、略過 null）、`toDisplayList`（空清單「尚無實機 APDU 紀錄」、`#N` 編號、跳過 null 且編號連續、max 截斷、max≤0 不截）、多筆 `formatSummary`（空清單／計數＋`#1` 最新、最多 10 筆）；單筆 `formatSummary` 保留「最近：」格式 |
| `ApduRuleStatsTest`（21） | APDU 規則命中統計純邏輯：`bump`（新 key 為 1、既有 +1、不改動傳入 map、前綴正規化小寫／空白／冒號、null／空／非 hex 原樣回新 map、超過 maxRules 淘汰次數最少者、同次數淘汰最早加入者、既有 key 遞增不淘汰、maxRules ≤ 0 不限制、null 值視 0）、`encode`／`decode`（次數 desc＋前綴 asc 排序、round trip、前綴正規化與重複相加、非法行略過、null／空字串、encode 略過 null／空 key 與非正數）、`formatTop`（空 map「尚無規則命中統計」、名次格式 `1. 前綴 · N 次`、max 截斷、max ≤ 0 全部）、`totalHits`（加總、null／負數視 0、空 map） |
| `ProfileStoreTest`（10） | `CardProfile` JSON round-trip、`ProfileStore` save/load/list/delete、備份槽、有 dump profile 篩選（≥16 bytes）、載入清單項目文字（UID／卡型／扇區數／金鑰數／dump bytes／更新時間）、存回 profile 更新 dump |
| `ProfileArchiveTest`（6） | 整庫 zip 匯出/匯入 round-trip、同名覆蓋、壞 zip、zip-slip |
| `WritePlanTest`（12） | 寫卡計畫（trailer 排除／含 trailer、keyA/keyB 選擇、4K 版面）、驗證比對、備份／還原計畫 |
| `WriteDiffTest`（8） | 寫卡前差異預覽（相同／不同 block、trailer 比對、null／長度不足、空計畫） |
| `WriteBackFlowTest`（7） | 共用寫回流程純邏輯：`sectorsForBlocks`（只收 1K 64／4K 256）、確認框訊息、trailer 二次確認（UID／`WRITE TRAILER` 忽略大小寫）、差異預覽提醒、備份 profile、寫入／還原結果與「是否詢問備份還原」規則 |
| `DumpViewTest`（9） | block hex/ascii、`setBlockHex`、value block 解碼、trailer（keyA/access bits 補數/keyB）、權限文字、扇區版面 |
| `ToolCatalogTest`（5） | 工具箱 5 分類／28 項與各分類數量、分類說明反映現行功能（字典測試／金鑰庫／寫回／APDU／0xD6）、標籤與 Activity 唯一、`findById` 邊界、`activity_help.xml` 動態版本（無寫死 v4.1.0）＋十章節關鍵字（含 hardnested 樣本格式、4 個 APDU 範本、缺漏扇區／下一步建議、快速排錯）與全部 28 項工具 |
| `WriteUiTest`（15） | 寫入背景流程純邏輯：`formatProgress`（正常範圍／tried 超過 total 夾住／負值夾 0／total ≤ 0「嘗試金鑰中…」）、`formatSteps`（正常範圍／done 超過 total 夾住／負值夾 0／total ≤ 0「label…」／null 或空 label 用「進度」）、`resultText`（成功×無 profile／已更新 dump／dump 未更新、取消與錯誤原樣回傳、不同 block 不視為成功、null → 空字串） |

**字典測試加速**：每扇區先試上一扇區成功的 keyA／keyB，再試已找到金鑰快取 → 完整字典；勾「快速模式」只試常見前 20 把（＋上一扇區成功的 key），適合先快速掃常見卡，找不到再取消勾選跑完整字典。

---

## 常見問題

**Q: 應用程式免費嗎？**
A: 是的，HeliRFID 完全免費且開源 (MIT License)。

**Q: 需要網路連線嗎？**
A: 主要功能皆離線運作；NFC Relay 中繼等透過網路的功能才需要連線。

**Q: 支援哪些卡片？**
A: MIFARE Classic／Ultralight、NTAG 系列、DESFire、FeliCa、ISO 14443 A/B、ISO 15693；另可透過 USB 連接 ACR122U 外接讀卡器。

**Q: 應用程式會上傳資料嗎？**
A: 不會，所有資料僅儲存在您的手機上。

---

## 貢獻與支援

我們歡迎您的貢獻！
- Fork 專案並提交 Pull Request
- 回報問題：[GitHub Issues](https://github.com/js0935/HeliRFID/issues)

詳細指南請參閱 [CONTRIBUTING.md](CONTRIBUTING.md)

---

## 授權

本專案採用 [MIT License](LICENSE) 授權。

```
Copyright (c) 2025-2026 禾秝軟體開發團隊 (HeliRFID Development Team)
```

---

<div align="center">

**Made with ❤️ by [禾秝軟體開發團隊](https://github.com/js0935)**

[⬆ 回到頂部](#helirfid---nfc-全功能工具箱)

⭐ 如果喜歡這個專案，請給我們一顆星星！

</div>