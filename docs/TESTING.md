# HeliRFID v4.17.0 真機測試清單（QA）

本文件是 **真機驗收** 清單：照順序打勾即可。單元測試（`./gradlew test`，312 tests）覆蓋純邏輯，
這裡只列 **需要實機／實卡／讀卡器** 的項目。

版本：v4.17.0（`versionCode 26`），分支 `master`

---

## 0. 環境與前置

### 0.1 裝置

- [ ] Android 手機（minSdk 23 / Android 6.0 以上），**NFC 已開啟**
- [ ] 已安裝 `app-release.apk`（或 `app-debug.apk`），App 可正常開啟
- [ ] 第二台手機（Android，NFC 開）＋ **NFC Tools**（或同類 NDEF 讀寫 App），用來驗證 HCE NDEF 與外部寫入
- [ ] 選填：USB 讀卡器（ACR122U / PN532）＋ `nfcpy` / `libnfc`，驗證自訂 APDU 腳本與 0xD6 寫入

### 0.2 測試卡

| 卡片 | 必要 | 用途 |
|---|---|---|
| MIFARE Classic 1K（已知 Key A，例出廠 `FFFFFFFFFFFF`） | **必要** | 主頁掃卡、字典測試、nested、驗證地圖、寫入、Memory Dump |
| MIFARE Classic 1K（改過 key，至少一把已知） | 選填 | nested 推其他扇區 |
| MIFARE Classic 4K | 選填 | 4K 版面（40 扇區） |
| NTAG213 / Ultralight | 選填 | NDEF 讀寫、NTAG 工具 |

> 寫入類測試請用「可以弄壞」的卡。

### 0.3 建置確認（開發者）

```bash
export JAVA_HOME=<JDK 17>          # JDK 21 與 Gradle 8.0 不相容
./gradlew test                     # 312 tests, 0 failures
./gradlew assembleDebug
./gradlew assembleRelease          # 需 keystore.properties
```

---

## 1. 主頁（`MainActivity`）

操作：開 App → 把卡靠近手機背面（NFC 天線位置）。

### 1.1 掃卡與格式轉換

- [ ] 貼卡後顯示 **UID**（4 bytes 卡 → 8 碼 hex，例 `A0B1C2D3`）
- [ ] **8 碼 / 10 碼十進位** 都有值
- [ ] **Wiegand 26**（4 bytes UID）／**Wiegand 34**（7 bytes UID）有值
- [ ] 「**手動輸入 UID**」→ 輸入 `A0B1C2D3` → 按「轉換卡號」→ 各格式與掃卡一致
- [ ] 「**複製風險分析**」→ 有結果文字（分析是否為常見 UID）
- [ ] 「**測試金鑰**」（單扇區）→ 顯示找到的金鑰名稱／hex 或「無可用金鑰」
- [ ] 「**跨磁區測試**」→ 逐扇區顯示 `S00: ✓ …` / `S00: ✗ 無可用金鑰`
- [ ] 「**匯出 CSV**」→ 產生 CSV（含掃描紀錄）
- [ ] 「**清除紀錄**」→ 歷史清單清空

### 1.2 主頁入口

