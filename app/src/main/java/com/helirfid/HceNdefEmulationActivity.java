package com.helirfid;

import android.content.Intent;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * NDEF HCE 模擬（方向 B）：
 * - 多筆 NDEF 記錄（文字／網址／電話／簡訊），可新增／刪除／上下調整順序
 * - 套用 → HceSimulationService.applyItems()（HCE NDEF Type 4，AID D2760000850101）
 * - 外部寫入（0xD6 UPDATE BINARY）→ service 解析回記錄清單並記時間，回到此頁會顯示「已被外部寫入」
 */
public class HceNdefEmulationActivity extends BaseNfcActivity {

    EditText editText, editUrl, editPhone, editSmsNumber, editSmsText;
    RadioGroup radioType;
    CheckBox chkEnabled;
    Button btnStart, btnStop, btnClear, btnReadTag, btnAddRecord;
    TextView txtStatus, txtWritten;
    LinearLayout recordsBox;

    private final List<NdefItem> items = new ArrayList<>();
    private long lastWrittenSeen = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hce_ndef_emulation);

        editText = findViewById(R.id.editHceNdefText);
        editUrl = findViewById(R.id.editHceNdefUrl);
        editPhone = findViewById(R.id.editHceNdefPhone);
        editSmsNumber = findViewById(R.id.editHceNdefSmsNumber);
        editSmsText = findViewById(R.id.editHceNdefSmsText);
        radioType = findViewById(R.id.radioHceNdefType);
        chkEnabled = findViewById(R.id.chkHceNdefEnabled);
        btnStart = findViewById(R.id.btnHceNdefStart);
        btnStop = findViewById(R.id.btnHceNdefStop);
        btnClear = findViewById(R.id.btnHceNdefClear);
        btnReadTag = findViewById(R.id.btnHceNdefReadTag);
        btnAddRecord = findViewById(R.id.btnHceNdefAddRecord);
        txtStatus = findViewById(R.id.txtHceNdefStatus);
        txtWritten = findViewById(R.id.txtHceNdefWritten);
        recordsBox = findViewById(R.id.hceNdefRecords);

        boolean isActive = HceSimulationService.isCustomNdefActive(this)
                || !HceSimulationService.getItems(this).isEmpty();
        chkEnabled.setChecked(isActive);
        updateStatus(isActive);
        restoreSavedNdefData();

        items.clear();
        items.addAll(HceSimulationService.getItems(this));
        lastWrittenSeen = HceSimulationService.getWrittenAt(this);
        renderRecords();
        refreshWritten();

        btnAddRecord.setOnClickListener(v -> addRecord());

        btnStart.setOnClickListener(v -> startEmulation());
        btnStop.setOnClickListener(v -> stopEmulation());
        btnClear.setOnClickListener(v -> {
            editText.setText("");
            editUrl.setText("");
            editPhone.setText("");
            editSmsNumber.setText("");
            editSmsText.setText("");
            items.clear();
            HceSimulationService.clearItems(this);
            renderRecords();
            txtStatus.setText("已清除模擬內容");
        });

        btnReadTag.setOnClickListener(v ->
                txtStatus.setText("請將 NDEF 標籤靠近手機以讀取內容"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        long w = HceSimulationService.getWrittenAt(this);
        if (w > lastWrittenSeen) {
            lastWrittenSeen = w;
            items.clear();
            items.addAll(HceSimulationService.getItems(this));
            renderRecords();
            txtStatus.setText("已被外部寫入（" + fmtTime(w) + "）→ 已更新記錄清單");
        }
        refreshWritten();
    }

    private static String fmtTime(long t) {
        if (t <= 0) return "-";
        return new java.text.SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new java.util.Date(t));
    }

    private void refreshWritten() {
        long w = HceSimulationService.getWrittenAt(this);
        byte[] ndef = HceSimulationService.buildNdefBytes(items);
        txtWritten.setText("目前 " + items.size() + " 筆（NDEF " + ndef.length + " bytes）"
                + (w > 0 ? " · 外部寫入：" + fmtTime(w) : " · 外部寫入：尚未偵測到"));
    }

    // ── 多筆記錄 ────────────────────────────────────────

    /** 依上方類型＋欄位組出一筆 NdefItem（失敗回 null 並 Toast） */
    private NdefItem readInput() {
        int selected = radioType.getCheckedRadioButtonId();
        if (selected == R.id.radioHceNdefText) {
            String text = editText.getText().toString().trim();
            if (text.isEmpty()) { Toast.makeText(this, "請輸入文字", Toast.LENGTH_SHORT).show(); return null; }
            return new NdefItem(NdefItem.TYPE_TEXT, text);
        } else if (selected == R.id.radioHceNdefUrl) {
            String url = editUrl.getText().toString().trim();
            if (url.isEmpty()) { Toast.makeText(this, "請輸入網址", Toast.LENGTH_SHORT).show(); return null; }
            if (!url.startsWith("http") && !url.contains("://")) url = "https://" + url;
            return new NdefItem(NdefItem.TYPE_URL, url);
        } else if (selected == R.id.radioHceNdefPhone) {
            String phone = editPhone.getText().toString().trim();
            if (phone.isEmpty()) { Toast.makeText(this, "請輸入電話號碼", Toast.LENGTH_SHORT).show(); return null; }
            return new NdefItem(NdefItem.TYPE_PHONE, phone);
        } else if (selected == R.id.radioHceNdefSms) {
            String number = editSmsNumber.getText().toString().trim();
            String body = editSmsText.getText().toString().trim();
            if (number.isEmpty()) { Toast.makeText(this, "請輸入號碼", Toast.LENGTH_SHORT).show(); return null; }
            return new NdefItem(NdefItem.TYPE_SMS, number + "|" + body);
        }
        return null;
    }

    private void addRecord() {
        NdefItem it = readInput();
        if (it == null) return;
        items.add(it);
        renderRecords();
        refreshWritten();
    }

    private void renderRecords() {
        recordsBox.removeAllViews();
        if (items.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("（尚無記錄，按「啟動模擬」會直接用上方欄位建立 1 筆）");
            tv.setTextColor(0xFFA0A0A0);
            tv.setTextSize(12);
            recordsBox.addView(tv);
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            NdefItem it = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView tv = new TextView(this);
            tv.setText((i + 1) + ". " + it.typeName() + "：" + it.value);
            tv.setTextColor(0xFFFFFFFF);
            tv.setTextSize(13);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(tv);

            row.addView(smallBtn("↑", v -> move(idx, -1)));
            row.addView(smallBtn("↓", v -> move(idx, 1)));
            row.addView(smallBtn("✕", v -> {
                items.remove(idx);
                renderRecords();
                refreshWritten();
            }));
            recordsBox.addView(row);
        }
    }

    private Button smallBtn(String label, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setMinimumWidth(0);
        b.setPadding(8, 0, 8, 0);
        b.setTextColor(0xFFFFFFFF);
        b.setOnClickListener(l);
        return b;
    }

    private void move(int idx, int delta) {
        int to = idx + delta;
        if (to < 0 || to >= items.size()) return;
        NdefItem tmp = items.get(idx);
        items.set(idx, items.get(to));
        items.set(to, tmp);
        renderRecords();
        refreshWritten();
    }

    // ── 讀標籤 ──────────────────────────────────────────

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Tag tag = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
        if (tag == null) return;

        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            txtStatus.setText("此標籤不支援 NDEF");
            return;
        }

        try {
            ndef.connect();
            NdefMessage msg = ndef.getNdefMessage();
            ndef.close();

            if (msg == null) {
                txtStatus.setText("標籤無 NDEF 資料");
                return;
            }

            StringBuilder sb = new StringBuilder("=== 標籤 NDEF 內容 ===\n");
            List<NdefItem> read = NdefCodec.decodeMessage(msg.toByteArray());
            for (NdefItem it : read) {
                sb.append(it.typeName()).append(": ").append(it.value).append("\n");
                items.add(it);
            }
            // 仍保留舊行為：把第一筆填進編輯欄位
            if (!read.isEmpty()) {
                NdefItem first = read.get(0);
                if (first.type == NdefItem.TYPE_URL) {
                    editUrl.setText(first.value);
                    radioType.check(R.id.radioHceNdefUrl);
                } else if (first.type == NdefItem.TYPE_PHONE) {
                    editPhone.setText(first.value);
                    radioType.check(R.id.radioHceNdefPhone);
                } else if (first.type == NdefItem.TYPE_SMS) {
                    String[] p = first.value.split("\\|", 2);
                    editSmsNumber.setText(p.length > 0 ? p[0] : "");
                    editSmsText.setText(p.length > 1 ? p[1] : "");
                    radioType.check(R.id.radioHceNdefSms);
                } else {
                    editText.setText(first.value);
                    radioType.check(R.id.radioHceNdefText);
                }
            }
            renderRecords();
            refreshWritten();
            sb.append("\n已加入記錄清單（共 ").append(items.size()).append(" 筆），可按「啟動模擬」套用");
            txtStatus.setText(sb.toString());
            vibrate();
        } catch (Exception e) {
            txtStatus.setText("讀取失敗: " + e.getMessage());
        }
    }

    private void restoreSavedNdefData() {
        if (!HceSimulationService.isCustomNdefActive(this)) return;
        int savedType = HceSimulationService.getNdefType(this);
        String savedData = HceSimulationService.getNdefData(this);
        if (savedData == null || savedData.isEmpty()) return;

        switch (savedType) {
            case HceSimulationService.NDEF_TYPE_TEXT:
                editText.setText(savedData);
                radioType.check(R.id.radioHceNdefText);
                txtStatus.setText("已還原上次儲存的文字: " + savedData);
                break;
            case HceSimulationService.NDEF_TYPE_URL:
                editUrl.setText(savedData);
                radioType.check(R.id.radioHceNdefUrl);
                txtStatus.setText("已還原上次儲存的網址: " + savedData);
                break;
            case HceSimulationService.NDEF_TYPE_PHONE:
                editPhone.setText(savedData);
                radioType.check(R.id.radioHceNdefPhone);
                txtStatus.setText("已還原上次儲存的電話: " + savedData);
                break;
            case HceSimulationService.NDEF_TYPE_SMS: {
                String[] parts = savedData.split("\\|", 2);
                editSmsNumber.setText(parts.length > 0 ? parts[0] : "");
                editSmsText.setText(parts.length > 1 ? parts[1] : "");
                radioType.check(R.id.radioHceNdefSms);
                txtStatus.setText("已還原上次儲存的簡訊設定");
                break;
            }
        }
    }

    private void startEmulation() {
        try {
            if (items.isEmpty()) {
                // 沒有記錄清單 → 直接用上方欄位建 1 筆
                NdefItem it = readInput();
                if (it == null) return;
                items.add(it);
            }
            HceSimulationService.applyItems(this, items);
            // 相容舊版單筆設定（舊欄位仍會存一份）
            NdefItem first = items.get(0);
            HceSimulationService.setCustomNdefData(this, toLegacyType(first.type), first.value);

            chkEnabled.setChecked(true);
            renderRecords();
            refreshWritten();
            updateStatus(true);
            Toast.makeText(this, "NDEF HCE 模擬已啟動（" + items.size() + " 筆）", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "啟動失敗: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static int toLegacyType(int itemType) {
        switch (itemType) {
            case NdefItem.TYPE_URL: return HceSimulationService.NDEF_TYPE_URL;
            case NdefItem.TYPE_PHONE: return HceSimulationService.NDEF_TYPE_PHONE;
            case NdefItem.TYPE_SMS: return HceSimulationService.NDEF_TYPE_SMS;
            default: return HceSimulationService.NDEF_TYPE_TEXT;
        }
    }

    private void stopEmulation() {
        HceSimulationService.clearItems(this);
        HceSimulationService.clearCustomNdef(this);
        chkEnabled.setChecked(false);
        updateStatus(false);
        Toast.makeText(this, "NDEF HCE 模擬已停止", Toast.LENGTH_SHORT).show();
    }

    private void updateStatus(boolean enabled) {
        txtStatus.setText(enabled ? "NDEF HCE 模擬中（" + items.size() + " 筆）\n請用其他手機靠近本機背面讀取"
                : "模擬已停止");
    }
}
