package com.helirfid;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** 模組 2：金鑰（字典測試 → nested attack → 讀出扇區 → 匯出 .mfd / .keys） */
public class KeyFragment extends Fragment {

    private static final int REQ_PICK = 1001;
    private static final int REQ_PICK_SAMPLE = 1002;
    private static final int REQ_PICK_LIB = 1003;
    private static final int REQ_PICK_HARDNESTED = 1004;

    private TextView txtResult, txtProgress;
    private ProgressBar pbProgress;
    private Button btnTest, btnCancel;
    private NfcAdapter nfcAdapter;
    private boolean scanning = false;

    private final List<String> keys = new ArrayList<>();
    private KeyTester.Result lastResult;
    private Tag lastTag;
    private ProfileStore profileStore;
    private String lastProfileMsg = "";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancel = new AtomicBoolean(false);
    private volatile boolean working = false;
    private String lastNestedMsg = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_key, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        txtResult = v.findViewById(R.id.txtKeyResult);
        txtProgress = v.findViewById(R.id.txtKeyProgress);
        pbProgress = v.findViewById(R.id.pbKeyProgress);
        btnTest = v.findViewById(R.id.btnKeyTest);
        btnCancel = v.findViewById(R.id.btnKeyCancel);
        nfcAdapter = NfcAdapter.getDefaultAdapter(requireContext());

        keys.clear();
        keys.addAll(KeyDictionary.builtin());
        profileStore = ProfileStore.forContext(requireContext());
        txtResult.setText("字典：" + keys.size() + " 把金鑰 · 已存 profile：" + profileStore.count() + " 張\n"
                + getString(R.string.key_hint));

        btnTest.setOnClickListener(x -> {
            scanning = !scanning;
            btnTest.setText(scanning ? R.string.key_stop : R.string.key_test);
            if (scanning) startScan(); else stopScan();
        });

        btnCancel.setOnClickListener(x -> {
            cancel.set(true);
            txtProgress.setText("取消中…（等目前這批驗證完）");
        });

