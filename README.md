# HeliRFID v5 — NFC 工具箱（讀卡號 / 金鑰 / 卡片模擬）

<div align="center">

**禾秝軟體開發團隊**

大改版：只留下三件事 —— **讀卡號（UID / NDEF / Ultralight pages）**、**金鑰（字典 / nested / darkside / 離線樣本 / 寫回卡片）**、**卡片模擬（HCE NDEF / 自訂 APDU）**

[![Version](https://img.shields.io/badge/version-v5.4.0-blue.svg)](https://github.com/js0935/HeliRFID/releases/latest)
[![License](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
[![Android](https://img.shields.io/badge/android-6.0%2B-green.svg)](https://developer.android.com/)

</div>

---

## 三個模組

### 1. 讀卡號（`UidFragment` / `NfcUid`）

| 功能 | 說明 |
|---|---|
| UID | hex、反轉、8 碼、**10 碼十進位**、**Wiegand 26**、**Wiegand 34** |
| 卡片資訊 | ATQA、SAK、技術清單、是否 MIFARE Classic、記憶體大小（sector / block） |
| NDEF | 讀出 NDEF 記錄並解析：文字（語言碼＋內容）、網址（URI 前綴表還原）、電話／簡訊、其他 TNF 顯示 hex（`NdefDecode`） |
| Ultralight / NTAG | 卡型判斷（ATQA／SAK／`MifareUltralight.getType()`）、預估 page 數、讀取前 16 pages（每 page 4 bytes hex）（`TagExtra`） |
| 其他 | 一鍵複製 UID；非 Classic / ISO-DEP 等卡只顯示技術清單，不 crash |

### 2. 金鑰（`KeyFragment` / `KeyTester` / `KeyDictionary` / `NestedAttack` / `DarksideAttack` / `Crapto1`）

| 功能 | 說明 |
|---|---|
| 字典測試 | 內建 80+ 把金鑰，逐扇區試 key A / key B；可載入 MCT `.keys` 或 M1T `.mfd` 當自訂字典 |
| Nested attack | 用已知金鑰推同卡其他扇區：`Crapto1`（Crypto1 LFSR / `lfsr_recovery32`）+ 分批 24 把驗證、可取消、進度回報、金鑰快取 |
| Darkside attack | 沒有已知金鑰時：收集 nonce → chosen Nr / NACK → `lfsrCommonPrefix` → 候選 → 分批驗證（見「已知限制」） |
| 離線樣本重播 | `DarksideSample` 文字格式（uid/sector/block/nt/nr/ar/ks/par/note/source）→ `attackOffline()` 走還原＋驗證 |
| Hardnested 樣本（資料層） | `HardnestedSample`：`uid/sector/block` ＋多筆 `auth=nt:ntEnc:par`（可附 `\|note`）parse／serialize、欄位驗證（hex 長度、uid 4–8 bytes、上限 512 筆）、統計（樣本數／不同 nt／parity 分佈） |
| Hardnested 核心（`HardnestedCore`） | `ks = ntEnc ^ nt` → `Crapto1.lfsrRecovery32(ks, nt ^ uid4)` 取候選狀態 → parity 過濾（4 個 parity bits，約濾掉一半）→ `lfsrRollbackWord` + `getLfsr` 得 12 碼 key → 多筆樣本 key 交集（兩筆樣本即收斂到唯一 key）；**尚未接 UI** |
| 金鑰庫 | `CardProfile` + `ProfileStore`：每張卡一個 profile（UID → 金鑰 → dump），`filesDir/profiles/<uid>.json`；掃到同 UID 自動載入、找到金鑰自動存檔 |
| 金鑰庫 UI | 列表（UID/卡型/金鑰數/更新時間）、點擊載入、長按刪除（確認） |
| 整庫匯出／匯入 | `ProfileArchive`：zip（`<uid>.json` + `<uid>.mfd`），同名覆蓋、壞檔略過、防 zip-slip |
| Dump 檢視／編輯 | `DumpView`：block hex/ascii、value block 解碼、sector trailer（keyA / access bits C1C2C3 + 補數檢查 / GPB / keyB）、權限文字（MF1S50 Table 7/8）；可編輯 block 寫回 profile |
| 匯出 | `.mfd` dump、`.keys` 金鑰檔（資料來自 profile） |
| **寫回卡片** | `WritePlan` + `CardWriter`：寫前備份（`ProfileStore` 備份槽）→ 逐扇區認證 → `writeBlock` → 讀回驗證；**預設跳過 sector trailer**，勾「含 trailer」要再輸入 UID／`WRITE TRAILER` 二次確認；失敗會問「要用備份還原嗎？」；詳見下方「寫回卡片」章節 |

### 3. 卡片模擬（`SimFragment` / `HceNdefService` / `HceApduService`）

**NDEF（多筆記錄）**
- 可新增／編輯／刪除多筆記錄，類型：文字 / 網址 / 電話 / 簡訊；列表可調順序（↑ ↓）
- 打包成單一 `NdefMessage`：文字用 `TNF_WELL_KNOWN + RTD_TEXT`（含語言碼 `zh`）、網址／電話／簡訊用 `RTD_URI`（前綴表：`https://`=0x04、`tel:`=0x05，簡訊用 0x00 + `sms:`）
- 存進 SharedPreferences（`sim_items`），重開 App 保留
- HCE AID：`D2760000850101`（NDEF Type 4 Tag）

**HCE 寫入（0xD6 UPDATE BINARY）**
- 外部讀卡機寫入的 NDEF → `NdefCodec.decodeMessage()` 解析回記錄清單 → 存回 `sim_items`
- 記錄 `sim_written_at`；`SimFragment` 回到前景時偵測到就更新清單並顯示「已被外部寫入（HH:mm:ss）」
- 維持 Type 4 Tag 結構：CC 檔 `E103`（14 bytes）、NDEF 檔 `E104`（2 bytes 長度 + NDEF）

**自訂 AID / APDU 腳本**
- 腳本格式（每行一條，`#` 開頭為註解）：

```
# 指令前綴hex=回應hex
00A4040007A0000002471001=6F0A9000
00A40400=9000
00CA9F7F=9F7F029000
```

- 比對規則：**最長前綴優先**；沒命中回 `6D00`
- 預設靜態 AID：`A0000002471001`（`apduservice_custom.xml`）
- 在「自訂 AID」欄位輸入其他 AID（hex）按儲存 → 嘗試用 `CardEmulation.registerAidsForService()` 動態註冊（category `other`）；失敗會提示只能用預設 AID

---

## 寫回卡片（金鑰 → 卡片）

在「金鑰」分頁，掃過卡（或從金鑰庫載入 profile）之後，按 **寫回卡片** 會把 profile 的 dump 寫回卡片。

### 流程

1. **確認對話框**：顯示要寫幾個 block，並警告「會覆蓋卡片內容，無法復原」；同時先讀一次卡片內容做**差異預覽**（「會變動 N 個 block（不變 M 個）」，列出前 20 筆 `Bxx 舊hex → 新hex`；讀不到就顯示「無法比較（讀不到卡片內容）」）
2. **寫前備份**：先用已知金鑰把可讀的扇區整區讀回 → 存到備份槽 `filesDir/profiles/<uid>.backup.json`（單一槽，新備份覆蓋舊的）→ 狀態列顯示「已備份 N 個扇區（M block），跳過 K 個扇區」
3. **寫入**：逐扇區認證 → `writeBlock`（每 block 回報進度、可取消）→ 全部寫完後**讀回驗證**
4. **結果**：`寫入完成：已寫 N/N block，驗證全部一致`；或錯誤碼 `NOT_CLASSIC`／`NO_UID`／`NO_OPS`／`AUTH_FAILED`／`WRITE_FAILED`／`VERIFY_MISMATCH`／`CANCELLED`
5. **失敗自動還原**：`VERIFY_MISMATCH`／`WRITE_FAILED` 且備份存在 → 跳對話框「要用備份還原嗎？」→ 按「還原」用備份 dump 再寫一次（trailer 設定沿用原計畫）

### 差異預覽（`WriteDiff`）

- 寫前先讀一次目前卡片內容（同一次讀取也當寫前備份），比對 `WritePlan` 內要寫的 block
- 顯示「會變動 N 個 block（不變 M 個）」，最多列 20 筆 `Bxx 舊hex → 新hex`
- 只比對計畫內的 block（含 trailer 的計畫 trailer 也比）；讀不到卡內容 → 「無法比較（讀不到卡片內容）」
- 有扇區讀不到會附註「其 block 差異可能不準」

### sector trailer 風險（預設不寫）

- 預設**跳過** sector trailer（block 3／7／…／`sector*4+3`）
- 只有勾「**含 sector trailer（key / access bits，風險高）**」才會寫；勾了之後**必須再輸入卡片 UID 或 `WRITE TRAILER`** 才能繼續
- trailer 存的是 Key A / Access bits / Key B：寫錯會讓該扇區**永久無法讀取**（除非有備份且 key 還在）

### 備份槽

| 方法 | 說明 |
|---|---|
| `ProfileStore.saveBackup(p)` | 寫 `<uid>.backup.json`（`backup=true`、`backupAt` 時間戳） |
| `ProfileStore.loadBackup(uid)`／`hasBackup(uid)`／`deleteBackup(uid)` | 讀／查／刪備份 |
| 注意 | `list()`／`count()`／整庫 zip 都**不含**備份檔 |

---

## 已知限制（Android 標準 NFC 堆疊）

| 限制 | 說明 |
|---|---|
| **Nested attack 的 parity** | mfoc 的 nested 需要控制 parity 位元與 CRC（raw frame）；Android 的 `NfcA.transceive` 會自動加 CRC / 算 parity → 加密 auth 指令只有約 1/16 機率 parity 剛好對，失敗會回 `RAW_UNSUPPORTED`（改用 PN532 / ACR122U 或把金鑰加進字典） |
| **Darkside 的 chosen Nr / NACK** | 需要送 chosen Nr 並讀 4-bit NACK；Android 無法控制 → 通常回 `RAW_UNSUPPORTED`。已提供 `DarksideSample` 離線樣本重播（外部工具抓樣本 → App 還原） |
| **無法模擬 MIFARE Classic UID** | Android HCE 只支援 NDEF Type 4 / ISO 7816-4 APDU；要模擬 Classic UID 需外接 PN532（`nfc-emulate-uid`）或改機 |
| **EV1 卡片** | PRNG 已修正（`validatePrngNonce` 為 false）→ nested / darkside 皆不適用（需 hardnested） |
| **HCE 自訂 AID** | 只能回應「已註冊的 AID」；動態註冊（`registerAidsForService`）在部分裝置／ROM 可能失敗，此時只能用預設 AID `A0000002471001` |
| **HCE 寫入** | 需要讀卡機（reader）主動送 `00 D6` UPDATE BINARY；手機彼此之間不一定能觸發 |

---

## 建置

```bash
# 需要 JDK 17+、Android SDK（platform 35）
./gradlew test            # 單元測試（JUnit 4）
./gradlew assembleDebug   # debug APK
./gradlew assembleRelease # release APK（簽章見下）
```

產出：
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

## 簽章（Release）

`app/build.gradle` 會讀專案根目錄的 `keystore.properties`：

```properties
storeFile=keystore/helirfid-release.jks
storePassword=<你的密碼>
keyAlias=helirfid
keyPassword=<你的密碼>
```

產生 keystore（RSA 2048、有效期 10000 天）：

```bash
mkdir keystore
keytool -genkeypair -v -keystore keystore/helirfid-release.jks -alias helirfid \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass <密碼> -keypass <密碼> \
  -dname "CN=HeliRFID, OU=HeliRFID Development Team, O=HeliRFID, L=Taipei, ST=Taipei, C=TW"
```

- `keystore.properties` 與 `keystore/` 已列在 `.gitignore`，**不會進版本控制**
- 沒有 `keystore.properties` 時，release build 會 fallback 用 debug 簽章（方便其他人建置）

---

## 測試

> 真機驗收清單（每模組可勾選步驟、預期結果、已知限制）：**[docs/TESTING.md](docs/TESTING.md)**

```bash
./gradlew test
```

| 測試類別 | 內容 |
|---|---|
| `Crapto1Test` | Crypto1 `create` / `crypto1Word` / `getLfsr` / `prngSuccessor` / `nonceDistance` / `lfsrRecovery32` / `lfsrRecovery64` / `lfsrCommonPrefix` / `rollbackWord`（向量由 C 版 crapto1 產生比對） |
| `DarksideAttackTest` | `DarksideCore` 候選 / 金鑰推導、`DarksideSample` parse / serialize / 驗證、`attackOffline` 狀態機 |
| `ProfileStoreTest` | `CardProfile` JSON round-trip、Base64、`ProfileStore` save/load/list/delete、壞檔 |
| `ProfileArchiveTest` | 整庫 zip 匯出/匯入 round-trip、同名覆蓋、壞 zip / 壞 JSON、zip-slip |
| `DumpViewTest` | block hex/ascii、value block、access bits（FF 07 80 / 7F 07 88 / 補數異常）、權限表、sector 版面 |
| `NdefCodecTest` | NDEF 多筆記錄編碼／解碼（TNF、語言碼、URI 前綴表）、prefs 字串 round-trip |
| `ApduScriptTest` | APDU 腳本解析、最長前綴比對、未命中 null、hex 工具 |
| `WritePlanTest` | 寫卡計畫（trailer 排除／含 trailer、keyA/keyB 選擇、4K 版面）、驗證比對、備份／還原計畫 |
| `WriteDiffTest` | 寫卡前差異預覽（相同／不同 block、trailer 比對、null／長度不足、空計畫） |
| `HardnestedSampleTest` | hardnested 樣本 parse／serialize round-trip、壞輸入（長度／非 hex／缺欄位／上限）、統計（樣本數、不同 nt、parity 1/0 分佈） |
| `HardnestedCoreTest` | hardnested 核心（C 版向量）：keystream、`lfsrRecovery32` 候選數、parity 過濾、候選→key、多筆樣本交集 |
| `NdefDecodeTest` | NDEF 解碼（text 語言碼／UTF-16、URI 前綴還原、電話／簡訊、其他 TNF hex、壞資料不丟例外） |
| `TagExtraTest` | Ultralight／NTAG／Ultralight C 卡型判斷、page 數預估、page 格式化 |

---

## 專案結構

```
app/src/main/java/com/helirfid/
  MainActivity.java        三個分頁（讀卡號 / 金鑰 / 卡片模擬）
  UidFragment.java         模組 1
  NdefDecode.java          NDEF 解碼（text/uri/其他 TNF）
  TagExtra.java            Ultralight／NTAG 卡型判斷、page 格式化
  KeyFragment.java         模組 2
  SimFragment.java         模組 3
  NfcUid.java              UID 格式轉換
  KeyDictionary.java       內建字典 + .keys / .mfd 解析
  KeyTester.java           字典測試 + 讀扇區 → dump
  DumpWriter.java          匯出 .mfd / .keys + 分享
  DumpView.java            dump 檢視／解碼／編輯
  WritePlan.java           寫卡計畫（哪些 block、驗證比對）
  WriteDiff.java           寫卡前差異預覽（目前卡 vs 計畫）
  CardWriter.java          寫回卡片（NFC I/O）
  Crapto1.java             Crypto1（crapto1 移植）
  NestedAttack.java        nested attack（已知金鑰）
  DarksideAttack.java      darkside attack（online / offline）
  DarksideCore.java        darkside 純運算
  DarksideSample.java      離線樣本格式
  HardnestedSample.java    hardnested 離線樣本（資料層）
  HardnestedCore.java      hardnested 核心（keystream / 候選狀態 / parity 過濾 / key 交集）
  CardProfile.java         每卡 profile
  ProfileStore.java        profile 存取（filesDir/profiles）
  ProfileArchive.java      整庫 zip 匯出／匯入
  MiniJson.java            極簡 JSON
  HceNdefService.java      HCE NDEF Type 4（多筆記錄 + 外部寫入解析）
  HceApduService.java      HCE 自訂 AID / APDU 腳本回應
  NdefItem.java            NDEF 單筆記錄
  NdefCodec.java           NDEF 編碼／解碼（TNF、語言碼、URI 前綴表）
  ApduScript.java          APDU 腳本解析與最長前綴比對
app/src/test/java/com/helirfid/   JUnit 測試
docs/TESTING.md            真機驗收清單（QA）
V5_PLAN.md                 改版規劃
```

## 授權

MIT（見 [LICENSE](LICENSE)）
