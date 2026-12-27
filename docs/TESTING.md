# HeliRFID v5 真機測試清單（QA）

本文件是 **真機驗收** 清單：每個模組照順序打勾即可。單元測試（`./gradlew test`，76 tests）已覆蓋純邏輯，
這份文件只列 **需要實機／實卡** 的項目。

版本：v5.2.0（`versionCode 520`）

---

## 0. 環境與前置

### 0.1 裝置

- [ ] Android 手機（minSdk 23 / Android 6.0 以上），**NFC 已開啟**（設定 → 連線 → NFC）
- [ ] 已安裝 `app-release.apk`（或 `app-debug.apk`），App 可正常開啟、三個分頁（讀卡號 / 金鑰 / 卡片模擬）都在
- [ ] 第二台手機（Android，NFC 開啟）＋ 可安裝 **NFC Tools**（或同類 NDEF 讀寫 App），用來驗證卡片模擬
- [ ] 選填：USB 讀卡機（ACR122U / PN532）＋ `nfcpy` / `libnfc`，用來驗證 HCE 的 APDU 腳本與 0xD6 寫入

### 0.2 測試卡

| 卡片 | 必要 | 用途 |
|---|---|---|
| MIFARE Classic 1K（已知 Key A / Key B，例出廠 `FFFFFFFFFFFF`） | **必要** | 讀卡號、金鑰測試、dump、寫回卡片 |
| MIFARE Classic 1K（已改過 key，至少一把已知） | 選填 | nested / 多扇區 |
| MIFARE Classic 4K | 選填 | 4K 版面（32+ 扇區、16 block/扇區） |
| MIFARE Ultralight / NTAG213 | 選填 | 非 Classic 的錯誤路徑（`NOT_CLASSIC`） |

> 建議：**寫回卡片** 測試請用「可以弄壞」的卡（或先備份），不要拿門禁卡練。

### 0.3 建置確認（開發者）

- [ ] `./gradlew test` → `BUILD SUCCESSFUL`（76 tests，0 failures）
- [ ] `./gradlew assembleDebug` → `BUILD SUCCESSFUL`
- [ ] `./gradlew assembleRelease` → `BUILD SUCCESSFUL`（APK 在 `app/build/outputs/apk/release/app-release.apk`）

---

## 1. 模組一：讀卡號（`UidFragment`）

操作：分頁 1 → 按「**開始掃描**」→ 把卡貼在手機 NFC 感應區（通常背面上方）→ 聽到提示音／震動後拿起。

### 1.1 基本資訊

- [ ] 貼卡後畫面出現 **UID**，格式為 8 碼 hex（4 bytes 卡，例 `A0B1C2D3`）
- [ ] **反轉** 欄位 = UID 位元組反轉（例 `D3C2B1A0`）
- [ ] **8 碼 / 10 碼** 欄位依卡片長度顯示（4 bytes → 8 碼；7 bytes → 14 碼）
- [ ] **Wiegand 26**（4 bytes UID）與 **Wiegand 34**（7 bytes UID）有值；4 bytes 卡 Wiegand 34 可能顯示不適用或補 0（依實作）
- [ ] **ATQA** 與 **SAK** 有值（Classic 1K 常見 `ATQA 0400` / `SAK 08`）
- [ ] **技術** 清單顯示 `NfcA`、`MifareClassic`（1K）、`Ndef`（若卡有 NDEF）
- [ ] **記憶體大小** 顯示 1024 bytes（1K 卡）／4096 bytes（4K 卡）
- [ ] 「**複製 UID**」→ 剪貼簿內容等於 UID 欄位

### 1.2 異常／邊界

- [ ] 貼非 NFC 卡（悠遊卡／信用卡）→ 顯示該卡 UID 與技術（不一定有 MifareClassic）
- [ ] 按「**停止掃描**」→ 按鈕文字變回「開始掃描」，再貼卡不會更新

### 1.3 NDEF 與 Ultralight（方向 U）

- [ ] 貼一張有 NDEF 的卡（NTAG / 手機模擬的 NDEF）→ 結果區出現 `NDEF : N 筆` 與記錄內容：
  - [ ] 文字記錄顯示 `文字 [語言碼] 內容`（例 `1. 文字 [zh] 哈囉 HeliRFID`）
  - [ ] 網址記錄顯示還原後的完整 URI（例 `2. 網址 https://example.com/a`）
  - [ ] 電話／簡訊顯示 `tel:…`／`sms:…?body=…`
  - [ ] 其他 TNF 顯示 `其他 TNF=4 type=ab 0102…`（payload hex）
