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

### [4.17.0] - 2026-12-28 - HCE APDU 範本、金鑰恢復徹底化與使用說明全面擴充

#### 新增

- **HCE 自訂 AID／APDU 腳本加入「載入範本」（方向 AO）**：新增純邏輯 `ApduTemplates`（不 import Android）：`Template`（`name`／`note`／`aidHex`／`script`）、`all()`（不可修改清單，提供 4 個可直接用範本：NDEF Type 4 基本 `D2760000850101`、EMV 支付（Visa AID）`A0000000031010`、ISO 7816 通用選卡 `A0000006472F0001`、門禁自訂 AID 起手式 `F001020304050607`；每個 script 通過 `ApduScript.validate` 且有 `00A40400` 選 AID 規則）、`findByName(name)`（名稱完全相符，null／找不到回 null）；`activity_hce.xml` 新增 `btnHceApduTemplate`「載入範本」；`HceActivity.showTemplatePicker()` 以 AlertDialog 標題「APDU 範本」列出 4 個「name — note」選項與取消鈕，`applyTemplate(t)` 只填入 AID／腳本編輯區、狀態列顯示「已載入範本「name」（尚未儲存，請確認後按儲存 APDU 腳本）」、清空測試 APDU 結果，不自動儲存／不註冊 AID／不動實機紀錄與統計
- **金鑰恢復徹底化（方向 AP）**：新增純邏輯 `KeyRecoveryPlanner`（不 import Android）：`DictionaryMerge`／`merge(hexKeys, labels)`（`KeyCandidates.normalize` 正規化大寫、去重、保留首次出現與首個來源標籤（首次為空也不覆蓋）、統計 `total`／`unique`／`invalid`／`duplicates`、回傳不可修改清單與 map、不改動傳入清單）、`missingSectors(sectorCount, found)`（0..sectorCount-1 缺漏扇區升冪，found 超界／負數／null 安全、sectorCount <= 0 回空清單）、`formatSectorList`（排序去重、連續 ≥3 壓縮 `a–b`、2 個以逗號分隔、空或全負數回「無」）、`missingSummary`（「已找到 x/y 扇區 · 尚缺 N 個：…」／「全部 y 個扇區已找到金鑰」／sectorCount <= 0「尚未取得扇區數（請貼卡掃描）」）、`nextStep`（0 扇區→先掃卡；0 把→Darkside／hardnested；部分→Nested／hardnested；全部→可寫回金鑰庫或儲存；foundCount 夾在 0..sectorCount）；`KeyDictionary.ParseStats`／`parseKeysTextStats`（解析 `.keys` 文字統計 `validCount`／`invalidCount`／`duplicateCount`，大寫去重保留首次順序、回傳不可修改清單）；`KeyManager.loadKeysStats`（UTF-8 讀檔，`loadKeys` 改走同一解析）；`KeyRecoveryActivity`：載入多個 `.keys` 統計重複／無效並顯示於狀態列、字典候選以 `KeyRecoveryPlanner.merge` 去重統計並於結果顯示「候選字典：T 把 · 去重後 U 把 · 無效 I 已略過」、掃描／Nested／Darkside／hardnested（已掃描目前卡片時）結果附缺漏扇區摘要與建議下一步、Nested／Darkside 完成狀態列附缺漏摘要
- **App 內使用說明全面擴充（方向 AQ）**：`activity_help.xml` 擴充為十章——新增「使用前須知與快速上手」（版本動態顯示、首次使用步驟、建議金鑰恢復流程、安全前提）；金鑰模組補自訂字典檔位置與格式、多字典載入統計、缺漏扇區摘要與下一步建議、Nested／Darkside／hardnested 流程與結果寫回規則，並新增「hardnested 樣本檔格式（KEY=VALUE）」卡片（範例、`auth=nt:ntEnc:par` 欄位定義、512 筆上限、2 筆不同 nt 才易收斂、外部工具輸出需轉檔）；HCE 章節改為條列並詳列 4 個 APDU 範本的 AID／指令／示範回應與載入規則；已知限制補 hardnested 格式限制、CPU 求解、HCE 0xD6 offset 0、APDU 靜態回應、本機資料備份提醒；新增「十、快速排錯」涵蓋貼卡、字典、Nested／Darkside、hardnested 匯入、金鑰庫、HCE、APDU 未命中、Dump 匯入、寫回失敗與金鑰庫備份
- **測試**：新增 `ApduTemplatesTest`（11，方向 AO）、`KeyRecoveryPlannerTest`（16，方向 AP）；`KeyDictionaryTest` 7 → 10；`ToolCatalogTest` 說明頁關鍵字補新章節（仍 5 tests）；合計 282 → **312 tests**（24 個測試檔）

#### 變更

- **版本**：versionName 4.16.0 → **4.17.0**、versionCode 25 → **26**
- **KeyManager 字典讀取**：新增 `loadKeysStats`（UTF-8、MCT `.keys` 同一規則：`#`／`//` 註解、空白／逗號／分號分隔、一行可多把、大小寫皆可、大寫去重、略過並統計無效 token）；`loadKeys` 改走同一解析
- **KeyRecoveryActivity 狀態與結果**：多檔 `.keys` 狀態列顯示「（K 個檔案，載入 M 把 · 重複 D 已略過 · 無效 I 已略過）」；結果上方顯示候選字典統計、缺漏扇區摘要與「建議下一步」；Nested／Darkside 完成後同步重繪結果區並於狀態列附缺漏摘要
- **README／發佈說明**：版本徽章、最新版本與下載連結更新至 v4.17.0；新增「本次更新亮點（v4.17.0）」；金鑰模組與 HCE 章節更新；版本資訊改為正式 v4.17.0 條目；測試章節 312 tests（`ApduTemplatesTest` 11、`KeyRecoveryPlannerTest` 16、`KeyDictionaryTest` 10）與專案規模 Java 161 個／測試檔 24 個

#### 修復

- **`KeyManager.loadKeys` 非 hex 字元可能產生錯誤金鑰**：舊版去除空白後只檢查長度 12，非 hex 字元以 `Character.digit` 取值可能組出非預期 bytes；現改為 `KeyDictionary.parseKeysTextStats` 同一規則，只接受合法 12 碼 hex 並統計無效行
- **`.keys` 半形空格以外的分隔與註解**：舊版只支援一行一把、只去掉空格；現支援逗號／分號／多把一行與 `#`／`//` 註解，與字典測試共用同一解析

#### 文件

- **`activity_help.xml`**：十章完整使用說明（快速上手、金鑰模組步驟、hardnested 樣本格式範例與欄位說明、4 個 APDU 範本清單、已知限制、快速排錯）
- **`README.md`**：v4.17.0 版本資訊、亮點、HCE／金鑰模組段落、測試與規模
- **`docs/TESTING.md`**：版本更新至 v4.17.0（versionCode 26）、App 版號範例 v4.17.0 (26)、說明頁十章節驗收更新；測試數維持 312 tests
- 版本 4.17.0（versionCode 26）

---

### [4.16.0] - 2026-12-28 - Memory Dump 讀取進度取消與匯出匯入互通

#### 新增

