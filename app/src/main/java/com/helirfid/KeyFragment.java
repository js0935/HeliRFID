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

/** 模組 2：金鑰（字典測試 → 讀出扇區 → 匯出 .mfd / .keys） */
public class KeyFragment extends Fragment {

    private static final int REQ_PICK = 1001;

    private TextView txtResult;
    private Button btnTest;
    private NfcAdapter nfcAdapter;
    private boolean scanning = false;

    private final List<String> keys = new ArrayList<>();
    private KeyTester.Result lastResult;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_key, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        txtResult = v.findViewById(R.id.txtKeyResult);
        btnTest = v.findViewById(R.id.btnKeyTest);
        nfcAdapter = NfcAdapter.getDefaultAdapter(requireContext());

        keys.clear();
        keys.addAll(KeyDictionary.builtin());
        txtResult.setText("字典：" + keys.size() + " 把金鑰\n" + getString(R.string.key_hint));

        btnTest.setOnClickListener(x -> {
            scanning = !scanning;
            btnTest.setText(scanning ? R.string.key_stop : R.string.key_test);
            if (scanning) startScan(); else stopScan();
        });

        v.findViewById(R.id.btnKeyLoad).setOnClickListener(x -> pickFile());
        v.findViewById(R.id.btnKeyExport).setOnClickListener(x -> exportDump());
        v.findViewById(R.id.btnKeyExportKeys).setOnClickListener(x -> exportKeys());
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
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

    private void onTag(Tag tag) {
        lastNestedMsg = "";
        ui.post(() -> txtResult.setText("測試中…（" + keys.size() + " 把金鑰）"));
        new Thread(() -> {
            KeyTester.Result r = KeyTester.test(tag, new ArrayList<>(keys),
                    msg -> ui.post(() -> txtResult.setText("測試中… " + msg)));
            if (r.isMifareClassic && !r.found.isEmpty() && r.found.size() < r.sectorCount) {
                try { runNested(tag, r); } catch (Exception ignored) {}
            }
            lastResult = r;
            ui.post(() -> showResult(r));
        }).start();
    }

    private String lastNestedMsg = "";

    private static KeyTester.Found foundSector(KeyTester.Result r, int s) {
        for (KeyTester.Found f : r.found) if (f.sector == s) return f;
        return null;
    }

    /** 字典沒全中 → 用已知金鑰對剩下的扇區跑 nested attack */
    private void runNested(Tag tag, KeyTester.Result r) {
        KeyTester.Found ex = r.found.get(0);
        byte[] exKey = NfcUid.fromHex(ex.keyA != null ? ex.keyA : ex.keyB);
        boolean exA = ex.keyA != null;
        boolean stop = false;
        for (int s = 0; s < r.sectorCount && !stop; s++) {
            if (foundSector(r, s) != null) continue;
            for (boolean targetA : new boolean[]{true, false}) {
                final int fs = s;
                ui.post(() -> txtResult.setText("Nested attack：sector " + (fs + 1) + " …"));
                NestedAttack.Result nr = NestedAttack.attack(tag, ex.sector, exKey, exA, s, targetA,
                        msg -> ui.post(() -> txtResult.setText("Nested：" + msg)));
                if (nr.ok) {
                    KeyTester.Found f = new KeyTester.Found();
                    f.sector = s;
                    if (targetA) f.keyA = nr.keyA; else f.keyB = nr.keyB;
                    r.found.add(f);
                    byte[] k = NfcUid.fromHex(targetA ? nr.keyA : nr.keyB);
                    KeyTester.readSectorWithKey(tag, s, k, targetA, r.dump);
                    break;
                }
                if ("RAW_UNSUPPORTED".equals(nr.code) || "NOT_VULNERABLE".equals(nr.code)) {
                    lastNestedMsg = nr.message;
                    stop = true;
                    break;
                }
            }
        }
    }

    private void showResult(KeyTester.Result r) {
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
        if (!lastNestedMsg.isEmpty()) sb.append("\nNested attack：").append(lastNestedMsg).append('\n');
        txtResult.setText(sb.toString());
    }

    private void exportDump() {
        if (lastResult == null || lastResult.dump == null) {
            Toast.makeText(requireContext(), "先測一張卡", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File f = DumpWriter.writeDump(requireContext(), lastResult.uid, lastResult.dump);
            Toast.makeText(requireContext(), "已寫出 " + f.getName(), Toast.LENGTH_SHORT).show();
            DumpWriter.share(requireContext(), f, "application/octet-stream");
        } catch (Exception e) {
            Toast.makeText(requireContext(), "匯出失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void exportKeys() {
        if (lastResult == null) {
            Toast.makeText(requireContext(), "先測一張卡", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> out = new ArrayList<>();
        for (KeyTester.Found f : lastResult.found) {
            if (f.keyA != null) out.add(f.keyA);
            if (f.keyB != null) out.add(f.keyB);
        }
        try {
            File f = DumpWriter.writeKeys(requireContext(), lastResult.uid, out);
            Toast.makeText(requireContext(), "已寫出 " + f.getName(), Toast.LENGTH_SHORT).show();
            DumpWriter.share(requireContext(), f, "text/plain");
        } catch (Exception e) {
            Toast.makeText(requireContext(), "匯出失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