- [ ] 貼 MIFARE Ultralight（4 bytes UID）→ 顯示 `Ultralight 卡型 : MIFARE Ultralight`、`預估 page 數 : 16`、`Pages（前 N 頁）` 每頁 4 bytes hex（`P00 : 04A1B2C3` …）
- [ ] 貼 NTAG213（7 bytes UID）→ 顯示 `NTAG 系列 / Ultralight（7 bytes UID）`、`預估 page 數 : 45`，讀到實際可讀的頁數（前 16 頁）
- [ ] 貼 ISO-DEP 卡（DESFire / 信用卡）→ 只顯示 UID、ATQA/SAK、技術清單，不 crash
- [ ] 貼沒有 NDEF 的 Classic 卡 → 不顯示 NDEF 區塊（或顯示「（無記錄）」），其餘欄位正常

### 1.4 已知限制

| 現象 | 原因 |
|---|---|
| 只有 UID、沒有 MifareClassic | 該卡不是 Classic（例如 NTAG / DESFire / CPU 卡） |
| 7 bytes UID 卡 Wiegand 26 不顯示 | Wiegand 26 只支援 4 bytes UID |
| 一直讀不到 | 手機 NFC 天線位置不對、卡太遠、或 NFC 被其他 App 佔用（先關其他 NFC App） |
| NDEF 顯示「讀取失敗」 | 卡是 NDEF Formatable（未格式化）或非 NDEF 卡；不影響 UID 顯示 |
| Ultralight 只讀到部分頁 | 該卡實際頁數小於 16（例 Ultralight 16 頁、NTAG213 45 頁），讀超出頁數會停 |
| NTAG 卡型只顯示「NTAG 系列」 | 未做 `GET_VERSION`，無法區分 NTAG213/215/216 |

---

## 2. 模組二：金鑰（`KeyFragment`）

操作：分頁 2 → 按「**開始測試**」→ 貼卡 → 字典逐把測試每個扇區（進度條＋取消鈕）。

### 2.1 字典測試（已知 key 的卡）

- [ ] 貼卡後進度條開始跑，狀態列顯示目前測試的扇區／key
- [ ] 找到 key 後該扇區列顯示 **Key A / Key B**（例 `FFFFFFFFFFFF`）
- [ ] 全部扇區跑完 → 顯示找到幾個扇區；**已找到的扇區會存進 profile**（`filesDir/profiles/<uid>.json`）
- [ ] 按「**停止**」→ 立刻中止，已找到的結果保留
- [ ] 換一張沒測過的卡再跑 → 進度從 0 開始、結果不混到上一張

### 2.2 dump 檢視與編輯

- [ ] 按「**檢視 dump**」→ 出現扇區清單（`S00  A=…  B=…`）
- [ ] 點任一扇區 → 顯示該扇區 4 個 block 的 hex / ASCII、value block（若為 value block）、access bits（`FF 07 80` 之類）與權限文字
- [ ] 選一個資料 block（非 trailer）→ 修改 hex → 按確定 → 回到金鑰頁，重新「檢視 dump」內容已更新（寫回 profile）
- [ ] 輸入非 32 個 hex → 應被拒絕（Toast 或錯誤訊息），不會改到 profile
- [ ] 選 trailer block 編輯 → 應提示 access bits／key 需符合格式（`FF0780` 類）

### 2.3 匯出／匯入

- [ ] 按「**匯出 dump**」→ 產生 `.mfd`（1024 bytes 對 1K 卡；4K 卡 4096 bytes）→ 可用檔案管理器開啟
- [ ] 按「**匯出金鑰**」→ 產生 `.keys` 文字檔（每行 `扇區:keyA:keyB` 之類，依實作）
- [ ] 按「**載入金鑰檔**」→ 選剛匯出的 `.keys` → 再跑字典測試 → 能直接用自訂字典找到 key
- [ ] 載入壞檔（隨機文字）→ 不崩潰、顯示錯誤或忽略

### 2.4 nested（已知一把 key 推其他扇區）