- [ ] 「**Memory Dump**」→ 進 `MemoryDumpActivity`，可讀出扇區 dump（需已知金鑰）
- [ ] Memory Dump 有金鑰庫同 UID profile 時，優先以金鑰庫 keyA／keyB 認證（keyA 失敗再試 keyB），列描述標「keyA 命中／keyB 命中」；讀取中按鈕停用、完成後 Toast 顯示成功扇區數與金鑰命中統計
- [ ] Memory Dump 全部扇區讀到 → 金鑰庫同 UID profile 更新完整 dump 與金鑰；只有部分扇區讀到 → 只更新讀到的金鑰與既有 dump 已讀 block（不覆蓋其他 block）
- [ ] Memory Dump 進入即自動讀取時就顯示水平進度列、「取消」鈕與狀態文字「讀取 Sector x/y · 金鑰 a/b」（起始「準備讀取…」）
- [ ] 讀取中進度文字遞增（每扇區開始、金鑰每 8 把或最後一把、命中時更新），進度條隨扇區推進
- [ ] 讀取中按「取消」→ 按鈕停用並顯示「取消中…」；狀態列在最後一把金鑰後停止，Toast 顯示「已取消：成功 x/y 扇區（keyA a · keyB b）」（有寫入金鑰庫時尾接「 · 已更新金鑰庫」）
- [ ] 取消後已讀到的列仍顯示在列表；取消不影響已命中金鑰寫入金鑰庫（回金鑰庫可見同 UID 金鑰／已讀 block 更新）
- [ ] 正常完成顯示「讀取完成：成功 x/y 扇區（keyA a · keyB b）」（有寫入時尾接「 · 已更新金鑰庫」），進度列／狀態文字／取消鈕自動隱藏、四顆按鈕恢復可用
- [ ] 讀取中離開畫面（返回）不閃退，背景讀取自動取消；重建進入後再讀取正常
- [ ] 讀到完整卡後按匯出 .bin → Downloads/HeliRFID/HeliRFID_Dump.bin 為原始二進位（1K 1024 bytes／4K 4096 bytes，每 block 16 bytes），可用 Dump 編輯器匯入且各 block 內容一致
- [ ] 按匯出 .eml → Downloads/HeliRFID/HeliRFID_Dump.eml 為標準文字格式（`+Sector:` 標頭＋每 block 一行 32 碼 hex）；用 Dump 編輯器匯入成功、block 數一致
- [ ] 部分讀取／有失敗 block 時匯出成功：.bin 失敗或跳號位置為 00（維持 block 對齊）、.eml 對應位置為 32 個 `0`；檔案內容不含「讀取失敗」文字
- [ ] 列表只有失敗列（無任何有效 block）時按匯出 → Toast「沒有可匯出的有效區塊」，不產生檔案
- [ ] 「**NFC 寫入**」→ 進 `WriteActivity`，可寫 block（需已知金鑰）；偵測到金鑰庫有同 UID profile 的卡時，狀態列顯示「金鑰庫：UID … · N 把金鑰 · dump X bytes」
- [ ] WriteActivity 寫入 block 成功且金鑰庫有同 UID profile → 狀態列多一行「已更新金鑰庫 dump」；沒有 profile → 「金鑰庫沒有這張卡（僅寫入）」
- [ ] 所有寫入動作（NDEF／Classic 區塊／UL 頁面／UID clone／Block 0／NTAG 密碼・解除・鎖定・格式化）都在背景執行並共用進度列／狀態文字／取消鈕；進行中其他寫入鈕停用；取消顯示「已取消（未寫入）」（write 前；格式化部分寫入時顯示「已取消（已部分寫入 N 頁，請重新讀取確認）」）；完成後按鈕恢復；未掃卡或格式錯誤仍即時 Toast
- [ ] 「**進階標籤資訊**」→ 進 `TagInfoActivity`，顯示 UID/ATQA/SAK/技術/記憶體
- [ ] 「**工具箱**」→ 進 `ToolsActivity`
- [ ] 「**說明**」→ 進 `HelpActivity`；標題列與頁首顯示「HeliRFID v4.17.0 使用說明」、頁尾「HeliRFID v4.17.0 | 禾秝軟體開發團隊」（皆由 `BuildConfig.VERSION_NAME` 動態填入，不是寫死的版本）
- [ ] 說明頁列出完整十章節：使用前須知與快速上手、基本操作、主畫面功能（含 Memory Dump／NFC 寫入金鑰庫整合）、工具箱 5 大類 28 項（含 4 張快速工具卡與貼卡快速選單 5 項、v4.4.0 起部分舊工具不從工具箱進入）、金鑰模組（字典測試／金鑰庫／金鑰恢復步驟／hardnested 樣本格式卡片／驗證地圖／進階金鑰檔案）、寫回卡片、Dump 編輯器（含從金鑰庫載入／存回）、HCE（多筆 NDEF／自訂 AID・APDU 腳本格式與 4 個範本清單）、已知限制、注意事項與法律免責、快速排錯
- [ ] 說明明細檢查：金鑰恢復條列「候選順序、多字典統計、缺漏扇區摘要（a–b）、下一步建議、Nested／Darkside／hardnested、DumpSync 寫回、儲存」；hardnested 樣本卡片含 KEY=VALUE 範例與 `auth=nt:ntEnc:par` 說明；HCE 卡片條列 4 個範本（NDEF Type 4 基本／EMV 支付 Visa／ISO 7816 通用／門禁自訂 AID 起手式）與未命中回 6D00；已知限制含 HCE 0xD6 僅 offset 0、APDU 靜態回應、hardnested 僅支援自家樣本格式；快速排錯含貼卡／字典／Nested／hardnested 匯入／HCE／APDU／Dump 匯入／寫回／備份
- [ ] GitHub README、「什麼是 HeliRFID？」、「核心功能一覽」、「本次更新亮點（v4.17.0）」、快速開始（5 大類 28 項）、版本資訊（v4.17.0 條目）、專案規模、測試數 312 與 GitHub About 描述、Release 說明一致，且不再主推已移除／不從工具箱進入的舊功能（EMV 信用卡、任務自動化、背景監控、NFC 生活工具）

### 1.3 已知限制

| 現象 | 原因 |
|---|---|
| 只讀到 UID、金鑰測試全 ✗ | 卡不是 Classic（NTAG / DESFire / CPU 卡）或 key 不在字典 |
| 7 bytes UID 卡沒有 Wiegand 26 | Wiegand 26 只支援 4 bytes UID |
| 貼卡沒反應 | NFC 天線位置、卡太遠、其他 NFC App 佔用 |

---

## 2. 工具箱（`ToolsActivity`，5 類 28 個工具）

操作：主頁 →「工具箱」。

### 2.1 上方快速工具卡（不用進分類）

- [ ] **Access Conditions 解碼**：輸入 `FF0780` → 顯示各 block 權限
- [ ] **Value Block 解碼**：輸入 32 個 hex（例 value=1, addr=0 的 value block）→ 顯示 value / addr / 補數檢查
- [ ] **Value Block 編碼**：輸入整數值 `1`、位址 `0` → 輸出 16 bytes hex
- [ ] **BCC 計算器**：輸入 `04:12:34:56` → 顯示 BCC
- [ ] **Hex + ASCII**：輸入 `48 65 6C 6C 6F` → 顯示 `Hello`

### 2.2 分類按鈕（8 類 → 實際 5 類 28 個）

- [ ] 工具箱下方顯示 5 個分類按鈕，每個標「名稱（數量）」＋說明，且總數為 **28**
- [ ] 點分類 → 進 `ToolsCategoryActivity`，標題為「分類名（N）」，列出該分類工具按鈕
- [ ] 每顆按鈕點下去能開對應畫面（標籤與舊版一致）

| 分類 | 數量 | 內容 |
|---|---|---|
| 讀取／辨識 | 6 | 卡片指紋辨識、訊號強度偵測、NFC 輪詢模式、Reader Mode 快速掃描、UID 掃描日誌、標籤歷史記錄 |
| Dump／分析 | 5 | Dump 編輯器、ASCII 檢視器、色彩高亮、Dump 匯出、Dump 比對 |
| 金鑰／認證 | 9 | 金鑰檔案管理、進階金鑰檔案、金鑰恢復、驗證地圖、魔術卡、NTAG 密碼、NTAG 簽章、原廠檢查、標籤安全檢查 |
| 模擬／HCE | 3 | HCE 標籤模擬、NDEF HCE 模擬、NFC Relay |
| 除錯／進階 | 5 | NFC 流量監聽、APDU 命令控制台、Proxmark3 Trace、應用程式日誌、ACR122U |

