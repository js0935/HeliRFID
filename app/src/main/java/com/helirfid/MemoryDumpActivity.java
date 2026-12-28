/*
 * HeliRFID - 智慧門禁管理系統
 * 禾秝軟體開發團隊 / 代碼：洪俊士 / 版本：4.0.1
 */
package com.helirfid;

import android.app.PendingIntent;
import android.content.Intent;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.MifareClassic;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class MemoryDumpActivity extends AppCompatActivity {

    RecyclerView rvDump;
    List<DumpItem> dumpList;
    DumpAdapter adapter;
    Tag currentTag;
    private NfcAdapter nfcAdapter;
    private PendingIntent pendingIntent;
    Button btnExportBin, btnExportEml, btnRefreshDump, btnCloneDump;
    ProgressBar pbDumpRead;
    TextView txtDumpReadStatus;
    Button btnDumpReadCancel;
    private final AtomicBoolean reading = new AtomicBoolean(false);
    private final AtomicBoolean cancelRead = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_memory_dump);

        rvDump = findViewById(R.id.rvDump);
        rvDump.setLayoutManager(new LinearLayoutManager(this));

        btnExportBin = findViewById(R.id.btnExportBin);
        btnExportEml = findViewById(R.id.btnExportEml);
        btnRefreshDump = findViewById(R.id.btnRefreshDump);
        btnCloneDump = findViewById(R.id.btnCloneDump);
        pbDumpRead = findViewById(R.id.pbDumpRead);
        txtDumpReadStatus = findViewById(R.id.txtDumpReadStatus);
        btnDumpReadCancel = findViewById(R.id.btnDumpReadCancel);

        btnDumpReadCancel.setOnClickListener(v -> {
            if (reading.get()) {
                cancelRead.set(true);
                btnDumpReadCancel.setEnabled(false);
                txtDumpReadStatus.setText("取消中…");
            }
        });

        dumpList = new ArrayList<>();
        adapter = new DumpAdapter(dumpList);
        rvDump.setAdapter(adapter);

        currentTag = getIntent().getParcelableExtra("tag");

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        Intent intent = new Intent(this, getClass());
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_MUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
        pendingIntent = PendingIntent.getActivity(this, 0, intent, flags);

        btnExportBin.setOnClickListener(v -> exportDump("bin"));
        btnExportEml.setOnClickListener(v -> exportDump("eml"));

        btnCloneDump.setOnClickListener(v -> {
            if (dumpList.isEmpty()) {
                Toast.makeText(this, "沒有 Dump 資料", Toast.LENGTH_SHORT).show();
                return;
            }
            DumpStore.saveDump(dumpList, "Memory Dump");
            startActivity(new Intent(this, CloneActivity.class));
        });

        btnRefreshDump.setOnClickListener(v -> {
            if (currentTag == null) {
                Toast.makeText(this, "無卡片資料", Toast.LENGTH_SHORT).show();
                return;
            }
            if (reading.get()) return;
            dumpList.clear();
            adapter.notifyDataSetChanged();
            startRead(currentTag);
        });

        if (currentTag != null) {
            startRead(currentTag);
        }
    }

    /** 進度回呼（方向 AL；不用 java.util.function 以相容舊 API） */
    private interface ProgressListener {
        void onProgress(int sectorIndex, int sectorCount, int keyTried, int keyTotal);
    }

    /** 背景讀卡（方向 N＋AL）：disable 按鈕防重入，進度列／取消鈕，完成後回主執行緒更新列表／Toast */
    private void startRead(final Tag tag) {
        if (!reading.compareAndSet(false, true)) return;
        cancelRead.set(false);
        setReadingUi(true);
        new Thread(() -> {
            final List<DumpItem> items = new ArrayList<>();
            String summary;
            try {
                summary = readDump(tag, items, cancelRead, (sectorIndex, sectorCount, keyTried, keyTotal) ->
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed() || !reading.get()) return;
                            pbDumpRead.setMax(Math.max(1, sectorCount));
                            pbDumpRead.setProgress(Math.min(sectorCount, Math.max(0, sectorIndex)));
                            txtDumpReadStatus.setText(
                                    DumpReadUi.formatProgress(sectorIndex, sectorCount, keyTried, keyTotal));
                        }));
            } catch (Exception e) {
                items.add(new DumpItem(-1, -1, "Error", DumpReadUi.formatFailure(e.getMessage())));
                summary = DumpReadUi.formatFailure(e.getMessage());
            } finally {
                reading.set(false);
            }
            final String msg = summary;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                dumpList.clear();
                dumpList.addAll(items);
                adapter.notifyDataSetChanged();
                setReadingUi(false);
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void setReadingUi(boolean busy) {
        btnRefreshDump.setEnabled(!busy);
        btnCloneDump.setEnabled(!busy);
        btnExportBin.setEnabled(!busy);
        btnExportEml.setEnabled(!busy);
        int vis = busy ? View.VISIBLE : View.GONE;
        pbDumpRead.setVisibility(vis);
        txtDumpReadStatus.setVisibility(vis);
        btnDumpReadCancel.setVisibility(vis);
        if (busy) {
            pbDumpRead.setMax(100);
            pbDumpRead.setProgress(0);
            txtDumpReadStatus.setText("準備讀取…");
        }
        btnDumpReadCancel.setEnabled(true);
        btnDumpReadCancel.setText("取消");
    }

    /**
     * 讀取整張卡（在背景執行緒執行）：金鑰順序為金鑰庫同扇區 keyA／keyB → 金鑰庫其他金鑰
     * → 上一扇區成功的 key → 605 常見金鑰＋內建字典＋auto_keys；每把先試 keyA 再試 keyB。
     * 結果同時併入金鑰庫（DumpSync：全讀到寫完整 dump；部分讀到只更新金鑰／既有 dump 的已讀 block）。
     */
    private String readDump(Tag tag, List<DumpItem> out, AtomicBoolean cancelRead, ProgressListener progress) {
        MifareClassic mfc = MifareClassic.get(tag);
        if (mfc == null) {
            out.add(new DumpItem(-1, -1, "Error", "不支援 MIFARE Classic"));
            return "不支援 MIFARE Classic";
        }
        final String uid = NfcUid.hex(tag.getId());
        final ProfileStore store = ProfileStore.forContext(this);
        CardProfile profile = store.load(uid);
        List<String> base = new ArrayList<>();
        base.addAll(KeyManager.loadKnownKeys(this));
        base.addAll(KeyDictionary.builtin());
        base.addAll(KeyManager.loadAutoKeys(this, uid));

        String lastGood = null;
        int okSectors = 0, keyAHits = 0, keyBHits = 0;
        DumpSync.ReadResult rr = new DumpSync.ReadResult();
        try {
            mfc.connect();
            int sectorCount = mfc.getSectorCount();
            int totalBlocks = mfc.getBlockCount();
            rr.sectorCount = sectorCount;
            rr.totalBlocks = totalBlocks;
            rr.keyA = new String[sectorCount];
            rr.keyB = new String[sectorCount];

            for (int s = 0; s < sectorCount; s++) {
                if (cancelRead.get()) break;
                List<String> candidates = KeyCandidates.forSector(profile, s, lastGood, base);
                if (progress != null) progress.onProgress(s, sectorCount, 0, candidates.size());
                String hitA = null, hitB = null;
                int tried = 0;
                for (String kHex : candidates) {
                    if (cancelRead.get()) break;
                    tried++;
                    if (progress != null && (tried == 1 || tried == candidates.size() || tried % 8 == 0)) {
                        progress.onProgress(s, sectorCount, tried, candidates.size());
                    }
                    byte[] key = KeyCandidates.hexToBytes(kHex);
                    if (key == null) continue;
                    try {
                        if (mfc.authenticateSectorWithKeyA(s, key)) {
                            hitA = kHex;
                            if (progress != null) progress.onProgress(s, sectorCount, tried, candidates.size());
                            break;
                        }
                    } catch (Exception ignored) {
                    }
                    if (cancelRead.get()) break;
                    try {
                        if (mfc.authenticateSectorWithKeyB(s, key)) {
                            hitB = kHex;
                            if (progress != null) progress.onProgress(s, sectorCount, tried, candidates.size());
                            break;
                        }
                    } catch (Exception ignored) {
                    }
                }

                int blockCount = mfc.getBlockCountInSector(s);
                int firstBlock = mfc.sectorToBlock(s);

                if (hitA == null && hitB == null) {
                    if (cancelRead.get()) break;
                    out.add(new DumpItem(s, firstBlock, "讀取失敗: 無可用金鑰", "Sector " + s));
                    continue;
                }

                String hitDesc = hitA != null ? "keyA 命中" : "keyB 命中";
                if (hitA != null) keyAHits++; else keyBHits++;
                rr.keyA[s] = hitA;
                rr.keyB[s] = hitB;
                lastGood = hitA != null ? hitA : hitB;

                boolean sectorOk = true;
                for (int b = 0; b < blockCount; b++) {
                    if (cancelRead.get()) {
                        sectorOk = false;
                        break;
                    }
                    int block = firstBlock + b;
                    try {
                        byte[] data = mfc.readBlock(block);
                        String hex = Converter.bytesToHex(data);
                        String desc;
                        if (s == 0 && b == 0) desc = "UID Block";
                        else if (b == blockCount - 1) desc = "Access / Key Block";
                        else desc = "Data Block";
                        desc = desc + " · " + hitDesc;
                        out.add(new DumpItem(s, block, hex, desc));
                        rr.readBlocks.put(block, data);
                    } catch (Exception e) {
                        sectorOk = false;
                        out.add(new DumpItem(s, block, "讀取失敗: " + e.getMessage(),
                                "Sector " + s + " · " + hitDesc));
                    }
                }
                if (sectorOk) {
                    rr.completeSectors.add(s);
                    okSectors++;
                }
            }
        } catch (Exception e) {
            out.add(new DumpItem(-1, -1, "Error", DumpReadUi.formatFailure(e.getMessage())));
            return DumpReadUi.formatFailure(e.getMessage());
        } finally {
            try { mfc.close(); } catch (Exception ignored) {
            }
        }

        boolean cancelled = cancelRead.get();
        CardProfile saved = null;
        if (hasHit(rr.keyA, rr.keyB)) {
            try {
                saved = DumpSync.apply(store, uid, rr);
            } catch (Exception ignored) {
            }
        }

        return DumpReadUi.formatSummary(cancelled, okSectors, rr.sectorCount,
                keyAHits, keyBHits, saved != null);
    }

    private static boolean hasHit(String[] a, String[] b) {
        if (a != null) for (String k : a) if (k != null && !k.isEmpty()) return true;
        if (b != null) for (String k : b) if (k != null && !k.isEmpty()) return true;
        return false;
    }

    private void exportDump(String format) {
        if (dumpList.isEmpty()) {
            Toast.makeText(this, "沒有資料可匯出", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            String fileName = "HeliRFID_Dump." + format;
            File path = new File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "HeliRFID");
            if (!path.exists()) path.mkdirs();

            File file = new File(path, fileName);

            try (FileOutputStream fos = new FileOutputStream(file);
                 OutputStreamWriter writer = new OutputStreamWriter(fos)) {

                if (format.equals("eml")) {
                    // EML format: one line per block, "Sector:Block:Data"
                    for (DumpItem item : dumpList) {
                        if (item.getSector() >= 0) {
                            writer.write(String.format("+Sector: %d\n", item.getSector()));
                            writer.write(String.format("+Block: %d\n", item.getBlock()));
                            writer.write(item.getData().replace(" ", "") + "\n");
                        }
                    }
                } else {
                    // BIN format: hex dump style
                    for (DumpItem item : dumpList) {
                        if (item.getSector() >= 0) {
                            writer.write(String.format("S%02d B%02d: %s  %s\n",
                                    item.getSector(), item.getBlock(),
                                    item.getData(), item.getDescription()));
                        }
                    }
                }

                writer.flush();
            }

            Toast.makeText(this, "匯出成功: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();

        } catch (Exception e) {
            Toast.makeText(this, "匯出失敗: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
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
    protected void onDestroy() {
        cancelRead.set(true);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_TECH_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_NDEF_DISCOVERED.equals(intent.getAction())) {
            Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
            if (tag != null) {
                if (reading.get()) {
                    Toast.makeText(this, "讀取中，請稍候…", Toast.LENGTH_SHORT).show();
                    return;
                }
                currentTag = tag;
                dumpList.clear();
                adapter.notifyDataSetChanged();
                startRead(currentTag);
            }
        }
    }
}