- [ ] 至少有一個扇區已找到 key 時按 nested → 進度顯示候選批次（每批 24 個）＋可取消
- [ ] 成功時新扇區的 key 出現在列表並存入 profile
- [ ] 按取消 → 立刻停止、不崩潰
- [ ] 已驗證過的 key 會快取（重跑不再重算同一個候選）

### 2.5 Darkside 與離線樣本

- [ ] 按「**Darkside**」→ 開始對卡做 darkside（會多次重啟卡片、進度回報）
- [ ] 中途按取消 → 停止
- [ ] 按「**載入樣本**」→ 貼上/載入一份 `DarksideSample` 文字（含 `uid` / `sector` / `block` / `nt` / `nr` / `ar` / `ks` / `par`）→ 離線解出候選 key
- [ ] 樣本格式錯誤 → 顯示驗證錯誤訊息，不崩潰

### 2.6 金鑰庫（profile）

- [ ] 按「**金鑰庫**」→ 列出已存的 profile（每列顯示 UID／扇區數／時間）
- [ ] 點一筆 → 載入該 profile（金鑰列表更新）
- [ ] 長按一筆 → 跳出刪除確認 → 確認後該筆消失
- [ ] 按「**匯出庫**」→ 產生 zip（內含所有 `<uid>.json`）
- [ ] 按「**匯入庫**」→ 選該 zip → 同名覆蓋、壞檔略過、不崩潰
- [ ] 匯入一個含 `../` 路徑的惡意 zip → 被拒絕（zip-slip 防護），不寫出目錄外檔案

### 2.7 已知限制

| 現象 | 原因 |
|---|---|
| nested 成功率不是 100% | Android NFC 無法控制 parity 位元；實測成功率約 1/16 級別（需重試多次） |
| darkside 一直失敗 | 同上：無法送 chosen Nr／讀 4-bit NACK；`RAW_UNSUPPORTED`／`NOT_VULNERABLE` 是正常回報，改用離線樣本 |
| EV1 卡（PRNG 已修正） | nested / darkside 皆不適用（需 hardnested，v5 未實作） |
| 4K 卡只找到部分扇區 | 4K 卡 sector 0–31 為 4 block/扇區、32–39 為 16 block/扇區；字典需含對應 key |
| 找不到 key | 卡片不在預設字典（先用「載入金鑰檔」自訂字典）或該扇區 key 未知 |

---

## 3. 模組三：卡片模擬（`SimFragment`）

> 先確認：設定 → NFC → **預設付款應用程式** 或 **預設 NFC 服務** 沒有把 HCE 攔走；HeliRFID 的 HCE service 已註冊（NDEF AID `D2760000850101`、自訂 AID `A0000002471001`）。

### 3.1 多筆 NDEF 記錄

- [ ] 選類型「文字」→ 輸入 `哈囉 HeliRFID` → 按「**新增記錄**」→ 列表出現 `1. 文字：哈囉 HeliRFID`
- [ ] 再新增「網址」`https://example.com/a`、電話 `0912345678`、簡訊 `0912345678|你好` → 列表共 4 筆
- [ ] 按 `↑` / `↓` → 順序改變（第 1 筆不能上移、最後 1 筆不能下移）
- [ ] 按 `✕` → 該筆移除
- [ ] 按「**套用模擬內容**」→ 狀態列顯示「目前模擬：4 筆記錄（NDEF N bytes）」
- [ ] 按「**清除模擬**」→ 列表清空、狀態列顯示已清除

### 3.2 用另一台手機讀取

- [ ] 兩台手機 NFC 對貼 → 另一台（NFC Tools / 系統讀取）看到 NDEF 記錄：文字內容、網址可點開、電話／簡訊可撥／發訊
- [ ] 多筆時另一台看到 **多筆記錄** 且順序一致
- [ ] 文字語言碼為 `zh`（若 App 顯示語言碼）

### 3.3 HCE 外部寫入（0xD6）

- [ ] 用讀卡機／另一台手機的寫入功能（NFC Tools → 寫入 NDEF）對貼 → 寫入一筆文字或網址
- [ ] 回到 HeliRFID 模擬分頁（切回前景）→ 狀態列顯示「**已被外部寫入（HH:mm:ss）** → 已更新記錄清單」，列表變成剛剛寫入的內容
- [ ] 重新按「套用模擬內容」→ 再用另一台讀取 → 讀到的是新內容
- [ ] 用只支援 Type 4 Tag 的讀卡機（ACR122U / PN532）→ `SELECT AID D2760000850101` → `READ BINARY E103`（CC）→ `READ BINARY E104`（NDEF）順序正確