### 2.3 貼卡快速選單

- [ ] 在工具箱頁貼卡 → 跳「偵測到 NFC 卡片 — 選擇工具」，共 **5 項**（標籤資訊／記憶體 Dump／卡片指紋辨識／NFC 流量監聽／金鑰檔案管理）
- [ ] 點任一項 → 開對應 Activity 並帶入該 tag

### 2.4 已知限制

| 現象 | 原因 |
|---|---|
| 分類只有 5 個、不是舊版 9 個 | v4.4.0 起移除 5 個舊分類（50 個入口）、再隱藏 6 個生活化工具；Activity 都還在，只是不從工具箱進入 |
| 部分工具打開是空畫面 | 需先貼卡或該工具需特定卡型（如 NTAG / DESFire） |

---

## 3. 金鑰（`KeyManagementActivity` / `AuthMapActivity` / `KeyRecoveryActivity`）

進入方式：工具箱 → 金鑰／認證 → 金鑰檔案管理 / 驗證地圖 / 金鑰恢復。

### 3.1 字典測試（`KeyManagementActivity`）

- [ ] 上方有「**快速模式（只試常見前 20 把＋上一扇區成功的 key）**」勾選框（預設不勾）
- [ ] 按「**掃描卡片 · 字典測試（內建 80+ 金鑰）**」→ 狀態列顯示「請將 MIFARE Classic 卡片靠近手機…（內建 83 把…）」
- [ ] 貼卡 → 進行中顯示 `字典測試：sector x/y · 本扇區 N 把 · 累計 M 把 · 找到 K`（目前扇區與已試金鑰數）
- [ ] 完成顯示 `UID … · 16 扇區 / 64 block`、`找到 N/16 扇區 · 試 M 次 · X ms`
- [ ] 結果逐列 **依扇區排序**：`S00 A=FFFFFFFFFFFF（keyA 命中）`；只找到 keyB 時顯示 `S05 B=…（keyB 命中）`
- [ ] **加速驗證**：第一扇區找到 key 後，後續同 key 扇區先命中（總嘗試次數明顯少於「扇區數 × 字典大小」）；上一扇區成功的 keyA／keyB 各自沿用
- [ ] **快速模式**：勾選後再測 → 狀態列含「快速模式：前 20 把＋上一扇區 key」，完成第一行含「（快速模式）」；不在常見前 20 把且不同於上一扇區的 key 不會被試到
- [ ] **取消鈕**：按字典測試進入等待貼卡 → 出現「取消字典測試」鈕、掃描鈕變灰；按取消 → 顯示「已取消等待貼卡」、取消鈕隱藏、掃描鈕恢復
- [ ] 測試進行中顯示「取消字典測試」鈕（掃描鈕停用）；按取消 → 文字變「取消中…」且停用，結束後隱藏並恢復掃描鈕
- [ ] 中途取消 → 狀態列開頭顯示「已取消（已驗證 N 扇區 · 找到 K 扇區 · 試 M 次 · T ms）」，下方照樣列出已找到的金鑰（依扇區排序＋keyA／keyB 命中）；有找到時照樣存金鑰庫
- [ ] 貼到非 MIFARE Classic → 顯示「這張卡不是 MIFARE Classic」，取消鈕隱藏、掃描鈕恢復
- [ ] 結果下方出現「已存金鑰庫（UID，金鑰 N 把）」
- [ ] 再貼同一張卡 → 先顯示「已從金鑰庫載入 N 把金鑰（UID …）」，再跑字典測試
- [ ] 字典大小：預設 **常見金鑰 605 把（`res/raw/keys_known.txt`）＋ `KeyDictionary.builtin()` 83 把**，加上自訂與 auto_keys

### 3.2 載入字典檔（MCT `.keys` / M1T `.mfd`）

- [ ] 準備一個 MCT 格式 `.keys`（一行一把 12 碼 hex，可含 `#` 註解）→ 按「**載入 .keys / .mfd**」選它 → 顯示「已載入 .keys：N 把（新增 K，自訂共 M 把）」
- [ ] 準備一個 1024 bytes（或 4096）`.mfd`（M1T dump）→ 載入 → 顯示「已載入 .mfd（1024 bytes）：32 把」（16 扇區 × keyA/keyB）
- [ ] **M1T auto_keys**：把 `<uid小寫>.key.mfd` 放到 `Downloads/HeliRFID/auto_keys/`（或 `Downloads/auto_keys/`）→ 掃同 UID 卡 → 字典測試會多出「含 auto_keys N 把」
- [ ] 載入壞檔（隨便文字）→ 不崩潰、顯示 0 把或錯誤訊息

### 3.3 匯出 `.mfd` / `.keys`

- [ ] 字典測試後按「**匯出 .mfd**」→ 顯示 `已匯出 dump_<uid>.mfd（1024 bytes）`＋路徑（`Downloads/HeliRFID/dumps/`）
- [ ] 按「**匯出 .keys**」→ 顯示 `已匯出 keys_<uid>.keys（N 把）`
- [ ] 用檔案管理器確認兩個檔案存在、`.keys` 一行一把 12 碼 hex

### 3.4 金鑰庫（profile）

- [ ] 按「**金鑰庫**」→ 列表每列 `UID · 1K/4K · 金鑰 N 把 · MM-dd HH:mm`
- [ ] 點一筆 → 載入：顯示該卡各扇區 `S00 A=… B=…`，自訂字典數量增加（重複金鑰不重算）
- [ ] 長按一筆 → 確認對話框 → 刪除後列表少一筆
- [ ] 按「**匯出庫**」→ 產生 `helirfid-keylibrary.zip` 並跳出分享（FileProvider），內容含 `<uid>.json`
- [ ] 按「**匯入庫**」→ 選該 zip → 顯示「金鑰庫匯入：N 張（目前共 M 張）」，同名覆蓋
- [ ] 匯入含 `../` 路徑的惡意 zip → 被拒絕（zip-slip 防護），不寫出目錄外檔案
- [ ] 金鑰庫檔案位置：`filesDir/profiles/<uid>.json`（`adb shell run-as com.helirfid ls files/profiles`）