- **MemoryDumpActivity 讀卡加入進度列、狀態文字與取消鈕（方向 AL）**：新增純邏輯 `DumpReadUi`（不 import Android）：`percent(done, total)`（total <= 0 或 done <= 0 → 0、done >= total → 100、其餘以 long 計算避免溢位）、`formatProgress(sectorIndex, sectorCount, keyTried, keyTotal)`（sectorCount <= 0 →「準備讀取…」；扇區 1 起算並夾在 1..sectorCount、keyTried 夾在 0..keyTotal、keyTotal 負數視 0；格式「讀取 Sector x/y · 金鑰 a/b」）、`formatSummary(cancelled, okSectors, sectorCount, keyAHits, keyBHits, saved)`（「已取消：成功 x/y 扇區（keyA a · keyB b）」／「讀取完成：成功 x/y 扇區（keyA a · keyB b）」，saved 時尾接「 · 已更新金鑰庫」）、`formatFailure(message)`（null／空白 →「讀取失敗: 未知錯誤」，其餘 trim 後「讀取失敗: 」＋訊息）；`activity_memory_dump.xml` 新增 `pbDumpRead`（水平進度列、預設 max 100、預設隱藏）、`txtDumpReadStatus`（12sp monospace 多行、預設「準備讀取…」、預設隱藏）、`btnDumpReadCancel`（「取消」、預設隱藏）；`MemoryDumpActivity` 的 `startRead` 重設 `cancelRead` 並在背景以節流 `ProgressListener` 更新進度（每扇區開始 0/N、`tried == 1`／`tried == candidates.size()`／`tried % 8 == 0`、命中時；UI 執行緒且 `!isFinishing() && !isDestroyed() && reading.get()` 才更新；進度列 max 為扇區數、progress 為已完成扇區數）；取消鈕按下後設 `cancelRead`、停用按鈕並顯示「取消中…」；扇區開始前、每把認證前、每 block 讀取前檢查取消（被取消扇區不加入 `completeSectors`）；取消後仍保留已讀 block 與已命中金鑰並照常 `DumpSync.apply` 寫回金鑰庫，摘要為「已取消：成功 x/y 扇區（keyA a · keyB b）」（有寫入時加「 · 已更新金鑰庫」）；例外改用 `DumpReadUi.formatFailure`；背景 `finally` 收尾 `reading`、完成回 UI 前檢查 `isFinishing() || isDestroyed()`，`onDestroy` 設定 `cancelRead` 自動取消；新增 `DumpReadUiTest`（15）
- **Memory Dump 匯出格式修正與 Dump 編輯器匯入互通（方向 AM）**：新增純邏輯 `DumpExport`（不 import Android）：`parseHexBlock(data)`（移除空白與冒號後須為 32 碼 hex，大小寫皆可，否則 null）、`toBin(items)`（只取 sector >= 0／block >= 0／合法 16 bytes hex 的項目，真正原始二進位並以 block 索引對齊，長度 (最大有效 block + 1) × 16，失敗／跳號位置補 0x00、不輸出失敗文字列，重複 block 後者覆蓋，全無效回 0 bytes）、`toEml(items)`（有效 block 依扇區分組、block 升冪，每扇區 `+Sector: n`＋空行＋每 block 一行 32 碼大寫 hex，一般扇區 4 行、4K 扇區 32–39 16 行，失敗／跳號位置補 32 個 0，扇區間空行）、`parseEml(content)`（容錯不丟例外：略過空行、`+`／`#` 行與失敗文字；相容裸 hex 行（可含空白分組、小寫）與舊 `Block: HEX`／`0: HEX` 格式（冒號後緊接空白），非 hex／奇數長度略過，資料 bytes 依序串接）、`hasExportableData(items)`；`MemoryDumpActivity.exportDump` 改寫真二進位 `.bin`（`toBin`，成功訊息加註「原始二進位 N bytes」）／UTF-8 標準 `.eml`（`toEml`，成功訊息加註「標準 EML」），無有效 block 顯示「沒有可匯出的有效區塊」，不再輸出失敗文字列與舊 `S01 B02:` 文字行；`DumpEditorActivity.importDumpFile` 的 `.eml` 分支改用 `DumpExport.parseEml`，解析為 0 bytes 時提示「匯入失敗: 檔案沒有可解析的區塊」且不清掉目前資料，非 `.eml` 維持 `loadDump(fileBytes)`；新增 `DumpExportTest`（16）
- **測試**：`DumpReadUiTest`（15）→ 測試 251 → 266；`DumpExportTest`（16）→ 測試 266 → **282 tests**

#### 變更

- **版本**：versionName 4.15.0 → **4.16.0**、versionCode 24 → **25**
- **MemoryDumpActivity 讀取流程**：背景讀卡改為顯示進度列／狀態文字／取消鈕，取消後保留已讀 block 與已命中金鑰、已命中金鑰仍寫回金鑰庫，完成或取消後進度列／狀態文字／取消鈕自動隱藏並恢復按鈕；離開畫面自動取消，UI 更新前檢查 Activity 是否 finishing／destroyed
- **MemoryDumpActivity 匯出**：`.bin` 改為原始二進位（每 block 16 bytes、維持 block 對齊，未讀到或失敗的 block 以 00 補齊）；`.eml` 改為標準文字（`+Sector:` 標頭＋每 block 一行 32 碼 hex），可直接被 Dump 編輯器重新匯入；匯出前先以 `hasExportableData` 檢查是否有有效 block
- **DumpEditorActivity 匯入**：`.eml` 解析改走 `DumpExport.parseEml`，支援外部標準 `.eml` 裸 32 碼 hex 行、舊 `Block: HEX`／`0: HEX` 格式，空／無效 `.eml` 不再清掉目前資料

#### 修復

- **`.bin` 匯出實為文字行**：原本輸出 `S%02d B%02d: <hex>  <desc>` 文字，Dump 編輯器以原始 bytes 匯入無法互通；現已改為真正原始二進位，可用 Dump 編輯器匯入且 block 內容一致
- **`.eml` 裸 hex 行被匯入解析丟棄**：原本匯入只接受含 `": "` 並 split 成兩段的行，標準 `.eml` 裸 hex 行全被丟掉導致 0 bytes；現已可正確解析標準格式與舊格式
- **失敗列被當資料匯出**：原本未濾掉資料為「讀取失敗: …」的列，會把失敗文字寫進匯出檔；現已只採用合法 16 bytes hex 的 block，失敗／Error 列不輸出，失敗位置以 00／32 個 `0` 補齊

#### 文件

- **`activity_help.xml`**：Memory Dump 章節補進度列／「讀取 Sector x/y · 金鑰 a/b」／取消（保留已讀 block 與已命中金鑰、已取消摘要、離開畫面自動取消）、`.bin` 原始二進位／`.eml` 標準格式與 Dump 編輯器互通／失敗列不輸出／無有效 block 擋下；Dump 編輯器章節補 `.bin`／標準 `.eml` 匯入格式與空檔提示
- **`README.md`**：Memory Dump／Dump 編輯器／金鑰庫整合段落補進度列、取消鈕與匯出匯入互通；版本資訊由 master 未發佈段改為正式 v4.16.0 條目（方向 AL＋AM）；測試章節 282 tests（`DumpReadUiTest` 15、`DumpExportTest` 16）；專案規模 Java 159 個、測試檔 22 個
- **`docs/TESTING.md`**：1.2 Memory Dump 手動驗收（進度列／取消、`.bin` 1024／4096 bytes 可被 Dump 編輯器匯入、`.eml` 匯入 block 數一致、部分失敗補 0、只有失敗列時擋下）與 4 Dump 編輯器（外部標準 `.eml` 可匯入、空／無效 `.eml` 不清資料並提示失敗）更新；版本 v4.16.0（versionCode 25）／282 tests 同步
- 版本 4.16.0（versionCode 25）

