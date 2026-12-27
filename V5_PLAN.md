# HeliRFID v5 — 大改版規劃

只做三件事，其他全部拿掉（舊版留在 `master` 分支）。

## 三個模組

| 模組 | 內容 |
|---|---|
| **1. 讀卡號** | UID（hex／反轉）、8 碼、10 碼十進位、Wiegand 26／34、ATQA／SAK、技術清單、MIFARE Classic 記憶體大小 |
| **2. 金鑰** | 內建 80+ 字典 → 每扇區試 key A／key B → 成功就讀整扇區 → 匯出 `.mfd` / `.keys`；可載入 MCT `.keys` 或 M1T `.mfd` 當自訂字典；Nested attack（nonce 已可讀，PRNG 還原待移植） |
| **3. 卡片模擬** | HCE NDEF Type 4 Tag（AID `D2760000850101`），文字／網址／電話／簡訊；HCE 無法模擬 MIFARE Classic UID（需外接 PN532 / ACR122U） |

## 參考

- `D:\FREE\M1T-Release`（MifareOneTool）：`mfoc`（nested）、`mfcuk`（darkside）、`libnfc_hardnested`、`nfc-mfclassic`、`nfc-emulate-uid`、`auto_keys/<uid>.key.mfd` 字典規則
- MIFARE Classic Tool（MCT）`.keys` 格式

## 檔案

```
app/src/main/java/com/helirfid/
  MainActivity.java      三個分頁
  UidFragment.java       模組 1
  KeyFragment.java       模組 2
  SimFragment.java       模組 3
  NfcUid.java            UID 格式轉換
  KeyDictionary.java     內建字典 + .keys/.mfd 解析
  KeyTester.java         字典測試 + 讀扇區 → dump
  DumpWriter.java        匯出 .mfd/.keys + 分享
  HceNdefService.java    HCE NDEF Type 4
  NestedAttack.java      nested attack（nonce／距離量測／lfsrRecovery32／候選金鑰驗證）
  Crapto1.java           Crypto1 LFSR（crapto1 移植：create/word/rollback/recovery32/prng）
```

## 建置

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

- AGP 8.7.3 / Gradle 8.9 / compileSdk 35 / minSdk 23