### 3.5 寫回卡片（`KeyManagementActivity`，`WritePlan`／`CardWriter`／`WriteDiff`）

> 請用可弄壞的卡；預設**不寫 sector trailer**。

- [ ] 金鑰庫載入某卡 dump 後，按「**寫回卡片（金鑰庫 dump）**」→ 先顯示差異預覽（最多 20 筆 block 舊→新 hex；相同 block 不列）
- [ ] 取消或無差異時不寫入
- [ ] 未勾 trailer → 確認後開始寫入，流程顯示備份 → 逐 block 寫入（進度訊息＋可取消）→ 讀回驗證
- [ ] 寫入完成顯示成功訊息；重新讀取卡片內容與 dump 一致，**sector trailer 維持原樣**
- [ ] 勾「**包含 sector trailer**」→ 出現第二次確認，需輸入卡片 UID 或 `WRITE TRAILER` 才會繼續（輸入錯誤則不寫）
- [ ] 寫前備份存入金鑰庫備份槽（`<uid>.backup.json`），**不會**出現在金鑰庫列表／數量、也不會被匯出 zip
- [ ] 寫入中途按取消 → 顯示已取消／部分結果；不會彈還原
- [ ] 故意用錯誤金鑰造成讀回驗證失敗 → 彈「要用備份還原嗎？」，按「還原」→ 用備份寫回並顯示還原結果；按「不用」→ 只顯示失敗訊息

### 3.6 驗證地圖（`AuthMapActivity`）

- [ ] 按「**掃描驗證 (靠近卡片)**」→ 顯示進度條＋「取消」鈕，狀態列 `掃描中：sector 3/16 · 本扇區 12 把 · 累計 812 把 · 找到 1`
- [ ] 貼卡 → 完成後逐扇區顯示 `S00 ✓ A=FFFFFFFFFFFF B=--------`／`S05 ✗ A=-------- B=-------- （未找到）`
- [ ] 掃描中按「**取消**」→ 顯示「已取消（已驗證 N 個扇區，已試 M 把金鑰）」＋目前結果
- [ ] 掃描中掃描鈕／清除鈕被 disable（不能重入）

### 3.7 金鑰恢復（`KeyRecoveryActivity`）

