# HeliRFID v5 — NFC 工具箱（讀卡號 / 金鑰 / 卡片模擬）

<div align="center">

**禾秝軟體開發團隊**

大改版：只留下三件事 —— **讀卡號**、**金鑰（字典 / nested / darkside / 離線樣本）**、**卡片模擬（HCE NDEF）**

[![Version](https://img.shields.io/badge/version-v5.0.0-blue.svg)](https://github.com/js0935/HeliRFID/releases/latest)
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
| 其他 | 一鍵複製 UID |

### 2. 金鑰（`KeyFragment` / `KeyTester` / `KeyDictionary` / `NestedAttack` / `DarksideAttack` / `Crapto1`）

| 功能 | 說明 |
|---|---|
| 字典測試 | 內建 80+ 把金鑰，逐扇區試 key A / key B；可載入 MCT `.keys` 或 M1T `.mfd` 當自訂字典 |
| Nested attack | 用已知金鑰推同卡其他扇區：`Crapto1`（Crypto1 LFSR / `lfsr_recovery32`）+ 分批 24 把驗證、可取消、進度回報、金鑰快取 |
| Darkside attack | 沒有已知金鑰時：收集 nonce → chosen Nr / NACK → `lfsrCommonPrefix` → 候選 → 分批驗證（見「已知限制」） |
| 離線樣本重播 | `DarksideSample` 文字格式（uid/sector/block/nt/nr/ar/ks/par/note/source）→ `attackOffline()` 走還原＋驗證 |
| 金鑰庫 | `CardProfile` + `ProfileStore`：每張卡一個 profile（UID → 金鑰 → dump），`filesDir/profiles/<uid>.json`；掃到同 UID 自動載入、找到金鑰自動存檔 |
| 金鑰庫 UI | 列表（UID/卡型/金鑰數/更新時間）、點擊載入、長按刪除（確認） |
| 整庫匯出／匯入 | `ProfileArchive`：zip（`<uid>.json` + `<uid>.mfd`），同名覆蓋、壞檔略過、防 zip-slip |
| Dump 檢視／編輯 | `DumpView`：block hex/ascii、value block 解碼、sector trailer（keyA / access bits C1C2C3 + 補數檢查 / GPB / keyB）、權限文字（MF1S50 Table 7/8）；可編輯 block 寫回 profile |
| 匯出 | `.mfd` dump、`.keys` 金鑰檔（資料來自 profile） |

### 3. 卡片模擬（`SimFragment` / `HceNdefService`）

- HCE NDEF Type 4 Tag（AID `D2760000850101`）：文字／網址／電話／簡訊
- 可套用／清除模擬內容（寫入 SharedPreferences + 通知 service reload）

---

## 已知限制（Android 標準 NFC 堆疊）

| 限制 | 說明 |
|---|---|
| **Nested attack 的 parity** | mfoc 的 nested 需要控制 parity 位元與 CRC（raw frame）；Android 的 `NfcA.transceive` 會自動加 CRC / 算 parity → 加密 auth 指令只有約 1/16 機率 parity 剛好對，失敗會回 `RAW_UNSUPPORTED`（改用 PN532 / ACR122U 或把金鑰加進字典） |
| **Darkside 的 chosen Nr / NACK** | 需要送 chosen Nr 並讀 4-bit NACK；Android 無法控制 → 通常回 `RAW_UNSUPPORTED`。已提供 `DarksideSample` 離線樣本重播（外部工具抓樣本 → App 還原） |
| **無法模擬 MIFARE Classic UID** | Android HCE 只支援 NDEF Type 4 / ISO 7816-4 APDU；要模擬 Classic UID 需外接 PN532（`nfc-emulate-uid`）或改機 |
| **EV1 卡片** | PRNG 已修正（`validatePrngNonce` 為 false）→ nested / darkside 皆不適用（需 hardnested） |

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

---

## 專案結構

```
app/src/main/java/com/helirfid/
  MainActivity.java        三個分頁（讀卡號 / 金鑰 / 卡片模擬）
  UidFragment.java         模組 1
  KeyFragment.java         模組 2
  SimFragment.java         模組 3
  NfcUid.java              UID 格式轉換
  KeyDictionary.java       內建字典 + .keys / .mfd 解析
  KeyTester.java           字典測試 + 讀扇區 → dump
  DumpWriter.java          匯出 .mfd / .keys + 分享
  DumpView.java            dump 檢視／解碼／編輯
  Crapto1.java             Crypto1（crapto1 移植）
  NestedAttack.java        nested attack（已知金鑰）
  DarksideAttack.java      darkside attack（online / offline）
  DarksideCore.java        darkside 純運算
  DarksideSample.java      離線樣本格式
  CardProfile.java         每卡 profile
  ProfileStore.java        profile 存取（filesDir/profiles）
  ProfileArchive.java      整庫 zip 匯出／匯入
  MiniJson.java            極簡 JSON
  HceNdefService.java      HCE NDEF Type 4
app/src/test/java/com/helirfid/   JUnit 測試
V5_PLAN.md                 改版規劃
```

## 授權

MIT（見 [LICENSE](LICENSE)）
