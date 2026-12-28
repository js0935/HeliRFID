package com.helirfid;

import android.app.PendingIntent;
import android.content.Intent;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.MifareClassic;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class KeyRecoveryActivity extends AppCompatActivity {

    private NfcAdapter nfcAdapter;
    private PendingIntent pendingIntent;
    private Tag currentTag;

    TextView txtStatus, txtResult;
    EditText editPattern;
    Button btnSave;

    List<byte[]> knownKeys = new ArrayList<>();
    List<String> knownKeySources = new ArrayList<>();
    private int fileKeyCount = 0;
    private int fileKeyDuplicate = 0;
    private int fileKeyInvalid = 0;
    private int lastCandidateTotal = 0;
    private int lastCandidateUnique = 0;
    private int lastCandidateInvalid = 0;
    Map<Integer, byte[]> recoveredKeys = new LinkedHashMap<>();
    Map<Integer, String> recoveryDetails = new LinkedHashMap<>();

    // ── 方向 A：nested / darkside / hardnested 樣本 ──────────
    private static final int REQ_HARDNESTED = 300;
    Button btnNested, btnDarkside, btnHardnested;
    final java.util.concurrent.atomic.AtomicBoolean cancel = new java.util.concurrent.atomic.AtomicBoolean(false);
    final Map<Integer, String> authKeyHex = new LinkedHashMap<>();     // 扇區 → 已知金鑰 hex
    final Map<Integer, Boolean> authIsKeyA = new LinkedHashMap<>();    // 該金鑰是 Key A 還是 Key B
    private int lastSectorCount = 0;
    private ProfileStore profileStore;

    // ── 方向 E：進度條 / 取消鈕 ──────────────────────────
    android.widget.ProgressBar pbRecovery;
    TextView txtRecoveryProgress;
    Button btnRecoveryCancel;
    private volatile boolean working = false;

    private void setBusy(boolean busy) {
        working = busy;
        runOnUiThread(() -> {
            pbRecovery.setVisibility(busy ? android.view.View.VISIBLE : android.view.View.GONE);
            btnRecoveryCancel.setVisibility(busy ? android.view.View.VISIBLE : android.view.View.GONE);
            btnNested.setEnabled(!busy);
            btnDarkside.setEnabled(!busy);
            btnHardnested.setEnabled(!busy);
            btnSave.setEnabled(!busy && !recoveredKeys.isEmpty());
            if (!busy) pbRecovery.setProgress(0);
        });
    }

    private void progressText(String msg, int percent) {
        runOnUiThread(() -> {
            if (txtRecoveryProgress != null) txtRecoveryProgress.setText(msg);
            if (percent >= 0 && percent <= 100) pbRecovery.setProgress(percent);
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_key_recovery);

        txtStatus = findViewById(R.id.txtKeyRecoveryStatus);
        txtResult = findViewById(R.id.txtKeyRecoveryResult);
        editPattern = findViewById(R.id.editBrutePattern);
        btnSave = findViewById(R.id.btnSaveRecoveredKeys);
        btnNested = findViewById(R.id.btnNestedAttack);
        btnDarkside = findViewById(R.id.btnDarksideAttack);
        btnHardnested = findViewById(R.id.btnHardnestedSample);
        pbRecovery = findViewById(R.id.pbKeyRecovery);
        txtRecoveryProgress = findViewById(R.id.txtKeyRecoveryProgress);
        btnRecoveryCancel = findViewById(R.id.btnKeyRecoveryCancel);

        btnNested.setOnClickListener(v -> runNested());
        btnDarkside.setOnClickListener(v -> runDarkside());
        btnHardnested.setOnClickListener(v -> pickHardnested());
        btnRecoveryCancel.setOnClickListener(v -> {
            cancel.set(true);
            txtRecoveryProgress.setText("取消中…（等目前這一批驗證完）");
        });

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        Intent intent = new Intent(this, getClass());
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_MUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
        pendingIntent = PendingIntent.getActivity(this, 0, intent, flags);

        loadBuiltinKeys();
        loadFileKeys();
        profileStore = ProfileStore.forContext(this);

        btnSave.setOnClickListener(v -> saveRecoveredKeys());
    }

    private void loadBuiltinKeys() {
        String[][] builtin = {
            {"工廠預設 (全 FF)",              "FFFFFFFFFFFF"},
            {"全零",                          "000000000000"},
            {"NXP 測試",                      "A0A1A2A3A4A5"},
            {"NDEF 預設",                     "D3F7D3F7D3F7"},
            {"順序 ABCDEF",                   "A0B0C0D0E0F0"},
            {"順序 B0B1B2",                   "B0B1B2B3B4B5"},
            {"順序 A1B2C3",                   "A1B2C3D4E5F6"},
            {"順序 C0C1C2",                   "C0C1C2C3C4C5"},
            {"Mifare 1K 運輸",               "4D3A99C351DD"},
            {"Mifare 4K 運輸",               "1A982C7E45EA"},
            {"Legic 運輸",                    "714C5C886E97"},
            {"NXP 半導體",                    "587EE4F9A8B3"},
            {"NXP 工程",                      "A18EEDCEA4F6"},
            {"NXP 測試 B",                    "506050605060"},
            {"VingCard A",                    "44454D4F414D"},
            {"VingCard B",                    "434144454D4F"},
            {"VingCard C",                    "56494E474341"},
            {"VingCard D",                    "56494E474344"},
            {"飯店 SALTON",                   "53414C544F4E"},
            {"飯店 hotel1",                   "686F74656C31"},
            {"荷蘭 OV-Chipkaart",             "4B0B20104B0B"},
            {"瑞典 Västtrafiken",             "828384858687"},
            {"iCopy-X 預設",                  "4A49434F5059"},
            {"RKF 地鐵",                      "50494B2B3752"},
            {"基輔地鐵 A",                    "8E0C99CCCCC0"},
            {"基輔地鐵 B",                    "81BD43176684"},
            {"XXT 停車卡",                    "931A4499C3D7"},
            {"Troika 交通卡",                 "8D540A123456"},
            {"香港八達通",                    "A234B456C789"},
            {"1 重複",                        "111111111111"},
            {"2 重複",                        "222222222222"},
            {"3 重複",                        "333333333333"},
            {"4 重複",                        "444444444444"},
            {"5 重複",                        "555555555555"},
            {"6 重複",                        "666666666666"},
            {"7 重複",                        "777777777777"},
            {"8 重複",                        "888888888888"},
            {"9 重複",                        "999999999999"},
            {"A 重複",                        "AAAAAAAAAAAA"},
            {"B 重複",                        "BBBBBBBBBBBB"},
            {"C 重複",                        "CCCCCCCCCCCC"},
            {"D 重複",                        "DDDDDDDDDDDD"},
            {"E 重複",                        "EEEEEEEEEEEE"},
            {"順序 01-06",                    "010203040506"},
            {"順序 0A-0F",                    "0A0B0C0D0E0F"},
            {"順序 11-16",                    "112233445566"},
            {"順序 12-17",                    "123456789ABC"},
            {"順序 40-45",                    "404142434445"},
            {"順序 61-66 (abcdef)",          "616263646566"},
            {"AABB 測試",                     "AABBCCDDEEFF"},
            {"ABAB 測試",                     "ABABABABABAB"},
            {"ABCD 測試",                     "ABCDEFABCDEF"},
            {"secret 字串",                   "736563726574"},
            {"univer 字串",                   "756E69766572"},
            {"FFFF-0000",                     "FFFFFF000000"},
            {"0000-FFFF",                     "000000FFFFFF"},
            {"01 重複",                       "010101010101"},
            {"02 重複",                       "020202020202"},
            {"03 重複",                       "030303030303"},
            {"04 重複",                       "040404040404"},
            {"05 重複",                       "050505050505"},
            {"06 重複",                       "060606060606"},
            {"07 重複",                       "070707070707"},
            {"08 重複",                       "080808080808"},
            {"09 重複",                       "090909090909"},
            {"0A 重複",                       "0A0A0A0A0A0A"},
            {"0B 重複",                       "0B0B0B0B0B0B"},
            {"0C 重複",                       "0C0C0C0C0C0C"},
            {"0D 重複",                       "0D0D0D0D0D0D"},
            {"0E 重複",                       "0E0E0E0E0E0E"},
            {"0F 重複",                       "0F0F0F0F0F0F"},
            {"F0 重複",                       "F0F0F0F0F0F0"},
            {"12 重複",                       "121212121212"},
            {"13 重複",                       "131313131313"},
            {"14 重複",                       "141414141414"},
            {"15 重複",                       "151515151515"},
            {"16 重複",                       "161616161616"},
            {"17 重複",                       "171717171717"},
            {"18 重複",                       "181818181818"},
            {"19 重複",                       "191919191919"},
            {"1A 重複",                       "1A1A1A1A1A1A"},
            {"1B 重複",                       "1B1B1B1B1B1B"},
            {"1C 重複",                       "1C1C1C1C1C1C"},
            {"1D 重複",                       "1D1D1D1D1D1D"},
            {"1E 重複",                       "1E1E1E1E1E1E"},
            {"1F 重複",                       "1F1F1F1F1F1F"},
            {"20 重複",                       "202020202020"},
            {"21 重複",                       "212121212121"},
            {"23 重複",                       "232323232323"},
            {"24 重複",                       "242424242424"},
            {"25 重複",                       "252525252525"},
            {"26 重複",                       "262626262626"},
            {"27 重複",                       "272727272727"},
            {"28 重複",                       "282828282828"},
            {"29 重複",                       "292929292929"},
            {"2A 重複",                       "2A2A2A2A2A2A"},
            {"2B 重複",                       "2B2B2B2B2B2B"},
            {"2C 重複",                       "2C2C2C2C2C2C"},
            {"2D 重複",                       "2D2D2D2D2D2D"},
            {"2E 重複",                       "2E2E2E2E2E2E"},
            {"2F 重複",                       "2F2F2F2F2F2F"},
            {"30 重複",                       "303030303030"},
            {"31 重複",                       "313131313131"},
            {"32 重複",                       "323232323232"},
            {"41 重複",                       "414141414141"},
            {"42 重複",                       "424242424242"},
            {"43 重複",                       "434343434343"},
            {"46 重複",                       "464646464646"},
            {"47 重複",                       "474747474747"},
            {"48 重複",                       "484848484848"},
            {"49 重複",                       "494949494949"},
            {"4A 重複",                       "4A4A4A4A4A4A"},
            {"4B 重複",                       "4B4B4B4B4B4B"},
            {"4C 重複",                       "4C4C4C4C4C4C"},
            {"4D 重複",                       "4D4D4D4D4D4D"},
            {"4E 重複",                       "4E4E4E4E4E4E"},
        };
        for (String[] entry : builtin) {
            knownKeys.add(hexToBytes(entry[1]));
            knownKeySources.add("(內建-"+entry[0]+")");
        }
        // 常見金鑰清單（res/raw/keys_known.txt，約 600 把）
        for (String k : KeyManager.loadKnownKeys(this)) {
            knownKeys.add(hexToBytes(k));
            knownKeySources.add("(常見金鑰)");
        }
        txtStatus.setText("內建 " + knownKeys.size() + " 組字典金鑰 + 檔案金鑰，請掃描 MIFARE Classic 卡片");
    }

    private void loadFileKeys() {
        List<String> keyFiles = KeyManager.getKeyFileNames(this);
        fileKeyCount = 0;
        fileKeyDuplicate = 0;
        fileKeyInvalid = 0;
        for (String fileName : keyFiles) {
            // 方向 AP：每個 .keys 檔以同一規則解析，統計重複與無效 token
            KeyDictionary.ParseStats stats = KeyManager.loadKeysStats(this, fileName);
            fileKeyDuplicate += stats.duplicateCount;
            fileKeyInvalid += stats.invalidCount;
            for (String hex : stats.keys) {
                byte[] key = KeyCandidates.hexToBytes(hex);
                if (key == null) continue;
                knownKeys.add(key);
                knownKeySources.add(fileName);
                fileKeyCount++;
            }
        }
        StringBuilder st = new StringBuilder("內建 ").append(knownKeys.size())
                .append(" 組字典金鑰 + 檔案金鑰");
        if (!keyFiles.isEmpty()) {
            st.append("（").append(keyFiles.size()).append(" 個檔案，載入 ").append(fileKeyCount).append(" 把");
            if (fileKeyDuplicate > 0) st.append(" · 重複 ").append(fileKeyDuplicate).append(" 已略過");
            if (fileKeyInvalid > 0) st.append(" · 無效 ").append(fileKeyInvalid).append(" 已略過");
            st.append("）");
        }
        st.append("，請掃描 MIFARE Classic 卡片");
        txtStatus.setText(st.toString());
    }

    private void recoverKeys() {
        if (currentTag == null) return;
        if (working) return;
        cancel.set(false);
        setBusy(true);

        final Tag tag = currentTag;
        final String uid = NfcUid.hex(tag.getId());
        final String pattern = editPattern.getText().toString().trim();

        // 方向 AI：掃描候選在 UI 執行緒建構，背景執行緒不再讀 UI 元件
        List<String> baseHexKeys = new ArrayList<>();
        List<String> baseLabels = new ArrayList<>();
        for (int i = 0; i < knownKeys.size(); i++) {
            byte[] kb = knownKeys.get(i);
            baseHexKeys.add(kb == null ? null : bytesToHex(kb));
            baseLabels.add(i < knownKeySources.size() ? knownKeySources.get(i) : "");
        }
        List<String> autoKeys = KeyManager.loadAutoKeys(this, uid);
        if (autoKeys != null) {
            for (String k : autoKeys) {
                String n = KeyCandidates.normalize(k);
                if (n == null) continue;
                baseHexKeys.add(n);
                baseLabels.add("MIFARE 自動金鑰");
            }
        }
        if (!pattern.isEmpty()) {
            List<byte[]> bruteKeys = generateBruteForceKeys(pattern);
            if (bruteKeys != null) {
                for (byte[] k : bruteKeys) {
                    if (k == null || k.length != 6) continue;
                    baseHexKeys.add(bytesToHex(k));
                    baseLabels.add("自訂暴力破解");
                }
            } else {
                txtResult.setText("暴力破解格式錯誤，最大支援 2 個 ??\n");
            }
        }
        // 方向 AP：合併並統計候選字典（正規化大寫、去重、非法略過）
        final KeyRecoveryPlanner.DictionaryMerge merged =
                KeyRecoveryPlanner.merge(baseHexKeys, baseLabels);
        final List<String> baseKeys = new ArrayList<>(merged.keys);
        final Map<String, String> baseSources = merged.sources;
        lastCandidateTotal = merged.total;
        lastCandidateUnique = merged.unique;
        lastCandidateInvalid = merged.invalid;
        final ProfileStore store = ProfileStore.forContext(this);
        final CardProfile profile = store.load(uid);
        final int totalToTry = baseKeys.size();

        new Thread(() -> {
            int totalTried = 0;
            try {
                final MifareClassic mfc = MifareClassic.get(tag);
                if (mfc == null) {
                    runOnUiThread(() -> txtStatus.setText("不支援 MIFARE Classic"));
                    setBusy(false);
                    return;
                }

                mfc.connect();
                mfc.setTimeout(2000);

                final int sectorCount = mfc.getSectorCount();
                lastSectorCount = sectorCount;
                StringBuilder uidSb = new StringBuilder("UID: ");
                for (byte b : tag.getId()) uidSb.append(String.format("%02X", b));

                runOnUiThread(() -> txtStatus.setText(uidSb.toString() + "\n掃描中... 共 " + sectorCount + " 個 Sector"));

                recoveredKeys.clear();
                recoveryDetails.clear();
                authKeyHex.clear();
                authIsKeyA.clear();

                DumpSync.ReadResult rr = new DumpSync.ReadResult();
                rr.sectorCount = sectorCount;
                rr.totalBlocks = mfc.getBlockCount();
                rr.keyA = new String[sectorCount];
                rr.keyB = new String[sectorCount];

                String lastGoodKeyHex = null;

                for (int sector = 0; sector < sectorCount; sector++) {
                    if (cancel.get()) break;
                    int blocksPerSector = mfc.getBlockCountInSector(sector);
                    int trailerBlock = mfc.sectorToBlock(sector) + blocksPerSector - 1;
                    boolean found = false;

                    List<String> candidates = KeyCandidates.forSector(profile, sector, lastGoodKeyHex, baseKeys);
                    for (String candidateHex : candidates) {
                        if (cancel.get()) break;
                        byte[] key = KeyCandidates.hexToBytes(candidateHex);
                        if (key == null) continue;
                        totalTried++;

                        boolean usedKeyA = false;
                        boolean authenticated = false;
                        try {
                            authenticated = mfc.authenticateSectorWithKeyA(sector, key);
                        } catch (Exception ignored) {
                        }
                        if (authenticated) {
                            usedKeyA = true;
                        } else {
                            try {
                                authenticated = mfc.authenticateSectorWithKeyB(sector, key);
                            } catch (Exception ignored) {
                            }
                        }
                        if (!authenticated) continue;

                        byte[] trailer = mfc.readBlock(trailerBlock);
                        byte[] keyA = new byte[6];
                        byte[] keyB = new byte[6];
                        System.arraycopy(trailer, 0, keyA, 0, 6);
                        System.arraycopy(trailer, 10, keyB, 0, 6);

                        String keyAHex = bytesToHex(keyA);
                        String keyBHex = bytesToHex(keyB);
                        String source = KeyCandidates.labelFor(baseSources, candidateHex,
                                candidateHex.equals(lastGoodKeyHex) ? "上一扇區金鑰" : "金鑰庫");

                        StringBuilder sb = new StringBuilder();
                        sb.append("Sector ").append(sector)
                                .append(" (Block ").append(trailerBlock).append(")\n");
                        sb.append("  Key A: ").append(keyAHex)
                                .append("  [").append(source).append("]\n");
                        sb.append("  Key B: ").append(keyBHex).append("\n");
                        sb.append("  命中方式：").append(usedKeyA ? "keyA" : "keyB").append("\n");
                        String bCheck = keyBHex.replace("0", "").replace("F", "");
                        if (!bCheck.isEmpty()) {
                            sb.append("  Key B 可讀取\n");
                        } else {
                            sb.append("  Key B 受限\n");
                        }

                        recoveryDetails.put(sector, sb.toString());
                        recoveredKeys.put(sector, keyA);
                        authKeyHex.put(sector, candidateHex);
                        authIsKeyA.put(sector, usedKeyA);
                        rr.keyA[sector] = keyAHex;
                        rr.keyB[sector] = keyBHex;
                        rr.readBlocks.put(trailerBlock, trailer);
                        lastGoodKeyHex = candidateHex;
                        found = true;
                        break;
                    }

                    if (!found) {
                        recoveryDetails.put(sector, "Sector " + sector + ": 所有金鑰認證失敗\n");
                    }

                    final int p = sector + 1;
                    final int tried = totalTried;
                    runOnUiThread(() -> txtStatus.setText(uidSb.toString()
                            + "\n進度: " + p + "/" + sectorCount + " sectors · 已試 " + tried + " 把金鑰"));
                    progressText(KeyTester.progressLine(p, sectorCount, tried, recoveredKeys.size()),
                            sectorCount > 0 ? p * 100 / sectorCount : 0);
                }

                mfc.close();
                // 掃描結果改用 DumpSync 寫回金鑰庫（只讀 trailer，不宣稱完整扇區）
                CardProfile saved = null;
                if (!authKeyHex.isEmpty()) {
                    try {
                        saved = DumpSync.apply(store, uid, rr);
                    } catch (Exception ignored) {
                    }
                }
                buildResultText(sectorCount);
                final boolean wasCancelled = cancel.get();
                final int found = recoveredKeys.size();
                final CardProfile savedProfile = saved;
                runOnUiThread(() -> {
                    setBusy(false);
                    if (wasCancelled) {
                        txtStatus.setText(uidSb.toString() + "\n已取消（已驗證 " + found + "）");
                    } else {
                        txtStatus.setText(uidSb.toString()
                                + "\n完成! " + totalToTry + " 組金鑰嘗試，恢復 "
                                + found + "/" + sectorCount + " 個金鑰"
                                + (savedProfile != null ? " · 已更新金鑰庫" : ""));
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    setBusy(false);
                    txtStatus.setText("錯誤: " + e.getMessage());
                    Toast.makeText(this, "錯誤: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private List<byte[]> generateBruteForceKeys(String pattern) {
        String clean = pattern.replace(" ", "").toUpperCase();
        if (clean.length() != 12) return null;

        List<Integer> unknownPositions = new ArrayList<>();
        for (int i = 0; i < clean.length(); i += 2) {
            if (clean.charAt(i) == '?' && clean.charAt(i + 1) == '?') {
                unknownPositions.add(i / 2);
            }
        }
        if (unknownPositions.isEmpty()) return null;
        if (unknownPositions.size() > 2) return null;

        byte[] base = new byte[6];
        for (int i = 0; i < 6; i++) {
            String pair = clean.substring(i * 2, i * 2 + 2);
            if (pair.equals("??")) {
                base[i] = 0;
            } else {
                base[i] = (byte) ((Character.digit(pair.charAt(0), 16) << 4)
                        + Character.digit(pair.charAt(1), 16));
            }
        }

        List<byte[]> results = new ArrayList<>();
        int pos0 = unknownPositions.get(0);
        if (unknownPositions.size() == 1) {
            for (int v0 = 0; v0 < 256; v0++) {
                byte[] k = base.clone();
                k[pos0] = (byte) v0;
                results.add(k);
            }
        } else {
            int pos1 = unknownPositions.get(1);
            for (int v0 = 0; v0 < 256; v0++) {
                for (int v1 = 0; v1 < 256; v1++) {
                    byte[] k = base.clone();
                    k[pos0] = (byte) v0;
                    k[pos1] = (byte) v1;
                    results.add(k);
                }
            }
        }
        return results;
    }

    private void buildResultText(int totalSectors) {
        StringBuilder sb = new StringBuilder();
        sb.append("金鑰恢復結果 (").append(recoveredKeys.size())
                .append("/").append(totalSectors).append(" sectors)\n");
        if (lastCandidateTotal > 0) {
            sb.append("候選字典：").append(lastCandidateTotal).append(" 把 · 去重後 ")
                    .append(lastCandidateUnique).append(" 把");
            if (lastCandidateInvalid > 0) sb.append(" · 無效 ").append(lastCandidateInvalid).append(" 已略過");
            sb.append("\n");
        }
        // 方向 AP：缺漏扇區摘要與下一步建議
        sb.append(KeyRecoveryPlanner.missingSummary(totalSectors, recoveredKeys.keySet())).append("\n");
        sb.append("建議下一步：").append(KeyRecoveryPlanner.nextStep(totalSectors, recoveredKeys.size())).append("\n---\n");
        for (int s = 0; s < totalSectors; s++) {
            String detail = recoveryDetails.get(s);
            if (detail != null) sb.append(detail).append("\n");
        }
        final String result = sb.toString();
        runOnUiThread(() -> txtResult.setText(result));
    }

    private void saveRecoveredKeys() {
        if (recoveredKeys.isEmpty()) {
            Toast.makeText(this, "沒有金鑰可儲存", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> hexLines = new ArrayList<>();
        for (byte[] key : recoveredKeys.values()) {
            hexLines.add(bytesToHex(key));
        }
        String fileName = "recovered_" + System.currentTimeMillis() + ".keys";
        if (KeyManager.saveKeys(this, fileName, hexLines)) {
            Toast.makeText(this, "已儲存 " + hexLines.size() + " 個金鑰到 " + fileName, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "儲存失敗", Toast.LENGTH_SHORT).show();
        }
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02X", b));
        return sb.toString();
    }

    // ── 方向 A：nested / darkside / hardnested 樣本 ──────────

    /**
     * 把找到的金鑰記進結果（並以 DumpSync 寫回金鑰庫，方向 AJ）。
     * uid 空／null 或金鑰庫不可用時仍更新畫面，只是不寫入金鑰庫。
     */
    private void recordKey(String uid, int sector, String keyHex, boolean isKeyA, byte[] trailerBytes) {
        authKeyHex.put(sector, keyHex);
        authIsKeyA.put(sector, isKeyA);
        recoveredKeys.put(sector, hexToBytes(keyHex));

        // Nested／Darkside 未提供 trailer 時，嘗試用目前卡片讀該扇區 trailer（失敗不影響已找到的金鑰）。
        // 僅在目前卡片 UID 與寫入目標一致時才讀，避免離線樣本（sample.uid）誤用旁卡 trailer。
        if (trailerBytes == null && currentTag != null && uid != null && !uid.isEmpty()) {
            try {
                if (uid.equalsIgnoreCase(NfcUid.hex(currentTag.getId()))) {
                    trailerBytes = readTrailerBytes(currentTag, sector, keyHex, isKeyA);
                }
            } catch (Exception ignored) {
            }
        }
        boolean savedToStore = false;
        if (uid != null && !uid.isEmpty()) {
            try {
                int sectors = Math.max(lastSectorCount > 0 ? lastSectorCount : 16, sector + 1);
                DumpSync.ReadResult rr = DumpSync.singleKeyResult(
                        sectors, sectors * 4, sector, keyHex, isKeyA, trailerBytes);
                if (rr != null) {
                    ProfileStore store = profileStore != null ? profileStore : ProfileStore.forContext(this);
                    savedToStore = DumpSync.apply(store, uid, rr) != null;
                }
            } catch (Exception ignored) {
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Sector ").append(sector).append("  找到金鑰（").append(isKeyA ? "Key A" : "Key B").append("）：")
                .append(keyHex).append('\n');
        if (savedToStore) sb.append("（已更新金鑰庫）\n");
        recoveryDetails.put(sector, sb.toString());
        final String added = sb.toString();
        runOnUiThread(() -> {
            btnSave.setEnabled(!recoveredKeys.isEmpty());
            txtResult.append("\n" + added);
        });
    }

    /** 用指定金鑰讀取扇區並取出 trailer block 的 16 bytes；失敗回 null */
    private static byte[] readTrailerBytes(Tag tag, int sector, String keyHex, boolean isKeyA) {
        if (tag == null) return null;
        try {
            byte[] key = KeyCandidates.hexToBytes(keyHex);
            if (key == null) return null;
            byte[] buf = new byte[256 * 16];
            if (!KeyTester.readSectorWithKey(tag, sector, key, isKeyA, buf)) return null;
            int idx = DumpSync.trailerBlockIndex(sector);
            if (idx < 0) return null;
            int off = idx * 16;
            if (off + 16 > buf.length) return null;
            byte[] trailer = new byte[16];
            System.arraycopy(buf, off, trailer, 0, 16);
            return trailer;
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Nested 攻擊：用已找到的扇區金鑰推其他扇區（可取消） */
    private void runNested() {
        if (working) return;
        if (currentTag == null) {
            Toast.makeText(this, "先貼卡掃描（需要至少一個已知金鑰扇區）", Toast.LENGTH_SHORT).show();
            return;
        }
        if (authKeyHex.isEmpty()) {
            Toast.makeText(this, "先用字典找到至少一個扇區的金鑰", Toast.LENGTH_SHORT).show();
            return;
        }
        final int exSector = authKeyHex.keySet().iterator().next();
        final byte[] exKey = hexToBytes(authKeyHex.get(exSector));
        final boolean exIsA = Boolean.TRUE.equals(authIsKeyA.get(exSector));
        final int sectorCount = lastSectorCount > 0 ? lastSectorCount : 16;
        cancel.set(false);
        setBusy(true);
        txtStatus.setText("Nested 攻擊中…（已知金鑰 S" + exSector + "，剩餘扇區逐一嘗試）");
        new Thread(() -> {
            int found = 0;
            boolean stop = false;
            for (int s = 0; s < sectorCount && !stop; s++) {
                if (authKeyHex.containsKey(s)) continue;
                for (boolean targetA : new boolean[]{true, false}) {
                    if (cancel.get()) { stop = true; break; }
                    final int fs = s;
                    final boolean fa = targetA;
                    runOnUiThread(() -> txtStatus.setText("Nested：sector " + (fs + 1) + (fa ? " (key A)" : " (key B)")));
                    progressText("Nested sector " + (fs + 1) + "/" + sectorCount
                            + (fa ? " key A" : " key B") + " · 已找到 " + found, fs * 100 / Math.max(1, sectorCount));
                    NestedAttack.Result nr = NestedAttack.attack(currentTag, exSector, exKey, exIsA,
                            s, targetA, cancel,
                            msg -> runOnUiThread(() -> txtStatus.setText("Nested：" + msg)));
                    if (nr.ok) {
                        recordKey(NfcUid.hex(currentTag.getId()), s, targetA ? nr.keyA : nr.keyB,
                                targetA, null);
                        found++;
                        break;
                    }
                    if (nr.cancelled) { stop = true; break; }
                    if ("RAW_UNSUPPORTED".equals(nr.code) || "NOT_VULNERABLE".equals(nr.code)) {
                        final String m = nr.message;
                        runOnUiThread(() -> txtStatus.setText("Nested 無法進行：" + m));
                        stop = true;
                        break;
                    }
                }
            }
            buildResultText(sectorCount);
            final int n = found;
            final boolean wasCancelled = cancel.get();
            final String plan = KeyRecoveryPlanner.missingSummary(sectorCount, recoveredKeys.keySet());
            runOnUiThread(() -> {
                setBusy(false);
                if (wasCancelled) {
                    txtStatus.setText("已取消（已驗證 " + n + "）");
                } else {
                    txtStatus.setText("Nested 完成：新找到 " + n + " 個扇區 · " + plan);
                }
            });
        }).start();
    }

    /** Darkside 攻擊：沒有已知金鑰時用（可取消） */
    private void runDarkside() {
        if (currentTag == null) {
            Toast.makeText(this, "先貼卡掃描", Toast.LENGTH_SHORT).show();
            return;
        }
        final int sectorCount = lastSectorCount > 0 ? lastSectorCount : 16;
        if (working) return;
        cancel.set(false);
        setBusy(true);
        txtStatus.setText("Darkside 攻擊中…");
        new Thread(() -> {
            int found = 0;
            boolean stop = false;
            for (int s = 0; s < sectorCount && !stop; s++) {
                if (authKeyHex.containsKey(s)) continue;
                for (boolean targetA : new boolean[]{true, false}) {
                    if (cancel.get()) { stop = true; break; }
                    final int fs = s;
                    final boolean fa = targetA;
                    runOnUiThread(() -> txtStatus.setText("Darkside：sector " + (fs + 1) + (fa ? " (key A)" : " (key B)")));
                    progressText("Darkside sector " + (fs + 1) + "/" + sectorCount
                            + (fa ? " key A" : " key B") + " · 已找到 " + found, fs * 100 / Math.max(1, sectorCount));
                    DarksideAttack.Result dr = DarksideAttack.attack(currentTag, s, targetA, cancel,
                            msg -> runOnUiThread(() -> txtStatus.setText("Darkside：" + msg)));
                    if (dr.ok) {
                        recordKey(NfcUid.hex(currentTag.getId()), s, targetA ? dr.keyA : dr.keyB,
                                targetA, null);
                        found++;
                        break;
                    }
                    if (dr.cancelled) { stop = true; break; }
                    if ("RAW_UNSUPPORTED".equals(dr.code) || "NOT_VULNERABLE".equals(dr.code)) {
                        final String m = dr.message;
                        runOnUiThread(() -> txtStatus.setText("Darkside 無法進行：" + m));
                        stop = true;
                        break;
                    }
                }
            }
            buildResultText(sectorCount);
            final int n = found;
            final boolean wasCancelled = cancel.get();
            final String plan = KeyRecoveryPlanner.missingSummary(sectorCount, recoveredKeys.keySet());
            runOnUiThread(() -> {
                setBusy(false);
                if (wasCancelled) {
                    txtStatus.setText("已取消（已驗證 " + n + "）");
                } else {
                    txtStatus.setText("Darkside 完成：新找到 " + n + " 個扇區 · " + plan);
                }
            });
        }).start();
    }

    /** hardnested 樣本：選檔 → parse → 統計 → HardnestedCore.solve → 顯示 key */
    private void pickHardnested() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_HARDNESTED);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HARDNESTED && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                runHardnestedSample(new String(bo.toByteArray(), "UTF-8"));
            } catch (Exception e) {
                txtResult.setText("讀取 hardnested 樣本失敗：" + e.getMessage());
            }
        }
    }

    private void runHardnestedSample(String text) {
        final HardnestedSample sample;
        try {
            sample = HardnestedSample.parse(text);
        } catch (Exception e) {
            txtResult.setText("hardnested 樣本格式錯誤：" + e.getMessage());
            return;
        }
        final HardnestedSample.Stats st = sample.stats();
        final String head = "hardnested 樣本：uid " + sample.uid + " · sector " + sample.sector
                + " · block " + sample.block + "\n樣本 " + st.count + " 筆（不同 nt " + st.distinctNt + " 個）\n";
        if (st.count == 0) {
            txtResult.setText(head + "沒有樣本（至少需要 1 筆 auth=nt:ntEnc:par）");
            return;
        }
        cancel.set(false);
        setBusy(true);
        txtStatus.setText("hardnested：還原候選狀態…");
        final Tag tag = currentTag;
        new Thread(() -> {
            HardnestedCore.Result r = HardnestedCore.solve(sample, cancel,
                    m -> {
                        runOnUiThread(() -> txtStatus.setText("hardnested：" + m));
                        progressText(m, -1);
                    });
            StringBuilder sb = new StringBuilder(head);
            sb.append("候選 ").append(r.recovered).append(" → parity 後 ").append(r.parityFiltered)
                    .append(" → 交集 key ").append(r.keys.size()).append(" 把\n");
            int verified = 0;
            if (r.cancelled) {
                sb.append("已取消");
            } else if (r.keys.isEmpty()) {
                sb.append("找不到 key（樣本不足或資料不符）");
            } else {
                for (String k : r.keys) {
                    sb.append("key：").append(k);
                    if (tag != null) {
                        byte[] dump = new byte[256 * 16];
                        byte[] kb = hexToBytes(k);
                        boolean okA = KeyTester.readSectorWithKey(tag, sample.sector, kb, true, dump);
                        boolean okB = !okA && KeyTester.readSectorWithKey(tag, sample.sector, kb, false, dump);
                        if (okA || okB) {
                            sb.append("  ✓ 卡片驗證通過（").append(okA ? "Key A" : "Key B").append("）");
                            byte[] trailerBytes = null;
                            int ti = DumpSync.trailerBlockIndex(sample.sector);
                            if (ti >= 0) {
                                int off = ti * 16;
                                if (off + 16 <= dump.length) {
                                    trailerBytes = new byte[16];
                                    System.arraycopy(dump, off, trailerBytes, 0, 16);
                                }
                            }
                            recordKey(NfcUid.hex(tag.getId()), sample.sector, k, okA, trailerBytes);
                            verified++;
                        } else {
                            sb.append("  ✗ 卡片驗證失敗（可能不是這張卡）");
                        }
                    } else {
                        sb.append("  （未貼卡，僅顯示結果）");
                        recordKey(sample.uid, sample.sector, k, true, null);
                        verified++;
                    }
                    sb.append('\n');
                }
            }
            // 方向 AP：已掃描過目前卡片時，附上缺漏扇區與下一步建議（離線樣本不混用卡片扇區數）
            if (tag != null && lastSectorCount > 0) {
                sb.append('\n').append(KeyRecoveryPlanner.missingSummary(lastSectorCount, recoveredKeys.keySet())).append('\n');
                sb.append("建議下一步：").append(KeyRecoveryPlanner.nextStep(lastSectorCount, recoveredKeys.size())).append('\n');
            } else if (tag != null) {
                sb.append("\n（尚未字典掃描：貼卡掃描後可查看缺漏扇區與下一步）\n");
            }
            final String out = sb.toString();
            final int nVerified = verified;
            final boolean wasCancelled = r.cancelled;
            runOnUiThread(() -> {
                setBusy(false);
                txtResult.setText(out);
                if (wasCancelled) {
                    txtStatus.setText("已取消（已驗證 " + nVerified + "）");
                } else {
                    txtStatus.setText(r.keys.isEmpty() ? "hardnested：找不到 key"
                            : "hardnested：找到 " + r.keys.size() + " 把");
                }
            });
        }).start();
    }

    private static byte[] hexToBytes(String s) {
        byte[] data = new byte[s.length() / 2];
        for (int i = 0; i < s.length(); i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nfcAdapter != null)
            nfcAdapter.enableForegroundDispatch(this, pendingIntent, null, null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfcAdapter != null)
            nfcAdapter.disableForegroundDispatch(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_TECH_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_NDEF_DISCOVERED.equals(intent.getAction())) {
            currentTag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
            recoverKeys();
        }
    }
}