- [ ] 進入後狀態列顯示「內建 N 組字典金鑰 + 檔案金鑰，請掃描 MIFARE Classic 卡片」（N ≈ 161 + 605 + 檔案金鑰）
- [ ] 若 `Downloads/HeliRFID/keys` 有多個 `.keys` 檔：狀態列顯示「內建 N 組字典金鑰 + 檔案金鑰（K 個檔案，載入 M 把 · 重複 D 已略過 · 無效 I 已略過），請掃描 MIFARE Classic 卡片」（無檔案時維持原訊息）；重複與無效 token 不重複載入
- [ ] 貼卡 → 自動字典掃描：狀態列 `進度: x/16 sectors · 已試 N 把金鑰`、進度條推進、下方逐扇區結果；每把候選先試 keyA，失敗才試 keyB，成功結果顯示 `命中方式：keyA` 或 `命中方式：keyB`
- [ ] **候選順序（金鑰庫優先）**：金鑰庫同扇區 keyA／keyB → 金鑰庫其他扇區 → 上一扇區成功金鑰 → 常見／內建／檔案金鑰 → MIFARE 自動金鑰（`auto_keys`）→ 自訂暴力破解（`??` 排最後）
- [ ] **金鑰庫已有金鑰的扇區最快命中**：金鑰庫 profile 已存某扇區 keyA／keyB 時，該扇區應第一個命中，結果 `[...]` 來源標示「金鑰庫」（或該金鑰的已知來源標籤）
- [ ] **只設 keyB 的扇區也能認證**：profile 只填 keyB（keyA 空白）→ 仍可掃到，結果顯示 `命中方式：keyB`；keyA 命中則顯示 `命中方式：keyA`
- [ ] **上一扇區成功 key 會提前嘗試**：上一扇區成功的 key 在下一扇區候選中排在常見／內建／檔案之前（非字典金鑰時來源標示「上一扇區金鑰」）
- [ ] **auto_keys 與暴力破解**：只有 `auto_keys/<uid>.key.mfd` 才有的金鑰命中時來源顯示「MIFARE 自動金鑰」；輸入含 `??` 的暴力格式（如 `A0A1??????FF`）時暴力金鑰固定排最後，命中來源顯示「自訂暴力破解」；格式錯誤（超過 2 個 `??`）顯示「暴力破解格式錯誤，最大支援 2 個 ??」
- [ ] **DumpSync 寫回金鑰庫**：掃描成功後回金鑰庫可見同 UID profile，`keyA`／`keyB` 皆更新為 trailer 讀到的值；完成狀態顯示「完成! N 組金鑰嘗試，恢復 K/M 個金鑰 · 已更新金鑰庫」
- [ ] **既有 dump 只更新已讀 trailer block**：原本有 dump 的 profile 掃描後，僅成功扇區的 trailer block（`sectorToBlock + blockCount - 1`）被更新，其他 block 與未成功扇區維持原樣
- [ ] **全新卡片不產生零填充假 dump**：金鑰庫原本沒有該 UID → 掃描後建立 profile 且 dump 為 0 bytes（不寫入零填充假 dump，不加入 `completeSectors`）
- [ ] 掃描結果上方顯示「候選字典：T 把 · 去重後 U 把（無效 I 已略過）」、缺漏扇區摘要（例「已找到 12/16 扇區 · 尚缺 4 個：1, 3–5」，連續 3 個以上壓縮為 a–b；全部找到顯示「全部 16 個扇區已找到金鑰」）與「建議下一步：…」（0 把→Darkside／hardnested；部分→Nested／hardnested；全部→可寫回金鑰庫或儲存）
- [ ] 掃描中「**取消**」→ 狀態列「已取消（已驗證 N）」
- [ ] 掃描中 Nested／Darkside／hardnested 按鈕被 disable
- [ ] **Nested 攻擊**：字典已找到 ≥1 扇區後按 → 逐扇區嘗試，成功時結果多一行 `Sector x 找到金鑰（Key A）：xxxxxxxxxxxx`（寫入成功時另起一行「（已更新金鑰庫）」）；按取消 → 「已取消（已驗證 N）」
- [ ] **Darkside 攻擊**：按 → 開始收集 nonce；若出現 `RAW_UNSUPPORTED`／`NOT_VULNERABLE` 屬正常（見 3.8）
- [ ] Nested／Darkside 完成後狀態列顯示「Nested 完成：新找到 N 個扇區 · 已找到 x/y 扇區 · 尚缺 …」（Darkside 類推），結果區同步更新缺漏扇區摘要與下一步建議
- [ ] **Nested／Darkside 寫回金鑰庫**：找到金鑰後回金鑰庫可見同 UID profile 更新（keyA 或 keyB）；keyB 結果只更新 keyB、不覆蓋既有 keyA（keyA 結果也不覆蓋既有 keyB）
- [ ] **trailer block 更新**：金鑰庫已有該 UID 的 dump 時，Nested／Darkside 讀得到扇區 trailer → 僅該扇區 trailer block（0–31：`sector * 4 + 3`；32–39：`128 + (sector - 32) * 16 + 15`）更新，其餘 block 維持原樣；讀不到 trailer 時只更新金鑰、不顯示寫入失敗、不影響已找到結果
- [ ] **全新卡不產生假 dump**：金鑰庫原本沒有該 UID → Nested／Darkside／hardnested 寫回後建立 profile 且 dump 為 0 bytes（不寫零填充假 dump）
- [ ] **hardnested 樣本**：按 → 選一份樣本檔（格式見下）→ 狀態列顯示 uid / sector / 樣本數 / 不同 nt → 進度訊息「候選 N → parity 後 M → 交集 key K 把」→ 顯示 `key：xxxxxxxxxxxx`
- [ ] 有貼卡時 hardnested 找到的 key 會顯示 `✓ 卡片驗證通過（Key A/B）` 或 `✗ 卡片驗證失敗`；驗證成功以目前卡片 UID 寫回金鑰庫，並由驗證 dump 更新該扇區 trailer block（僅該 block）
- [ ] **hardnested 離線樣本**：未貼卡時解出 key → 以樣本 `sample.uid`／`sample.sector` 寫入金鑰庫（回金鑰庫列表可見該 UID profile，dump 為 0 bytes、無零填充假 dump）
- [ ] 已貼卡且完成字典掃描後匯入 hardnested 樣本求解：結果尾端附缺漏扇區摘要與下一步建議；尚未字典掃描過就貼卡匯入樣本：顯示「（尚未字典掃描：貼卡掃描後可查看缺漏扇區與下一步）」
- [ ] hardnested 按取消 → 「已取消（已驗證 N）」

**hardnested 樣本檔格式（KEY=VALUE）**

```
# HeliRFID hardnested sample v1
uid=A0B1C2D3
sector=1
block=7
auth=11223344:4BF5A913:A0
auth=55667788:2F1588A3:F0
source=PN532
```

- `auth=nt:ntEnc:par`：nt（4B）、ntEnc（4B）、par（1 byte；bit7..bit4 = nonce byte0..3 的 parity）
- 至少 2 筆、不同 nt 才能收斂到唯一 key

### 3.8 已知限制

| 現象 | 原因 |
|---|---|
| nested 成功率低（約 1/16 級別） | Android NFC 無法控制 parity 位元；多試幾次或換卡 |
| darkside 一直失敗／`RAW_UNSUPPORTED`／`NOT_VULNERABLE` | 無法送 chosen Nr／讀 4-bit NACK；需外接 PN532/ACR122U 抓樣本後離線解（hardnested 樣本） |
| EV1 卡（PRNG 修正） | nested / darkside 皆不適用（需 hardnested 樣本） |
| 4K 卡只找到部分扇區 | sector 32–39 為 16 block/扇區，字典需含對應 key |
| auto_keys 沒生效 | 檔名需 `<uid小寫>.key.mfd`、放在 `Downloads/HeliRFID/auto_keys` 或 `Downloads/auto_keys`；`<uid>` 要與卡片 UID 相同 |

---

## 4. Dump 檢視／編輯（`DumpEditorActivity`，`DumpView`）

操作：工具箱 → Dump／分析 → **Dump 編輯器**（或由金鑰庫／Memory Dump 流程帶入 dump）。