---

### [4.15.0] - 2026-12-28 - 金鑰恢復整合金鑰庫、keyB 與 DumpSync

#### 新增

- **KeyRecoveryActivity 字典掃描對齊方向 N（方向 AI）**：`KeyCandidates` 新增 `sourceMap(hexKeys, labels)`（合法金鑰正規化 → 第一個來源標籤；非法／null 略過；labels 不足或 null 用 `""`；重複金鑰保留先出現 label；不改動傳入清單）與 `labelFor(sources, candidateHex, fallback)`（命中且非空白回該 label，否則回 fallback，fallback null → `""`）；`KeyRecoveryActivity.recoverKeys` 在 UI 執行緒先讀 `editPattern` 並建構候選：既有 `knownKeys`（內建＋605 常見＋檔案金鑰）＋`KeyManager.loadAutoKeys`（非法值略過，來源「MIFARE 自動金鑰」）＋暴力金鑰（來源「自訂暴力破解」，排最後），以 `sourceMap` 建來源表；每扇區用 `KeyCandidates.forSector(profile, sector, lastGoodKeyHex, base)`（金鑰庫同扇區 keyA／keyB → 金鑰庫其他扇區 → 上一扇區成功金鑰 → 常見／內建／檔案 → 自動金鑰 → 暴力），每把先 `authenticateSectorWithKeyA` 失敗再 `authenticateSectorWithKeyB`，成功才讀 trailer 並標示來源與「命中方式：keyA／keyB」、更新 `lastGoodKeyHex`；掃描結束以 `DumpSync.apply` 寫回金鑰庫（`rr.keyA`／`rr.keyB` 取自 trailer、只把已讀 trailer 放進 `readBlocks`、不加入 `completeSectors`；既有 dump 僅更新已讀 trailer block、全新 profile dump 保持 0 bytes、不產生零填充假 dump），完成狀態加「已更新金鑰庫」
- **KeyRecoveryActivity Nested／Darkside／hardnested 統一走 DumpSync（方向 AJ）**：`DumpSync` 新增 `trailerBlockIndex(sector)`（0–31 → `sector * 4 + 3`、32–39 → `128 + (sector - 32) * 16 + 15`、超出回 -1）與 `singleKeyResult(sectorCount, totalBlocks, sector, keyHex, isKeyA, trailerBytes)`（`KeyCandidates.normalize`；只設 keyA 或 keyB 單邊、不覆蓋既有另一側金鑰；trailer 16 bytes clone 進 `readBlocks`、不加入 `completeSectors`；非法參數回 null）；`KeyRecoveryActivity.recordKey(uid, sector, keyHex, isKeyA, trailerBytes)` 改用 `DumpSync.singleKeyResult`＋`DumpSync.apply` 寫回金鑰庫（成功時結果附加「（已更新金鑰庫）」；uid 空或寫入失敗仍更新畫面），移除舊 `saveProfileKey`；Nested／Darkside 以 `KeyTester.readSectorWithKey` 讀扇區取出 trailer block（讀不到只更新金鑰、不影響結果）；hardnested 貼卡驗證成功直接由驗證 dump 取 trailer、離線樣本以 `sample.uid` 寫入；既有 profile 只更新該扇區 trailer block 與單側金鑰、全新 profile 不產生零填充假 dump
- **測試**：`KeyCandidatesTest` 11 → 18（方向 AI：`sourceMap`／`labelFor` 7 個新測試）；新增 `DumpSyncSingleKeyTest`（11，方向 AJ：`trailerBlockIndex` 邊界、`singleKeyResult` 單邊設定／trailer clone／非法參數／4K、`DumpSync.apply` 搭配）；合計 233 → 240 → **251 tests**

#### 變更

- **版本**：versionName 4.14.0 → **4.15.0**、versionCode 23 → **24**
- **KeyRecoveryActivity 字典掃描**：候選順序改為金鑰庫優先、每把自動嘗試 keyA／keyB、加入 `auto_keys` 與自訂暴力金鑰（排最後）；結果多一行「命中方式：keyA／keyB」；寫回統一改走 `DumpSync.apply`（更新 keyA／keyB 與已讀 trailer block、不覆蓋其他既有 dump、全新卡不留零填充假 dump）
- **KeyRecoveryActivity Nested／Darkside／hardnested 寫回**：統一改走 `DumpSync.singleKeyResult`＋`DumpSync.apply`，移除舊 `saveProfileKey`；Nested／Darkside 嘗試讀取扇區 trailer 同步更新既有 dump、hardnested 貼卡由驗證 dump 取 trailer、離線樣本以 `sample.uid` 寫入；成功寫入時結果附加「（已更新金鑰庫）」

#### 文件

- **`activity_help.xml`**：金鑰恢復段落更新為候選順序（金鑰庫同扇區 keyA／keyB → 金鑰庫其他扇區 → 上一扇區成功金鑰 → 常見／內建／檔案 → auto_keys → 暴力）、keyA 失敗自動試 keyB、來源與命中方式、`DumpSync` 寫回（更新 keyA／keyB 與已讀 trailer block、不覆蓋其他既有 dump、全新卡不產生假 dump）；Nested／Darkside／hardnested 統一 `DumpSync` 寫回、trailer 更新、離線 `sample.uid`
- **`README.md`**：金鑰模組／金鑰恢復列、版本資訊新增 v4.15.0 條目（方向 AI＋AJ）、測試章節 251 tests（`KeyCandidatesTest` 18、`DumpSyncSingleKeyTest` 11）、專案規模（Java 157 個、測試檔 20 個）
- **`docs/TESTING.md`**：3.7 金鑰恢復手動驗收補候選順序、keyB、上一扇區提前、auto_keys／暴力順序、`DumpSync` 寫回、既有 dump 只更新 trailer block、全新卡不產生假 dump、Nested／Darkside 寫回與 trailer 更新、hardnested 離線樣本、keyB 單邊更新；版本更新至 v4.15.0（versionCode 24）／251 tests

---

### [4.14.0] - 2026-12-28 - HCE 實機紀錄歷史與規則命中統計

#### 新增