### 3.4 自訂 AID / APDU 腳本

- [ ] 在「自訂 AID」欄位輸入 `A0000002471001`（或按提示留空用預設）
- [ ] 在腳本欄位輸入（每行 `指令前綴hex=回應hex`）：

  ```
  # 自訂 APDU 腳本
  00A4040007A0000002471001=6F0A9000
  00A40400=9000
  00CA9F7F=9F7F029000
  ```

- [ ] 按「**儲存 APDU 腳本**」→ 狀態列顯示「APDU 腳本已儲存：3 條規則」；若 AID 有註冊成功顯示「AID A0000002471001 已註冊」，失敗顯示「（動態註冊失敗，僅能用預設 AID A0000002471001）」
- [ ] 用讀卡機送 `00 A4 04 00 07 A0 00 00 02 47 10 01` → 回 `6F 0A 90 00`（較長前綴優先）
- [ ] 送 `00 A4 04 00 02 AB CD` → 命中 `00A40400` → 回 `90 00`
- [ ] 送 `00 B0 00 00 10`（腳本沒有的指令）→ 回 `6D 00`
- [ ] 送 `00 CA 9F 7F 00` → 回 `9F 7F 02 90 00`
- [ ] 腳本含空回應（`00A4=`）→ 回空資料（0 bytes，無 9000）
- [ ] 腳本含註解行 `# …` 與壞行 → 忽略不影響其他規則

### 3.5 已知限制

| 現象 | 原因 |
|---|---|
| 無法模擬 MIFARE Classic 的 UID | Android HCE 只模擬 ISO 7816-4 / NDEF Type 4，不能模擬 Classic UID（需 PN532 / ACR122U） |
| 另一台手機讀不到 | 對方手機 NFC 天線位置、或對方未開 NFC / 螢幕鎖定；HCE 需裝置解鎖（本 App `requireDeviceUnlock=false`，但部分 ROM 仍要求解鎖） |
| 自訂 AID 動態註冊失敗 | `CardEmulation.registerAidsForService()` 在部分裝置／ROM 不支援；改用預設 `A0000002471001` |
| 外部寫入沒觸發 | 需讀卡機主動送 `00 D6` UPDATE BINARY 到 NDEF 檔（`E104`）；手機對手機不一定會送 |
| 套用後另一台讀到舊內容 | 套用後 service 需要 reload；重新切換分頁或重開 App 再試 |

---

## 4. 寫回卡片（`KeyFragment` → 寫回卡片）

前置：已掃過一張卡（有 `lastTag`）＋已載入 profile（或本次測試找到金鑰）＋ dump 有內容。

### 4.1 差異預覽

- [ ] 按「**寫回卡片**」→ 先顯示「讀取卡片內容以計算差異…」→ 跳出確認對話框
- [ ] 對話框顯示「會覆蓋卡片內容（共 N 個 block），無法復原」，下方「差異預覽：會變動 X 個 block（不變 Y 個）」
- [ ] 有變動時列出前 20 筆：`B01  舊hex → 新hex`（超過 20 筆顯示「… 還有 K 個」）
- [ ] 若卡片內容與 profile 完全相同 → 顯示「會變動 0 個 block（不變 N 個）」
- [ ] 若讀不到卡片內容（key 不對／卡離開）→ 顯示「**無法比較（讀不到卡片內容）**」，仍可繼續寫入
- [ ] 有扇區讀不到時 → 附註「（有 K 個扇區讀不到，其 block 差異可能不準）」

### 4.2 確認與 trailer 二次確認

- [ ] 不勾「含 sector trailer」→ 按「寫入」→ 直接開始（不寫 trailer block 3/7/…）
- [ ] 勾「含 sector trailer（key / access bits，風險高）」→ 按「寫入」→ **再跳一個對話框**「寫入 trailer 二次確認」
- [ ] 輸入卡片 UID（不分大小寫）→ 按「繼續」→ 開始寫入（含 trailer）
- [ ] 輸入 `WRITE TRAILER` → 也接受
- [ ] 輸入其他文字 → Toast「輸入不符，已取消」→ 不寫入
- [ ] 按「取消」→ 不寫入、狀態列不變