- [ ] 載入一筆 MIFARE Classic 1K dump（16 扇區 / 64 block）→ 列表顯示 64 列，每列上排 `[NN] HEX ASCII`
- [ ] **一般資料 block** 下排顯示 `C1C2C3=x,x,x 權限：…`（權限文字依 MF1S50 Table 7/8，隨 sector trailer 的 access bits 改變）
- [ ] **value block**（例 value=1、addr=0 的 16 bytes）下排顯示 `value block：value=1 addr=0`；把補數改壞 → 顯示補數不符提示
- [ ] **sector trailer** 列以底色標出（每 4 個 block 最後一個；4K 卡 sector 32–39 為 16 block 的最後一個）
- [ ] trailer 列下排顯示 `Key A … GPB … Key B …`、`Access xx xx xx`（把 access bytes 的補數位改壞 → 標「補數不一致」）、`trailer 權限：…`，並列出本扇區各資料 block 的 `C1C2C3=x,x,x 權限：…`
- [ ] 點任一 block → 編輯對話框標題 `編輯區塊 N（S 扇區）`；trailer／value block 會多一行警告提示
- [ ] 輸入非 32 碼 hex（少於 32 碼或含 G）→ 拒絕並提示；輸入 32 碼 hex → 存檔後列表該列更新，且解碼文字同步重算
- [ ] 改完 trailer 的 access bits 後，本扇區資料 block 的權限文字跟著更新
- [ ] 4K dump（40 扇區 / 256 block）→ sector 32 以後的 block 編號與 trailer 高亮位置正確
- [ ] 離開再進入／切換畫面 → 編輯結果有保留（同步 `DumpStore`）
- [ ] 按「**從金鑰庫載入**」：金鑰庫沒有 dump 時 Toast「金鑰庫沒有 dump（先做字典測試或 Memory Dump）」；有 dump 的 profile 列為清單（每項 `UID · 卡型 · N 扇區 · K 把金鑰 · dump B bytes · yyyy-MM-dd HH:mm`），點選後列表載入該 dump、`txtDumpInfo` 顯示「已從金鑰庫載入 UID …（N blocks）」
- [ ] 未先載入就按「**存回金鑰庫**」→ Toast「先用『從金鑰庫載入』選一張卡」
- [ ] 從金鑰庫載入後改某個 block → 按「**存回金鑰庫**」→ Toast／`txtDumpInfo` 顯示「已存回金鑰庫（UID …，N blocks）」；回金鑰管理載入同 UID profile 確認 dump 已更新、金鑰仍在
- [ ] 載入後按「匯入 Dump」或「清除」→ 再按「存回金鑰庫」會被要求先從金鑰庫載入（不會誤存回別張卡）
- [ ] 「匯入 Dump」選外部標準 .eml（裸 32 碼 hex 行、可含 `+Sector:`／`#` 註解、舊 `Block: HEX`／`0: HEX` 格式）→ 可匯入、block 數與內容正確
- [ ] 「匯入 Dump」選空或無效 .eml（無任何合法 hex 資料行）→ Toast「匯入失敗: 檔案沒有可解析的區塊」，目前列表／編輯資料不被清掉

### 4.1 寫回卡片（`DumpEditorActivity`，共用 `WriteBackFlow`）

> 請用可弄壞的卡；預設**不寫 sector trailer**。流程與 3.5 相同，差別是寫入來源為「目前編輯中的 dump」。

- [ ] 沒有 dump 時按「**寫回卡片**」→ Toast「沒有 dump 可寫」，不進入等待
- [ ] 匯入非 64／256 block 的 dump（例：32 block）按「寫回卡片」→ Toast 拒絕（只支援 1K／4K），不進入等待
- [ ] 1K（64 block）或 4K（256 block）dump 按「**寫回卡片**」→ 出現「取消」鈕並停用寫回鈕，狀態列顯示「請把要寫入的 MIFARE Classic 卡片靠近手機…」
- [ ] 等待貼卡時按「取消」→ 狀態列「已取消等待貼卡」、取消鈕隱藏、按鈕恢復
- [ ] 等待貼卡時貼一張金鑰庫沒有 profile 的卡 → 狀態列「金鑰庫沒有這張卡的金鑰（先到金鑰管理做字典測試）」，取消鈕隱藏、按鈕恢復
- [ ] 貼金鑰庫有金鑰的同 UID 卡 → 背景讀卡（進度條＋可取消）→ 跳確認框：會寫 N 個 block／含 trailer 再加 M 個、差異預覽（最多 20 筆）、勾「含 sector trailer（key / access bits，風險高）」
- [ ] 讀卡途中按取消 → 不跳確認框，狀態列「已取消讀取卡片內容」，UI 收尾
- [ ] 未勾 trailer 按「寫入」→ 寫前備份存 `<uid>.backup.json` → 逐 block 寫入＋讀回驗證；成功顯示結果並 Toast；重新讀取卡片與編輯中的 dump 一致、**trailer 維持原樣**
- [ ] 勾 trailer 按「寫入」→ 二次確認需輸入該卡 UID 或 `WRITE TRAILER`（輸入錯誤不寫），成功後 trailer 也更新
- [ ] 寫入中進度條＋取消鈕可見、寫回鈕停用；按取消 → 文字「取消中…」並停用，結果為已取消、不彈還原
- [ ] 故意讓讀回驗證失敗（錯誤金鑰／不可寫卡）→ 狀態列顯示失敗原因，彈「要用備份還原嗎？」→ 按「還原」用備份寫回並顯示還原結果；按「不用」只顯示失敗
- [ ] 金鑰庫的「寫回卡片（金鑰庫 dump）」流程（3.5）行為不變

---

## 5. 卡片模擬（HCE）

> 先確認：設定 → NFC → 預設 NFC 服務沒有把 HCE 攔走。

### 5.1 多筆 NDEF（`HceNdefEmulationActivity`）

- [ ] 工具箱 → 模擬／HCE → **NDEF HCE 模擬**
- [ ] 選「純文字」輸入 `哈囉 HeliRFID` → 按「**新增記錄**」→ 列表出現 `1. 文字：哈囉 HeliRFID`
- [ ] 再新增 網址 `https://example.com/a`、電話 `0912345678`、簡訊 `0912345678|你好` → 共 4 筆
- [ ] 用 `↑` `↓` 調順序（第一筆不能上移、最後一筆不能下移）、`✕` 刪除
- [ ] 按「**啟動模擬**」→ 狀態列「NDEF HCE 模擬已啟動（4 筆）」；下方顯示 `目前 4 筆（NDEF N bytes）· 外部寫入：尚未偵測到`
- [ ] 另一台手機（NFC Tools）貼近 → 讀到 4 筆記錄且順序一致（文字／網址可點開、電話／簡訊可撥／發訊）
- [ ] 按「**清除**」→ 列表清空、狀態列「已清除模擬內容」
- [ ] 按「**從 NFC 標籤讀取 NDEF**」→ 貼實體 NDEF 標籤 → 讀到的記錄加入清單並填入編輯欄