- **HCE 實機紀錄擴充為最近 10 筆（方向 AE）**：`ApduHitLog` 新增 `DEFAULT_HISTORY_LIMIT = 10`、`pushEntry`（回傳新清單不改動傳入清單、最新在 index 0、超過 limit 截掉最舊、`limit <= 0` 回空、`e == null` 仍套用 limit、略過 null）、`encodeHistory`／`decodeHistory`（`\n` 連接 `toStorage`／`\r?\n` 切行、非法／空行略過、順序維持最新在前、`limit` 截斷、不丟例外）、`toDisplayList`（`#N` 編號＋`toDisplay`、跳過 null 且編號連續、`max` 截斷、空清單「尚無實機 APDU 紀錄」）、多筆 `formatSummary(int, int, List<Entry>, TimeZone)`（計數行＋最近 10 筆）；既有單筆 `formatSummary` 保留「最近：」格式；`HceSimulationService` 新增 `KEY_APDU_HISTORY = "apdu_history"`、`recordApduHit`（`synchronized`）同步寫入歷史、`getApduHistory`、`clearApduHitStats` 一併清除；`HceActivity` 實機紀錄顯示最近 10 筆（最新在上、`#1`～`#10`、`txtHceApduLastHit` 多行不截斷、`onCreate`／`onResume` 更新）；`ApduHitLogTest` 13 → 25
- **APDU 規則命中統計（方向 AG）**：新純邏輯 `ApduRuleStats`（`bump`：`LinkedHashMap` 前綴 hex 大寫正規化 → 命中次數、不改動傳入 map、上限 20 條、超過先淘汰次數最少者（同次數取最早加入者）、既有 key 遞增不淘汰、`maxRules <= 0` 不限制；`encode`／`decode`：`前綴=次數` 依次數 desc、同次數前綴 asc，重複前綴相加、非法行略過、不丟例外；`formatTop`：`1. 前綴 · N 次` 排名；`totalHits`）；`HceSimulationService` 新增 `KEY_APDU_RULE_STATS = "apdu_rule_stats"`、`DEFAULT_RULE_STATS_LIMIT = 20`、`recordApduHit` 僅命中時 bump（未命中不動統計）、`getApduRuleStats`、`clearApduHitStats` 一併移除；`HceActivity`／`activity_hce.xml` 新增 `txtHceApduRuleStats` 顯示「熱門規則（前 5）：」＋`formatTop(stats, 5)`（次數 desc、同次數前綴 asc）；新增 `ApduRuleStatsTest`（21）；測試 212 → 233
- **測試**：`ApduHitLogTest`（25）、`ApduRuleStatsTest`（21）→ 合計 **233 tests**

#### 變更

- **版本**：versionName 4.13.0 → **4.14.0**、versionCode 22 → **23**
- **HceActivity 實機區塊**：`txtHceApduLastHit` 改為多行顯示最近 10 筆（`singleLine="false"`、`minLines="1"`、`maxLines="24"`）；新增 `txtHceApduRuleStats`（`maxLines="12"`）；「清除實機紀錄」同時清除最近一次、命中／未命中計數、最近 10 筆歷史與規則統計

#### 文件

- **`activity_help.xml`**：HCE 章節更新為最近 10 筆歷史（最新在上、含命中／未命中、行號、前綴、回應與 APDU）與規則命中統計「熱門規則（前 5）」（依命中次數排序、同次數前綴字母升冪），清除鈕一併清除歷史、計數與規則統計
- **`README.md`**：HCE 段落補最近 10 筆歷史、`apdu_history`、規則命中統計與 `apdu_rule_stats`；版本資訊新增 v4.14.0 條目（方向 AE＋AG）；專案規模 Java 157 個（另 19 個單元測試檔）；測試章節 233 tests、`ApduHitLogTest`（25）、`ApduRuleStatsTest`（21）
- **`docs/TESTING.md`**：5.3 HCE 手動驗收補最近 10 筆清單（編號 `#1` 最新在上、超過 10 筆只留最新 10 筆）與規則命中統計（不同規則次數排行、同次數前綴字母升冪、只顯示前 5、未命中不計入、清除歸零、onResume 更新）；版本更新至 v4.14.0（versionCode 23）／233 tests

---
### [4.13.0] - 2026-12-28 - APDU 腳本模擬專精與實機命中紀錄

#### 新增

- **APDU 腳本行內註解＋嚴格解析與驗證（方向 AA）**：`ApduScript` 每行先切除第一個 `#` 或 `//` 之後的內容再 trim（修掉行尾註解被吃進回應的 bug，例 `00A40400=9000 # select` → 回應 `9000`）；`parse` 與 `validate` 共用嚴格規則（必須有 `=`、前綴非空且只含 hex、偶數長度，回應可空但只含 hex、偶數長度，分隔只允許空白與冒號 `:`）；`Entry` 新增 `line`（1-based 原始行號，保留 `Entry(String,String)` 建構子 line=0）；新增 `validate(text)` 以「第 N 行：原因」列出六類錯誤（缺少 `=`／指令前綴為空／指令前綴含非 hex 字元／指令前綴長度需為偶數／回應含非 hex 字元／回應長度需為偶數）、`isValidApduHex`、`explainHex`（命中行號／前綴／回應、空回應「（空，僅回狀態字）」、未命中 6D00、格式錯誤）
- **App 內 APDU 即時測試與儲存前驗證（方向 AA）**：`activity_hce.xml`／`HceActivity` 新增 `editHceApduTest`（singleLine monospace）、`btnHceApduTest`「測試 APDU（用上方目前腳本）」、`txtHceApduTestResult`——直接以編輯區目前腳本 `ApduScript.parse`＋`explainHex` 顯示結果（不必先儲存、不跳 Toast）；`saveApduScript` 先嚴格驗證 AID（留空用預設；非空需只含 hex、偶數長度、5–16 bytes 即 10–32 碼，可含空白／冒號，不合格 Toast 並中止不儲存不註冊）；再以 `ApduScript.validate` 驗證腳本，有錯跳出 `AlertDialog`「APDU 腳本有 N 行錯誤」（最多列 10 行，超過加「…其餘 K 行」），可「仍要儲存」（狀態列加註「（已略過 N 行錯誤）」）或「取消」（狀態列「腳本有 N 行錯誤，未儲存」）；儲存邏輯抽出 `doSaveApduScript(aid, script)`
- **HCE 實機 APDU 命中紀錄（方向 AC）**：`ApduScript.matchEntry`（與 `matchHex` 同一套最長前綴比對，回傳命中 `Entry` 含 `line`／`prefixHex`／`responseHex`，沒命中回 null；`matchHex` 改用它）；新純邏輯 `ApduHitLog`（`Entry`、`matched`／`missed`、`toStorage`／`fromStorage`（`timeMillis|matched(1/0)|ruleLine|prefixHex|responseHex|apduHex`，非法輸入回 null 不丟例外）、`formatTime`、`toDisplay`（命中／未命中／空回應／null「尚無實機 APDU 紀錄」）、`formatSummary`（計數＋最近一次））
- **實機紀錄儲存與服務端記錄（方向 AC）**：`HceSimulationService` 於 `PREF="hce_v5"` 新增 `KEY_APDU_LAST_HIT`／`KEY_APDU_HIT_COUNT`／`KEY_APDU_MISS_COUNT` 與 `recordApduHit`（`synchronized`，寫最近一次＋計數）、`getLastApduHit`、`getApduHitCount`、`getApduMissCount`、`clearApduHitStats`；`HceApduService.processCommandApdu` 改以 `matchEntry` 比對，命中／未命中都記錄（`try/catch` 包住，記錄失敗不影響回應；未命中仍回 6D00）
- **HceActivity 實機紀錄顯示與清除（方向 AC）**：`activity_hce.xml` 新增 `txtHceApduLastHit`（小字 monospace、可多行）與 `btnHceApduClearHit`「清除實機紀錄」；`refreshApduHitStatus()` 以 `ApduHitLog.formatSummary` 顯示「實機 APDU 紀錄：命中 X · 未命中 Y」＋最近一次（`onCreate`／`onResume` 更新）；清除呼叫 `clearApduHitStats` → 刷新 → Toast「已清除實機 APDU 紀錄」
- **測試**：`ApduScriptTest` 7 → 24（方向 AA：行內註解、`validate` 六類錯誤與行號、合法腳本與 parse 行數一致、嚴格分隔、`isValidApduHex`、`explainHex`、`Entry.line`）→ 26（方向 AC：`matchEntry` 最長前綴／短前綴／未命中／空腳本）；新增 `ApduHitLogTest`（13：儲存往返、非法輸入、hex 正規化、`toDisplay`、`formatSummary`、`formatTime`）→ 合計 168 → 185 → **200 tests**