### 4.3 進度、驗證、結果

- [ ] 寫入時狀態列顯示「備份：…」→「寫入：寫入 block N（i/total）」→「驗證 block N」
- [ ] 完成顯示「寫入完成：已寫 N/N block，驗證全部一致」＋ Toast「寫入完成」
- [ ] 寫入後用另一支 App 或重新掃描 → 卡片內容 = profile dump（trailer 未被改，除非有勾）
- [ ] 按取消鈕 → 中止，顯示「CANCELLED」訊息含已寫數量
- [ ] 錯誤路徑：
  - [ ] 拿非 Classic 卡 → `NOT_CLASSIC`「這張卡不是 MIFARE Classic」
  - [ ] 沒有 key 的扇區被略過（不應出現 `AUTH_FAILED`）
  - [ ] 故意把 profile 的 key 改錯 → `AUTH_FAILED`「扇區 S 認證失敗（key …）」
  - [ ] 中途把卡拿開 → `WRITE_FAILED`／`ERROR`

### 4.4 備份與還原

- [ ] 寫入前自動備份 → 狀態列顯示「已備份 N 個扇區（M block），跳過 K 個扇區」
- [ ] 檔案存在：`filesDir/profiles/<uid>.backup.json`（可用 adb `run-as com.helirfid ls files/profiles` 確認）
- [ ] 金鑰庫列表 **不會** 多出備份檔那一筆；「匯出庫」zip 內也 **沒有** `.backup.json`
- [ ] 模擬失敗（例如寫到一半把卡拿開）→ 跳出「**要用備份還原嗎？**」
- [ ] 按「還原」→ 狀態列顯示「還原：…」→ 完成「還原完成：已寫 N/N block，驗證全部一致」
- [ ] 按「不用」→ 不還原、維持失敗訊息

### 4.5 已知限制

| 現象 | 原因 |
|---|---|
| 無法寫入某些扇區 | 該扇區 key 不在 profile／認證失敗（`AUTH_FAILED`） |
| 寫入後讀不到該扇區 | 勾了「含 sector trailer」且寫入的 access bits 鎖住該扇區 → 需有備份且 key 還在才能還原 |
| 驗證不一致 `VERIFY_MISMATCH` | 卡為 value block／特殊 access bits／寫入期間卡離開 → 用備份還原 |
| 備份只有部分扇區 | 沒 key 或認證失敗的扇區讀不到（`sectorsSkipped`） |
| 差異預覽不準 | 讀不到的扇區在備份 dump 內為 0 → 會被當成「會變動」 |

---

## 5. 已知限制總表（Android 標準 NFC 堆疊）

| 限制 | 影響模組 | 說明 |
|---|---|---|
| 無法控制 parity / CRC | 金鑰（nested / darkside） | 成功率低，回 `RAW_UNSUPPORTED`／`NOT_VULNERABLE` |
| 無法送 chosen Nr / 讀 4-bit NACK | 金鑰（darkside） | 需外接 PN532 / ACR122U；離線樣本可重播 |
| EV1 卡（PRNG 修正） | 金鑰 | nested / darkside 無效，需 hardnested（未實作） |
| HCE 無法模擬 MIFARE Classic UID | 卡片模擬 | 只模擬 NDEF Type 4 / ISO 7816-4 |
| HCE 自訂 AID 動態註冊可能失敗 | 卡片模擬 | 退回預設 AID `A0000002471001` |
| HCE 寫入需 reader 送 `00 D6` | 卡片模擬 | 手機對手機不一定觸發 |
| sector trailer 寫入風險 | 寫回卡片 | 預設跳過；勾選需二次確認 |
| 4K 卡版面 | 金鑰／寫回 | 32+ 扇區為 16 block/扇區（已支援，需自備 4K 卡驗證） |

---

## 6. 驗收回報格式

```
裝置：<型號> / Android <版本>
App：v5.2.0 (520)
測試卡：<UID> / <1K|4K> / key=<已知 key>
結果：
- 讀卡號：PASS / FAIL（失敗項：…）
- 金鑰：PASS / FAIL（…）
- 卡片模擬：PASS / FAIL（…）
- 寫回卡片：PASS / FAIL（…）
備註：<logcat / 截圖 / 失敗訊息>
```

logcat 過濾（除錯用）：

```bash
adb logcat -s HeliRFID:V AndroidRuntime:E
```
