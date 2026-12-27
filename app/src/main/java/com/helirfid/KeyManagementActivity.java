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

    // ── 字典測試（方向 A）──────────────────────────────
    Button btnScanDictTest, btnLoadDictFile, btnExportMfd, btnExportKeys;
    TextView txtDictTestResult;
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
        btnLoadDictFile = findViewById(R.id.btnLoadDictFile);
        btnExportMfd = findViewById(R.id.btnExportMfd);
        btnExportKeys = findViewById(R.id.btnExportKeys);
        txtDictTestResult = findViewById(R.id.txtDictTestResult);

        profileStore = ProfileStore.forContext(this);
        btnKeyLibrary = findViewById(R.id.btnKeyLibrary);
        btnLibExport = findViewById(R.id.btnLibExport);
        btnLibImport = findViewById(R.id.btnLibImport);
        btnKeyLibrary.setOnClickListener(v -> showLibraryDialog());
        btnLibExport.setOnClickListener(v -> exportLibrary());
        btnLibImport.setOnClickListener(v -> pickLibraryZip());
        txtDictTestResult.setText("按「掃描卡片 · 字典測試」後把卡片靠近手機（金鑰庫 " + profileStore.count() + " 張）");

        refreshList();

        btnScanDictTest.setOnClickListener(v -> {
            waitingTag = true;
            txtDictTestResult.setText("請將 MIFARE Classic 卡片靠近手機…（內建 " + KeyDictionary.builtin().size()
                    + " 把" + (extraKeys.isEmpty() ? "" : " ＋ 自訂 " + extraKeys.size() + " 把") + "）");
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
        final List<String> dict = new ArrayList<>(KeyManager.loadKnownKeys(this));
        dict.addAll(KeyDictionary.builtin());
        // M1T auto_keys：<uid小寫>.key.mfd
        List<String> auto = KeyManager.loadAutoKeys(this, NfcUid.hex(tag.getId()));
        dict.addAll(auto);
        dict.addAll(extraKeys);
        final int autoCount = auto.size();
        txtDictTestResult.setText("字典測試中…（" + dict.size() + " 把金鑰"
                + (autoCount > 0 ? "，含 auto_keys " + autoCount + " 把" : "") + "）");
        new Thread(() -> {
            final KeyTester.Result r = KeyTester.test(tag, dict,
                    msg -> runOnUiThread(() -> txtDictTestResult.setText("字典測試：" + msg)));
            lastTestResult = r;
            saveProfileFromResult(r);
            final String saved = lastProfileSaved;
            runOnUiThread(() -> {
                if (!r.isMifareClassic) {
                    txtDictTestResult.setText("這張卡不是 MIFARE Classic");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append("UID ").append(r.uid).append(" · ").append(r.sectorCount).append(" 扇區 / ")
                        .append(r.blockCount).append(" block\n");
                sb.append("找到 ").append(r.found.size()).append("/").append(r.sectorCount)
                        .append(" 扇區 · 試 ").append(r.triedKeys).append(" 次 · ").append(r.elapsedMs).append(" ms\n");
                for (KeyTester.Found f : r.found) {
                    sb.append(String.format(Locale.US, "S%02d ", f.sector));
                    if (f.keyA != null) sb.append("A=").append(f.keyA).append(' ');
                    if (f.keyB != null) sb.append("B=").append(f.keyB);
                    sb.append('\n');
                }
                if (r.found.isEmpty()) sb.append("（字典沒中；可載入自訂 .keys / .mfd）\n");
                if (!saved.isEmpty()) sb.append(saved).append('\n');
                txtDictTestResult.setText(sb.toString());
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