#### 變更

- **版本**：versionName 4.12.0 → **4.13.0**、versionCode 21 → **22**
- **APDU 腳本解析更嚴格**：只允許 hex、空白、冒號；非 hex 字元、奇數長度、缺少 `=` 一律不進規則（儲存前會提示），不再默默刪字元
- **AID 驗證更嚴格**：自訂 AID 需 5–16 bytes 的 hex（10–32 碼），不再默默刪除非 hex 字元

#### 修復

- **行尾註解被吃進回應**：`00A40400=9000 # select` 原本會被 `clean()` 解析成回應 `9000EC`，現已正確回 `9000`（`#` 與 `//` 行內註解皆支援）
- **錯誤行默默略過**：儲存 APDU 腳本前會列出錯誤行號與原因，不再無聲忽略

#### 文件

- **`activity_help.xml`**：HCE 章節補行首／行尾 `#`、`//` 註解、儲存前驗證錯誤行（可仍要儲存）、App 內即時測試 APDU、AID 5–16 bytes hex、實機 APDU 命中紀錄與清除
- **`README.md`**：HCE 核心功能與「自訂 AID / APDU 腳本」段落補行內註解、嚴格解析、儲存前驗證、App 內測試、AID 驗證、實機命中紀錄；版本資訊新增 v4.13.0 條目（方向 AA＋AC）；測試章節 200 tests、`ApduScriptTest`（26）、`ApduHitLogTest`（13）；專案規模 Java 156 個（另 18 個單元測試檔）
- **`docs/TESTING.md`**：5.3 HCE 區塊補行內註解、錯誤行「仍要儲存」／「取消」、測試 APDU 命中／空回應／未命中／格式錯誤／不必先儲存、AID 驗證、實機紀錄（計數與最近內容、清除歸零、onResume 更新）；版本更新至 v4.13.0（versionCode 22）／200 tests；說明頁預期版本同步 v4.13.0
- 版本 4.13.0（versionCode 22）

---

### [4.12.0] - 2026-12-28 - WriteActivity 全流程背景化與可取消寫入

#### 新增

- **WriteActivity 寫入區塊背景化＋進度＋取消（方向 S）**：`NFCWriter` 新增 `KeyAttemptListener`（`onAttempt(tried, total)`）與可取消重載 `writeMifareBlock(Tag, int, int, byte[], AtomicBoolean cancel, KeyAttemptListener)`（每把合法 6-byte key 嘗試前、keyA 失敗試 keyB 前、認證成功 `writeBlock` 前檢查取消，取消時關閉連線回「已取消（未寫入）」；既有 4／5 參數簽章保留 delegate）；`activity_write.xml` 新增 `pbWriteBlock`（水平 indeterminate）、`txtWriteBlockStatus`、`btnWriteBlockCancel`（MaterialButton「取消」，預設 `gone`）；`WriteActivity.btnWriteBlock` 改背景執行緒（同步驗證不變、互斥防重入、候選金鑰 `ProfileStore.load`／`KeyCandidates.forSector`／`toByteKeys` 與寫入全在背景、進度「嘗試金鑰 N/M」節流第 1／每 5／最後一把、取消鈕「取消中…」、成功才 `CardProfile.updateProfileBlock`＋`save`、`onDestroy` 設取消）；新增 `WriteUi`（`formatProgress`／`resultText`，純 Java）與 `WriteUiTest`（10）
- **WriteActivity 全流程共用背景 runner（方向 X）**：`startWriteTask(initialStatus, Callable<String>, longToast)` 共用 runner——防重入 Toast「寫入進行中，請稍候」、進行中停用 9 顆寫入鈕（NDEF／Classic 區塊／UL 頁面／UID clone／Block 0／NTAG 設定密碼・解除密碼・鎖定・格式化）、共用 `pbWriteBlock`／`txtWriteBlockStatus`／`btnWriteBlockCancel`、開始前已取消不呼叫 API、任何 `Throwable` 轉「寫入失敗: …」、完成隱藏進度並恢復按鈕（`isFinishing`／`isDestroyed` 僅收尾狀態）、`onDestroy` 進行中設取消；其餘 8 流程全部背景化：`btnWriteNdef`（記錄建立留 UI）、`btnWriteULPage`、`btnWriteUidClone`、`btnWriteBlock0`、`btnSetNtagPassword`／`btnRemoveNtagPassword`／`btnLockNtag`／`btnFormatNtag`（UI 驗證與 Toast 順序不變；NTAG／UID clone／Block 0 維持 `LONG`，其餘 `SHORT`）；`btnWriteBlock` 改用同一 runner（行為與文字完全維持）
- **可取消重載（方向 X）**：`NFCWriter.writeManufacturerBlock(Tag, byte[], AtomicBoolean cancel, KeyAttemptListener)`（每把 key 前檢查並回報 `(tried, total)`、認證成功 `writeBlock` 前再檢查，舊 2 參數簽章保留 delegate）；`NfcUltralightUtils.ProgressListener` 與 `formatUltralight(Tag, AtomicBoolean cancel, ProgressListener)`（`connect` 後與每頁 `writePage` 前檢查取消、每頁前回報 `(done, total)`；已寫入 > 0 頁才取消回「已取消（已部分寫入 N 頁，請重新讀取確認）」，尚未寫入回「已取消（未寫入）」；舊 1 參數簽章保留 delegate）
- **`WriteUi.formatSteps(label, done, total)`**：label 為 null／空 →「進度」；`total <= 0` → `label + "…"`；否則 `label done/total`（done 夾在 0..total，例「格式化頁面 5/40」）
- **測試**：`WriteUiTest` 10 → 15（方向 X 補 `formatSteps` 5 個測試）→ 合計 153 → **168 tests**

#### 變更

- **版本**：versionName 4.11.0 → **4.12.0**、versionCode 20 → **21**
- **WriteActivity 寫入流程**：Classic 區塊、NDEF、UL 頁面、UID clone、Block 0、NTAG 密碼／解除／鎖定／格式化全部在背景執行緒執行，UI 不再被數百把候選金鑰或 NFC I/O 阻塞；取消採合作式檢查（每把 key／每頁寫入前與 `writeBlock` 前）
- **格式化進度**：`btnFormatNtag` 狀態列以「格式化頁面 done/total」顯示已寫入頁數

#### 文件