### 5.2 外部寫入（0xD6 UPDATE BINARY）

- [ ] 模擬啟動中，用讀卡器／另一台手機的寫入功能寫入一筆新 NDEF（文字或網址）
- [ ] 回到 App 模擬頁（切回前景）→ 狀態列「**已被外部寫入（MM-dd HH:mm:ss）→ 已更新記錄清單**」，列表變成剛剛寫入的內容
- [ ] 再按「啟動模擬」→ 另一台讀取 → 讀到新內容
- [ ] 用讀卡器（ACR122U / PN532）：`SELECT AID D2760000850101` → `READ BINARY E103`（CC）→ `READ BINARY E104`（NDEF）順序正確

### 5.3 自訂 AID / APDU 腳本（`HceActivity`）

- [ ] 工具箱 → 模擬／HCE → **HCE 標籤模擬** → 頁面下方「自訂 AID / APDU 腳本」
- [ ] AID 欄輸入 `A0000002471001`（或留空用預設），腳本欄輸入：

  ```
  # 自訂 APDU 腳本
  00A4040007A0000002471001=6F0A9000
  00A40400=9000
  00CA9F7F=9F7F029000
  ```

- [ ] 按「**儲存 APDU 腳本**」→ 狀態列「APDU 腳本已儲存：3 條規則 · AID A0000002471001 已註冊」（失敗則「動態註冊失敗，只能用預設 AID A0000002471001」）
- [ ] 讀卡器送 `00 A4 04 00 07 A0 00 00 02 47 10 01` → 回 `6F 0A 90 00`（最長前綴優先）
- [ ] 送 `00 A4 04 00 02 AB CD` → 命中 `00A40400` → 回 `90 00`
- [ ] 送 `00 CA 9F 7F 00` → 回 `9F 7F 02 90 00`
- [ ] 送腳本沒有的指令（例 `00 B0 00 00 10`）→ 回 `6D 00`
- [ ] 腳本含註解（行首／行尾 `#`、`//`）與壞行 → 有效規則照常運作；行尾註解不會被吃進回應
- [ ] 行內註解：腳本輸入 `00A40400=9000 # select`、`00CA9F7F=9F7F029000 // get data` → 儲存後送對應 APDU 回 `9000`／`9F7F029000`（回應不含註解字母）
- [ ] 腳本錯誤行：輸入含 `garbage`、`00A4=900` 的腳本按「儲存 APDU 腳本」→ 跳出「APDU 腳本有 N 行錯誤」，訊息列「第 N 行：缺少 '='」等（最多 10 行，超過加「…其餘 K 行」）
- [ ] 承上按「取消」→ 狀態列「腳本有 N 行錯誤，未儲存」，不儲存、不重新註冊 AID
- [ ] 承上按「仍要儲存」→ 狀態列「APDU 腳本已儲存：M 條規則（已略過 N 行錯誤） · AID … 已註冊／使用預設 AID …」
- [ ] 測試 APDU：輸入 `00A4040007A0000002471001` 按「測試 APDU（用上方目前腳本）」→ 下方顯示「命中第 N 行規則（前綴 …）→ 回應 …」（不跳 Toast）；輸入未命中 APDU → 「未命中任何規則 → 服務會回 6D00」；輸入空／奇數長度／非 hex（例 `xyz`）→ 「APDU 格式錯誤（需為非空、偶數長度的 hex）」；不必先儲存，即時套用編輯區目前腳本
- [ ] 空回應規則：`00A4=` → 測試顯示「命中第 N 行規則（前綴 00A4）→ 回應 （空，僅回狀態字）」
- [ ] AID 驗證：輸入 `A000`（2 bytes）或含非 hex → Toast「AID 格式錯誤：需 5–16 bytes 的 hex（10–32 碼，可含空白／冒號）」且不儲存、不註冊；`A0 00 00 02 47 10 01`（含空白）可儲存；留空使用預設 AID
- [ ] 實機紀錄：另一支手機／讀卡機送出命中 APDU（例 `00 A4 04 00 07 A0 00 00 02 47 10 01`）後回到 HceActivity（或重開頁面，onResume 更新）→ 下方顯示「實機 APDU 紀錄：命中 1 · 未命中 0」與編號清單「#1 HH:mm:ss 命中第 N 行（前綴 00A4040007A0000002471001）→ 回應 6F0A9000」＋第二行「APDU …」（最長前綴命中較長那條、最新在上；文字可多行顯示不被截成單行）
- [ ] 再送未命中 APDU（例 `00 B0 00 00 10`）→ 「命中 1 · 未命中 1」，清單最上方變「#1 HH:mm:ss 未命中（回 6D00）」＋「APDU 00B0000010」，原命中紀錄變「#2 …」
- [ ] 命中空回應規則（`00A4=`）→ 清單中該筆顯示「→ 回應 （空，僅回狀態字）」
- [ ] 連續送超過 10 筆 APDU → 清單只顯示最新 10 筆（`#1`～`#10`，最新在上），較舊紀錄不再顯示；計數仍累計全部
- [ ] 按「清除實機紀錄」→ Toast「已清除實機 APDU 紀錄」，下方恢復「尚無實機 APDU 紀錄」；再送 APDU 計數從 0 重新累計且歷史只從 #1 開始
- [ ] 送出 APDU 前先切到其他 App 再回到 HceActivity → 實機紀錄即時反映最新一筆（onResume 更新）
- [ ] 規則命中統計：連續送出 `00 A4 04 00 07 A0 00 00 02 47 10 01` 3 次、`00 CA 9F 7F 00` 2 次、`00 A4 04 00 02 AB CD` 1 次 → 下方「熱門規則（前 5）：」顯示「1. 00A4040007A0000002471001 · 3 次」「2. 00CA9F7F · 2 次」「3. 00A40400 · 1 次」（依次數由多到少）
- [ ] 同次數排序：兩條規則各命中 1 次 → 排行依前綴字母升冪（例 `00A40400` 排在 `00CA9F7F` 前）
- [ ] 只顯示前 5：命中 6 種以上不同規則 → 排行只列前 5 名（第 6 名以後不顯示；命中計數仍累計全部；統計最多保留 20 條前綴，超過時淘汰次數最少者）
- [ ] 未命中 APDU（例 `00 B0 00 00 10`）→ 命中／未命中計數與歷史照常更新，但規則命中統計不變（未命中不計入）
- [ ] 按「清除實機紀錄」→ 規則統計恢復「尚無規則命中統計」（同時清除歷史與計數）；再送命中 APDU 排行從 1 次重新累計
- [ ] 送出 APDU 後回到 HceActivity → 規則排行即時反映（onResume 更新）
- [ ] 空回應（`00A4=`）→ 回 0 bytes（無 9000）

