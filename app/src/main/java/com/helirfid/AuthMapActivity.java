package com.helirfid;

import android.nfc.NfcAdapter;
import android.nfc.NfcManager;
import android.nfc.Tag;
import android.nfc.tech.MifareClassic;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 驗證地圖：用 KeyTester（內建＋常見金鑰字典）掃描卡片，逐扇區顯示 Key A / Key B 是否找到。
 * 背景執行緒 + 進度條 + 取消鈕。
 */
public class AuthMapActivity extends AppCompatActivity {

    TextView txtResult;
    Button btnScan, btnClear, btnCancel;
    ProgressBar pb;
    private final AtomicBoolean cancel = new AtomicBoolean(false);
    private volatile boolean working = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth_map);

        txtResult = findViewById(R.id.txtAuthMapResult);
        btnScan = findViewById(R.id.btnAuthMapScan);
        btnClear = findViewById(R.id.btnAuthMapClear);
        btnCancel = findViewById(R.id.btnAuthMapCancel);
        pb = findViewById(R.id.pbAuthMap);

        btnClear.setOnClickListener(v -> txtResult.setText(""));
        btnScan.setOnClickListener(v -> txtResult.setText("請將 MIFARE Classic 卡片靠近手機…"));
        btnCancel.setOnClickListener(v -> {
            cancel.set(true);
            txtResult.setText("取消中…");
        });
    }

    private void setBusy(boolean busy) {
        working = busy;
        pb.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnCancel.setVisibility(busy ? View.VISIBLE : View.GONE);
        btnScan.setEnabled(!busy);
        btnClear.setEnabled(!busy);
        if (!busy) pb.setProgress(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        NfcManager nfcManager = (NfcManager) getSystemService(NFC_SERVICE);
        NfcAdapter nfcAdapter = nfcManager.getDefaultAdapter();
        if (nfcAdapter != null) {
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 0,
                    new android.content.Intent(this, getClass())
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    android.app.PendingIntent.FLAG_MUTABLE);
            nfcAdapter.enableForegroundDispatch(this, pi, null, null);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        NfcManager nfcManager = (NfcManager) getSystemService(NFC_SERVICE);
        NfcAdapter nfcAdapter = nfcManager.getDefaultAdapter();
        if (nfcAdapter != null) nfcAdapter.disableForegroundDispatch(this);
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        if (NfcAdapter.ACTION_TAG_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_TECH_DISCOVERED.equals(intent.getAction())
                || NfcAdapter.ACTION_NDEF_DISCOVERED.equals(intent.getAction())) {
            Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
            if (tag != null) scanAuth(tag);
        }
    }

    /** 用新版 KeyTester 掃描（內建＋常見金鑰字典），逐扇區顯示 Key A / B */
    private void scanAuth(final Tag tag) {
        if (working) return;
        if (MifareClassic.get(tag) == null) {
            txtResult.setText("此卡片不是 MIFARE Classic");
            return;
        }
        final List<String> dict = new java.util.ArrayList<>(KeyManager.loadKnownKeys(this));
        dict.addAll(KeyDictionary.builtin());
        cancel.set(false);
        setBusy(true);
        txtResult.setText("掃描中…（字典 " + dict.size() + " 把）");
        new Thread(() -> {
            final KeyTester.Result r = KeyTester.test(tag, dict, msg -> runOnUiThread(() -> {
                txtResult.setText("掃描中：" + msg);
                int slash = msg.indexOf('/');
                if (slash > 0) {
                    try {
                        int cur = Integer.parseInt(msg.substring(msg.indexOf("sector ") + 7, slash));
                        int total = Integer.parseInt(msg.substring(slash + 1, msg.indexOf(' ', slash + 1)));
                        if (total > 0) pb.setProgress(cur * 100 / total);
                    } catch (Exception ignored) {}
                }
            }), cancel);
            runOnUiThread(() -> {
                setBusy(false);
                if (r.cancelled) {
                    txtResult.setText("已取消（已驗證 " + r.found.size() + " 個扇區，已試 " + r.triedKeys + " 把金鑰）\n\n"
                            + buildMap(r));
                } else {
                    txtResult.setText(buildMap(r));
                }
            });
        }).start();
    }

    private static String buildMap(KeyTester.Result r) {
        StringBuilder sb = new StringBuilder();
        sb.append("驗證地圖 · UID ").append(r.uid).append("\n");
        sb.append("扇區 ").append(r.sectorCount).append(" · block ").append(r.blockCount)
                .append(" · 找到 ").append(r.found.size()).append("/").append(r.sectorCount).append("\n");
        sb.append("（內建＋常見金鑰字典 · 試 ")
                .append(r.triedKeys).append(" 次 · ").append(r.elapsedMs).append(" ms）\n\n");

        String[] keyA = new String[r.sectorCount];
        String[] keyB = new String[r.sectorCount];
        for (KeyTester.Found f : r.found) {
            if (f.sector >= 0 && f.sector < r.sectorCount) {
                keyA[f.sector] = f.keyA;
                keyB[f.sector] = f.keyB;
            }
        }
        for (int s = 0; s < r.sectorCount; s++) {
            boolean ok = keyA[s] != null || keyB[s] != null;
            sb.append(String.format(Locale.US, "S%02d  %s  ", s, ok ? "✓" : "✗"));
            sb.append("A=").append(keyA[s] != null ? keyA[s] : "--------");
            sb.append("  B=").append(keyB[s] != null ? keyB[s] : "--------");
            if (!ok) sb.append("  （未找到）");
            sb.append('\n');
        }
        return sb.toString();
    }
}