- **`docs/TESTING.md`**：版本更新至 v4.12.0（versionCode 21）／168 tests；WriteActivity 驗收項擴充為所有寫入動作共用背景進度列／狀態文字／取消鈕、進行中停用按鈕、取消顯示「已取消（未寫入）」（格式化部分寫入顯示已部分寫入 N 頁）、完成後按鈕恢復；說明頁預期版本同步 v4.12.0
- **`README.md`**：版本標記與最新版本更新至 v4.12.0（APK 連到 v4.12.0 release）；版本資訊新增 v4.12.0 條目（方向 S＋X）；測試章節 168 tests 與 `WriteUiTest`（15）；專案規模 Java 檔案 155 個
- 版本 4.12.0（versionCode 21）

---

### [4.11.0] - 2026-12-28 - 金鑰庫整合收尾與說明更新

#### 新增

- **Memory Dump 接金鑰庫（方向 N）**：新增 `KeyCandidates`（純邏輯，扇區候選金鑰順序：profile 同扇區 keyA／keyB → 其他 profile 金鑰 → 上一扇區成功 key → 605 常見＋內建＋auto_keys，大寫去重、略過非法 hex）、`DumpSync`（全部扇區讀到 → 組完整 dump 覆蓋 profile 並寫入 keyA／keyB；部分讀到 → 只更新讀到的金鑰與既有 dump 已讀 block，全新 profile 不留零填充假 dump；無金鑰不建檔）、`CardProfile.updateProfileBlock`（dump 為 null／長度不足／data 非 16 bytes → false）；`MemoryDumpActivity` 改背景執行緒讀取（按鈕停用防重入）、候選金鑰每把先 keyA 再 keyB、列描述標「keyA 命中／keyB 命中」、讀完同步金鑰庫並以 Toast 摘要；`NFCWriter.writeMifareBlock` 新增候選金鑰清單重載（舊簽章保留並 fallback 內建清單）；`WriteActivity` 寫入 block 使用金鑰庫＋常見金鑰候選、成功後以 `updateProfileBlock` 更新同 UID profile dump 並標「已更新金鑰庫 dump」／「金鑰庫沒有這張卡（僅寫入）」、偵測卡片顯示「金鑰庫：UID … · N 把金鑰 · dump X bytes」
- **Dump 編輯器接金鑰庫（方向 R）**：`DumpEditorActivity` 新增「從金鑰庫載入」`btnLoadProfileDump`（列出 dump ≥ 16 bytes 的 profile：UID／卡型／扇區數／金鑰數／dump bytes／更新時間，點選載入編輯區）與「存回金鑰庫」`btnSaveToProfile`（`putDump`＋更新 `updatedAt`＋`save`）；外部匯入／清除後解除 `loadedProfileUid` 綁定；`ProfileStore.profilesWithDump`／`formatDumpProfileLabel`／`formatUpdatedAt`（純邏輯）
- **App 內說明與 GitHub 說明同步（方向 T）**：`HelpActivity` 說明頁標題、頁首、頁尾版本改由 `BuildConfig.VERSION_NAME` 動態顯示（不再寫死 v4.1.0）；`activity_help.xml` 全面改寫符合現況（基本操作、主畫面功能、工具箱 5 大類 28 項＋4 張快速工具卡＋5 項貼卡快速選單、v4.4.0 起部分舊工具不從工具箱進入、金鑰模組、寫回卡片安全流程、Dump 編輯器、HCE、已知限制、免責）；`ToolCatalog` 分類說明更新（工具清單／數量不變）；`README.md` 核心功能與快速開始改為現況；GitHub About description／topics 更新；`docs/TESTING.md` 補說明頁與 GitHub 一致性驗收項
- **測試**：新增 `KeyCandidatesTest`（11）、`ToolCatalogTest`（5）、`ProfileStoreTest` 6 → 10 → 合計 148 → **153 tests**；新增 `activity_dump_editor.xml` 兩顆按鈕（`btnLoadProfileDump`／`btnSaveToProfile`）

#### 變更

- **版本**：versionName 4.10.0 → **4.11.0**、versionCode 19 → **20**
- **`app/build.gradle`**：開啟 `buildFeatures.buildConfig true`，讓 `BuildConfig.VERSION_NAME` 可供說明頁動態使用
- **金鑰庫寫入**：`WriteActivity.btnWriteBlock` 候選金鑰改為 profile（同 UID）keyA[s]／keyB[s] → 其他 profile 金鑰 → `loadKnownKeys`＋`KeyDictionary.builtin`＋`loadAutoKeys`；`CloneActivity` 使用的 `DumpStore.saveDump` 維持不變

#### 文件

- **`README.md`**：版本標記與最新版本更新至 v4.11.0；「什麼是 HeliRFID？」、「核心功能一覽」、快速開始、專案規模、FAQ 同步現況（不再主推已移除工具）；版本資訊新增 v4.11.0 條目
- **`docs/TESTING.md`**：更新至 v4.11.0（versionCode 20）／153 tests；第 1.2 節補說明頁動態版本與 GitHub 一致性驗收項
- 版本 4.11.0（versionCode 20）

---

### [4.10.0] - 2026-12-28 - 字典測試取消鈕與 Dump 編輯器寫回

#### 新增

- **字典測試取消鈕（方向 P）**：`KeyManagementActivity` 新增「取消字典測試」鈕（`btnDictCancel`，樣式比照 `btnWriteCancel`、預設 `GONE`）；**等待貼卡**與**測試進行中**皆可取消——按取消 → `dictCancel.set(true)`、文字改「取消中…」並停用防連按；取消等待 → 顯示「已取消等待貼卡」；結束（完成／取消／非 MIFARE Classic／例外）一律收起取消鈕並恢復掃描鈕；`setWriting` 時強制收起避免誤按；取消後仍顯示已找到的金鑰（依扇區排序並標 keyA／keyB 命中），有找到照常存金鑰庫、沒找到不覆寫
- **`KeyTester`**：`Result.verifiedSectors`（已驗證扇區數）、純函式 `buildResultSummary()`（取消時第一行「已取消（已驗證 N 扇區 · 找到 K 扇區 · 試 M 次 · T ms）」，正常完成格式不變）
- **`WriteBackFlow` 共用元件（方向 M）**：把寫回安全流程抽成共用元件——差異預覽／確認框／sector trailer 二次確認（輸入 UID 或 `WRITE TRAILER`）／寫前備份（`ProfileStore` 備份槽）／`CardWriter.write` 讀回驗證／失敗詢問備份還原；讀卡計算差異途中也可取消；`KeyManagementActivity` 改用共用流程（既有行為不變）
- **`DumpEditorActivity` 寫回卡片（方向 M）**：`onNewIntent` 接 `ACTION_TAG_DISCOVERED`／`TECH`／`NDEF`；新增「寫回卡片」按鈕（`btnWriteBackDump`）、取消鈕（`btnWriteCancelDump`）、進度條（`pbWriteDump`）、狀態列（`txtDumpWriteStatus`）；只支援 1K（64 blocks）／4K（256 blocks）其餘拒絕；等待貼卡可取消；以 UID 讀 `ProfileStore` 取 keyA／keyB，用目前編輯中的 dump 進入共用寫回流程；沒有 profile／缺金鑰／沒有可寫 block 皆有提示；進度＋取消、結束收尾恢復按鈕
- **測試**：`KeyTesterTest` 10 → 13、新增 `WriteBackFlowTest`（7）→ 合計 126 → **133 tests**

