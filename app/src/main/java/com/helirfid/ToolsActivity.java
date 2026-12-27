/*
 * HeliRFID - 智慧門禁管理系統
 * 禾秝軟體開發團隊 / 代碼：洪俊士 / 版本：4.3.1
 */
package com.helirfid;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * 工具箱（第一層）：上方保留 4 個內建快速工具（Access Conditions / Value Block / BCC / Hex+ASCII），
 * 下方為 8 個分類按鈕（ToolCatalog），點進去由 ToolsCategoryActivity 列出該分類的原有工具。
 */
public class ToolsActivity extends AppCompatActivity {

    private NfcAdapter nfcAdapter;
    private PendingIntent pendingIntent;
    private IntentFilter[] nfcFilters;
    private Tag pendingTag;

    EditText editAccessBytes, editValueBlock, editEncodeValue, editEncodeAddr, editBccUid, editHexAscii;
    TextView txtAccessResult, txtValueResult, txtBccResult, txtHexAsciiResult;
    Button btnDecodeAccess, btnDecodeValue, btnEncodeValue, btnCalcBcc, btnShowHexAscii;
    LinearLayout categoryContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tools);

        editAccessBytes = findViewById(R.id.editAccessBytes);
        editValueBlock = findViewById(R.id.editValueBlock);
        editEncodeValue = findViewById(R.id.editEncodeValue);
        editEncodeAddr = findViewById(R.id.editEncodeAddr);
        editBccUid = findViewById(R.id.editBccUid);
        editHexAscii = findViewById(R.id.editHexAscii);

        txtAccessResult = findViewById(R.id.txtAccessResult);
        txtValueResult = findViewById(R.id.txtValueResult);
        txtBccResult = findViewById(R.id.txtBccResult);
        txtHexAsciiResult = findViewById(R.id.txtHexAsciiResult);

        btnDecodeAccess = findViewById(R.id.btnDecodeAccess);
        btnDecodeValue = findViewById(R.id.btnDecodeValue);
        btnEncodeValue = findViewById(R.id.btnEncodeValue);
        btnCalcBcc = findViewById(R.id.btnCalcBcc);
        btnShowHexAscii = findViewById(R.id.btnShowHexAscii);
        categoryContainer = findViewById(R.id.toolsCategoryContainer);

        btnDecodeAccess.setOnClickListener(v -> {
            String input = editAccessBytes.getText().toString().trim().replace(" ", "");
            if (input.length() < 12) {
                txtAccessResult.setText("請輸入至少 6 bytes (12 hex 字元)");
                return;
            }
            try {
                byte[] data = hexToBytes(input);
                txtAccessResult.setText(MifareUtils.decodeAccessConditions(data));
            } catch (Exception e) {
                txtAccessResult.setText("解碼失敗: " + e.getMessage());
            }
        });

        btnDecodeValue.setOnClickListener(v -> {
            String input = editValueBlock.getText().toString().trim().replace(" ", "");
            if (input.length() != 32) {
                txtValueResult.setText("請輸入 16 bytes (32 hex 字元)");
                return;
            }
            try {
                byte[] data = hexToBytes(input);
                txtValueResult.setText(MifareUtils.decodeValueBlock(data));
            } catch (Exception e) {
                txtValueResult.setText("解碼失敗: " + e.getMessage());
            }
        });

        btnEncodeValue.setOnClickListener(v -> {
            String valStr = editEncodeValue.getText().toString().trim();
            String addrStr = editEncodeAddr.getText().toString().trim();
            if (TextUtils.isEmpty(valStr) || TextUtils.isEmpty(addrStr)) {
                txtValueResult.setText("請輸入整數值和位址");
                return;
            }
            try {
                int value = Integer.parseInt(valStr);
                int addr = Integer.parseInt(addrStr) & 0xFF;
                byte[] data = MifareUtils.encodeValueBlock(value, (byte)addr);
                StringBuilder sb = new StringBuilder("編碼結果 (16 bytes):\n");
                for (byte b : data) sb.append(String.format("%02X ", b));
                txtValueResult.setText(sb.toString().trim());
            } catch (Exception e) {
                txtValueResult.setText("編碼失敗: " + e.getMessage());
            }
        });

        btnCalcBcc.setOnClickListener(v -> {
            String input = editBccUid.getText().toString().trim();
            if (TextUtils.isEmpty(input)) {
                txtBccResult.setText("請輸入 UID");
                return;
            }
            txtBccResult.setText(MifareUtils.calculateBcc(input));
        });

        btnShowHexAscii.setOnClickListener(v -> {
            String input = editHexAscii.getText().toString().trim().replace(" ", "");
            if (TextUtils.isEmpty(input)) {
                txtHexAsciiResult.setText("請輸入 hex 資料");
                return;
            }
            try {
                byte[] data = hexToBytes(input);
                txtHexAsciiResult.setText(MifareUtils.hexWithAscii(data));
            } catch (Exception e) {
                txtHexAsciiResult.setText("轉換失敗: " + e.getMessage());
            }
        });

        buildCategoryButtons();

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        Intent intent = new Intent(this, getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_MUTABLE;
        pendingIntent = PendingIntent.getActivity(this, 0, intent, flags);
        nfcFilters = new IntentFilter[]{
                new IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
                new IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED),
                new IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
        };
    }

    /** 由 ToolCatalog 產生分類按鈕（點擊開 ToolsCategoryActivity） */
    private void buildCategoryButtons() {
        categoryContainer.removeAllViews();
        TextView summary = findViewById(R.id.txtToolsSummary);
        if (summary != null) {
            summary.setText("共 " + ToolCatalog.categories().size() + " 類 · "
                    + ToolCatalog.totalEntries() + " 個工具（原按鈕功能不變）");
        }
        for (ToolCatalog.Category cat : ToolCatalog.categories()) {
            MaterialButton btn = new MaterialButton(this);
            btn.setText(cat.name + "（" + cat.entries.size() + "）\n" + cat.desc);
            btn.setAllCaps(false);
            btn.setCornerRadius(dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                Intent i = new Intent(this, ToolsCategoryActivity.class);
                i.putExtra(ToolsCategoryActivity.EXTRA_CATEGORY, cat.id);
                startActivity(i);
            });
            categoryContainer.addView(btn);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nfcAdapter != null)
            nfcAdapter.enableForegroundDispatch(this, pendingIntent, nfcFilters, null);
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
            Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
            if (tag != null) {
                pendingTag = tag;
                showNfcToolDialog();
            }
        }
    }

    private void showNfcToolDialog() {
        String[] items = {"標籤資訊 (TagInfoActivity)", "記憶體 Dump", "NTAG 進階工具",
                "EMV 信用卡讀取", "卡片指紋辨識", "NFC 流量監聽", "廠商區塊寫入",
                "金鑰測試", "寫入 (WriteActivity)", "格式化 (TagFormat)"};
        String[] activities = {"TagInfoActivity", "MemoryDumpActivity", "NtagActivity",
                "EmvCardActivity", "CardFingerprintActivity", "NfcMonitorActivity", "WriteBlock0Activity",
                "KeyManagementActivity", "WriteActivity", "TagFormatActivity"};

        new AlertDialog.Builder(this)
                .setTitle("偵測到 NFC 卡片 — 選擇工具")
                .setItems(items, (dialog, which) -> {
                    try {
                        Class<?> cls = Class.forName("com.helirfid." + activities[which]);
                        Intent i = new Intent(this, cls);
                        i.putExtra(NfcAdapter.EXTRA_TAG, pendingTag);
                        startActivity(i);
                    } catch (ClassNotFoundException e) {
                        Toast.makeText(this, "啟動失敗", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private byte[] hexToBytes(String s) {
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                    + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }
}