- [ ] 按「**載入範本**」→ 跳出標題「APDU 範本」的選單，含 4 個範本：NDEF Type 4 基本／EMV 支付（Visa AID）／ISO 7816 通用選卡／門禁自訂 AID 起手式（每項附說明）
- [ ] 先記下目前 AID／腳本、狀態列、測試 APDU 結果與實機紀錄／統計 → 按「載入範本」選 NDEF Type 4 基本 → AID 欄填入 `D2760000850101`、腳本欄填入 3 條規則（選 NDEF App、選 CC E103、讀 CC），狀態列顯示 `已載入範本「NDEF Type 4 基本」（尚未儲存，請確認後按儲存 APDU 腳本）`、測試 APDU 結果清空；實機紀錄／統計不變，且尚未儲存或註冊新 AID
- [ ] 按「載入範本」後在選單按「取消」→ 編輯區 AID／腳本、狀態列與測試 APDU 結果均不變
- [ ] 載入 NDEF Type 4 基本範本後按「**儲存 APDU 腳本**」→ 狀態列顯示「APDU 腳本已儲存：3 條規則 · AID D2760000850101 已註冊」（動態註冊失敗時顯示「動態註冊失敗，只能用預設 AID A0000002471001」），規則數與 AID 註冊結果正確
- [ ] 以載入的 NDEF 範本在「測試 APDU」輸入 `00A4040007D2760000850101` 按「測試 APDU（用上方目前腳本）」→ 顯示「命中第 N 行規則（前綴 00A4040007D2760000850101）→ 回應 9000」

### 5.4 已知限制

| 現象 | 原因 |
|---|---|
| 無法模擬 MIFARE Classic 的 UID | Android HCE 只模擬 ISO 7816-4 / NDEF Type 4 |
| 另一台手機讀不到 | 對方 NFC 天線位置、未開 NFC／螢幕鎖定；部分 ROM 要求解鎖 |
| 自訂 AID 動態註冊失敗 | `registerAidsForService()` 部分裝置不支援 → 改用預設 `A0000002471001` |
| 外部寫入沒觸發 | 需讀卡器主動送 `00 D6` 到 NDEF 檔（`E104`）；手機對手機不一定會送 |
| 套用後讀到舊內容 | service 需 reload；切回前景或重開 App 再試 |

---

## 6. 已知限制總表（Android 標準 NFC 堆疊）

| 限制 | 影響 | 說明 |
|---|---|---|
| 無法控制 parity / CRC | 金鑰（nested / darkside） | 成功率低，回 `RAW_UNSUPPORTED`／`NOT_VULNERABLE` |
| 無法送 chosen Nr / 讀 4-bit NACK | 金鑰（darkside） | 需 PN532 / ACR122U；可用 hardnested 樣本離線解 |
| EV1 卡（PRNG 修正） | 金鑰 | nested / darkside 無效，需 hardnested 樣本 |
| HCE 無法模擬 Classic UID | 卡片模擬 | 只模擬 NDEF Type 4 / ISO 7816-4 |
| HCE 自訂 AID 動態註冊可能失敗 | 卡片模擬 | 退回預設 `A0000002471001` |
| HCE 寫入需 reader 送 `00 D6` | 卡片模擬 | 手機對手機不一定觸發 |
| 4K 卡版面 | 金鑰／寫回 | 32+ 扇區為 16 block/扇區 |
| 快速模式可能漏找 | 字典測試 | 只試常見前 20 把＋上一扇區成功的 key；找不到時取消勾選改跑完整字典 |
| Dump 編輯器只解析 Classic 結構 | Dump 檢視 | value block／trailer 解碼只適用 MIFARE Classic；NTAG／DESFire 不適用 |

---

## 7. 驗收回報格式

```
裝置：<型號> / Android <版本>
App：v4.17.0 (26)
測試卡：<UID> / <1K|4K> / key=<已知 key>
結果：
- 主頁：PASS / FAIL（失敗項：…）
- 工具箱：PASS / FAIL（…）
- 金鑰（字典／快速模式／金鑰庫／驗證地圖／恢復）：PASS / FAIL（…）
- Dump 檢視／編輯（DumpView）：PASS / FAIL（…）
- 寫回卡片（WritePlan／CardWriter／WriteDiff／WriteBackFlow；金鑰管理＋Dump 編輯器）：PASS / FAIL（…）
- 卡片模擬：PASS / FAIL（…）
備註：<logcat / 截圖 / 失敗訊息>
```

除錯用 logcat：

```bash
adb logcat -s HeliRFID:V AndroidRuntime:E
```
