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
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class DumpEditorActivity extends BaseNfcActivity {

    private static final int REQUEST_IMPORT_DUMP = 300;

    ListView listBlocks;
    Button btnSave, btnImport, btnClear;
    TextView txtDumpInfo;

    // ── 寫回卡片（方向 M，共用 WriteBackFlow）────────────
    Button btnWriteBackDump, btnWriteCancelDump;
    ProgressBar pbWriteDump;
    TextView txtDumpWriteStatus;
    private final AtomicBoolean dumpWriteCancel = new AtomicBoolean(false);
    private volatile boolean writing = false;
    private boolean waitingWriteTag = false;
    private ProfileStore profileStore;
    private WriteBackFlow writeController;

    // ── 金鑰庫載入／存回（方向 R）────────────────────────
    Button btnLoadProfileDump, btnSaveToProfile;
    String loadedProfileUid = null;

    BlockAdapter adapter;
    ArrayList<byte[]> blocks = new ArrayList<>();
    String currentFilePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dump_editor);

        listBlocks = findViewById(R.id.listDumpBlocks);
        btnSave = findViewById(R.id.btnSaveEditedDump);
        btnImport = findViewById(R.id.btnImportDump);
        btnClear = findViewById(R.id.btnClearDump);
        txtDumpInfo = findViewById(R.id.txtDumpInfo);
        btnWriteBackDump = findViewById(R.id.btnWriteBackDump);
        btnWriteCancelDump = findViewById(R.id.btnWriteCancelDump);
        pbWriteDump = findViewById(R.id.pbWriteDump);
        txtDumpWriteStatus = findViewById(R.id.txtDumpWriteStatus);
        btnLoadProfileDump = findViewById(R.id.btnLoadProfileDump);
        btnSaveToProfile = findViewById(R.id.btnSaveToProfile);

        profileStore = ProfileStore.forContext(this);
        writeController = new WriteBackFlow(new WriteBackFlow.Listener() {
            @Override public android.app.Activity activity() { return DumpEditorActivity.this; }
            @Override public ProfileStore profileStore() { return profileStore; }
            @Override public AtomicBoolean cancelFlag() { return dumpWriteCancel; }
            @Override public void runOnUi(Runnable r) { runOnUiThread(r); }
            @Override public void setWriting(boolean busy) { DumpEditorActivity.this.setWriting(busy); }
            @Override public void progress(String msg, int percent) { dumpWriteProgress(msg, percent); }
            @Override public void status(String msg) { txtDumpWriteStatus.setText(msg); }
            @Override public void toast(String msg, boolean longToast) {
                Toast.makeText(DumpEditorActivity.this, msg,
                        longToast ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
            }
        });

        adapter = new BlockAdapter();
        listBlocks.setAdapter(adapter);

        byte[] dumpData = DumpStore.getDumpData();
        if (dumpData != null) {
            loadDump(dumpData);
        }

        btnImport.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/octet-stream", "text/plain"});
            startActivityForResult(intent, REQUEST_IMPORT_DUMP);
        });

        btnSave.setOnClickListener(v -> {
            if (blocks.isEmpty()) {
                Toast.makeText(this, "沒有資料可儲存", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                File dir = new File(getExternalFilesDir(null), "Dumps");
                dir.mkdirs();
                File file = new File(dir, "edited_dump_" + System.currentTimeMillis() + ".bin");
                FileOutputStream fos = new FileOutputStream(file);
                for (byte[] blk : blocks) fos.write(blk);
                fos.close();
                currentFilePath = file.getAbsolutePath();
                txtDumpInfo.setText("已儲存: " + file.getName() + " (" + (blocks.size() * 16) + " bytes)");
                Toast.makeText(this, "儲存成功", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "儲存失敗: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        btnClear.setOnClickListener(v -> {
            blocks.clear();
            adapter.notifyDataSetChanged();
            txtDumpInfo.setText("已清除");
            DumpStore.clearDump();
            loadedProfileUid = null;
        });

        btnLoadProfileDump.setOnClickListener(v -> {
            if (writing || waitingWriteTag) return;
            showLoadProfileDialog();
        });
        btnSaveToProfile.setOnClickListener(v -> {
            if (writing || waitingWriteTag) return;
            saveBackToProfile();
        });

        btnWriteBackDump.setOnClickListener(v -> beginWriteBackDump());
        btnWriteCancelDump.setOnClickListener(v -> {
            if (waitingWriteTag) {
                endWaitingUi();
                txtDumpWriteStatus.setText("已取消等待貼卡");
                return;
            }
            if (!writing) return;
            dumpWriteCancel.set(true);
            btnWriteCancelDump.setText("取消中…");
            btnWriteCancelDump.setEnabled(false);
        });
    }

    // ── 金鑰庫載入／存回（方向 R）────────────────────────

    /** 「從金鑰庫載入」：列出 dump >= 16 bytes 的 profile，點選載入編輯區並記住 UID */
    private void showLoadProfileDialog() {
        List<CardProfile> all = profileStore == null ? new ArrayList<>() : profileStore.list();
        final List<CardProfile> profiles = ProfileStore.profilesWithDump(all);
        if (profiles.isEmpty()) {
            Toast.makeText(this, "金鑰庫沒有 dump（先做字典測試或 Memory Dump）", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] labels = new String[profiles.size()];
        for (int i = 0; i < profiles.size(); i++) {
            labels[i] = ProfileStore.formatDumpProfileLabel(profiles.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle("從金鑰庫載入 dump")
                .setItems(labels, (d, which) -> {
                    CardProfile p = profiles.get(which);
                    loadDump(p.dump);
                    loadedProfileUid = p.uid;
                    txtDumpInfo.setText("已從金鑰庫載入 " + p.uid + "（" + blocks.size() + " blocks）");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 「存回金鑰庫」：把目前編輯中的 dump 寫回 loadedProfileUid 的 profile 並存檔 */
    private void saveBackToProfile() {
        if (loadedProfileUid == null) {
            Toast.makeText(this, "先用『從金鑰庫載入』選一張卡", Toast.LENGTH_SHORT).show();
            return;
        }
        if (blocks.isEmpty()) {
            Toast.makeText(this, "沒有 dump 可存回", Toast.LENGTH_SHORT).show();
            return;
        }
        CardProfile p = profileStore == null ? null : profileStore.load(loadedProfileUid);
        if (p == null) {
            Toast.makeText(this, "金鑰庫找不到 " + loadedProfileUid, Toast.LENGTH_SHORT).show();
            return;
        }
        p.putDump(dumpBytes());
        p.updatedAt = System.currentTimeMillis();
        if (profileStore.save(p)) {
            String msg = "已存回金鑰庫（" + p.uid + "，" + blocks.size() + " blocks）";
            txtDumpInfo.setText(msg);
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "存回金鑰庫失敗", Toast.LENGTH_SHORT).show();
        }
    }

    // ── 寫回卡片（方向 M：DumpEditorActivity → 共用 WriteBackFlow）──────

    /** 寫回按鈕：檢查 dump 大小（只支援 1K/4K）→ 等待貼卡（顯示取消鈕、停用按鈕） */
    private void beginWriteBackDump() {
        if (writing || waitingWriteTag) return;
        if (blocks.isEmpty()) {
            Toast.makeText(this, "沒有 dump 可寫", Toast.LENGTH_SHORT).show();
            return;
        }
        int sectors = WriteBackFlow.sectorsForBlocks(blocks.size());
        if (sectors < 0) {
            Toast.makeText(this, "只支援 1K（64 blocks）或 4K（256 blocks）的 dump（目前 "
                    + blocks.size() + " blocks）", Toast.LENGTH_LONG).show();
            return;
        }
        waitingWriteTag = true;
        dumpWriteCancel.set(false);
        btnWriteBackDump.setEnabled(false);
        btnImport.setEnabled(false);
        btnSave.setEnabled(false);
        btnClear.setEnabled(false);
        btnLoadProfileDump.setEnabled(false);
        btnSaveToProfile.setEnabled(false);
        btnWriteCancelDump.setText("取消");
        btnWriteCancelDump.setEnabled(true);
        btnWriteCancelDump.setVisibility(View.VISIBLE);
        txtDumpWriteStatus.setText("請把要寫入的 MIFARE Classic 卡片靠近手機…");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_TECH_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_NDEF_DISCOVERED.equals(intent.getAction())) {
            Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
            if (tag == null) return;
            if (waitingWriteTag) {
                waitingWriteTag = false;
                handleWriteTag(tag);
            }
        }
    }

    /** 等待中貼到卡：取 UID → 金鑰庫找 keyA/keyB → 用目前編輯中的 dump 進入共用寫回流程 */
    private void handleWriteTag(final Tag tag) {
        final String uid = NfcUid.hex(tag.getId());
        final int sectors = WriteBackFlow.sectorsForBlocks(blocks.size());
        final int blockCount = blocks.size();
        CardProfile p = profileStore == null ? null : profileStore.load(uid);
        String[] ka = new String[Math.max(sectors, 0)];
        String[] kb = new String[Math.max(sectors, 0)];
        int keyCount = 0;
        if (p != null && sectors > 0) {
            for (int s = 0; s < sectors; s++) {
                if (p.keyA != null && s < p.keyA.length) ka[s] = p.keyA[s];
                if (p.keyB != null && s < p.keyB.length) kb[s] = p.keyB[s];
                if (ka[s] != null && !ka[s].isEmpty()) keyCount++;
                if (kb[s] != null && !kb[s].isEmpty()) keyCount++;
            }
        }
        if (p == null || keyCount == 0 || sectors < 0) {
            endWaitingUi();
            txtDumpWriteStatus.setText("金鑰庫沒有這張卡的金鑰（先到金鑰管理做字典測試）");
            return;
        }
        byte[] dump = dumpBytes();
        // 沒有可寫 block 時 WriteBackFlow.start 會 Toast「沒有可寫的 block（缺金鑰）」並回 false
        if (!writeController.start(tag, uid, dump, sectors, blockCount, ka, kb)) {
            endWaitingUi();
            txtDumpWriteStatus.setText("沒有可寫的 block（缺金鑰）");
        }
    }

    /** 取消等待貼卡／提前結束：收起取消鈕、恢復按鈕 */
    private void endWaitingUi() {
        waitingWriteTag = false;
        btnWriteCancelDump.setVisibility(View.GONE);
        btnWriteCancelDump.setText("取消");
        btnWriteCancelDump.setEnabled(true);
        if (!writing) {
            btnWriteBackDump.setEnabled(true);
            btnImport.setEnabled(true);
            btnSave.setEnabled(true);
            btnClear.setEnabled(true);
            btnLoadProfileDump.setEnabled(true);
            btnSaveToProfile.setEnabled(true);
        }
    }

    /** 寫入／備份／還原中：進度條＋取消鈕可見、按鈕停用；結束（成功／失敗／取消／例外）一律收尾恢復 */
    private void setWriting(boolean busy) {
        writing = busy;
        runOnUiThread(() -> {
            pbWriteDump.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnWriteCancelDump.setVisibility(busy ? View.VISIBLE : View.GONE);
            btnWriteCancelDump.setText("取消");
            btnWriteCancelDump.setEnabled(true);
            btnWriteBackDump.setEnabled(!busy && !waitingWriteTag);
            btnImport.setEnabled(!busy);
            btnSave.setEnabled(!busy);
            btnClear.setEnabled(!busy);
            btnLoadProfileDump.setEnabled(!busy);
            btnSaveToProfile.setEnabled(!busy);
            if (!busy) pbWriteDump.setProgress(0);
        });
    }

    private void dumpWriteProgress(String msg, int percent) {
        runOnUiThread(() -> {
            txtDumpWriteStatus.setText(msg);
            if (percent >= 0 && percent <= 100) pbWriteDump.setProgress(percent);
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_DUMP && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            importDumpFile(uri);
        }
    }

    private void importDumpFile(Uri uri) {
        try {
            String fileName = uri.getLastPathSegment();
            if (fileName == null) fileName = "";
            boolean isEml = fileName.toLowerCase().endsWith(".eml");

            byte[] fileBytes;
            try (java.io.InputStream is = getContentResolver().openInputStream(uri)) {
                java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
                fileBytes = baos.toByteArray();
            }

            if (isEml) {
                String content = new String(fileBytes, java.nio.charset.StandardCharsets.UTF_8);
                ArrayList<Byte> allBytes = new ArrayList<>();
                String[] lines = content.split("\n");
                for (String line : lines) {
                    line = line.trim();
                    if (line.startsWith("+") || line.isEmpty()) continue;
                    String[] parts = line.split(":\\s+");
                    if (parts.length == 2) {
                        String hex = parts[1].replace(" ", "");
                        for (int i = 0; i < hex.length(); i += 2) {
                            allBytes.add((byte) ((Character.digit(hex.charAt(i), 16) << 4)
                                    + Character.digit(hex.charAt(i + 1), 16)));
                        }
                    }
                }
                byte[] data = new byte[allBytes.size()];
                for (int i = 0; i < allBytes.size(); i++) data[i] = allBytes.get(i);
                loadDump(data);
            } else {
                loadDump(fileBytes);
            }
            // 匯入外部 dump 後不再與原本的金鑰庫 profile 綁定，避免誤存回別張卡
            loadedProfileUid = null;
            Toast.makeText(this, "已匯入: " + fileName + " (" + (blocks.size() * 16) + " bytes)", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "匯入失敗: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadDump(byte[] data) {
        blocks.clear();
        int blockCount = data.length / 16;
        for (int i = 0; i < blockCount; i++) {
            byte[] block = new byte[16];
            System.arraycopy(data, i * 16, block, 0, 16);
            blocks.add(block);
        }
        adapter.notifyDataSetChanged();
        txtDumpInfo.setText("已載入 " + blockCount + " 區塊 (" + data.length + " bytes)");
        DumpStore.setDumpData(data);
    }

    private class BlockAdapter extends BaseAdapter {
        @Override
        public int getCount() { return blocks.size(); }

        @Override
        public Object getItem(int pos) { return blocks.get(pos); }

        @Override
        public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            if (convert == null)
                convert = getLayoutInflater().inflate(R.layout.dump_editor_item, parent, false);

            TextView txtBlockNum = convert.findViewById(R.id.txtEditorBlockNum);
            TextView txtBlockHex = convert.findViewById(R.id.txtEditorBlockHex);
            TextView txtBlockAscii = convert.findViewById(R.id.txtEditorBlockAscii);
            TextView txtBlockDetail = convert.findViewById(R.id.txtEditorBlockDetail);

            byte[] blk = blocks.get(pos);
            txtBlockNum.setText(String.format("[%03d]", pos));

            byte[] dump = dumpBytes();
            txtBlockHex.setText(DumpView.blockHex(dump, pos));
            txtBlockAscii.setText(DumpView.blockAscii(dump, pos));

            // 詳細解碼（DumpView）：value block / trailer / 權限
            String detail = buildDetail(dump, pos);
            if (detail == null || detail.isEmpty()) {
                txtBlockDetail.setVisibility(View.GONE);
            } else {
                txtBlockDetail.setVisibility(View.VISIBLE);
                txtBlockDetail.setText(detail);
            }

            int sector = blockToSector(pos);
            boolean isTrailer = sector >= 0 && pos == DumpView.sectorTrailerBlock(sector);
            if (isTrailer) {
                convert.setBackgroundColor(0x20FFAA00);
            } else {
                convert.setBackgroundColor(0x00000000);
            }

            convert.setOnClickListener(v -> showEditDialog(pos));
            return convert;
        }
    }

    /** 把目前 blocks 拼成完整 dump（給 DumpView 解碼用） */
    private byte[] dumpBytes() {
        byte[] dump = new byte[blocks.size() * 16];
        for (int i = 0; i < blocks.size(); i++) {
            System.arraycopy(blocks.get(i), 0, dump, i * 16, 16);
        }
        return dump;
    }

    /** block 編號 → 扇區（1K：block/4；4K 的 block 128+：32 + (block-128)/16）；超出範圍回 -1 */
    static int blockToSector(int block) {
        if (block < 0) return -1;
        if (block < 128) return block / 4;
        return 32 + (block - 128) / 16;
    }

    /** 用 DumpView 產生該 block 的詳細文字（value block / trailer key 與 access bits / 權限） */
    private String buildDetail(byte[] dump, int pos) {
        if (dump == null || pos * 16 + 16 > dump.length) return "";
        int sector = blockToSector(pos);
        if (sector < 0) return "";
        StringBuilder sb = new StringBuilder();
        if (pos == DumpView.sectorTrailerBlock(sector)) {
            DumpView.Trailer t = DumpView.decodeTrailer(dump, sector);
            sb.append("Key A ").append(t.keyA)
                    .append("  GPB ").append(String.format("%02X", t.gpb))
                    .append("  Key B ").append(t.keyB).append('\n');
            sb.append("Access ").append(t.accessHex)
                    .append(t.bitsValid ? "" : "（補數不一致！）").append('\n');
            sb.append("trailer 權限：").append(t.trailerPerm);
            // 本扇區各資料 block 的 C1C2C3 與權限
            int n = DumpView.sectorBlockCount(sector);
            for (int i = 0; i < n - 1; i++) {
                DumpView.Access a = t.access[i];
                sb.append("\n  B").append(String.format("%02d", DumpView.sectorFirstBlock(sector) + i))
                        .append(" C1C2C3=").append(a.c1).append(a.c2).append(a.c3)
                        .append(a.valid ? "" : "（補數不一致）")
                        .append("  ").append(t.dataPerm[i]);
            }
        } else if (DumpView.looksLikeValueBlock(dump, pos)) {
            DumpView.ValueBlock v = DumpView.decodeValueBlock(
                    java.util.Arrays.copyOfRange(dump, pos * 16, pos * 16 + 16));
            sb.append("value block：value=").append(v.value)
                    .append(" addr=").append(v.addr)
                    .append(v.valid ? "" : "（補數／格式不一致！）");
        } else {
            // 一般資料 block：顯示該扇區的 C1C2C3 與權限
            DumpView.Trailer t = DumpView.decodeTrailer(dump, sector);
            int n = DumpView.sectorBlockCount(sector);
            int idx = pos - DumpView.sectorFirstBlock(sector);
            if (idx >= 0 && idx < n - 1 && t.access != null && idx < t.access.length) {
                DumpView.Access a = t.access[idx];
                sb.append("C1C2C3=").append(a.c1).append(a.c2).append(a.c3)
                        .append(a.valid ? "" : "（補數不一致）")
                        .append("  ").append(t.dataPerm[idx]);
            }
        }
        return sb.toString();
    }

    private void showEditDialog(int pos) {
        byte[] blk = blocks.get(pos);
        StringBuilder sb = new StringBuilder();
        for (byte b : blk) sb.append(String.format("%02X ", b));

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(47)});
        input.setText(sb.toString().trim());
        input.setSelection(input.getText().length());
        input.setSingleLine(true);
        input.setTypeface(android.graphics.Typeface.MONOSPACE);

        int sector = blockToSector(pos);
        String title = "編輯區塊 " + pos + (sector >= 0 ? "（S" + sector + "）" : "");
        String msg = "輸入 16 bytes hex (空格分隔)";
        if (sector >= 0 && pos == DumpView.sectorTrailerBlock(sector)) {
            msg = "這是 sector trailer（keyA / access bits / keyB）\n" + msg;
        } else if (DumpView.looksLikeValueBlock(dumpBytes(), pos)) {
            msg = "這是 value block\n" + msg;
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setView(input)
                .setPositiveButton("確定", (DialogInterface dialog, int which) -> {
                    String hex = input.getText().toString().trim().replace(" ", "");
                    if (!hex.matches("[0-9A-Fa-f]{32}")) {
                        Toast.makeText(this, "需要 32 個 hex 字元（0-9 A-F）", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    byte[] newBlk = new byte[16];
                    for (int i = 0; i < 16; i++)
                        newBlk[i] = (byte) ((Character.digit(hex.charAt(i * 2), 16) << 4)
                                + Character.digit(hex.charAt(i * 2 + 1), 16));
                    blocks.set(pos, newBlk);
                    // 同步回 DumpStore（儲存時才寫檔）
                    DumpStore.setDumpData(dumpBytes());
                    adapter.notifyDataSetChanged();
                    Toast.makeText(this, "已更新區塊 " + pos, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
