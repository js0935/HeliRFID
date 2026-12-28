/*
 * HeliRFID - 智慧門禁管理系統
 * 禾秝軟體開發團隊 / 代碼：洪俊士 / 版本：4.0.1
 */
package com.helirfid;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.text.InputType;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public class KeyManagementActivity extends BaseNfcActivity {

    private static final int REQUEST_IMPORT_KEYS = 200;
    private static final int REQUEST_LOAD_DICT = 201;
    private static final int REQUEST_IMPORT_LIB = 202;

    EditText editFileName;
    Button btnCreate, btnImport;
    ListView listView;
    List<String> fileNames;
    ArrayAdapter<String> adapter;

    // ── 金鑰庫（方向：金鑰庫）──────────────────────────
    Button btnKeyLibrary, btnLibExport, btnLibImport;
    ProfileStore profileStore;

    // ── 寫回卡片（方向 G）──────────────────────────────
    Button btnWriteBack, btnWriteCancel;
    android.widget.ProgressBar pbWrite;
    private final java.util.concurrent.atomic.AtomicBoolean writeCancel =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private volatile boolean writing = false;
    private volatile CardWriter.Backup preWriteBackup;
    private String writeUid = "";

    // ── 字典測試（方向 A）──────────────────────────────
    Button btnScanDictTest, btnDictCancel, btnLoadDictFile, btnExportMfd, btnExportKeys;
    TextView txtDictTestResult;
    android.widget.CheckBox chkQuickMode;
    private final java.util.concurrent.atomic.AtomicBoolean dictCancel =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private boolean dictTesting = false;
    private Tag currentTag;
    private boolean waitingTag = false;
    private final List<String> extraKeys = new ArrayList<>();   // 從 .keys / .mfd 載入
    private KeyTester.Result lastTestResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_key_management);

        editFileName = findViewById(R.id.editNewKeyFileName);
        btnCreate = findViewById(R.id.btnCreateKeyFile);
        btnImport = findViewById(R.id.btnImportKeyFile);
        listView = findViewById(R.id.listKeyFiles);

        btnScanDictTest = findViewById(R.id.btnScanDictTest);
        btnDictCancel = findViewById(R.id.btnDictCancel);
        btnLoadDictFile = findViewById(R.id.btnLoadDictFile);
        btnExportMfd = findViewById(R.id.btnExportMfd);
        btnExportKeys = findViewById(R.id.btnExportKeys);
        txtDictTestResult = findViewById(R.id.txtDictTestResult);
        chkQuickMode = findViewById(R.id.chkQuickMode);

        profileStore = ProfileStore.forContext(this);
        btnKeyLibrary = findViewById(R.id.btnKeyLibrary);
        btnLibExport = findViewById(R.id.btnLibExport);
        btnLibImport = findViewById(R.id.btnLibImport);
        btnKeyLibrary.setOnClickListener(v -> showLibraryDialog());
        btnLibExport.setOnClickListener(v -> exportLibrary());
        btnLibImport.setOnClickListener(v -> pickLibraryZip());
        btnWriteBack = findViewById(R.id.btnWriteBack);
        btnWriteCancel = findViewById(R.id.btnWriteCancel);
        pbWrite = findViewById(R.id.pbWrite);
        btnWriteBack.setOnClickListener(v -> confirmWriteBack());
        btnWriteCancel.setOnClickListener(v -> {
            writeCancel.set(true);
            txtDictTestResult.setText("取消寫入中…");
        });
        txtDictTestResult.setText("按「掃描卡片 · 字典測試」後把卡片靠近手機（金鑰庫 " + profileStore.count() + " 張）");

        refreshList();

        btnScanDictTest.setOnClickListener(v -> {
            if (writing || dictTesting || waitingTag) return;
            waitingTag = true;
            dictCancel.set(false);
            showDictCancel();
            txtDictTestResult.setText("請將 MIFARE Classic 卡片靠近手機…（內建 " + KeyDictionary.builtin().size()
                    + " 把" + (extraKeys.isEmpty() ? "" : " ＋ 自訂 " + extraKeys.size() + " 把") + "）");
        });
        btnDictCancel.setOnClickListener(v -> {
            if (waitingTag) {
                waitingTag = false;
                endDictTestUi();
                txtDictTestResult.setText("已取消等待貼卡");
                return;
            }
            if (!dictTesting) return;
            dictCancel.set(true);
            btnDictCancel.setText("取消中…");
            btnDictCancel.setEnabled(false);
        });
        btnLoadDictFile.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQUEST_LOAD_DICT);
        });
        btnExportMfd.setOnClickListener(v -> exportMfd());
        btnExportKeys.setOnClickListener(v -> exportKeys());

        btnImport.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQUEST_IMPORT_KEYS);
        });

        btnCreate.setOnClickListener(v -> {
            String name = editFileName.getText().toString().trim();
            if (!name.endsWith(".keys")) name += ".keys";
            if (name.isEmpty() || name.equals(".keys")) {
                Toast.makeText(this, "請輸入檔名", Toast.LENGTH_SHORT).show();
                return;
            }
            if (KeyManager.saveKeys(this, name, new ArrayList<>())) {
                Toast.makeText(this, "金鑰檔案已建立", Toast.LENGTH_SHORT).show();
                refreshList();
                editFileName.setText("");
            } else {
                Toast.makeText(this, "建立失敗", Toast.LENGTH_SHORT).show();
            }
        });

        listView.setOnItemClickListener((AdapterView<?> parent, android.view.View view, int position, long id) -> {
            String fileName = fileNames.get(position);
            showKeyFileDialog(fileName);
        });
    }

    private void refreshList() {
        fileNames = KeyManager.getKeyFileNames(this);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, fileNames);
        listView.setAdapter(adapter);
    }

    private void showKeyFileDialog(String fileName) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(fileName);

        StringBuilder content = new StringBuilder();
        List<byte[]> keys = KeyManager.loadKeys(this, fileName);
        for (int i = 0; i < keys.size(); i++) {
            byte[] key = keys.get(i);
            StringBuilder hex = new StringBuilder();
            for (byte b : key) hex.append(String.format("%02X ", b));
            content.append("Key ").append(i+1).append(": ").append(hex.toString().trim()).append("\n");
        }
        if (keys.isEmpty()) content.append("(空檔案)");

        builder.setMessage(content.toString());
        builder.setPositiveButton("新增金鑰", (DialogInterface dialog, int which) -> showAddKeyDialog(fileName));
        builder.setNeutralButton("刪除檔案", (DialogInterface dialog, int which) -> {
            if (KeyManager.deleteKeyFile(this, fileName)) {
                Toast.makeText(this, "已刪除", Toast.LENGTH_SHORT).show();
                refreshList();
            }
        });
        builder.setNegativeButton("關閉", null);
        builder.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_KEYS && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            importKeyFile(uri);
        }
        if (requestCode == REQUEST_LOAD_DICT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            loadDictFile(data.getData());
        }
        if (requestCode == REQUEST_IMPORT_LIB && resultCode == RESULT_OK && data != null && data.getData() != null) {
            importLibrary(data.getData());
        }
    }

    // ── 金鑰庫（profile）────────────────────────────────

    /** 把金鑰庫裡同 UID 的金鑰加進自訂字典（回傳新增數量） */
    private int mergeProfileKeys(String uid) {
        if (profileStore == null || uid == null) return 0;
        try {
            CardProfile p = profileStore.load(uid);
            if (p == null) return 0;
            LinkedHashSet<String> set = new LinkedHashSet<>(extraKeys);
            int before = set.size();
            for (String k : p.allKeys()) if (k != null && k.length() == 12) set.add(k);
            extraKeys.clear();
            extraKeys.addAll(set);
            return extraKeys.size() - before;
        } catch (Exception e) {
            return 0;
        }
    }

    /** 字典測試完 → 寫進金鑰庫（新卡或更新） */
    private void saveProfileFromResult(KeyTester.Result r) {
        if (profileStore == null || r == null || !r.isMifareClassic || r.uid == null || r.sectorCount <= 0) return;
        try {
            CardProfile p = profileStore.load(r.uid);
            if (p == null || p.sectorCount != r.sectorCount || p.blockCount != r.blockCount) {
                p = new CardProfile(r.uid, r.sectorCount, r.blockCount);
            }
            p.ensureSize();
            for (KeyTester.Found f : r.found) p.putKey(f.sector, f.keyA, f.keyB);
            if (r.dump != null) p.putDump(r.dump);
            if (profileStore.save(p)) {
                lastProfileSaved = "已存金鑰庫（" + p.uid + "，金鑰 " + p.keyCount() + " 把）";
            }
        } catch (Exception ignored) {
        }
    }

    private String lastProfileSaved = "";

    private static String fmtTime(long t) {
        if (t <= 0) return "-";
        return new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US).format(new java.util.Date(t));
    }

    private void showLibraryDialog() {
        final List<CardProfile> list = profileStore.list();
        if (list.isEmpty()) {
            Toast.makeText(this, "金鑰庫是空的（先做字典測試或匯入庫）", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            CardProfile p = list.get(i);
            items[i] = p.uid + " · " + p.cardType + " · 金鑰 " + p.keyCount() + " 把 · " + fmtTime(p.updatedAt);
        }
        final android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("金鑰庫（" + list.size() + " 張）")
                .setItems(items, (d, which) -> loadProfile(list.get(which)))
                .setNegativeButton("關閉", null)
                .create();
        dialog.setOnShowListener(x -> {
            ListView lv = dialog.getListView();
            if (lv != null) {
                lv.setOnItemLongClickListener((parent, view, pos, id) -> {
                    confirmDeleteProfile(list.get(pos));
                    dialog.dismiss();
                    return true;
                });
            }
        });
        dialog.show();
    }

    private void loadProfile(CardProfile p) {
        LinkedHashSet<String> set = new LinkedHashSet<>(extraKeys);
        int before = set.size();
        for (String k : p.allKeys()) if (k != null && k.length() == 12) set.add(k);
        extraKeys.clear();
        extraKeys.addAll(set);
        StringBuilder sb = new StringBuilder();
        sb.append("已載入金鑰庫：").append(p.uid).append("（").append(p.cardType).append("，金鑰 ")
                .append(p.keyCount()).append(" 把）\n");
        sb.append("自訂字典：").append(extraKeys.size()).append(" 把（新增 ").append(extraKeys.size() - before).append("）\n");
        for (int s = 0; s < p.sectorCount; s++) {
            String a = s < p.keyA.length ? p.keyA[s] : null;
            String b = s < p.keyB.length ? p.keyB[s] : null;
            if (a == null && b == null) continue;
            sb.append(String.format(Locale.US, "S%02d ", s));
            if (a != null) sb.append("A=").append(a).append(' ');
            if (b != null) sb.append("B=").append(b);
            sb.append('\n');
        }
        txtDictTestResult.setText(sb.toString());
        Toast.makeText(this, "已載入 " + p.uid, Toast.LENGTH_SHORT).show();
    }

    private void confirmDeleteProfile(CardProfile p) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("刪除金鑰庫項目？")
                .setMessage(p.uid + "（" + p.cardType + "，金鑰 " + p.keyCount() + " 把）")
                .setPositiveButton("刪除", (d, w) -> {
                    profileStore.delete(p.uid);
                    Toast.makeText(this, "已刪除 " + p.uid, Toast.LENGTH_SHORT).show();
                    showLibraryDialog();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void exportLibrary() {
        try {
            java.io.File dir = profileStore.dir();
            java.io.File outDir = new java.io.File(getCacheDir(), "share");
            if (!outDir.exists()) outDir.mkdirs();
            java.io.File zip = new java.io.File(outDir, "helirfid-keylibrary.zip");
            ProfileArchive.exportToFile(dir, zip);
            txtDictTestResult.setText("已匯出 " + zip.getName() + "（" + profileStore.count() + " 張）");
            android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(this,
                    getPackageName() + ".fileprovider", zip);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/zip");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "分享金鑰庫 zip"));
        } catch (Exception e) {
            txtDictTestResult.setText("匯出庫失敗：" + e.getMessage());
        }
    }

    private void pickLibraryZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQUEST_IMPORT_LIB);
    }

    private void importLibrary(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            int cnt = ProfileArchive.importZip(profileStore.dir(), bo.toByteArray());
            txtDictTestResult.setText("金鑰庫匯入：" + cnt + " 張（目前共 " + profileStore.count() + " 張）\n（同名覆蓋，壞檔已略過）");
            Toast.makeText(this, "匯入 " + cnt + " 張", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            txtDictTestResult.setText("匯入庫失敗：" + e.getMessage());
        }
    }

    // ── 寫回卡片（方向 G：WritePlan / CardWriter / WriteDiff + 安全機制）──

    private void setWriting(boolean busy) {
        writing = busy;
        runOnUiThread(() -> {
            pbWrite.setVisibility(busy ? android.view.View.VISIBLE : android.view.View.GONE);
            btnWriteCancel.setVisibility(busy ? android.view.View.VISIBLE : android.view.View.GONE);
            btnWriteBack.setEnabled(!busy);
            btnScanDictTest.setEnabled(!busy);
            // 寫回卡片時強制收起字典測試的取消鈕，避免誤按
            btnDictCancel.setVisibility(android.view.View.GONE);
            btnDictCancel.setEnabled(!busy);
            if (!busy) pbWrite.setProgress(0);
        });
    }

    /** 字典測試／等待貼卡進行中：顯示取消鈕並停用掃描鈕（避免重入） */
    private void showDictCancel() {
        btnDictCancel.setText("取消字典測試");
        btnDictCancel.setEnabled(true);
        btnDictCancel.setVisibility(android.view.View.VISIBLE);
        btnScanDictTest.setEnabled(false);
    }

    /** 字典測試／等待貼卡結束（完成、取消、非 Classic、例外）：收起取消鈕並恢復掃描鈕 */
    private void endDictTestUi() {
        dictTesting = false;
        btnDictCancel.setVisibility(android.view.View.GONE);
        btnDictCancel.setText("取消字典測試");
        btnDictCancel.setEnabled(true);
        btnScanDictTest.setEnabled(!writing);
    }

    private void writeProgress(String msg, int percent) {
        runOnUiThread(() -> {
            txtDictTestResult.setText(msg);
            if (percent >= 0 && percent <= 100) pbWrite.setProgress(percent);
        });
    }

    /** 寫回卡片：先讀目前卡內容算差異預覽，再跳確認對話框 */
    private void confirmWriteBack() {
        if (writing) return;
        if (currentTag == null) {
            Toast.makeText(this, "先按「掃描卡片 · 字典測試」貼卡", Toast.LENGTH_SHORT).show();
            return;
        }
        final String uid = NfcUid.hex(currentTag.getId());
        CardProfile p = profileStore == null ? null : profileStore.load(uid);
        final byte[] dump;
        final int sectors;
        if (p != null && p.dump != null && p.dump.length >= 16 && p.sectorCount > 0) {
            dump = p.dump;
            sectors = p.sectorCount;
        } else if (lastTestResult != null && lastTestResult.dump != null && lastTestResult.dump.length >= 16) {
            dump = lastTestResult.dump;
            sectors = lastTestResult.sectorCount;
        } else {
            Toast.makeText(this, "金鑰庫沒有這張卡的 dump（先做字典測試）", Toast.LENGTH_SHORT).show();
            return;
        }
        final int blocks = dump.length / 16;
        final String[] ka = new String[sectors];
        final String[] kb = new String[sectors];
        if (p != null) {
            for (int s = 0; s < sectors && s < p.keyA.length; s++) ka[s] = p.keyA[s];
            for (int s = 0; s < sectors && s < p.keyB.length; s++) kb[s] = p.keyB[s];
        } else if (lastTestResult != null) {
            for (KeyTester.Found f : lastTestResult.found) {
                if (f.sector >= 0 && f.sector < sectors) {
                    ka[f.sector] = f.keyA;
                    kb[f.sector] = f.keyB;
                }
            }
        }
        final WritePlan.Plan noTrailer = WritePlan.build(dump, sectors, blocks, ka, kb, false);
        final WritePlan.Plan withTrailer = WritePlan.build(dump, sectors, blocks, ka, kb, true);
        final int extra = withTrailer.ops.size() - noTrailer.ops.size();
        if (noTrailer.ops.isEmpty()) {
            Toast.makeText(this, "沒有可寫的 block（缺金鑰）", Toast.LENGTH_SHORT).show();
            return;
        }
        writeUid = uid;
        writeCancel.set(false);
        setWriting(true);
        writeProgress("讀取卡片內容以計算差異…", 0);
        final Tag tag = currentTag;
        new Thread(() -> {
            CardWriter.Backup bk = CardWriter.backup(tag, sectors, blocks, ka, kb, writeCancel,
                    m -> writeProgress("讀取：" + m, -1));
            preWriteBackup = bk;
            WriteDiff.Diff diff = WriteDiff.compute(bk.blocksRead > 0 ? bk.dump : null, noTrailer);
            StringBuilder dt = new StringBuilder(WriteDiff.describe(diff, 20));
            if (bk.blocksRead > 0 && bk.sectorsSkipped > 0) {
                dt.append("\n（有 ").append(bk.sectorsSkipped).append(" 個扇區讀不到，其 block 差異可能不準）");
            }
            final String diffText = dt.toString();
            setWriting(false);
            runOnUiThread(() -> showWriteConfirmDialog(dump, sectors, blocks, ka, kb,
                    noTrailer.ops.size(), extra, diffText));
        }).start();
    }

    private void showWriteConfirmDialog(final byte[] dump, final int sectors, final int blocks,
                                        final String[] ka, final String[] kb,
                                        final int opCount, final int extra, final String diffText) {
        final android.widget.CheckBox cbTrailer = new android.widget.CheckBox(this);
        cbTrailer.setText("含 sector trailer（key / access bits，風險高）");
        String msg = "會覆蓋卡片內容（共 " + opCount + " 個 block），無法復原。"
                + (extra > 0 ? "\n（含 trailer 會再加 " + extra + " 個 block）" : "")
                + "\n\n差異預覽：\n" + diffText;
        new android.app.AlertDialog.Builder(this)
                .setTitle("寫回卡片？")
                .setMessage(msg)
                .setView(cbTrailer)
                .setPositiveButton("寫入", (d, w) -> {
                    if (cbTrailer.isChecked()) {
                        confirmTrailerThenWrite(dump, sectors, blocks, ka, kb);
                    } else {
                        runWrite(dump, sectors, blocks, ka, kb, false);
                    }
                })
                .setNegativeButton("取消", (d, w) -> preWriteBackup = null)
                .show();
    }

    /** 勾了「含 sector trailer」→ 二次確認：輸入卡片 UID 或 WRITE TRAILER */
    private void confirmTrailerThenWrite(final byte[] dump, final int sectors, final int blocks,
                                         final String[] ka, final String[] kb) {
        final String uid = writeUid;
        final android.widget.EditText ed = new android.widget.EditText(this);
        ed.setHint("UID 或 WRITE TRAILER");
        ed.setTypeface(android.graphics.Typeface.MONOSPACE);
        new android.app.AlertDialog.Builder(this)
                .setTitle("寫入 trailer 二次確認")
                .setMessage("將覆蓋 sector trailer（key / access bits），可能導致卡片無法再讀取。\n\n"
                        + "請輸入卡片 UID（" + uid + "）或輸入 WRITE TRAILER 才能繼續。")
                .setView(ed)
                .setPositiveButton("繼續", (d, w) -> {
                    String in = ed.getText().toString().trim();
                    if (in.equalsIgnoreCase(uid) || in.equalsIgnoreCase("WRITE TRAILER")) {
                        runWrite(dump, sectors, blocks, ka, kb, true);
                    } else {
                        Toast.makeText(this, "輸入不符，已取消", Toast.LENGTH_SHORT).show();
                        preWriteBackup = null;
                    }
                })
                .setNegativeButton("取消", (d, w) -> preWriteBackup = null)
                .show();
    }

    private void runWrite(final byte[] dump, final int sectors, final int blocks,
                          final String[] ka, final String[] kb, final boolean includeTrailer) {
        writeCancel.set(false);
        setWriting(true);
        writeProgress("寫回卡片中…" + (includeTrailer ? "（含 trailer）" : "（不含 trailer）"), 0);
        final Tag tag = currentTag;
        new Thread(() -> {
            // 1) 寫前備份（沿用確認前那次讀取；沒有才重讀）
            CardWriter.Backup cached = preWriteBackup;
            preWriteBackup = null;
            CardWriter.Backup bk = cached != null ? cached
                    : CardWriter.backup(tag, sectors, blocks, ka, kb, writeCancel,
                    m -> writeProgress("備份：" + m, -1));
            if (bk.dump != null && bk.blocksRead > 0 && profileStore != null) {
                CardProfile bp = new CardProfile(writeUid, sectors, blocks);
                bp.putDump(bk.dump);
                for (int s = 0; s < sectors; s++) bp.putKey(s, ka[s], kb[s]);
                profileStore.saveBackup(bp);
            }
            final String backupMsg = bk.message;
            writeProgress(backupMsg, -1);

            // 2) 寫入 + 讀回驗證
            CardWriter.Result r = CardWriter.write(tag, dump, sectors, blocks, ka, kb, includeTrailer,
                    writeCancel, m -> writeProgress("寫入：" + m, -1));
            final String out = r.ok ? (backupMsg + "；" + r.message)
                    : ("寫入失敗（" + r.code + "）：" + r.message);
            setWriting(false);
            runOnUiThread(() -> {
                txtDictTestResult.setText(out);
                Toast.makeText(this, r.ok ? "寫入完成" : "寫入有問題：" + r.code, Toast.LENGTH_LONG).show();
                if (!r.ok && !r.cancelled && bk.dump != null && bk.blocksRead > 0) {
                    askRestore(tag, bk, sectors, blocks, ka, kb, includeTrailer);
                }
            });
        }).start();
    }

    private void askRestore(final Tag tag, final CardWriter.Backup bk, final int sectors, final int blocks,
                            final String[] ka, final String[] kb, final boolean includeTrailer) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("要用備份還原嗎？")
                .setMessage(bk.message + "\n\n會用備份的 block 寫回卡片（"
                        + (includeTrailer ? "含 trailer" : "不含 trailer") + "）")
                .setPositiveButton("還原", (d, w) -> runRestore(tag, bk.dump, sectors, blocks, ka, kb, includeTrailer))
                .setNegativeButton("不用", null)
                .show();
    }

    private void runRestore(final Tag tag, final byte[] backupDump, final int sectors, final int blocks,
                            final String[] ka, final String[] kb, final boolean includeTrailer) {
        writeCancel.set(false);
        setWriting(true);
        writeProgress("還原中…", 0);
        new Thread(() -> {
            CardWriter.Result rr = CardWriter.write(tag, backupDump, sectors, blocks, ka, kb, includeTrailer,
                    writeCancel, m -> writeProgress("還原：" + m, -1));
            setWriting(false);
            final String out = rr.ok ? ("還原完成：" + rr.message) : ("還原失敗（" + rr.code + "）：" + rr.message);
            runOnUiThread(() -> {
                txtDictTestResult.setText(out);
                Toast.makeText(this, rr.ok ? "還原完成" : "還原失敗：" + rr.code, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    // ── 字典測試（方向 A）──────────────────────────────

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_TECH_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_NDEF_DISCOVERED.equals(intent.getAction())) {
            Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
            if (tag == null) return;
            currentTag = tag;
            // 掃到同 UID 卡 → 自動載入金鑰庫的金鑰
            int loaded = mergeProfileKeys(NfcUid.hex(tag.getId()));
            if (loaded > 0) {
                txtDictTestResult.setText("已從金鑰庫載入 " + loaded + " 把金鑰（UID "
                        + NfcUid.hex(tag.getId()) + "）");
            }
            if (waitingTag) {
                waitingTag = false;
                runDictTest(tag);
            }
        }
    }

    private void runDictTest(final Tag tag) {
        dictCancel.set(false);
        dictTesting = true;
        showDictCancel();
        lastProfileSaved = "";
        final List<String> dict = new ArrayList<>(KeyManager.loadKnownKeys(this));
        dict.addAll(KeyDictionary.builtin());
        // M1T auto_keys：<uid小寫>.key.mfd
        List<String> auto = KeyManager.loadAutoKeys(this, NfcUid.hex(tag.getId()));
        dict.addAll(auto);
        dict.addAll(extraKeys);
        final int autoCount = auto.size();
        final boolean quick = chkQuickMode != null && chkQuickMode.isChecked();
        txtDictTestResult.setText("字典測試中…（" + dict.size() + " 把金鑰"
                + (autoCount > 0 ? "，含 auto_keys " + autoCount + " 把" : "")
                + (quick ? "，快速模式：前 " + KeyTester.QUICK_LIMIT + " 把＋上一扇區 key" : "") + "）");
        new Thread(() -> {
            KeyTester.Result result;
            try {
                result = KeyTester.test(tag, dict,
                        msg -> runOnUiThread(() -> txtDictTestResult.setText("字典測試：" + msg)),
                        dictCancel, quick);
                lastTestResult = result;
                // 取消時若一把都沒找到就不覆寫金鑰庫；有找到照正常流程存
                if (!result.cancelled || !result.found.isEmpty()) saveProfileFromResult(result);
            } catch (Exception e) {
                final String err = e.getMessage() != null ? e.getMessage() : e.toString();
                runOnUiThread(() -> {
                    endDictTestUi();
                    txtDictTestResult.setText("字典測試失敗：" + err);
                });
                return;
            }
            final KeyTester.Result r = result;
            final String saved = lastProfileSaved;
            runOnUiThread(() -> {
                endDictTestUi();
                if (!r.isMifareClassic) {
                    txtDictTestResult.setText("這張卡不是 MIFARE Classic");
                    return;
                }
                txtDictTestResult.setText(KeyTester.buildResultSummary(r, quick, saved));
            });
        }).start();
    }

    /** 載入 MCT .keys（文字）或 M1T .mfd（>=1024 bytes）當自訂字典 */
    private void loadDictFile(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            byte[] raw = bo.toByteArray();

            List<String> loaded;
            String kind;
            if (raw.length >= 1024) {
                loaded = KeyDictionary.parseMfd(raw);
                kind = ".mfd";
            } else {
                loaded = KeyDictionary.parseKeysText(new String(raw, "UTF-8"));
                kind = ".keys";
            }
            LinkedHashSet<String> set = new LinkedHashSet<>(extraKeys);
            int before = set.size();
            set.addAll(loaded);
            extraKeys.clear();
            extraKeys.addAll(set);
            String msg = "已載入 " + kind + "：" + loaded.size() + " 把（新增 " + (extraKeys.size() - before)
                    + "，自訂共 " + extraKeys.size() + " 把）";
            txtDictTestResult.setText(msg);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            txtDictTestResult.setText("載入字典失敗：" + e.getMessage());
        }
    }

    private File exportDir() {
        File dir = new File(android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS), "HeliRFID/dumps");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void exportMfd() {
        if (lastTestResult == null || lastTestResult.dump == null || lastTestResult.dump.length == 0) {
            Toast.makeText(this, "先按「掃描卡片 · 字典測試」", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File f = new File(exportDir(), "dump_" + lastTestResult.uid + ".mfd");
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(lastTestResult.dump);
            fos.close();
            txtDictTestResult.setText("已匯出 " + f.getName() + "（" + lastTestResult.dump.length + " bytes）\n" + f.getAbsolutePath());
            Toast.makeText(this, "已匯出 " + f.getName(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            txtDictTestResult.setText("匯出 .mfd 失敗：" + e.getMessage());
        }
    }

    private void exportKeys() {
        if (lastTestResult == null || lastTestResult.found.isEmpty()) {
            Toast.makeText(this, "先按「掃描卡片 · 字典測試」", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            LinkedHashSet<String> keys = new LinkedHashSet<>();
            for (KeyTester.Found fd : lastTestResult.found) {
                if (fd.keyA != null) keys.add(fd.keyA);
                if (fd.keyB != null) keys.add(fd.keyB);
            }
            File f = new File(exportDir(), "keys_" + lastTestResult.uid + ".keys");
            StringBuilder sb = new StringBuilder("# HeliRFID keys (" + lastTestResult.uid + ")\n");
            for (String k : keys) sb.append(k).append('\n');
            FileOutputStream fos = new FileOutputStream(f);
            fos.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            fos.close();
            txtDictTestResult.setText("已匯出 " + f.getName() + "（" + keys.size() + " 把）\n" + f.getAbsolutePath());
            Toast.makeText(this, "已匯出 " + f.getName(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            txtDictTestResult.setText("匯出 .keys 失敗：" + e.getMessage());
        }
    }

    private void importKeyFile(Uri uri) {
        try {
            List<String> hexLines = new ArrayList<>();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri)))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    String hex = line.toUpperCase().replace(" ", "");
                    if (hex.length() == 12 && hex.matches("[0-9A-F]+")) {
                        hexLines.add(hex);
                    }
                }
            }

            String fileName = uri.getLastPathSegment();
            if (fileName == null) fileName = "imported.keys";
            if (!fileName.endsWith(".keys")) fileName += ".keys";

            if (KeyManager.saveKeys(this, fileName, hexLines)) {
                Toast.makeText(this, "已匯入 " + hexLines.size() + " 個金鑰到 " + fileName, Toast.LENGTH_LONG).show();
                refreshList();
            } else {
                Toast.makeText(this, "匯入失敗", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "匯入失敗: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showAddKeyDialog(String fileName) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("新增金鑰到 " + fileName);

        EditText input = new EditText(this);
        input.setHint("6 bytes hex (12 字元，如 AABBCCDDEEFF)");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setTypeface(android.graphics.Typeface.MONOSPACE);
        builder.setView(input);

        builder.setPositiveButton("新增", (DialogInterface dialog, int which) -> {
            String keyHex = input.getText().toString().trim().replace(" ", "").toUpperCase();
            if (keyHex.length() != 12) {
                Toast.makeText(this, "請輸入 12 個 16 進制字元 (6 bytes)", Toast.LENGTH_SHORT).show();
                return;
            }
            List<byte[]> existing = KeyManager.loadKeys(this, fileName);
            List<String> hexLines = new ArrayList<>();
            for (byte[] k : existing) {
                StringBuilder h = new StringBuilder();
                for (byte b : k) h.append(String.format("%02X", b));
                hexLines.add(h.toString());
            }
            hexLines.add(keyHex);
            if (KeyManager.saveKeys(this, fileName, hexLines)) {
                Toast.makeText(this, "金鑰已新增", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("取消", null);
        builder.show();
    }
}