#### 文件

- **`docs/TESTING.md`**：更新至 v4.10.0／133 tests；3.1 補字典測試取消鈕驗收步驟；新增 4.1 Dump 編輯器寫回卡片驗收清單
- **`README.md`**：版本標記與版本歷史更新至 v4.10.0；金鑰模組補字典測試取消鈕與共用 `WriteBackFlow` 說明；測試章節同步 133 tests
- 版本 4.10.0（versionCode 19）

---

### [4.9.0] - 2026-12-28 - 字典測試加速

#### 新增

- **字典測試加速（方向 K）**：`KeyTester.buildCandidates()`（上一扇區成功 key → 已找到金鑰快取 → 完整字典／快速模式前 20 把，大寫去重）、`promoteKey()`、`runCandidates()`（取消檢查／keyA・keyB 命中即停／進度回呼）、`QUICK_LIMIT = 20`；`test()` 新增 5 參數 `quickMode` 重載（保留 3／4 參數），每扇區先試上一扇區成功的 keyA／keyB，再試快取＋字典，每 16 把節流回報進度
- **`KeyManagementActivity`**：新增「快速模式（只試常見前 20 把＋上一扇區成功的 key）」勾選；進度顯示 `sector x/y · 本扇區 N 把 · 累計 M 把 · 找到 K`；完成結果依扇區排序並標出「keyA 命中／keyB 命中」
- **測試**：`KeyTesterTest` 3 → 10（候選排序、快速模式清單、快取、取消、進度回呼）→ 合計 **123 tests**

#### 文件

- **`docs/TESTING.md`**：更新至 v4.8.0／123 tests；3.1 字典測試補快速模式勾選、進度格式、依扇區排序與 keyA／keyB 命中、加速驗證；新增 3.5 寫回卡片與第 4 章 Dump 檢視／編輯；章節重新編號、勾選項 82 → 105
- **`README.md`**：金鑰模組補字典測試加速與快速模式說明；測試章節同步 123 tests 與 `KeyTesterTest`（10）
- 版本 4.9.0（versionCode 18）

---

### [4.8.0] - 2026-12-28 - Dump 檢視強化

#### 新增

- **`DumpView`（自 revamp-v5 移植，純 Java）**：block hex／ASCII、`setBlockHex`、value block 解碼（value／~value 補數檢查／addr）、sector trailer 解碼（`Trailer{keyA, accessHex, gpb, keyB, bitsValid, access[], dataPerm[], trailerPerm}`，C1C2C3 含補數檢查）、`dataBlockPerm()`／`trailerBlockPerm()` 權限文字（NXP MF1S50 Table 7/8）、1K／4K 扇區版面換算（`sectorFirstBlock`／`sectorBlockCount`／`sectorTrailerBlock`）、`describeBlock()`／`describeSector()`
- **`DumpEditorActivity` 解碼顯示**：每個 block 列 hex＋ASCII，下方新增一行詳細解碼——trailer 顯示 `Key A / GPB / Key B`、`Access xxxxxx`（補數不一致標註）、`trailer 權限` 並列出本扇區各資料 block 的 `C1C2C3 + 權限`；value block 顯示 `value=… addr=…`；一般 block 顯示 `C1C2C3 + 權限文字`
- **`dump_editor_item.xml`**：改為兩層（上排 block/hex/ascii，下排 `txtEditorBlockDetail`）
- **測試**：`DumpViewTest`(9) → 合計 **116 tests**

#### 變更

- `DumpEditorActivity`：trailer 高亮改用 `DumpView.sectorTrailerBlock()`（支援 4K 版面）；編輯對話框標題顯示扇區、trailer／value block 加提示；hex 驗證改用 `[0-9A-Fa-f]{32}`；編輯後同步 `DumpStore.setDumpData()`
- 版本 4.8.0（versionCode 17）

---

### [4.7.0] - 2026-12-28 - 寫回卡片與安全機制

#### 新增

- **寫回卡片核心（自 revamp-v5 移植）**：`WritePlan`（寫卡計畫：每扇區選 keyA 優先／fallback keyB、**預設跳過 sector trailer**、`includeTrailer` 才寫；1K/4K 版面；`verify()` 讀回比對；`buildBackup()`／`buildRestore()`）、`CardWriter`（NFC I/O：`backup()` 寫前備份、`write()` 逐扇區認證→`writeBlock`→讀回驗證、進度回報、`AtomicBoolean` 取消、錯誤碼 `NOT_CLASSIC`／`NO_UID`／`NO_OPS`／`AUTH_FAILED`／`WRITE_FAILED`／`VERIFY_MISMATCH`／`CANCELLED`）、`WriteDiff`（差異預覽：變動清單＋舊/新 16 bytes、不變數、無法比較）
- **寫回卡片 UI（`KeyManagementActivity`）**：按「寫回卡片（金鑰庫 dump）」→ 先背景讀目前卡內容算差異（「會變動 N 個 block（不變 M 個）」＋前 20 筆 `Bxx 舊hex → 新hex`）→ 確認對話框（勾「含 sector trailer（風險高）」）→ **勾 trailer 需再輸入卡片 UID 或 `WRITE TRAILER`** → 寫前備份存 `ProfileStore` 備份槽 → 寫入（進度條＋取消鈕、執行中 disable 按鈕）→ 讀回驗證 → 失敗且備份存在時跳「要用備份還原嗎？」
- **測試**：`WritePlanTest`(12)、`WriteDiffTest`(8) → 合計 **107 tests**

#### 變更

- 版本 4.7.0（versionCode 16）
- README：金鑰模組加「寫回卡片」一列＋「寫回卡片的安全機制」章節

---

### [4.6.0] - 2026-12-28 - 金鑰庫與操作體驗收尾

#### 新增

- **金鑰庫（profile）**：`CardProfile`（uid / cardType / sectorCount / keyA·keyB / dump / 時間戳 / JSON）、`ProfileStore`（`filesDir/profiles/<uid>.json`、`list`／`load`／`save`／`delete`、備份槽）、`MiniJson`、`ProfileArchive`（整庫 zip 匯出／匯入、同名覆蓋、壞檔略過、防 zip-slip）
- **`KeyManagementActivity` 金鑰庫 UI**：「金鑰庫」列表（`UID · 1K/4K · 金鑰 N 把 · 時間`，點載入／長按刪除）、「匯出庫」（`FileProvider` 分享 zip）、「匯入庫」；字典測試完自動存 profile、掃到同 UID 卡自動載入金鑰庫金鑰
- **`KeyRecoveryActivity`**：nested／darkside／hardnested 找到金鑰後自動寫入金鑰庫（字典掃描結果也會寫）
- **`AdvancedKeyManagerActivity`**：從檔案載入 `.mfd`／`.keys`（`KeyDictionary.parseMfd`／`parseKeysText`，顯示金鑰數與預覽）並匯出 `.keys`
- **進度條與取消鈕**：`KeyRecoveryActivity`（字典掃描／nested／darkside／hardnested）與 `AuthMapActivity` 加 `ProgressBar`＋「取消」；取消顯示「已取消（已驗證 N）」；執行中 disable 按鈕避免重入；字典掃描進度 `sector x/y · 已試 N 把金鑰 · 找到 M`
- **`KeyTester`**：`test()` 加 `AtomicBoolean cancel` 重載與 `Result.cancelled`，新增純邏輯 `progressLine()`
- **文件**：`docs/TESTING.md` 真機驗收清單（主機／工具箱 5 類 28 個／金鑰／HCE／已知限制）；README 加「測試」章節與連結
- **測試**：`KeyTesterTest`(3)、`ProfileStoreTest`(6)、`ProfileArchiveTest`(6) → 合計 **87 tests**