        v.findViewById(R.id.btnKeyLoad).setOnClickListener(x -> pickFile());
        v.findViewById(R.id.btnKeyExport).setOnClickListener(x -> exportDump());
        v.findViewById(R.id.btnKeyExportKeys).setOnClickListener(x -> exportKeys());
        v.findViewById(R.id.btnKeyDarkside).setOnClickListener(x -> {
            if (lastTag == null) {
                Toast.makeText(requireContext(), "先掃描一張卡（按開始測試）", Toast.LENGTH_SHORT).show();
                return;
            }
            runDarkside(lastTag);
        });
        v.findViewById(R.id.btnKeyLoadSample).setOnClickListener(x -> pickSample());
        v.findViewById(R.id.btnKeyHardnested).setOnClickListener(x -> pickHardnestedSample());
        v.findViewById(R.id.btnKeyLibrary).setOnClickListener(x -> showLibraryDialog());
        v.findViewById(R.id.btnKeyLibExport).setOnClickListener(x -> exportLibrary());
        v.findViewById(R.id.btnKeyLibImport).setOnClickListener(x -> pickLibraryZip());
        v.findViewById(R.id.btnKeyDumpView).setOnClickListener(x -> showDumpDialog());
        v.findViewById(R.id.btnKeyWrite).setOnClickListener(x -> confirmWriteDialog());
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK);
    }

    private void pickSample() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK_SAMPLE);
    }

    private void pickLibraryZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK_LIB);
    }

    private void pickHardnestedSample() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK_HARDNESTED);
    }

    // ── 金鑰庫 UI（方向 I）─────────────────────────────

    private static String fmtTime(long t) {
        if (t <= 0) return "-";
        return new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US).format(new java.util.Date(t));
    }

    private void showLibraryDialog() {
        final java.util.List<CardProfile> list = profileStore.list();
        if (list.isEmpty()) {
            Toast.makeText(requireContext(), "金鑰庫是空的", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            CardProfile p = list.get(i);
            items[i] = p.uid + "  ·  " + p.cardType + "  ·  金鑰 " + p.keyCount() + " 把  ·  " + fmtTime(p.updatedAt);
        }
        final android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(requireContext())
                .setTitle("金鑰庫（" + list.size() + " 張）")
                .setItems(items, (d, which) -> loadProfileIntoResult(list.get(which)))
                .setNegativeButton("關閉", null)
                .create();
        dialog.setOnShowListener(x -> {
            android.widget.ListView lv = dialog.getListView();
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

    private void confirmDeleteProfile(CardProfile p) {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("刪除 profile？")
                .setMessage(p.uid + "（" + p.cardType + "，金鑰 " + p.keyCount() + " 把）")
                .setPositiveButton("刪除", (d, w) -> {
                    profileStore.delete(p.uid);
                    Toast.makeText(requireContext(), "已刪除 " + p.uid, Toast.LENGTH_SHORT).show();
                    showLibraryDialog();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void loadProfileIntoResult(CardProfile p) {
        KeyTester.Result r = lastResult;
        if (r == null || r.uid == null || !r.uid.equalsIgnoreCase(p.uid)) {
            r = new KeyTester.Result();
            r.uid = p.uid;
            r.isMifareClassic = true;
            r.sectorCount = p.sectorCount;
            r.blockCount = p.blockCount;
            r.dump = new byte[Math.max(1, p.blockCount) * 16];
            lastResult = r;
        }
        if (r.dump == null || r.dump.length < p.dump.length) r.dump = new byte[p.dump.length];
        for (int s = 0; s < p.sectorCount; s++) {
            String a = s < p.keyA.length ? p.keyA[s] : null;
            String b = s < p.keyB.length ? p.keyB[s] : null;
            if (a == null && b == null) continue;
            KeyTester.Found f = foundSector(r, s);
            if (f == null) {
                f = new KeyTester.Found();
                f.sector = s;
                r.found.add(f);
            }
            if (a != null) f.keyA = a;
            if (b != null) f.keyB = b;
        }
        if (p.dump != null) System.arraycopy(p.dump, 0, r.dump, 0, Math.min(p.dump.length, r.dump.length));
        lastProfileMsg = "已從金鑰庫載入 " + p.uid + "（金鑰 " + p.keyCount() + " 把）";
        showResult(r);
        Toast.makeText(requireContext(), lastProfileMsg, Toast.LENGTH_SHORT).show();
    }

    // ── Dump 檢視／編輯（方向 J）─────────────────────────

    private byte[] currentDump() {
        CardProfile p = (profileStore != null && lastResult != null && lastResult.uid != null)
                ? profileStore.load(lastResult.uid) : null;
        if (p != null && p.dump != null && p.dump.length > 0) return p.dump;
        if (lastResult != null && lastResult.dump != null && lastResult.dump.length > 0) return lastResult.dump;
        return null;
    }

    private int currentSectorCount() {
        CardProfile p = (profileStore != null && lastResult != null && lastResult.uid != null)
                ? profileStore.load(lastResult.uid) : null;
        if (p != null && p.sectorCount > 0) return p.sectorCount;
        if (lastResult != null && lastResult.sectorCount > 0) return lastResult.sectorCount;
        return 0;
    }

    private void persistDump(byte[] dump) {
        if (lastResult != null && dump != null) {
            lastResult.dump = dump;
            saveProfile(lastResult);
        }
    }

    // ── 寫回卡片（方向 P）───────────────────────────────

    private void confirmWriteDialog() {
        if (working) return;
        if (lastTag == null) {
            Toast.makeText(requireContext(), "先掃描一張卡（按開始測試）", Toast.LENGTH_SHORT).show();
            return;
        }
        final byte[] dump = currentDump();
        final int sectors = currentSectorCount();
        if (dump == null || sectors <= 0) {
            Toast.makeText(requireContext(), "先掃描一張卡或載入 profile", Toast.LENGTH_SHORT).show();
            return;
        }
        final int blocks = dump.length / 16;

        final String[] ka = new String[sectors];
        final String[] kb = new String[sectors];
        CardProfile p = (profileStore != null && lastResult != null && lastResult.uid != null)
                ? profileStore.load(lastResult.uid) : null;
        if (p != null) {
            for (int s = 0; s < sectors && s < p.keyA.length; s++) ka[s] = p.keyA[s];
            for (int s = 0; s < sectors && s < p.keyB.length; s++) kb[s] = p.keyB[s];
        } else if (lastResult != null) {
            for (KeyTester.Found f : lastResult.found) {
                if (f.sector < sectors) {
                    ka[f.sector] = f.keyA;
                    kb[f.sector] = f.keyB;
                }
            }
        }

        final WritePlan.Plan noTrailer = WritePlan.build(dump, sectors, blocks, ka, kb, false);
        final WritePlan.Plan withTrailer = WritePlan.build(dump, sectors, blocks, ka, kb, true);
        final int extra = withTrailer.ops.size() - noTrailer.ops.size();
        if (noTrailer.ops.isEmpty()) {
            Toast.makeText(requireContext(), "沒有可寫的 block（缺金鑰）", Toast.LENGTH_SHORT).show();
            return;
        }

        // 方向 S：先讀一次目前卡片內容，算差異預覽（同一次讀取也當作寫前備份）
        final Tag tag = lastTag;
        cancel.set(false);
        setBusy(true);
        progress("讀取卡片內容以計算差異…");
        new Thread(() -> {
            CardWriter.Backup bk = CardWriter.backup(tag, sectors, blocks, ka, kb, cancel,
                    m -> progress("讀取：" + m));
            preWriteBackup = bk;
            WriteDiff.Diff diff = WriteDiff.compute(bk.blocksRead > 0 ? bk.dump : null, noTrailer);
            StringBuilder dt = new StringBuilder(WriteDiff.describe(diff, 20));
            if (bk.blocksRead > 0 && bk.sectorsSkipped > 0) {
                dt.append("\n（有 ").append(bk.sectorsSkipped).append(" 個扇區讀不到，其 block 差異可能不準）");
            }
            final String diffText = dt.toString();
            setBusy(false);
            ui.post(() -> showWriteConfirmDialog(dump, sectors, blocks, ka, kb, noTrailer,
                    extra, diffText));
        }).start();
    }

    /** 寫前備份讀到的內容（差異預覽那次讀取），確認後直接沿用，不重讀 */
    private volatile CardWriter.Backup preWriteBackup;

    private void showWriteConfirmDialog(final byte[] dump, final int sectors, final int blocks,
                                        final String[] ka, final String[] kb,
                                        final WritePlan.Plan noTrailer, final int extra,
                                        final String diffText) {
        if (!isAdded()) return;
        final android.widget.CheckBox cbTrailer = new android.widget.CheckBox(requireContext());
        cbTrailer.setText(R.string.key_write_include_trailer);

        String msg = getString(R.string.key_write_confirm_msg, noTrailer.ops.size())
                + (extra > 0 ? "\n（含 trailer 會再加 " + extra + " 個 block）" : "")
                + "\n\n差異預覽：\n" + diffText;

        new android.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.key_write_confirm_title)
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

    /** 勾了「含 sector trailer」→ 二次確認：要輸入 UID 或 WRITE TRAILER */
    private void confirmTrailerThenWrite(final byte[] dump, final int sectors, final int blocks,
                                         final String[] ka, final String[] kb) {
        final String uid = (lastResult != null && lastResult.uid != null && !lastResult.uid.isEmpty())
                ? lastResult.uid
                : (lastTag != null ? NfcUid.hex(lastTag.getId()) : "");
        final android.widget.EditText ed = new android.widget.EditText(requireContext());
        ed.setHint("UID 或 WRITE TRAILER");
        ed.setTypeface(android.graphics.Typeface.MONOSPACE);

        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("寫入 trailer 二次確認")
                .setMessage("將覆蓋 sector trailer（key / access bits），可能導致卡片無法再讀取。\n\n"
                        + "請輸入卡片 UID（" + uid + "）或輸入 WRITE TRAILER 才能繼續。")
                .setView(ed)
                .setPositiveButton("繼續", (d, w) -> {
                    String in = ed.getText().toString().trim();
                    if (in.equalsIgnoreCase(uid) || in.equalsIgnoreCase("WRITE TRAILER")) {
                        runWrite(dump, sectors, blocks, ka, kb, true);
                    } else {
                        Toast.makeText(requireContext(), "輸入不符，已取消", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void runWrite(final byte[] dump, final int sectors, final int blocks,
                          final String[] ka, final String[] kb, final boolean includeTrailer) {
        cancel.set(false);
        setBusy(true);
        progress("寫卡前備份中…" + (includeTrailer ? "（含 trailer）" : "（不含 trailer）"));
        final Tag tag = lastTag;
        new Thread(() -> {
            // 1) 寫前備份（沿用確認前那次讀取；沒有才重讀）
            CardWriter.Backup cached = preWriteBackup;
            preWriteBackup = null;
            CardWriter.Backup bk = cached != null ? cached
                    : CardWriter.backup(tag, sectors, blocks, ka, kb, cancel,
                    m -> progress("備份：" + m));
            if (bk.dump != null && bk.blocksRead > 0 && profileStore != null) {
                String uid = (lastResult != null && lastResult.uid != null && !lastResult.uid.isEmpty())
                        ? lastResult.uid : NfcUid.hex(tag.getId());
                CardProfile bp = new CardProfile(uid, sectors, blocks);
                bp.putDump(bk.dump);
                for (int s = 0; s < sectors; s++) bp.putKey(s, ka[s], kb[s]);
                profileStore.saveBackup(bp);
            }
            final String backupMsg = bk.message;
            ui.post(() -> txtProgress.setText(backupMsg));

            // 2) 寫入
            CardWriter.Result r = CardWriter.write(tag, dump, sectors, blocks, ka, kb, includeTrailer,
                    cancel, m -> progress("寫入：" + m));
            setBusy(false);
            lastNestedMsg = r.ok ? (backupMsg + "；" + r.message)
                    : ("寫入失敗（" + r.code + "）：" + r.message);
            ui.post(() -> {
                txtProgress.setText(lastNestedMsg);
                Toast.makeText(requireContext(), r.ok ? "寫入完成" : "寫入有問題：" + r.code, Toast.LENGTH_LONG).show();
                if (!r.ok && !r.cancelled && bk.dump != null && bk.blocksRead > 0) {
                    askRestore(tag, bk, sectors, blocks, ka, kb, includeTrailer);
                }
            });
        }).start();
    }

    /** 寫入失敗且有備份 → 問要不要還原 */
    private void askRestore(final Tag tag, final CardWriter.Backup bk, final int sectors, final int blocks,
                            final String[] ka, final String[] kb, final boolean includeTrailer) {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("要用備份還原嗎？")
                .setMessage(bk.message + "\n\n會用備份的 block 寫回卡片（"
                        + (includeTrailer ? "含 trailer" : "不含 trailer") + "）")
                .setPositiveButton("還原", (d, w) -> runRestore(tag, bk.dump, sectors, blocks, ka, kb, includeTrailer))
                .setNegativeButton("不用", null)
                .show();
    }

    private void runRestore(final Tag tag, final byte[] backupDump, final int sectors, final int blocks,
                            final String[] ka, final String[] kb, final boolean includeTrailer) {
        cancel.set(false);
        setBusy(true);
        progress("還原中…");
        new Thread(() -> {
            CardWriter.Result rr = CardWriter.write(tag, backupDump, sectors, blocks, ka, kb, includeTrailer,
                    cancel, m -> progress("還原：" + m));
            setBusy(false);
            lastNestedMsg = rr.ok ? ("還原完成：" + rr.message) : ("還原失敗（" + rr.code + "）：" + rr.message);
            ui.post(() -> {
                txtProgress.setText(lastNestedMsg);
                Toast.makeText(requireContext(), rr.ok ? "還原完成" : "還原失敗：" + rr.code, Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void showDumpDialog() {
        final byte[] dump = currentDump();
        final int sectors = currentSectorCount();
        if (dump == null || sectors <= 0) {
            Toast.makeText(requireContext(), "先掃描一張卡或載入 profile", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[sectors];
        for (int s = 0; s < sectors; s++) {
            DumpView.Trailer t = DumpView.decodeTrailer(dump, s);
            items[s] = String.format(java.util.Locale.US, "S%02d  A=%s  B=%s%s", s, t.keyA, t.keyB,
                    t.bitsValid ? "" : "  (access 異常)");
        }
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Dump 檢視（" + sectors + " 扇區）")
                .setItems(items, (d, which) -> showSectorDialog(dump, which))
                .setNegativeButton("關閉", null)
                .show();
    }

    private void showSectorDialog(final byte[] dump, final int sector) {
        android.widget.TextView tv = new android.widget.TextView(requireContext());
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setTextSize(11);
        tv.setText(DumpView.describeSector(dump, sector));
        tv.setTextIsSelectable(true);

        final int firstBlock = DumpView.sectorFirstBlock(sector);
        final android.widget.EditText edBlock = new android.widget.EditText(requireContext());
        edBlock.setHint("block 編號");
        edBlock.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        edBlock.setText(String.valueOf(firstBlock));
        final android.widget.EditText edHex = new android.widget.EditText(requireContext());
        edHex.setHint("32 個 hex（16 bytes）");
        edHex.setTypeface(android.graphics.Typeface.MONOSPACE);
        edHex.setText(DumpView.blockHex(dump, firstBlock));

        android.widget.LinearLayout box = new android.widget.LinearLayout(requireContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (12 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        box.addView(tv);
        box.addView(edBlock);
        box.addView(edHex);

        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("扇區 " + sector)
                .setView(box)
                .setPositiveButton("寫入 block", (d, w) -> {
                    int blk;
                    try {
                        blk = Integer.parseInt(edBlock.getText().toString().trim());
                    } catch (Exception e) {
                        Toast.makeText(requireContext(), "block 編號錯誤", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!DumpView.setBlockHex(dump, blk, edHex.getText().toString())) {
                        Toast.makeText(requireContext(), "hex 需 32 個字元（16 bytes）", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    persistDump(dump);
                    Toast.makeText(requireContext(), "已寫入 block " + blk + " 並存檔", Toast.LENGTH_SHORT).show();
                    ui.post(() -> showSectorDialog(dump, sector));
                })
                .setNegativeButton("關閉", null)
                .show();
    }

    private void exportLibrary() {
        try {
            java.io.File dir = profileStore.dir();
            java.io.File outDir = requireContext().getExternalFilesDir(null);
            if (outDir == null) outDir = requireContext().getFilesDir();
            java.io.File zip = new java.io.File(outDir, "helirfid-keylibrary.zip");
            ProfileArchive.exportToFile(dir, zip);
            Toast.makeText(requireContext(), "已匯出 " + zip.getName() + "（" + profileStore.count() + " 張）", Toast.LENGTH_SHORT).show();
            DumpWriter.share(requireContext(), zip, "application/zip");
        } catch (Exception e) {
            Toast.makeText(requireContext(), "匯出失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;

        if (requestCode == REQ_PICK_LIB) {
            try {
                InputStream in = requireContext().getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                int cnt = ProfileArchive.importZip(profileStore.dir(), bo.toByteArray());
                txtResult.setText("金鑰庫匯入：" + cnt + " 張（目前共 " + profileStore.count() + " 張）\n"
                        + "（同名覆蓋，壞檔已略過）");
                Toast.makeText(requireContext(), "匯入 " + cnt + " 張", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                txtResult.setText("匯入失敗：" + e.getMessage());
            }
            return;
        }
        if (requestCode == REQ_PICK_SAMPLE) {
            try {
                InputStream in = requireContext().getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                runOfflineSample(new String(bo.toByteArray(), "UTF-8"));
            } catch (Exception e) {
                txtResult.setText("讀取樣本失敗：" + e.getMessage());
            }
            return;
        }
        if (requestCode == REQ_PICK_HARDNESTED) {
            try {
                InputStream in = requireContext().getContentResolver().openInputStream(uri);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                in.close();
                runHardnestedSample(new String(bo.toByteArray(), "UTF-8"));
            } catch (Exception e) {
                txtResult.setText("讀取 hardnested 樣本失敗：" + e.getMessage());
            }
            return;
        }
        if (requestCode != REQ_PICK) return;
        try {
            InputStream in = requireContext().getContentResolver().openInputStream(uri);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            byte[] raw = bo.toByteArray();

            List<String> loaded = new ArrayList<>();
            if (raw.length >= 1024) {
                loaded.addAll(KeyDictionary.parseMfd(raw));
            } else {
                loaded.addAll(KeyDictionary.parseKeysText(new String(raw, "UTF-8")));
            }
            LinkedHashSet<String> set = new LinkedHashSet<>(keys);
            set.addAll(loaded);
            keys.clear();
            keys.addAll(set);
            txtResult.setText("已載入 " + loaded.size() + " 把（字典共 " + keys.size() + " 把）");
        } catch (Exception e) {
            txtResult.setText("載入失敗：" + e.getMessage());
        }
    }

    private void startScan() {
        if (nfcAdapter == null) {
            Toast.makeText(requireContext(), "此裝置不支援 NFC", Toast.LENGTH_SHORT).show();
            scanning = false;
            btnTest.setText(R.string.key_test);
            return;
        }
        nfcAdapter.enableReaderMode(requireActivity(), this::onTag,
                NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                        | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V
                        | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                null);
    }

    private void stopScan() {
        if (nfcAdapter != null) nfcAdapter.disableReaderMode(requireActivity());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (scanning) startScan();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopScan();
    }

    private void setBusy(boolean busy) {
        working = busy;
        ui.post(() -> {
            pbProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnCancel.setVisibility(busy ? View.VISIBLE : View.GONE);
            if (!busy) btnCancel.setText(R.string.key_cancel);
        });
    }

    private void progress(String msg) {
        ui.post(() -> txtProgress.setText(msg));
    }

    private void onTag(Tag tag) {
        if (working) return;
        lastTag = tag;
        cancel.set(false);
        lastNestedMsg = "";
        lastResult = null;
        setBusy(true);
        progress("字典測試中…（" + keys.size() + " 把金鑰）");
        new Thread(() -> {
            KeyTester.Result r = KeyTester.test(tag, new ArrayList<>(keys),
                    msg -> progress("字典測試：" + msg));
            mergeProfile(r);
            lastResult = r;
            ui.post(() -> showResult(r));

            if (r.isMifareClassic && !r.found.isEmpty() && r.found.size() < r.sectorCount) {
                try { runNested(tag, r); } catch (Exception ignored) {}
            }
            saveProfile(r);
            setBusy(false);
            ui.post(() -> {
                showResult(r);
                txtProgress.setText(lastNestedMsg.isEmpty() ? "完成" : lastNestedMsg);
            });
        }).start();
    }

    private static KeyTester.Found foundSector(KeyTester.Result r, int s) {
        for (KeyTester.Found f : r.found) if (f.sector == s) return f;
        return null;
    }

    /** 字典沒全中 → 用已知金鑰對剩下的扇區跑 nested attack（分批、可取消、即時更新） */
    private void runNested(Tag tag, KeyTester.Result r) {
        KeyTester.Found ex = r.found.get(0);
        byte[] exKey = NfcUid.fromHex(ex.keyA != null ? ex.keyA : ex.keyB);
        boolean exA = ex.keyA != null;
        boolean stop = false;
        for (int s = 0; s < r.sectorCount && !stop; s++) {
            if (foundSector(r, s) != null) continue;
            for (boolean targetA : new boolean[]{true, false}) {
                if (cancel.get()) {
                    lastNestedMsg = "使用者取消（已驗證 " + (lastVerified) + " 個候選）";
                    return;
                }
                final int fs = s;
                progress("Nested attack：sector " + (fs + 1) + (targetA ? " (key A)" : " (key B)"));
                NestedAttack.Result nr = NestedAttack.attack(tag, ex.sector, exKey, exA, s, targetA,
                        cancel, msg -> {
                            lastVerified = parseVerified(msg);
                            progress("Nested：" + msg);
                        });
                lastVerified = Math.max(lastVerified, nr.verified);
                if (nr.ok) {
                    KeyTester.Found f = new KeyTester.Found();
                    f.sector = s;
                    if (targetA) f.keyA = nr.keyA; else f.keyB = nr.keyB;
                    r.found.add(f);
                    byte[] k = NfcUid.fromHex(targetA ? nr.keyA : nr.keyB);
                    KeyTester.readSectorWithKey(tag, s, k, targetA, r.dump);
                    saveProfile(r);
                    lastNestedMsg = "sector " + (s + 1) + " 找到金鑰（" + (targetA ? "A" : "B") + "）";
                    ui.post(() -> {
                        showResult(r);
                        txtProgress.setText(lastNestedMsg);
                    });
                    break;
                }
                if (nr.cancelled) {
                    lastNestedMsg = nr.message;
                    return;
                }
                if ("RAW_UNSUPPORTED".equals(nr.code) || "NOT_VULNERABLE".equals(nr.code)) {
                    lastNestedMsg = nr.message;
                    stop = true;
                    break;
                }
            }
        }
    }

    private int lastVerified = 0;

    /** 離線 darkside 樣本：parse → common prefix 還原 → 分批驗證（有卡片時） */
    private void runOfflineSample(String text) {
        if (working) return;
        final DarksideSample sample;
        try {
            sample = DarksideSample.parse(text);
        } catch (Exception e) {
            txtResult.setText("樣本格式錯誤：" + e.getMessage());
            return;
        }
        cancel.set(false);
        setBusy(true);
        progress("離線樣本：sector " + (sample.sector + 1) + "，候選還原中…");
        final Tag tag = lastTag;
        new Thread(() -> {
            DarksideAttack.Result dr = null;
            for (boolean keyA : new boolean[]{true, false}) {
                if (cancel.get()) break;
                dr = DarksideAttack.attackOffline(sample, tag, keyA, cancel, msg -> progress("離線：" + msg));
                if (dr.ok) {
                    KeyTester.Result r = lastResult;
                    if (r == null) {
                        r = new KeyTester.Result();
                        r.uid = sample.uid;
                        r.isMifareClassic = true;
                        android.nfc.tech.MifareClassic mfc = tag == null ? null : android.nfc.tech.MifareClassic.get(tag);
                        r.sectorCount = mfc != null ? mfc.getSectorCount() : (sample.sector + 1);
                        r.blockCount = mfc != null ? mfc.getBlockCount() : r.sectorCount * 4;
                        r.dump = new byte[r.blockCount * 16];
                        lastResult = r;
                    }
                    KeyTester.Found f = new KeyTester.Found();
                    f.sector = sample.sector;
                    if (keyA) f.keyA = dr.keyA; else f.keyB = dr.keyB;
                    r.found.add(f);
                    if (tag != null) {
                        KeyTester.readSectorWithKey(tag, sample.sector,
                                NfcUid.fromHex(keyA ? dr.keyA : dr.keyB), keyA, r.dump);
                    }
                    saveProfile(r);
                    lastNestedMsg = "離線樣本 sector " + (sample.sector + 1) + " 找到金鑰（" + (keyA ? "A" : "B") + "）";
                    final KeyTester.Result fr = r;
                    ui.post(() -> {
                        showResult(fr);
                        txtProgress.setText(lastNestedMsg);
                    });
                    break;
                }
                if (!"NOT_FOUND".equals(dr.code)) break;
            }
            final DarksideAttack.Result fdr = dr;
            setBusy(false);
            ui.post(() -> {
                if (fdr != null && !fdr.ok) {
                    lastNestedMsg = fdr.message;
                    showResult(lastResult);
                    txtProgress.setText(fdr.message);
                } else if (fdr == null) {
                    txtProgress.setText("離線樣本：未執行");
                }
            });
        }).start();
    }

    // ── hardnested 樣本（方向 E 第三階段）───────────────

    /** 選 hardnested 樣本 → parse → 統計 → HardnestedCore.solve → 顯示 key／驗證／存 profile */
    private void runHardnestedSample(String text) {
        if (working) return;
        final HardnestedSample sample;
        try {
            sample = HardnestedSample.parse(text);
        } catch (Exception e) {
            txtResult.setText("hardnested 樣本格式錯誤：" + e.getMessage());
            return;
        }
        final HardnestedSample.Stats st = sample.stats();
        final String head = "hardnested 樣本：uid " + sample.uid + " · sector " + sample.sector
                + " · block " + sample.block + "\n"
                + "樣本 " + st.count + " 筆（不同 nt " + st.distinctNt + " 個）\n"
                + sample.summary() + "\n";
        if (st.count == 0) {
            txtResult.setText(head + "沒有樣本（至少需要 1 筆 auth=nt:ntEnc:par）");
            return;
        }
        cancel.set(false);
        setBusy(true);
        txtResult.setText(head + "分析中…");
        progress("hardnested：還原候選狀態…");
        final Tag tag = lastTag;
        new Thread(() -> {
            HardnestedCore.Result r = HardnestedCore.solve(sample, cancel,
                    m -> progress("hardnested：" + m));
            StringBuilder sb = new StringBuilder(head);
            sb.append("候選 ").append(r.recovered).append(" → parity 後 ").append(r.parityFiltered)
                    .append(" → 交集 key ").append(r.keys.size()).append(" 把\n");
            if (r.cancelled) {
                sb.append("已取消（已算 ").append(r.perSampleKeys.size()).append(" 筆樣本）");
                lastNestedMsg = "hardnested：已取消";
            } else if (r.keys.isEmpty()) {
                sb.append("找不到 key：樣本不足（建議 ≥ 2 筆、不同 nt）或資料不符（uid / 卡片不是這把 key）");
                lastNestedMsg = "hardnested：找不到 key";
            } else {
                for (String k : r.keys) sb.append("key：").append(k).append('\n');
                for (String k : r.keys) sb.append(applyHardnestedKey(sample, k, tag)).append('\n');
                lastNestedMsg = "hardnested：找到 " + r.keys.size() + " 把 key";
            }
            final String out = sb.toString();
            final boolean ok = !r.keys.isEmpty();
            final int nKeys = r.keys.size();
            setBusy(false);
            ui.post(() -> {
                txtResult.setText(out);
                txtProgress.setText(lastNestedMsg);
                if (ok) Toast.makeText(requireContext(), "hardnested 找到 " + nKeys + " 把 key", Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    /**
     * 把 hardnested 找到的 key 套進目前結果：有卡片就驗證（Key A → Key B）並讀該扇區進 dump，
     * 然後存 profile。回傳一行結果文字。
     */
    private String applyHardnestedKey(HardnestedSample sample, String keyHex, Tag tag) {
        KeyTester.Result r = lastResult;
        if (r == null || r.uid == null || !r.uid.equalsIgnoreCase(sample.uid)) {
            r = new KeyTester.Result();
            r.uid = sample.uid;
            r.isMifareClassic = true;
            android.nfc.tech.MifareClassic mfc = tag == null ? null : android.nfc.tech.MifareClassic.get(tag);
            r.sectorCount = mfc != null ? mfc.getSectorCount() : (sample.sector + 1);
            r.blockCount = mfc != null ? mfc.getBlockCount() : r.sectorCount * 4;
            r.dump = new byte[Math.max(1, r.blockCount) * 16];
            lastResult = r;
        }
        if (r.dump == null || r.dump.length < r.blockCount * 16) {
            r.dump = new byte[Math.max(1, r.blockCount) * 16];
        }

        boolean usedA = true;
        boolean verified = false;
        if (tag != null) {
            byte[] kb = NfcUid.fromHex(keyHex);
            verified = KeyTester.readSectorWithKey(tag, sample.sector, kb, true, r.dump);
            if (!verified) {
                usedA = false;
                verified = KeyTester.readSectorWithKey(tag, sample.sector, kb, false, r.dump);
            }
        }

        KeyTester.Found f = foundSector(r, sample.sector);
        if (f == null) {
            f = new KeyTester.Found();
            f.sector = sample.sector;
            r.found.add(f);
        }
        if (tag == null) {
            if (f.keyA == null) f.keyA = keyHex;     // 沒卡就只記金鑰
        } else if (verified) {
            if (usedA) f.keyA = keyHex; else f.keyB = keyHex;
        }
        saveProfile(r);
        final KeyTester.Result fr = r;
        ui.post(() -> showResult(fr));

        StringBuilder sb = new StringBuilder();
        if (tag == null) {
            sb.append("key ").append(keyHex).append("：沒有掃到卡片，只寫進金鑰庫（未驗證）");
        } else if (verified) {
            sb.append("key ").append(keyHex).append("：卡片驗證通過（Key ").append(usedA ? "A" : "B")
                    .append("），已讀 sector ").append(sample.sector).append(" 進 dump");
        } else {
            sb.append("key ").append(keyHex).append("：卡片驗證失敗（Key A / Key B 都不過，可能不是這張卡）");
        }
        if (!lastProfileMsg.isEmpty()) sb.append(" · ").append(lastProfileMsg);
        return sb.toString();
    }

    /** Darkside 攻擊：沒有已知金鑰時用（分批、可取消、有進度） */
    private void runDarkside(Tag tag) {        if (working) return;
        cancel.set(false);
        setBusy(true);
        KeyTester.Result r = lastResult;
        if (r == null) {
            r = new KeyTester.Result();
            r.uid = NfcUid.hex(tag.getId());
            android.nfc.tech.MifareClassic mfc = android.nfc.tech.MifareClassic.get(tag);
            if (mfc != null) {
                r.isMifareClassic = true;
                r.sectorCount = mfc.getSectorCount();
                r.blockCount = mfc.getBlockCount();
                r.dump = new byte[r.blockCount * 16];
            }
            lastResult = r;
        }
        final KeyTester.Result rr = r;
        progress("Darkside 攻擊啟動…");
        new Thread(() -> {
            boolean stop = false;
            for (int s = 0; s < rr.sectorCount && !stop; s++) {
                if (foundSector(rr, s) != null) continue;
                for (boolean keyA : new boolean[]{true, false}) {
                    if (cancel.get()) { stop = true; break; }
                    final int fs = s;
                    progress("Darkside：sector " + (fs + 1) + (keyA ? " (key A)" : " (key B)"));
                    DarksideAttack.Result dr = DarksideAttack.attack(tag, s, keyA, cancel,
                            msg -> progress("Darkside：" + msg));
                    if (dr.ok) {
                        KeyTester.Found f = new KeyTester.Found();
                        f.sector = s;
                        if (keyA) f.keyA = dr.keyA; else f.keyB = dr.keyB;
                        rr.found.add(f);
                        byte[] k = NfcUid.fromHex(keyA ? dr.keyA : dr.keyB);
                        KeyTester.readSectorWithKey(tag, s, k, keyA, rr.dump);
                        saveProfile(rr);
                        lastNestedMsg = "darkside sector " + (s + 1) + " 找到金鑰";
                        ui.post(() -> {
                            showResult(rr);
                            txtProgress.setText(lastNestedMsg);
                        });
                        break;
                    }
                    if (dr.cancelled || "RAW_UNSUPPORTED".equals(dr.code) || "NOT_VULNERABLE".equals(dr.code)) {
                        lastNestedMsg = dr.message;
                        stop = true;
                        break;
                    }
                }
            }
            setBusy(false);
            ui.post(() -> {
                showResult(rr);
                txtProgress.setText(lastNestedMsg.isEmpty() ? "Darkside 完成" : lastNestedMsg);
            });
        }).start();
    }

    private static int parseVerified(String msg) {
        try {
            int i = msg.indexOf("已驗證 ");
            if (i < 0) return 0;
            int j = msg.indexOf(' ', i + 4);
            return Integer.parseInt(msg.substring(i + 4, j));
        } catch (Exception e) {
            return 0;
        }
    }

    /** 掃到卡時把金鑰庫裡同 UID 的金鑰／dump 補進結果 */
    private void mergeProfile(KeyTester.Result r) {
        if (profileStore == null || r == null || r.uid == null || !r.isMifareClassic) return;
        try {
            CardProfile p = profileStore.load(r.uid);
            if (p == null) return;
            for (int s = 0; s < r.sectorCount; s++) {
                String a = s < p.keyA.length ? p.keyA[s] : null;
                String b = s < p.keyB.length ? p.keyB[s] : null;
                if (a == null && b == null) continue;
                KeyTester.Found f = foundSector(r, s);
                if (f == null) {
                    f = new KeyTester.Found();
                    f.sector = s;
                    r.found.add(f);
                }
                if (f.keyA == null && a != null) f.keyA = a;
                if (f.keyB == null && b != null) f.keyB = b;
            }
            if (p.dump != null && p.dump.length > 0 && r.dump != null) {
                int n = Math.min(p.dump.length, r.dump.length);
                for (int i = 0; i < n; i++) if (r.dump[i] == 0) r.dump[i] = p.dump[i];
            }
            lastProfileMsg = "已載入 profile：金鑰 " + p.keyCount() + " 把";
        } catch (Exception ignored) {}
    }

    /** 把目前結果寫回金鑰庫（新建或更新） */
    private void saveProfile(KeyTester.Result r) {
        if (profileStore == null || r == null || r.uid == null || !r.isMifareClassic) return;
        if (r.sectorCount <= 0) return;
        try {
            CardProfile p = profileStore.load(r.uid);
            if (p == null || p.sectorCount != r.sectorCount || p.blockCount != r.blockCount) {
                p = new CardProfile(r.uid, r.sectorCount, r.blockCount);
            }
            p.ensureSize();
            for (KeyTester.Found f : r.found) p.putKey(f.sector, f.keyA, f.keyB);
            if (r.dump != null) p.putDump(r.dump);
            if (profileStore.save(p)) {
                lastProfileMsg = "已存 profile（金鑰 " + p.keyCount() + " 把）";
            }
        } catch (Exception ignored) {}
    }

    private void showResult(KeyTester.Result r) {
        if (r == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("UID : ").append(r.uid).append('\n');
        if (!r.isMifareClassic) {
            sb.append("這張卡不是 MIFARE Classic，無法用金鑰字典測試。\n");
            txtResult.setText(sb.toString());
            return;
        }
        sb.append("扇區 : ").append(r.sectorCount).append(" / block ").append(r.blockCount).append('\n');
        sb.append("嘗試 : ").append(r.triedKeys).append(" 次 · ").append(r.elapsedMs).append(" ms\n");
        sb.append("找到 : ").append(r.found.size()).append(" / ").append(r.sectorCount).append(" 扇區\n\n");
        for (KeyTester.Found f : r.found) {
            sb.append("S").append(String.format("%02d", f.sector)).append("  ");
            if (f.keyA != null) sb.append("A=").append(f.keyA).append(' ');
            if (f.keyB != null) sb.append("B=").append(f.keyB);
            sb.append('\n');
        }
        if (r.found.isEmpty()) sb.append("（字典沒中；可載入自訂 .keys 或改用 nested attack）\n");
        if (!lastProfileMsg.isEmpty()) sb.append("\n").append(lastProfileMsg).append('\n');
        if (!lastNestedMsg.isEmpty()) sb.append("\nNested attack：").append(lastNestedMsg).append('\n');
        txtResult.setText(sb.toString());
    }

    private void exportDump() {
        CardProfile p = (profileStore != null && lastResult != null && lastResult.uid != null)
                ? profileStore.load(lastResult.uid) : null;
        byte[] dump = (p != null && p.dump != null && p.dump.length > 0) ? p.dump
                : (lastResult != null ? lastResult.dump : null);
        String uid = (p != null && p.uid != null && !p.uid.isEmpty()) ? p.uid
                : (lastResult != null ? lastResult.uid : "card");
        if (dump == null || dump.length == 0) {
            Toast.makeText(requireContext(), "先測一張卡", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File f = DumpWriter.writeDump(requireContext(), uid, dump);
            Toast.makeText(requireContext(), "已寫出 " + f.getName(), Toast.LENGTH_SHORT).show();
            DumpWriter.share(requireContext(), f, "application/octet-stream");
        } catch (Exception e) {
            Toast.makeText(requireContext(), "匯出失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void exportKeys() {
        CardProfile p = (profileStore != null && lastResult != null && lastResult.uid != null)
                ? profileStore.load(lastResult.uid) : null;
        List<String> out = new ArrayList<>();
        if (p != null) out.addAll(p.allKeys());
        if (out.isEmpty() && lastResult != null) {
            for (KeyTester.Found f : lastResult.found) {
                if (f.keyA != null) out.add(f.keyA);
                if (f.keyB != null) out.add(f.keyB);
            }
        }
        if (out.isEmpty()) {
            Toast.makeText(requireContext(), "先測一張卡", Toast.LENGTH_SHORT).show();
            return;
        }
        String uid = (p != null && p.uid != null && !p.uid.isEmpty()) ? p.uid
                : (lastResult != null ? lastResult.uid : "card");
        try {
            File f = DumpWriter.writeKeys(requireContext(), uid, out);
            Toast.makeText(requireContext(), "已寫出 " + f.getName(), Toast.LENGTH_SHORT).show();
            DumpWriter.share(requireContext(), f, "text/plain");
        } catch (Exception e) {
            Toast.makeText(requireContext(), "匯出失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