#### 修正

- `KeyTester.KEY_ENTRIES` 的「cardpass 字串」是 14 碼（非合法 6-byte key）→ 修正為 12 碼 `636172647061`
- 版本 4.6.0（versionCode 15）

---

### [4.5.0] - 2026-12-28 - 金鑰核心與卡片模擬專精

#### 新增

- **金鑰核心移植（自 revamp-v5 驗證版）**：`Crapto1`（Crypto1 / filter / parity / lfsrRollback / lfsrRecovery32·64 / lfsrPrefixKs / lfsrCommonPrefix）、`NestedAttack`、`DarksideAttack`＋`DarksideCore`＋`DarksideSample`、`HardnestedSample`＋`HardnestedCore`（ks=ntEnc^nt → lfsrRecovery32 → parity 過濾 → rollback+getLfsr → 多樣本交集）、`KeyDictionary`、`NfcUid`
- **`KeyTester` 併入新版 API**：`Found`/`Result`/`test(tag, keys, progress)`/`readSectorWithKey(...)`（原本 `KEY_ENTRIES` 160 組字典與靜態方法保留）
- **常見金鑰字典**：`res/raw/keys_known.txt` 605 把（來源 Majess69 gist「Know Keys RFID card」）＋ `KeyManager.loadKnownKeys()`；字典測試／驗證地圖／金鑰恢復掃描都會用到（合計約 690 把，未含自訂）
- **M1T auto_keys**：`KeyManager.findAutoKeyMfd()`／`loadAutoKeys()`，讀 `Downloads/HeliRFID/auto_keys` 或 `Downloads/auto_keys` 的 `<uid>.key.mfd`（`KeyDictionary.matchesAutoKeyName()`）
- **卡片模擬**：`NdefItem`、`NdefCodec`（多筆 NDEF：text 含語言碼、URI 前綴表、電話／簡訊）、`ApduScript`（`指令前綴hex=回應hex`、最長前綴優先）、`HceApduService`（預設 AID `A0000002471001`，未命中 `6D00`）＋ `apduservice_custom.xml`
- **測試**：`Crapto1Test`(9)、`DarksideAttackTest`(9)、`HardnestedCoreTest`(16)、`HardnestedSampleTest`(14)、`KeyDictionaryTest`(7)、`NdefCodecTest`(10)、`ApduScriptTest`(7) → 共 **72 tests**；`app/build.gradle` 加 `testImplementation junit:junit:4.13.2`

#### 變更

- `KeyRecoveryActivity`：加「Nested 攻擊」「Darkside 攻擊」「hardnested 樣本」按鈕（選檔 → parse → 統計 → `HardnestedCore.solve` → 顯示 key，貼卡時用 `readSectorWithKey` 驗證）
- `KeyManagementActivity`：加「掃描卡片 · 字典測試」「載入 .keys / .mfd」「匯出 .mfd」「匯出 .keys」；原有金鑰檔案管理（建立／匯入／刪除）保留
- `AuthMapActivity`：改用 `KeyTester.test` 掃描，逐扇區顯示 `S00 ✓ A=… B=…`
- `HceSimulationService`：支援多筆 NDEF（`sim_items`）＋ 0xD6 外部寫入解析回記錄清單（`sim_written_at`）＋ 自訂 AID／APDU 腳本設定（`sim_aid`／`sim_apdu_script`），原本 profile 模擬保留
- `HceNdefEmulationActivity`：多筆 NDEF 記錄 UI（新增／↑↓／刪除）、套用、顯示外部寫入時間；讀標籤改用 `NdefCodec.decodeMessage`
- `HceActivity`：新增自訂 AID／APDU 腳本區塊（儲存 + 動態 `registerAidsForService`，失敗提示只能用預設 AID）
- 移除 `KeyDictionary.BUILTIN` 裡長度錯誤的 8 碼 `48454C49`
- 版本 4.5.0（versionCode 14）

---

### [4.4.0] - 2026-12-28 - 工具箱分類收納（5 類 28 個工具）

#### 新增

- **工具箱分類收納**：`ToolsActivity` 上方保留 4 張快速工具卡（Access Conditions 解碼 / Value Block 編解碼 / BCC 計算器 / Hex+ASCII），下方改為分類按鈕
- `ToolCatalog`（純資料分類目錄：5 類 28 個工具）＋ `ToolsCategoryActivity`（第二層清單，依分類列出原本的按鈕）＋ `activity_tools_category.xml`；`AndroidManifest.xml` 註冊 `ToolsCategoryActivity`
- `proguard-rules.pro` 加 `-keep class com.helirfid.*Activity`（工具箱用 `Class.forName` 動態啟動 Activity，避免 release 混淆後找不到）
- `.gitignore` 補 `keystore/`、`*.jks`（避免 release keystore 被加入版控）

#### 變更

- 工具箱原本 84 個按鈕改由 `ToolCatalog` 產生，**按鈕標籤與目標 Activity／Intent 完全不變**，只是搬到分類裡
- 移除 5 個舊分類（共 50 個入口）：NDEF 與 QR 工具、標籤讀寫、金融卡與識別、任務自動化、NFC 生活工具
- 再隱藏 6 個：NFC 保險庫、應用程式封鎖器、PC Companion（有 TODO）、記憶體地圖、背景 NFC 監控、存取條件解碼器（與快速工具卡重複）
- 貼卡快速選單（`showNfcToolDialog`）由 10 項縮為 5 項：標籤資訊 / 記憶體 Dump / 卡片指紋辨識 / NFC 流量監聽 / 金鑰檔案管理（`WriteActivity` 仍由主頁「寫入」進入）
- **未刪除任何 Activity 或 manifest 宣告**（被移除／隱藏的工具仍存在，只是不從工具箱進入）
- 版本 4.4.0（versionCode 13）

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

---

## 🔗 版本比較連結

[4.17.0]: https://github.com/js0935/HeliRFID/compare/v4.16.0...v4.17.0
[4.16.0]: https://github.com/js0935/HeliRFID/compare/v4.15.0...v4.16.0
[4.15.0]: https://github.com/js0935/HeliRFID/compare/v4.14.0...v4.15.0
[4.14.0]: https://github.com/js0935/HeliRFID/compare/v4.13.0...v4.14.0
[4.13.0]: https://github.com/js0935/HeliRFID/compare/v4.12.0...v4.13.0
[4.12.0]: https://github.com/js0935/HeliRFID/compare/v4.11.0...v4.12.0
[4.11.0]: https://github.com/js0935/HeliRFID/compare/v4.10.0...v4.11.0
[4.10.0]: https://github.com/js0935/HeliRFID/compare/v4.9.0...v4.10.0
